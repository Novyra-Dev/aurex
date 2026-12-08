package org.aurex

import org.aurex.data.BACKUP_VERSION
import org.aurex.data.BackupCard
import org.aurex.data.BackupException
import org.aurex.data.Entry
import org.aurex.data.Item
import org.aurex.data.ItemType
import org.aurex.data.KIND_DONE
import org.aurex.data.KIND_IDEA
import org.aurex.data.KIND_TODO
import org.aurex.data.STATUS_ACTIVE
import org.aurex.data.STATUS_PAUSED
import org.aurex.data.backupKey
import org.aurex.data.decodeBackup
import org.aurex.data.encodeBackup
import org.aurex.data.selectNew
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupTest {
    private fun failsWith(text: String): String {
        try {
            decodeBackup(text)
        } catch (e: BackupException) {
            return e.message ?: ""
        }
        fail("Expected a BackupException")
        return ""
    }

    @Test fun roundTripKeepsEverything() {
        val types = listOf(ItemType("Game", 1), ItemType("Book", 0))
        val items = listOf(
            Item(
                id = 7, title = "Zelda", type = "Game", status = STATUS_PAUSED,
                nowText = "Dungeon 3", notes = "n", createdAt = 100, updatedAt = 200, pinned = true
            )
        )
        val entries = listOf(
            Entry(id = 1, itemId = 7, kind = KIND_TODO, text = "Find the key", createdAt = 110),
            Entry(id = 2, itemId = 7, kind = KIND_DONE, text = "Beat boss", createdAt = 120, doneAt = 130),
            Entry(id = 3, itemId = 7, kind = KIND_IDEA, text = "Try speedrun", createdAt = 140)
        )

        val data = decodeBackup(encodeBackup(types, items, entries))

        assertEquals(listOf("Book", "Game"), data.types)
        assertEquals(1, data.cards.size)
        val card = data.cards[0]
        assertEquals("Zelda", card.title)
        assertEquals("Game", card.type)
        assertEquals(STATUS_PAUSED, card.status)
        assertEquals("Dungeon 3", card.now)
        assertEquals("n", card.notes)
        assertEquals(100L, card.createdAt)
        assertEquals(200L, card.updatedAt)
        assertTrue(card.pinned)
        assertEquals(3, card.lines.size)
        assertEquals(KIND_DONE, card.lines[1].kind)
        assertEquals(130L, card.lines[1].doneAt)
    }

    @Test fun exportWritesAppNameAndVersion() {
        val root = JSONObject(encodeBackup(emptyList(), emptyList(), emptyList()))
        assertEquals("aurex", root.getString("app"))
        assertEquals(BACKUP_VERSION, root.getInt("version"))
    }

    @Test fun emptyBackupLoadsWithNoCards() {
        val data = decodeBackup(encodeBackup(emptyList(), emptyList(), emptyList()))
        assertEquals(0, data.cards.size)
        assertEquals(0, data.types.size)
    }

    @Test fun oldBackupWithoutOptionalFieldsStillLoads() {
        val data = decodeBackup("""{"items":[{"title":"Old card","type":"Book"}]}""", nowMs = 555)
        assertEquals(1, data.cards.size)
        val card = data.cards[0]
        assertEquals(STATUS_ACTIVE, card.status)
        assertFalse(card.pinned)
        assertEquals(555L, card.createdAt)
        assertEquals(0, card.lines.size)
        assertEquals(0, data.types.size)
    }

    @Test fun blankTitleIsSkippedAndBlankTypeBecomesGeneral() {
        val data = decodeBackup("""{"items":[{"title":"  ","type":"A"},{"title":" Keep ","type":""}]}""")
        assertEquals(1, data.cards.size)
        assertEquals("Keep", data.cards[0].title)
        assertEquals("General", data.cards[0].type)
    }

    @Test fun unknownStatusFallsBackToWorking() {
        val data = decodeBackup("""{"items":[{"title":"A","type":"B","status":"NOPE"}]}""")
        assertEquals(STATUS_ACTIVE, data.cards[0].status)
    }

    @Test fun badLinesAreSkipped() {
        val text = """{"items":[{"title":"A","type":"B","entries":[
            {"kind":"TODO","text":"good"},
            {"kind":"WRONG","text":"bad kind"},
            {"kind":"IDEA","text":"   "}
        ]}]}"""
        val lines = decodeBackup(text).cards[0].lines
        assertEquals(1, lines.size)
        assertEquals("good", lines[0].text)
    }

    @Test fun typeNamesAreTrimmedAndEmptyOnesDropped() {
        val data = decodeBackup("""{"types":[" Game ","",  "Book"],"items":[]}""")
        assertEquals(listOf("Game", "Book"), data.types)
    }

    @Test fun rejectsEmptyFile() {
        assertEquals("This file is empty.", failsWith("   "))
    }

    @Test fun rejectsFileThatIsNotJson() {
        assertEquals("This is not an Aurex backup file.", failsWith("hello"))
    }

    @Test fun rejectsJsonWithoutItems() {
        assertEquals("This is not an Aurex backup file.", failsWith("""{"app":"aurex"}"""))
    }

    @Test fun rejectsBackupFromAnotherApp() {
        assertEquals("This backup is from another app.", failsWith("""{"app":"other","items":[]}"""))
    }

    @Test fun rejectsBackupFromNewerVersion() {
        val message = failsWith("""{"app":"aurex","version":${BACKUP_VERSION + 1},"items":[]}""")
        assertTrue(message.contains("newer version"))
    }

    @Test fun backupKeyIgnoresCaseAndSpaces() {
        assertEquals(backupKey("Zelda", "Game"), backupKey("  zelda ", "GAME"))
    }

    @Test fun selectNewSkipsKnownCardsAndRepeatsInsideTheFile() {
        fun card(title: String, type: String) = BackupCard(
            title = title, type = type, status = STATUS_ACTIVE, now = "", notes = "",
            createdAt = 0, updatedAt = 0, pinned = false, lines = emptyList()
        )
        val known = setOf(backupKey("Zelda", "Game"))
        val fresh = selectNew(
            listOf(card("zelda", "game"), card("Mario", "Game"), card("MARIO", "game"), card("Mario", "Book")),
            known
        )
        assertEquals(listOf("Mario", "Mario"), fresh.map { it.title })
        assertEquals(listOf("Game", "Book"), fresh.map { it.type })
    }

    @Test fun dueDateSurvivesABackup() {
        val items = listOf(Item(id = 1, title = "Alpha", type = "Project"))
        val entries = listOf(
            Entry(id = 1, itemId = 1, kind = KIND_TODO, text = "dated", dueDay = 20000),
            Entry(id = 2, itemId = 1, kind = KIND_TODO, text = "undated")
        )
        val lines = decodeBackup(encodeBackup(emptyList(), items, entries)).cards[0].lines
        assertEquals(20000L, lines[0].dueDay)
        assertEquals(0L, lines[1].dueDay)
    }

    @Test fun oldBackupWithoutDueDatesLoadsWithNoDates() {
        val old = """{"app":"aurex","version":1,"items":[{"title":"Alpha","type":"Project","entries":[{"kind":"TODO","text":"x"}]}]}"""
        assertEquals(0L, decodeBackup(old).cards[0].lines[0].dueDay)
    }

    @Test fun jsonNullIsNotTheTextNull() {
        val data = decodeBackup("""{"types":[null,"Book"],"items":[{"title":"A","type":null,"now":null,"notes":null,"entries":[{"kind":"TODO","text":null}]}]}""")
        assertEquals(listOf("Book"), data.types)
        val card = data.cards[0]
        assertEquals("General", card.type)
        assertEquals("", card.now)
        assertEquals("", card.notes)
        assertEquals(0, card.lines.size)
    }
}
