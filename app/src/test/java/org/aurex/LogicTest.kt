package org.aurex

import org.aurex.data.DueState
import org.aurex.data.Entry
import org.aurex.data.Item
import org.aurex.data.KIND_DONE
import org.aurex.data.KIND_IDEA
import org.aurex.data.KIND_TODO
import org.aurex.data.SORT_AZ
import org.aurex.data.SORT_PROGRESS
import org.aurex.data.SORT_RECENT
import org.aurex.data.STATUS_ACTIVE
import org.aurex.data.STATUS_DONE
import org.aurex.data.STATUS_PAUSED
import org.aurex.data.cardSummary
import org.aurex.data.doneThisWeek
import org.aurex.data.dueDayLabel
import org.aurex.data.dueState
import org.aurex.data.overdueCount
import org.aurex.data.sortTodos
import org.aurex.data.filterAndSort
import org.aurex.data.backupFileName
import org.aurex.data.nextTaskByItem
import org.aurex.data.progressByItem
import org.aurex.data.searchTextByItem
import org.junit.Assert.assertEquals
import org.junit.Test

class LogicTest {
    private fun item(
        id: Long,
        title: String,
        type: String = "Project",
        status: String = STATUS_ACTIVE,
        now: String = "",
        notes: String = "",
        pinned: Boolean = false
    ) = Item(id = id, title = title, type = type, status = status, nowText = now, notes = notes, pinned = pinned)

    private fun entry(id: Long, itemId: Long, kind: String, text: String = "t$id", doneAt: Long = 0, dueDay: Long = 0) =
        Entry(id = id, itemId = itemId, kind = kind, text = text, doneAt = doneAt, dueDay = dueDay)

    private val none = emptyMap<Long, Pair<Int, Int>>()

    private fun ids(list: List<Item>) = list.map { it.id }

    // ---- progress and next task ----

    @Test fun progressIsCountedPerCard() {
        val entries = listOf(
            entry(1, 1, KIND_DONE), entry(2, 1, KIND_TODO), entry(3, 2, KIND_IDEA)
        )
        val map = progressByItem(entries)
        assertEquals(Pair(1, 2), map[1L])
        assertEquals(Pair(0, 0), map[2L])
    }

    @Test fun nextTaskIsTheOldestOneStillToDo() {
        val entries = listOf(
            entry(5, 1, KIND_TODO, "later"),
            entry(2, 1, KIND_TODO, "first"),
            entry(1, 1, KIND_DONE, "finished")
        )
        assertEquals("first", nextTaskByItem(entries)[1L])
    }

    @Test fun cardWithNoTaskHasNoNextTask() {
        assertEquals(null, nextTaskByItem(listOf(entry(1, 1, KIND_DONE)))[1L])
    }

    @Test fun doneThisWeekCountsOnlyTheLastSevenDays() {
        val now = 10L * 24L * 60L * 60L * 1000L
        val day = 24L * 60L * 60L * 1000L
        val entries = listOf(
            entry(1, 1, KIND_DONE, doneAt = now - 1 * day),
            entry(2, 1, KIND_DONE, doneAt = now - 6 * day),
            entry(3, 1, KIND_DONE, doneAt = now - 8 * day),
            entry(4, 1, KIND_TODO, doneAt = 0)
        )
        assertEquals(2, doneThisWeek(entries, now))
    }

    // ---- filter ----

    private val library = listOf(
        item(1, "Alpha", type = "Game", now = "level two"),
        item(2, "bravo", type = "Book", status = STATUS_PAUSED, notes = "Great ending"),
        item(3, "Charlie", type = "Game", status = STATUS_DONE)
    )

    @Test fun noFilterKeepsEveryCard() {
        assertEquals(listOf(1L, 2L, 3L), ids(filterAndSort(library, none, "", null, null, SORT_RECENT)))
    }

    @Test fun filterByType() {
        assertEquals(listOf(1L, 3L), ids(filterAndSort(library, none, "", "Game", null, SORT_RECENT)))
    }

    @Test fun filterByStatus() {
        assertEquals(listOf(2L), ids(filterAndSort(library, none, "", null, STATUS_PAUSED, SORT_RECENT)))
    }

