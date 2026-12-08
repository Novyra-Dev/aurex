package org.aurex.data

import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

const val SORT_RECENT = 0
const val SORT_PROGRESS = 1
const val SORT_AZ = 2

// (done, total) for every card that has tasks.
fun progressByItem(entries: List<Entry>): Map<Long, Pair<Int, Int>> =
    entries.groupBy { it.itemId }.mapValues { progressOf(it.value) }

// Today as a day number (days since 1970-01-01), the same unit as Entry.dueDay.
fun todayDay(): Long = LocalDate.now().toEpochDay()

enum class DueState { NONE, OVERDUE, TODAY, SOON, LATER }

// SOON means within the next 3 days. A dueDay of 0 or less means "no date".
fun dueState(dueDay: Long, today: Long): DueState = when {
    dueDay <= 0 -> DueState.NONE
    dueDay < today -> DueState.OVERDUE
    dueDay == today -> DueState.TODAY
    dueDay - today <= 3 -> DueState.SOON
    else -> DueState.LATER
}

// A day number as plain text that never changes with the phone language, for example 2026-12-20.
fun dueDayLabel(day: Long): String = LocalDate.ofEpochDay(day).toString()

// Tasks with a date come first, the earliest date first. The rest keep the order they were added in.
fun sortTodos(todo: List<Entry>): List<Entry> =
    todo.sortedWith(
        compareBy<Entry>(
            { if (it.dueDay > 0) 0 else 1 },
            { if (it.dueDay > 0) it.dueDay else 0L },
            { it.id }
        )
    )

// How many tasks still to do are past their date. Pass only the entries of cards that are still open.
fun overdueCount(entries: List<Entry>, today: Long): Int =
    entries.count { it.kind == KIND_TODO && dueState(it.dueDay, today) == DueState.OVERDUE }

// The task to do next on each card: the earliest date first, otherwise the oldest task.
fun nextTaskByItem(entries: List<Entry>): Map<Long, String> =
    entries.filter { it.kind == KIND_TODO }
        .groupBy { it.itemId }
        .mapValues { (_, list) -> sortTodos(list).firstOrNull()?.text ?: "" }

// All task, done and idea text of each card in one string, so the home search can look inside cards.
fun searchTextByItem(entries: List<Entry>): Map<Long, String> =
    entries.groupBy { it.itemId }.mapValues { (_, list) -> list.joinToString("\n") { it.text } }

// Backup file name with the date, for example aurex-backup-2026-12-08.json.
fun backupFileName(nowMs: Long): String =
    "aurex-backup-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs)) + ".json"

private const val WEEK_MS = 7L * 24L * 60L * 60L * 1000L

fun doneThisWeek(entries: List<Entry>, nowMs: Long): Int {
    val cutoff = nowMs - WEEK_MS
    return entries.count { it.kind == KIND_DONE && it.doneAt >= cutoff }
}

// Home screen list: filter, then sort, then put pinned cards first.
// "items" must already be in the order you want for SORT_RECENT.
fun filterAndSort(
    items: List<Item>,
    progress: Map<Long, Pair<Int, Int>>,
    query: String,
    typeFilter: String?,
    statusFilter: String?,
    sortMode: Int,
    entryText: Map<Long, String> = emptyMap()
): List<Item> {
    val q = query.trim()
    val filtered = items.filter { item ->
        (typeFilter == null || item.type == typeFilter) &&
            (statusFilter == null || item.status == statusFilter) &&
            (q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.type.contains(q, ignoreCase = true) ||
                item.nowText.contains(q, ignoreCase = true) ||
                item.notes.contains(q, ignoreCase = true) ||
                entryText[item.id]?.contains(q, ignoreCase = true) == true)
    }
    val sorted = when (sortMode) {
        SORT_PROGRESS -> filtered.sortedByDescending { item ->
            val p = progress[item.id]
            if (p == null || p.second == 0) -1f else p.first.toFloat() / p.second
        }
        SORT_AZ -> filtered.sortedBy { it.title.lowercase() }
        else -> filtered
    }
    // The sort is stable, so the chosen order holds inside the pinned and unpinned groups.
    return sorted.sortedByDescending { it.pinned }
}

// Plain-text summary of a card, for the Share button.
fun cardSummary(
    item: Item,
    now: String,
    notes: String,
    todo: List<Entry>,
    done: List<Entry>,
    ideas: List<Entry>
): String = buildString {
    appendLine(item.title)
    appendLine(item.type + " · " + statusLabel(item.status))
    if (now.isNotBlank()) {
        appendLine()
        appendLine("Working on now: " + now.trim())
    }
    if (todo.isNotEmpty()) {
        appendLine()
        appendLine("Remaining:")
        todo.forEach {
            val due = if (it.dueDay > 0) " (due " + dueDayLabel(it.dueDay) + ")" else ""
            appendLine("- [ ] " + it.text + due)
        }
    }
    if (done.isNotEmpty()) {
        appendLine()
        appendLine("Done:")
        done.forEach { appendLine("- [x] " + it.text) }
    }
    if (ideas.isNotEmpty()) {
        appendLine()
        appendLine("Ideas:")
        ideas.forEach { appendLine("- " + it.text) }
    }
    if (notes.isNotBlank()) {
        appendLine()
        appendLine("Notes:")
        appendLine(notes.trim())
    }
}.trim()
