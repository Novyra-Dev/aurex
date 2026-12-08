@file:OptIn(ExperimentalMaterial3Api::class)

package org.aurex.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.aurex.MainViewModel
import org.aurex.R
import org.aurex.data.ALL_STATUSES
import org.aurex.data.Entry
import org.aurex.data.Item
import org.aurex.data.KIND_DONE
import org.aurex.data.KIND_IDEA
import org.aurex.data.KIND_TODO
import org.aurex.data.ItemType
import org.aurex.data.DueState
import org.aurex.data.cardSummary
import org.aurex.data.dueState
import org.aurex.data.sortTodos
import org.aurex.data.todayDay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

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
    var confirmClearDone by rememberSaveable { mutableStateOf(false) }
    // The line (task, done task or idea) whose text is being edited.
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    // The task whose due date is being chosen.
    var dueEditId by rememberSaveable { mutableStateOf<Long?>(null) }
    val today = remember { todayDay() }

    val todo = sortTodos(entries.filter { it.kind == KIND_TODO })
    val done = entries.filter { it.kind == KIND_DONE }.sortedByDescending { it.doneAt }
    val ideas = entries.filter { it.kind == KIND_IDEA }
    val total = todo.size + done.size

    val now = rememberDebounced(item.id, item.nowText) { vm.setNow(item.id, it) }
    val notes = rememberDebounced(item.id, item.notes) { vm.setNotes(item.id, it) }

    // Android 15 draws the app edge to edge, so keep clear of the status bar, the navigation bar and the keyboard.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.setPinned(item.id, !item.pinned) }) {
                Text(
                    (if (item.pinned) stringResource(R.string.unpin) else stringResource(R.string.pin)).uppercase(),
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
                context.startActivity(Intent.createChooser(send, context.getString(R.string.share_card)))
            }) {
                Text(stringResource(R.string.share).uppercase(), fontSize = 12.sp, letterSpacing = 1.5.sp)
            }
            TextButton(onClick = { showEdit = true }) {
                Text(stringResource(R.string.edit).uppercase(), fontSize = 12.sp, letterSpacing = 1.5.sp)
            }
            IconButton(onClick = { confirmDelete = true }) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.delete_card_desc),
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
            SectionLabel(stringResource(R.string.added_on, formatDate(item.createdAt)))
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ALL_STATUSES.forEach { s ->
                FilterChip(
                    selected = item.status == s,
                    onClick = { vm.setStatus(item.id, s) },
                    label = { Text(statusText(s)) }
                )
            }
        }

        SectionLabel(stringResource(R.string.working_on_now), accent = true)
        OutlinedTextField(
            value = now.value,
            onValueChange = { now.value = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.working_on_now_hint)) },
            maxLines = 3
        )

        if (total > 0) {
            SectionLabel(stringResource(R.string.progress))
            LinearProgressIndicator(
                progress = { done.size.toFloat() / total },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.secondaryContainer
            )
            Text(
                stringResource(R.string.progress_text, done.size, total, done.size * 100 / total),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        }

        SectionLabel(stringResource(R.string.remaining_count, todo.size))
        todo.forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = false, onCheckedChange = { vm.tick(e) })
                Text(
                    e.text,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { editingId = e.id }
                        .padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onBackground
                )
                DueButton(e.dueDay, today) { dueEditId = e.id }
                RemoveButton { vm.deleteEntry(e) }
            }
        }
        AddRow(stringResource(R.string.add_task)) { vm.addEntry(item.id, KIND_TODO, it) }

        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.done_count, done.size), modifier = Modifier.weight(1f))
            if (done.isNotEmpty()) {
                TextButton(onClick = { confirmClearDone = true }) {
                    Text(stringResource(R.string.clear).uppercase(), fontSize = 12.sp, letterSpacing = 1.5.sp)
                }
            }
        }
        done.forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = true, onCheckedChange = { vm.untick(e) })
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { editingId = e.id }
                        .padding(vertical = 4.dp)
                ) {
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

        SectionLabel(stringResource(R.string.ideas_count, ideas.size))
        ideas.forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    e.text,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { editingId = e.id }
                        .padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(onClick = { vm.promote(e) }) {
                    Text(stringResource(R.string.to_task).uppercase(), fontSize = 12.sp, letterSpacing = 1.sp)
                }
                RemoveButton { vm.deleteEntry(e) }
            }
        }
        AddRow(stringResource(R.string.add_idea)) { vm.addEntry(item.id, KIND_IDEA, it) }

        SectionLabel(stringResource(R.string.notes))
        OutlinedTextField(
            value = notes.value,
            onValueChange = { notes.value = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.notes_hint)) },
            minLines = 4
        )
        Spacer(Modifier.height(24.dp))
    }

    if (showEdit) {
        ItemDialog(
            heading = stringResource(R.string.edit_card),
            confirmLabel = stringResource(R.string.save),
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

    val editing = entries.firstOrNull { it.id == editingId }
    if (editing != null) {
        EditEntryDialog(
            initial = editing.text,
            onDismiss = { editingId = null },
            onSave = { text ->
                editingId = null
                vm.editEntry(editing, text)
            }
        )
    }

    val dueEntry = entries.firstOrNull { it.id == dueEditId }
    if (dueEntry != null) {
        DueDialog(
            current = dueEntry.dueDay,
            onDismiss = { dueEditId = null },
            onPick = { day ->
                dueEditId = null
                vm.setDue(dueEntry, day)
            }
        )
    }

    if (confirmClearDone) {
        AlertDialog(
            onDismissRequest = { confirmClearDone = false },
            title = { Text(stringResource(R.string.clear_done_title)) },
            text = { Text(stringResource(R.string.clear_done_text, done.size)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearDone = false
                    vm.clearDone(item.id)
                }) { Text(stringResource(R.string.clear), color = MaterialTheme.colorScheme.tertiary) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearDone = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_card_title)) },
            text = { Text(stringResource(R.string.delete_card_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteItem(item.id)
                    onBack()
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.tertiary) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

// The date next to a task: "DUE" when it has none, the date when it has one (red when it is late).
@Composable
private fun DueButton(dueDay: Long, today: Long, onClick: () -> Unit) {
    val state = dueState(dueDay, today)
    TextButton(onClick = onClick) {
        Text(
            (if (dueDay > 0) formatDay(dueDay) else stringResource(R.string.due_set)).uppercase(),
            fontSize = 11.sp,
            letterSpacing = 1.sp,
            color = when (state) {
                DueState.OVERDUE -> MaterialTheme.colorScheme.tertiary
                DueState.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.primary
            }
        )
    }
}

// Calendar dialog for the due date. The calendar works in UTC, so the chosen date is turned into a
// day number in UTC and back; that way the day never shifts by one in any time zone.
@Composable
private fun DueDialog(current: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = if (current > 0) {
            LocalDate.ofEpochDay(current).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        } else null
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val ms = state.selectedDateMillis
                    if (ms != null) {
                        onPick(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay())
                    }
                },
                enabled = state.selectedDateMillis != null
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (current > 0) {
                    TextButton(onClick = { onPick(0) }) { Text(stringResource(R.string.clear_due)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        }
    ) {
        DatePicker(state = state)
    }
}

// Small dialog to change the text of one line. The text survives a rotation.
@Composable
private fun EditEntryDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_line_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 5
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(text) },
                enabled = text.isNotBlank()
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun RemoveButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            Icons.Default.Close,
            contentDescription = stringResource(R.string.remove_desc),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AddRow(placeholder: String, onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }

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
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_desc))
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { submit() })
    )
}