    @Test fun typeAndStatusFiltersWorkTogether() {
        assertEquals(listOf(3L), ids(filterAndSort(library, none, "", "Game", STATUS_DONE, SORT_RECENT)))
    }

    @Test fun searchLooksInTitleTypeNowAndNotesIgnoringCase() {
        assertEquals(listOf(2L), ids(filterAndSort(library, none, "BRAVO", null, null, SORT_RECENT)))
        assertEquals(listOf(2L), ids(filterAndSort(library, none, "book", null, null, SORT_RECENT)))
        assertEquals(listOf(1L), ids(filterAndSort(library, none, "level", null, null, SORT_RECENT)))
        assertEquals(listOf(2L), ids(filterAndSort(library, none, "ending", null, null, SORT_RECENT)))
    }

    @Test fun searchIgnoresSpacesAroundTheQuery() {
        assertEquals(listOf(3L), ids(filterAndSort(library, none, "  charlie ", null, null, SORT_RECENT)))
    }

    @Test fun searchWithNoMatchReturnsNothing() {
        assertEquals(emptyList<Long>(), ids(filterAndSort(library, none, "zzz", null, null, SORT_RECENT)))
    }

    // ---- sort ----

    @Test fun sortAZIgnoresCase() {
        val items = listOf(item(1, "banana"), item(2, "Apple"), item(3, "cherry"))
        assertEquals(listOf(2L, 1L, 3L), ids(filterAndSort(items, none, "", null, null, SORT_AZ)))
    }

    @Test fun sortByProgressPutsTheMostDoneFirstAndCardsWithoutTasksLast() {
        val items = listOf(item(1, "a"), item(2, "b"), item(3, "c"))
        val progress = mapOf(1L to Pair(1, 4), 2L to Pair(3, 4), 3L to Pair(0, 0))
        assertEquals(listOf(2L, 1L, 3L), ids(filterAndSort(items, progress, "", null, null, SORT_PROGRESS)))
    }

    @Test fun pinnedCardsComeFirstAndKeepTheChosenOrderInsideEachGroup() {
        val items = listOf(
            item(1, "a"), item(2, "b", pinned = true), item(3, "c"), item(4, "d", pinned = true)
        )
        assertEquals(listOf(2L, 4L, 1L, 3L), ids(filterAndSort(items, none, "", null, null, SORT_RECENT)))
    }

    // ---- share text ----

    @Test fun summaryOfAnEmptyCardIsTwoLines() {
        val text = cardSummary(item(1, "Idea box", type = "Idea"), "", "", emptyList(), emptyList(), emptyList())
        assertEquals("Idea box\nIdea · Working", text)
    }

    @Test fun summaryListsTasksDoneIdeasAndNotes() {
        val text = cardSummary(
            item(1, "Game jam", type = "Project"),
            "  drawing sprites ",
            "  remember snacks  ",
            listOf(entry(1, 1, KIND_TODO, "write code")),
            listOf(entry(2, 1, KIND_DONE, "pick a theme")),
            listOf(entry(3, 1, KIND_IDEA, "add music"))
        )
        val expected = listOf(
            "Game jam",
            "Project · Working",
            "",
            "Working on now: drawing sprites",
            "",
            "Remaining:",
            "- [ ] write code",
            "",
            "Done:",
            "- [x] pick a theme",
            "",
            "Ideas:",
            "- add music",
            "",
            "Notes:",
            "remember snacks"
        ).joinToString("\n")
        assertEquals(expected, text)
    }
    // ---- search inside tasks and ideas (0.4.0) ----
    @Test fun searchTextJoinsAllLinesOfACard() {
        val map = searchTextByItem(
            listOf(
                entry(1, 1, KIND_TODO, "buy milk"),
                entry(2, 1, KIND_IDEA, "add music"),
                entry(3, 2, KIND_DONE, "pick a theme")
            )
        )
        assertEquals("buy milk\nadd music", map[1L])
        assertEquals("pick a theme", map[2L])
    }

