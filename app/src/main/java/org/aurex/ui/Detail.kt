@file:OptIn(ExperimentalMaterial3Api::class)

package org.aurex.ui

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.aurex.MainViewModel
import org.aurex.data.ALL_STATUSES
import org.aurex.data.Entry
import org.aurex.data.Item
import org.aurex.data.KIND_DONE
import org.aurex.data.KIND_IDEA
import org.aurex.data.KIND_TODO
import org.aurex.data.ItemType
import org.aurex.data.statusLabel

@Composable
fun DetailScreen(vm: MainViewModel, id: Long, onBack: () -> Unit) {
    val flow = remember(id) { vm.item(id) }
    val entriesFlow = remember(id) { vm.entries(id) }
    val item by flow.collectAsStateWithLifecycle(initialValue = null)
    val entries by entriesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val types by vm.types.collectAsStateWithLifecycle()

    val current = item
    if (current != null) {
        DetailContent(vm, current, entries, types, onBack)
    } else {
        Box(modifier = Modifier.fillMaxSize())
    }
}

// Keeps what you type in memory and saves it half a second after you stop typing,
// and once more when you leave the screen. Nothing is written if nothing changed.
@Composable
private fun rememberDebounced(key: Any, initial: String, save: (String) -> Unit): MutableState<String> {
    val text = remember(key) { mutableStateOf(initial) }
    val saved = remember(key) { mutableStateOf(initial) }
    LaunchedEffect(text.value) {
        delay(500)
        if (text.value != saved.value) {
            saved.value = text.value
            save(text.value)
        }
    }
    DisposableEffect(key) {
        onDispose {
            if (text.value != saved.value) {
                saved.value = text.value
                save(text.value)
            }
        }
    }
    return text
}

@Composable
private fun DetailContent(
    vm: MainViewModel,
    item: Item,
    entries: List<Entry>,
    types: List<ItemType>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showEdit by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val todo = entries.filter { it.kind == KIND_TODO }
    val done = entries.filter { it.kind == KIND_DONE }.sortedByDescending { it.doneAt }
    val ideas = entries.filter { it.kind == KIND_IDEA }
    val total = todo.size + done.size

    val now = rememberDebounced(item.id, item.nowText) { vm.setNow(item.id, it) }
    val notes = rememberDebounced(item.id, item.notes) { vm.setNotes(item.id, it) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.setPinned(item.id, !item.pinned) }) {
                Text(
                    if (item.pinned) "UNPIN" else "PIN",
                    fontSize = 12.sp,
                    letterSpacing = 1.5.sp,
                    color = if (item.pinned) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                )
            }
            TextButton(onClick = {
                val text = cardSummary(item, now.value, notes.value, todo, done, ideas)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                context.startActivity(Intent.createChooser(send, "Share card"))
            }) {
                Text("SHARE", fontSize = 12.sp, letterSpacing = 1.5.sp)
            }
            TextButton(onClick = { showEdit = true }) {
                Text("EDIT", fontSize = 12.sp, letterSpacing = 1.5.sp)
            }
            IconButton(onClick = { confirmDelete = true }) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete card",
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }
        }

        Text(
            item.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TypeTag(item.type)
            SectionLabel("Added " + formatDate(item.createdAt))
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ALL_STATUSES.forEach { s ->
                FilterChip(
                    selected = item.status == s,
                    onClick = { vm.setStatus(item.id, s) },
                    label = { Text(statusLabel(s)) }
                )
            }
        }

        SectionLabel("Working on now", accent = true)
        OutlinedTextField(
            value = now.value,
            onValueChange = { now.value = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("What are you doing right now?") },
            maxLines = 3
        )

        if (total > 0) {
            SectionLabel("Progress")
            LinearProgressIndicator(
                progress = { done.size.toFloat() / total },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.secondaryContainer
            )
            Text(
                "${done.size} of $total done · ${done.size * 100 / total}%",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        }

        SectionLabel("Remaining (${todo.size})")
        todo.forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = false, onCheckedChange = { vm.tick(e) })
                Text(
                    e.text,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onBackground
                )
                RemoveButton { vm.deleteEntry(e) }
            }
        }
        AddRow("Add a task") { vm.addEntry(item.id, KIND_TODO, it) }

        SectionLabel("Done (${done.size})")
        done.forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = true, onCheckedChange = { vm.untick(e) })
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        e.text,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = TextDecoration.LineThrough
                    )
                    if (e.doneAt > 0) {
                        Text(
                            formatDate(e.doneAt),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
                RemoveButton { vm.deleteEntry(e) }
            }
        }

        SectionLabel("Ideas (${ideas.size})")
        ideas.forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    e.text,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(onClick = { vm.promote(e) }) {
                    Text("TO TASK", fontSize = 12.sp, letterSpacing = 1.sp)
                }
                RemoveButton { vm.deleteEntry(e) }
            }
        }
        AddRow("Add an idea") { vm.addEntry(item.id, KIND_IDEA, it) }

        SectionLabel("Notes")
        OutlinedTextField(
            value = notes.value,
            onValueChange = { notes.value = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Anything else about it") },
            minLines = 4
        )
        Spacer(Modifier.height(24.dp))
    }

    if (showEdit) {
        ItemDialog(
            heading = "Edit card",
            confirmLabel = "Save",
            initialTitle = item.title,
            initialType = item.type,
            types = types,
            onDismiss = { showEdit = false },
            onConfirm = { title, type ->
                showEdit = false
                vm.rename(item.id, title, type)
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this card?") },
            text = { Text("Its tasks, ideas and notes are deleted with it.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteItem(item.id)
                    onBack()
                }) { Text("Delete", color = MaterialTheme.colorScheme.tertiary) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

// Plain-text summary of a card, for the Share button.
private fun cardSummary(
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
        todo.forEach { appendLine("- [ ] " + it.text) }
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

@Composable
private fun RemoveButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            Icons.Default.Close,
            contentDescription = "Remove",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AddRow(placeholder: String, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }

    fun submit() {
        val clean = text.trim()
        if (clean.isNotEmpty()) {
            onAdd(clean)
            text = ""
        }
    }

    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text(placeholder) },
        trailingIcon = {
            IconButton(onClick = { submit() }) {
                Icon(Icons.Default.Add, contentDescription = "Add")
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { submit() })
    )
}
