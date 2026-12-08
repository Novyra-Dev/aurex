package org.aurex.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

const val BACKUP_APP = "aurex"
const val BACKUP_VERSION = 1

// Thrown with a message that is safe to show to the person.
class BackupException(message: String) : Exception(message)

data class BackupLine(val kind: String, val text: String, val createdAt: Long, val doneAt: Long, val dueDay: Long = 0)

data class BackupCard(
    val title: String,
    val type: String,
    val status: String,
    val now: String,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean,
    val lines: List<BackupLine>
)

data class BackupData(val types: List<String>, val cards: List<BackupCard>)

// The same title and type means the same card, whatever the letter case.
fun backupKey(title: String, type: String): String =
    title.trim().lowercase() + "|" + type.trim().lowercase()

// Only the cards that are not already known. A card repeated inside the file is added once.
fun selectNew(cards: List<BackupCard>, knownKeys: Set<String>): List<BackupCard> {
    val seen = knownKeys.toMutableSet()
    return cards.filter { seen.add(backupKey(it.title, it.type)) }
}

fun encodeBackup(types: List<ItemType>, items: List<Item>, entries: List<Entry>): String {
    val byItem = entries.groupBy { it.itemId }
    val itemsArr = JSONArray()
    items.forEach { i ->
        val lines = JSONArray()
        byItem[i.id].orEmpty().forEach { e ->
            lines.put(
                JSONObject()
                    .put("kind", e.kind)
                    .put("text", e.text)
                    .put("createdAt", e.createdAt)
                    .put("doneAt", e.doneAt)
                    .put("dueDay", e.dueDay)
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
    types.sortedBy { it.sortOrder }.forEach { typesArr.put(it.name) }
    return JSONObject()
        .put("app", BACKUP_APP)
        .put("version", BACKUP_VERSION)
        .put("types", typesArr)
        .put("items", itemsArr)
        .toString(2)
}

// Like optString, but a JSON null (or a missing key) gives "" instead of the text "null".
private fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key)

// Reads a backup file and checks all of it before anything is saved.
// Old backups without "pinned", "entries" or "types" still load.
fun decodeBackup(text: String, nowMs: Long = System.currentTimeMillis()): BackupData {
    if (text.isBlank()) throw BackupException("This file is empty.")
    val root = try {
        JSONObject(text)
    } catch (e: JSONException) {
        throw BackupException("This is not an Aurex backup file.")
    }
    val app = root.optString("app", BACKUP_APP)
    if (app != BACKUP_APP) throw BackupException("This backup is from another app.")
    if (root.optInt("version", BACKUP_VERSION) > BACKUP_VERSION) {
        throw BackupException("This backup was made by a newer version of Aurex. Update the app first.")
    }
    val arr = root.optJSONArray("items") ?: throw BackupException("This is not an Aurex backup file.")

    val types = mutableListOf<String>()
    val typeNames = root.optJSONArray("types")
    if (typeNames != null) {
        for (i in 0 until typeNames.length()) {
            val name = (if (typeNames.isNull(i)) "" else typeNames.optString(i)).trim()
            if (name.isNotEmpty()) types.add(name)
        }
    }

    val cards = mutableListOf<BackupCard>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val title = o.text("title").trim()
        if (title.isEmpty()) continue
        val type = o.text("type").trim().ifEmpty { "General" }
        val status = o.text("status")
        val lines = mutableListOf<BackupLine>()
        val rawLines = o.optJSONArray("entries")
        if (rawLines != null) {
            for (j in 0 until rawLines.length()) {
                val e = rawLines.optJSONObject(j) ?: continue
                val kind = e.text("kind")
                val lineText = e.text("text").trim()
                if (lineText.isEmpty() || kind !in ALL_KINDS) continue
                lines.add(
                    BackupLine(
                        kind = kind,
                        text = lineText,
                        createdAt = e.optLong("createdAt", nowMs),
                        doneAt = e.optLong("doneAt", 0),
                        // old backups have no dates
                        dueDay = e.optLong("dueDay", 0).coerceAtLeast(0)
                    )
                )
            }
        }
        cards.add(
            BackupCard(
                title = title,
                type = type,
                status = if (status in ALL_STATUSES) status else STATUS_ACTIVE,
                now = o.text("now"),
                notes = o.text("notes"),
                createdAt = o.optLong("createdAt", nowMs),
                updatedAt = o.optLong("updatedAt", nowMs),
                pinned = o.optBoolean("pinned", false),
                lines = lines
            )
        )
    }
    return BackupData(types, cards)
}