    @Test fun searchFindsTextInsideTasksIgnoringCase() {
        val items = listOf(item(1, "Alpha"), item(2, "Bravo"))
        val text = mapOf(1L to "Write the INTRO", 2L to "fix bug")
        assertEquals(listOf(1L), ids(filterAndSort(items, none, "intro", null, null, SORT_RECENT, text)))
        assertEquals(listOf(2L), ids(filterAndSort(items, none, "bug", null, null, SORT_RECENT, text)))
    }

    @Test fun searchWithoutTaskTextStillWorks() {
        val items = listOf(item(1, "Alpha"), item(2, "Bravo"))
        assertEquals(listOf(2L), ids(filterAndSort(items, none, "bravo", null, null, SORT_RECENT)))
    }

    @Test fun backupFileNameHasTheDate() {
        val saved = java.util.TimeZone.getDefault()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
        try {
            // 2026-12-08 12:00 UTC
            assertEquals("aurex-backup-2026-12-08.json", backupFileName(1796731200000L))
        } finally {
            java.util.TimeZone.setDefault(saved)
        }
    }

    // ---- due dates (0.6.0) ----
    // Day numbers: 20000 is an arbitrary "today" for these tests.

    @Test fun noDateMeansNoDueState() {
        assertEquals(DueState.NONE, dueState(0, 20000))
    }

    @Test fun dueStateFollowsTheDay() {
        assertEquals(DueState.OVERDUE, dueState(19999, 20000))
        assertEquals(DueState.TODAY, dueState(20000, 20000))
        assertEquals(DueState.SOON, dueState(20001, 20000))
        assertEquals(DueState.SOON, dueState(20003, 20000))
        assertEquals(DueState.LATER, dueState(20004, 20000))
    }

    @Test fun datedTasksComeFirstEarliestFirst() {
        val sorted = sortTodos(
            listOf(
                entry(1, 1, KIND_TODO, "no date"),
                entry(2, 1, KIND_TODO, "late one", dueDay = 20010),
                entry(3, 1, KIND_TODO, "early one", dueDay = 20001),
                entry(4, 1, KIND_TODO, "also no date")
            )
        )
        assertEquals(listOf("early one", "late one", "no date", "also no date"), sorted.map { it.text })
    }

    @Test fun tasksWithTheSameDateKeepTheirOrder() {
        val sorted = sortTodos(
            listOf(
                entry(7, 1, KIND_TODO, "b", dueDay = 20005),
                entry(3, 1, KIND_TODO, "a", dueDay = 20005)
            )
        )
        assertEquals(listOf("a", "b"), sorted.map { it.text })
    }

    @Test fun nextTaskPrefersTheEarliestDate() {
        val entries = listOf(
            entry(1, 1, KIND_TODO, "oldest, no date"),
            entry(2, 1, KIND_TODO, "dated", dueDay = 20002)
        )
        assertEquals("dated", nextTaskByItem(entries)[1L])
    }

    @Test fun overdueCountsOnlyLateTasksStillToDo() {
        val entries = listOf(
            entry(1, 1, KIND_TODO, dueDay = 19990),
            entry(2, 1, KIND_TODO, dueDay = 20000),
            entry(3, 1, KIND_TODO, dueDay = 0),
            entry(4, 1, KIND_DONE, dueDay = 19990),
            entry(5, 2, KIND_TODO, dueDay = 19999)
        )
        assertEquals(2, overdueCount(entries, 20000))
    }

    @Test fun dueDayLabelIsAnIsoDate() {
        // day 0 is 1970-01-01, so 20000 days later is 2024-10-04
        assertEquals("1970-01-01", dueDayLabel(0))
        assertEquals("2024-10-04", dueDayLabel(20000))
    }

    @Test fun shareTextShowsTheDueDate() {
        val text = cardSummary(
            item(1, "Alpha"), "", "",
            listOf(entry(1, 1, KIND_TODO, "ship it", dueDay = 20000), entry(2, 1, KIND_TODO, "relax")),
            emptyList(), emptyList()
        )
        assertEquals(
            listOf("Alpha", "Project · Working", "", "Remaining:", "- [ ] ship it (due 2024-10-04)", "- [ ] relax")
                .joinToString("\n"),
            text
        )
    }
}
