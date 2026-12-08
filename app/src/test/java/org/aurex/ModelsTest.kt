package org.aurex

import org.aurex.data.ALL_STATUSES
import org.aurex.data.Entry
import org.aurex.data.KIND_DONE
import org.aurex.data.KIND_IDEA
import org.aurex.data.KIND_TODO
import org.aurex.data.STATUS_ACTIVE
import org.aurex.data.progressOf
import org.aurex.data.statusLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class ModelsTest {
    private fun entry(kind: String, id: Long = 0) = Entry(id = id, itemId = 1, kind = kind, text = "x")

    @Test fun progressCountsDoneOverDonePlusTodo() {
        val list = listOf(entry(KIND_DONE), entry(KIND_DONE), entry(KIND_TODO))
        assertEquals(Pair(2, 3), progressOf(list))
    }

    @Test fun progressIgnoresIdeas() {
        val list = listOf(entry(KIND_IDEA), entry(KIND_IDEA), entry(KIND_TODO))
        assertEquals(Pair(0, 1), progressOf(list))
    }

    @Test fun progressOfNothingIsZero() {
        assertEquals(Pair(0, 0), progressOf(emptyList()))
    }

    @Test fun statusLabelsAreReadable() {
        assertEquals("Working", statusLabel(STATUS_ACTIVE))
        assertEquals("Planned", statusLabel("PLANNED"))
        assertEquals("Paused", statusLabel("PAUSED"))
        assertEquals("Done", statusLabel("DONE"))
        assertEquals("Dropped", statusLabel("DROPPED"))
    }

    @Test fun unknownStatusIsShownAsIs() {
        assertEquals("WHATEVER", statusLabel("WHATEVER"))
    }

    @Test fun everyStatusHasAFriendlyLabel() {
        ALL_STATUSES.forEach { assertEquals(false, statusLabel(it) == it) }
    }
}
