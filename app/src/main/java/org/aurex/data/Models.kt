package org.aurex.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

const val STATUS_ACTIVE = "ACTIVE"
const val STATUS_PLANNED = "PLANNED"
const val STATUS_PAUSED = "PAUSED"
const val STATUS_DONE = "DONE"
const val STATUS_DROPPED = "DROPPED"

val ALL_STATUSES = listOf(STATUS_ACTIVE, STATUS_PLANNED, STATUS_PAUSED, STATUS_DONE, STATUS_DROPPED)

const val KIND_TODO = "TODO"
const val KIND_DONE = "DONE"
const val KIND_IDEA = "IDEA"

val ALL_KINDS = listOf(KIND_TODO, KIND_DONE, KIND_IDEA)

fun statusLabel(status: String): String = when (status) {
    STATUS_ACTIVE -> "Working"
    STATUS_PLANNED -> "Planned"
    STATUS_PAUSED -> "Paused"
    STATUS_DONE -> "Done"
    STATUS_DROPPED -> "Dropped"
    else -> status
}

// One card: a project, a game, a book, an idea... its type is a name you choose.
@Entity(tableName = "items")
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String,
    val status: String = STATUS_ACTIVE,
    // "what I am working on right now"
    val nowText: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    // pinned cards stay at the top
    @ColumnInfo(defaultValue = "0") val pinned: Boolean = false
)

// A line inside a card: a task still to do, something already done, or an idea.
@Entity(tableName = "entries", indices = [Index("itemId")])
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val kind: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    // when a task was ticked off (0 = not done)
    val doneAt: Long = 0,
    // due date of a task as a day number (days since 1970-01-01, see dueState), 0 = no date
    @ColumnInfo(defaultValue = "0") val dueDay: Long = 0
)

// The types you can pick for a card. You create and delete them yourself.
@Entity(tableName = "types")
data class ItemType(
    @PrimaryKey val name: String,
    val sortOrder: Int = 0
)

// Returns (done, total) for a card's task list. Ideas do not count.
fun progressOf(entries: List<Entry>): Pair<Int, Int> {
    val done = entries.count { it.kind == KIND_DONE }
    val todo = entries.count { it.kind == KIND_TODO }
    return Pair(done, done + todo)
}
