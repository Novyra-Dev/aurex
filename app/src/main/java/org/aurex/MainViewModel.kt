package org.aurex

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.aurex.data.ALL_KINDS
import org.aurex.data.ALL_STATUSES
import org.aurex.data.AppDatabase
import org.aurex.data.Entry
import org.aurex.data.Item
import org.aurex.data.ItemType
import org.aurex.data.KIND_DONE
import org.aurex.data.KIND_TODO
import org.aurex.data.STATUS_ACTIVE
import org.json.JSONArray
import org.json.JSONObject

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).dao()

    val items: StateFlow<List<Item>> = dao.observeItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val types: StateFlow<List<ItemType>> = dao.observeTypes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allEntries: StateFlow<List<Entry>> = dao.observeAllEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

    fun deleteItem(id: Long) {
        viewModelScope.launch {
            dao.deleteEntriesFor(id)
            dao.deleteItem(id)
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
            dao.upsertEntry(entry.copy(kind = KIND_DONE, doneAt = now))
            dao.touch(entry.itemId, now)
        }
    }

    // Un-tick: back to "Remaining".
    fun untick(entry: Entry) {
        viewModelScope.launch {
            dao.upsertEntry(entry.copy(kind = KIND_TODO, doneAt = 0))
            dao.touch(entry.itemId, System.currentTimeMillis())
        }
    }

    // Turn an idea into a real task.
    fun promote(entry: Entry) {
        viewModelScope.launch {
            dao.upsertEntry(entry.copy(kind = KIND_TODO))
            dao.touch(entry.itemId, System.currentTimeMillis())
        }
    }

    fun deleteEntry(entry: Entry) {
        viewModelScope.launch { dao.deleteEntry(entry.id) }
    }

    // ---- types ----
    fun addType(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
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
            dao.deleteAllEntries()
            dao.deleteAllItems()
        }
    }

    // ---- backup: one plain JSON file ----
    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val byItem = dao.getEntries().groupBy { it.itemId }
        val itemsArr = JSONArray()
        dao.getItems().forEach { i ->
            val lines = JSONArray()
            byItem[i.id].orEmpty().forEach { e ->
                lines.put(
                    JSONObject()
                        .put("kind", e.kind)
                        .put("text", e.text)
                        .put("createdAt", e.createdAt)
                        .put("doneAt", e.doneAt)
                )
            }
            itemsArr.put(
                JSONObject()
                    .put("title", i.title)
                    .put("type", i.type)
                    .put("status", i.status)
                    .put("now", i.nowText)
                    .put("notes", i.notes)
                    .put("createdAt", i.createdAt)
                    .put("updatedAt", i.updatedAt)
                    .put("pinned", i.pinned)
                    .put("entries", lines)
            )
        }
        val typesArr = JSONArray()
        dao.getTypes().sortedBy { it.sortOrder }.forEach { typesArr.put(it.name) }
        JSONObject()
            .put("app", "aurex")
            .put("version", 1)
            .put("types", typesArr)
            .put("items", itemsArr)
            .toString(2)
    }

    // Import adds cards that are not already there (same title + type). Returns how many were added.
    suspend fun importJson(text: String): Int = withContext(Dispatchers.IO) {
        val root = JSONObject(text)
        var order = dao.getTypes().size

        val typeNames = root.optJSONArray("types")
        if (typeNames != null) {
            for (i in 0 until typeNames.length()) {
                val name = typeNames.optString(i).trim()
                if (name.isNotEmpty()) dao.insertType(ItemType(name, order++))
            }
        }

        val arr = root.getJSONArray("items")
        val known = dao.getItems().map { it.title.lowercase() + "|" + it.type.lowercase() }.toMutableSet()
        val nowMs = System.currentTimeMillis()
        var added = 0
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val title = o.optString("title").trim()
            if (title.isEmpty()) continue
            val type = o.optString("type").trim().ifEmpty { "General" }
            if (!known.add(title.lowercase() + "|" + type.lowercase())) continue
            dao.insertType(ItemType(type, order++))
            val status = o.optString("status")
            val newId = dao.upsertItem(
                Item(
                    title = title,
                    type = type,
                    status = if (status in ALL_STATUSES) status else STATUS_ACTIVE,
                    nowText = o.optString("now"),
                    notes = o.optString("notes"),
                    createdAt = o.optLong("createdAt", nowMs),
                    updatedAt = o.optLong("updatedAt", nowMs),
                    pinned = o.optBoolean("pinned", false)
                )
            )
            val lines = o.optJSONArray("entries")
            if (lines != null) {
                for (j in 0 until lines.length()) {
                    val e = lines.getJSONObject(j)
                    val kind = e.optString("kind")
                    val lineText = e.optString("text").trim()
                    if (lineText.isEmpty() || kind !in ALL_KINDS) continue
                    dao.upsertEntry(
                        Entry(
                            itemId = newId,
                            kind = kind,
                            text = lineText,
                            createdAt = e.optLong("createdAt", nowMs),
                            doneAt = e.optLong("doneAt", 0)
                        )
                    )
                }
            }
            added++
        }
        added
    }
}
