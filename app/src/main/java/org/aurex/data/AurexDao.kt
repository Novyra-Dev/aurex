package org.aurex.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AurexDao {
    // ---- items ----
    @Query("SELECT * FROM items ORDER BY updatedAt DESC")
    fun observeItems(): Flow<List<Item>>

    @Query("SELECT * FROM items")
    suspend fun getItems(): List<Item>

    @Query("SELECT * FROM items WHERE id = :id")
    fun observeItem(id: Long): Flow<Item?>

    @Upsert
    suspend fun upsertItem(item: Item): Long

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("DELETE FROM items")
    suspend fun deleteAllItems()

    @Query("UPDATE items SET notes = :notes, updatedAt = :now WHERE id = :id")
    suspend fun setNotes(id: Long, notes: String, now: Long)

    @Query("UPDATE items SET nowText = :text, updatedAt = :now WHERE id = :id")
    suspend fun setNow(id: Long, text: String, now: Long)

    @Query("UPDATE items SET status = :status, updatedAt = :now WHERE id = :id")
    suspend fun setStatus(id: Long, status: String, now: Long)

    @Query("UPDATE items SET title = :title, type = :type, updatedAt = :now WHERE id = :id")
    suspend fun setTitleAndType(id: Long, title: String, type: String, now: Long)

    @Query("UPDATE items SET updatedAt = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long)

    @Query("UPDATE items SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    // ---- entries ----
    @Query("SELECT * FROM entries")
    fun observeAllEntries(): Flow<List<Entry>>

    @Query("SELECT * FROM entries")
    suspend fun getEntries(): List<Entry>

    @Query("SELECT * FROM entries WHERE itemId = :itemId ORDER BY id")
    fun observeEntries(itemId: Long): Flow<List<Entry>>

    @Upsert
    suspend fun upsertEntry(entry: Entry): Long

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteEntry(id: Long)

    @Query("DELETE FROM entries WHERE itemId = :itemId")
    suspend fun deleteEntriesFor(itemId: Long)

    @Query("UPDATE entries SET text = :text WHERE id = :id")
    suspend fun setEntryText(id: Long, text: String)

    @Query("UPDATE entries SET kind = :kind, doneAt = :doneAt WHERE id = :id")
    suspend fun setEntryKind(id: Long, kind: String, doneAt: Long)

    @Query("UPDATE entries SET dueDay = :dueDay WHERE id = :id")
    suspend fun setEntryDue(id: Long, dueDay: Long)

    @Query("DELETE FROM entries WHERE itemId = :itemId AND kind = 'DONE'")
    suspend fun deleteDoneEntries(itemId: Long)

    @Query("DELETE FROM entries")
    suspend fun deleteAllEntries()

    // ---- types ----
    @Query("SELECT * FROM types ORDER BY sortOrder, name")
    fun observeTypes(): Flow<List<ItemType>>

    @Query("SELECT * FROM types")
    suspend fun getTypes(): List<ItemType>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertType(type: ItemType)

    @Query("DELETE FROM types WHERE name = :name")
    suspend fun deleteType(name: String)

    @Query("SELECT COUNT(*) FROM items WHERE type = :name")
    suspend fun countItemsOfType(name: String): Int
}
