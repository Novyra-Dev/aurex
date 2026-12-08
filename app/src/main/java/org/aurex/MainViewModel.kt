package org.aurex

import android.app.Application
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.aurex.data.AppDatabase
import org.aurex.data.Entry
import org.aurex.data.Item
import org.aurex.data.ItemType
import org.aurex.data.KIND_DONE
import org.aurex.data.KIND_TODO
import org.aurex.data.backupKey
import org.aurex.data.decodeBackup
import org.aurex.data.encodeBackup
import org.aurex.data.selectNew

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val dao = db.dao()

    val items: StateFlow<List<Item>> = dao.observeItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val types: StateFlow<List<ItemType>> = dao.observeTypes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allEntries: StateFlow<List<Entry>> = dao.observeAllEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Home screen search, filters, sort and scroll position. They live here, so they are still
    // there after you open a card and come back.
    var query by mutableStateOf("")
    var typeFilter by mutableStateOf<String?>(null)
    var statusFilter by mutableStateOf<String?>(null)
    var sortMode by mutableStateOf(0)
    val homeListState = LazyListState()

    fun item(id: Long): Flow<Item?> = dao.observeItem(id)

    fun entries(itemId: Long): Flow<List<Entry>> = dao.observeEntries(itemId)

    // ---- cards ----
    fun createItem(title: String, type: String, notes: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = dao.upsertItem(Item(title = title.trim(), type = type, notes = notes))
            onCreated(id)
        }
    }

    fun rename(id: Long, title: String, type: String) {
        viewModelScope.launch { dao.setTitleAndType(id, title.trim(), type, System.currentTimeMillis()) }
    }

    fun setPinned(id: Long, pinned: Boolean) {
        viewModelScope.launch { dao.setPinned(id, pinned) }
    }

    fun setStatus(id: Long, status: String) {
        viewModelScope.launch { dao.setStatus(id, status, System.currentTimeMillis()) }
    }

    fun setNow(id: Long, text: String) {
        viewModelScope.launch { dao.setNow(id, text.trim(), System.currentTimeMillis()) }
    }

    fun setNotes(id: Long, notes: String) {
        viewModelScope.launch { dao.setNotes(id, notes, System.currentTimeMillis()) }
    }

    // One transaction, so a card is never left without its tasks, or tasks without their card.
    fun deleteItem(id: Long) {
        viewModelScope.launch {
            db.withTransaction {
                dao.deleteEntriesFor(id)
                dao.deleteItem(id)
            }
        }
    }

    // ---- lines inside a card ----
    fun addEntry(itemId: Long, kind: String, text: String) {
        viewModelScope.launch {
            dao.upsertEntry(Entry(itemId = itemId, kind = kind, text = text.trim()))
            dao.touch(itemId, System.currentTimeMillis())
        }
    }

    // Tick a task: it moves from "Remaining" to "Done" with today's date.
    fun tick(entry: Entry) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            dao.setEntryKind(entry.id, KIND_DONE, now)
            dao.touch(entry.itemId, now)
        }
    }

    // Un-tick: back to "Remaining".
    fun untick(entry: Entry) {
        viewModelScope.launch {
            dao.setEntryKind(entry.id, KIND_TODO, 0)
            dao.touch(entry.itemId, System.currentTimeMillis())
        }
    }

    // Turn an idea into a real task.
    fun promote(entry: Entry) {
        viewModelScope.launch {
            dao.setEntryKind(entry.id, KIND_TODO, 0)
            dao.touch(entry.itemId, System.currentTimeMillis())
        }
    }

    fun deleteEntry(entry: Entry) {
        viewModelScope.launch {
            db.withTransaction {
                dao.deleteEntry(entry.id)
                dao.touch(entry.itemId, System.currentTimeMillis())
            }
        }
    }

    // Set or change the due date of a task. dueDay 0 removes the date.
    fun setDue(entry: Entry, dueDay: Long) {
        viewModelScope.launch {
            db.withTransaction {
                dao.setEntryDue(entry.id, dueDay.coerceAtLeast(0))
                dao.touch(entry.itemId, System.currentTimeMillis())
            }
        }
    }

    // Change the text of a task, a done task or an idea. Empty or unchanged text does nothing.
    fun editEntry(entry: Entry, text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || clean == entry.text) return
        viewModelScope.launch {
            db.withTransaction {
                dao.setEntryText(entry.id, clean)
                dao.touch(entry.itemId, System.currentTimeMillis())
            }
        }
    }

    // Remove every ticked task of one card in one step.
    fun clearDone(itemId: Long) {
        viewModelScope.launch {
            db.withTransaction {
                dao.deleteDoneEntries(itemId)
                dao.touch(itemId, System.currentTimeMillis())
            }
        }
    }

    // ---- types ----
    fun addType(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        // "book" and "Book" are the same type.
        if (types.value.any { it.name.equals(clean, ignoreCase = true) }) return
        viewModelScope.launch { dao.insertType(ItemType(clean, types.value.size)) }
    }

    // A type that cards still use cannot be deleted. onResult(false) tells the screen why.
    fun deleteType(name: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            if (dao.countItemsOfType(name) > 0) {
                onResult(false)
            } else {
                dao.deleteType(name)
                onResult(true)
            }
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            db.withTransaction {
                dao.deleteAllEntries()
                dao.deleteAllItems()
            }
        }
    }

    // ---- backup: one plain JSON file (the format lives in data/Backup.kt) ----
    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        encodeBackup(dao.getTypes(), dao.getItems(), dao.getEntries())
    }

    // Import adds cards that are not already there (same title + type). Returns how many were added.
    // The whole file is checked first and everything is saved in one transaction, so a bad file
    // changes nothing. Throws BackupException with a message you can show.
    suspend fun importJson(text: String): Int = withContext(Dispatchers.IO) {
        val data = decodeBackup(text)
        db.withTransaction {
            val existing = dao.getTypes()
            var order = existing.size
            // lower-case name -> the name as it is stored, so "book" and "Book" stay one type
            val typeByLower = existing.associate { it.name.lowercase() to it.name }.toMutableMap()
            fun resolveType(name: String): String = typeByLower.getOrPut(name.lowercase()) { name }
            data.types.forEach { name ->
                val before = typeByLower.size
                val resolved = resolveType(name)
                if (typeByLower.size > before) dao.insertType(ItemType(resolved, order++))
            }
            val known = dao.getItems().map { backupKey(it.title, it.type) }.toSet()
            val fresh = selectNew(data.cards, known)
            for (card in fresh) {
                val before = typeByLower.size
                val cardType = resolveType(card.type)
                if (typeByLower.size > before) dao.insertType(ItemType(cardType, order++))
                val newId = dao.upsertItem(
                    Item(
                        title = card.title,
                        type = cardType,
                        status = card.status,
                        nowText = card.now,
                        notes = card.notes,
                        createdAt = card.createdAt,
                        updatedAt = card.updatedAt,
                        pinned = card.pinned
                    )
                )
                for (line in card.lines) {
                    dao.upsertEntry(
                        Entry(
                            itemId = newId,
                            kind = line.kind,
                            text = line.text,
                            createdAt = line.createdAt,
                            doneAt = line.doneAt,
                            dueDay = line.dueDay
                        )
                    )
                }
            }
            fresh.size
        }
    }
}
