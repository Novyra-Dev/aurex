@file:OptIn(ExperimentalMaterial3Api::class)

package org.aurex.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.aurex.MainViewModel
import org.aurex.data.ALL_STATUSES
import org.aurex.data.Item
import org.aurex.data.KIND_DONE
import org.aurex.data.KIND_TODO
import org.aurex.data.STATUS_ACTIVE
import org.aurex.data.STATUS_DONE
import org.aurex.data.STATUS_DROPPED
import org.aurex.data.progressOf
import org.aurex.data.statusLabel

private val sortLabels = listOf("Recent", "Progress", "A-Z")

@Composable
fun AurexApp(sharedText: String? = null, onSharedHandled: () -> Unit = {}) {
    val vm: MainViewModel = viewModel()
    val types by vm.types.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = showSettings || openId != null) {
        if (showSettings) showSettings = false else openId = null
    }

    val id = openId
    if (showSettings) {
        SettingsScreen(vm = vm, onBack = { showSettings = false })
    } else if (id != null) {
        DetailScreen(vm = vm, id = id, onBack = { openId = null })
    } else {
        HomeScreen(
            vm = vm,
            onOpen = { openId = it },
            onSettings = { showSettings = true }
        )
    }

    // Text shared from another app: save it as a new card.
    if (sharedText != null) {
        val firstLine = sharedText.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty().take(80)
        ItemDialog(
            heading = "Save to Aurex",
            confirmLabel = "Create",
            initialTitle = firstLine,
            initialType = "",
            types = types,
            onDismiss = onSharedHandled,
            onConfirm = { title, type ->
                val full = sharedText.trim()
                onSharedHandled()
                showSettings = false
                vm.createItem(title, type, if (full == title) "" else full) { newId -> openId = newId }
            }
        )
    }
}

@Composable
private fun HomeScreen(
    vm: MainViewModel,
    onOpen: (Long) -> Unit,
    onSettings: () -> Unit
) {
    val items by vm.items.collectAsStateWithLifecycle()
    val types by vm.types.collectAsStateWithLifecycle()
    val entries by vm.allEntries.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var statusFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var sortMode by rememberSaveable { mutableStateOf(0) }
    var showNew by rememberSaveable { mutableStateOf(false) }

    val progress = remember(entries) {
        entries.groupBy { it.itemId }.mapValues { progressOf(it.value) }
    }
    // The first task still to do on each card.
    val nextTask = remember(entries) {
        entries.filter { it.kind == KIND_TODO }
            .groupBy { it.itemId }
            .mapValues { (_, list) -> list.minByOrNull { it.id }?.text ?: "" }
    }
    val workingCount = remember(items) { items.count { it.status == STATUS_ACTIVE } }
    val doneThisWeek = remember(entries) {
        val cutoff = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
        entries.count { it.kind == KIND_DONE && it.doneAt >= cutoff }
    }

    val shown = remember(items, query, typeFilter, statusFilter, sortMode, progress) {
        val q = query.trim()
        val filtered = items.filter { item ->
            (typeFilter == null || item.type == typeFilter) &&
                (statusFilter == null || item.status == statusFilter) &&
                (q.isEmpty() ||
                    item.title.contains(q, ignoreCase = true) ||
                    item.type.contains(q, ignoreCase = true) ||
                    item.nowText.contains(q, ignoreCase = true) ||
                    item.notes.contains(q, ignoreCase = true))
        }
        val sorted = when (sortMode) {
            1 -> filtered.sortedByDescending { item ->
                val p = progress[item.id]
                if (p == null || p.second == 0) -1f else p.first.toFloat() / p.second
            }
            2 -> filtered.sortedBy { it.title.lowercase() }
            else -> filtered
        }
        // Pinned cards first. The sort is stable, so the chosen order holds inside each group.
        sorted.sortedByDescending { it.pinned }
    }
    val working = shown.filter { it.status == STATUS_ACTIVE }
    val rest = shown.filter { it.status != STATUS_ACTIVE }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNew = true },
                shape = RoundedCornerShape(4.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "New card")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "AUREX",
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 6.sp
                )
                TextButton(onClick = { sortMode = (sortMode + 1) % sortLabels.size }) {
                    Text(
                        "SORT: " + sortLabels[sortMode].uppercase(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp
                    )
                }
                IconButton(onClick = onSettings) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (items.isNotEmpty()) {
                Text(
                    "$workingCount working · $doneThisWeek tasks done this week",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                singleLine = true,
                placeholder = { Text("Search") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
            )

            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = typeFilter == null,
                    onClick = { typeFilter = null },
                    label = { Text("All types") }
                )
                types.forEach { t ->
                    FilterChip(
                        selected = typeFilter == t.name,
                        onClick = { typeFilter = if (typeFilter == t.name) null else t.name },
                        label = { Text(t.name) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("Any status") }
                )
                ALL_STATUSES.forEach { s ->
                    FilterChip(
                        selected = statusFilter == s,
                        onClick = { statusFilter = if (statusFilter == s) null else s },
                        label = { Text(statusLabel(s)) }
                    )
                }
            }

            if (items.isEmpty()) {
                EmptyState(
                    "Nothing here yet",
                    "Tap + to start your first card, or share text from any app to Aurex."
                )
            } else if (shown.isEmpty()) {
                EmptyState("No matches", "Try another search or clear the filters.")
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (working.isNotEmpty()) {
                        item { SectionLabel("Working now", accent = true) }
                        items(working, key = { it.id }) { item ->
                            val p = progress[item.id] ?: Pair(0, 0)
                            ItemCard(item, p.first, p.second, nextTask[item.id]) { onOpen(item.id) }
                        }
                    }
                    if (rest.isNotEmpty()) {
                        item {
                            SectionLabel(
                                "Library",
                                modifier = Modifier.padding(top = if (working.isNotEmpty()) 8.dp else 0.dp)
                            )
                        }
                        items(rest, key = { it.id }) { item ->
                            val p = progress[item.id] ?: Pair(0, 0)
                            ItemCard(item, p.first, p.second, nextTask[item.id]) { onOpen(item.id) }
                        }
                    }
                }
            }
        }
    }

    if (showNew) {
        ItemDialog(
            heading = "New card",
            confirmLabel = "Create",
            initialTitle = "",
            initialType = "",
            types = types,
            onDismiss = { showNew = false },
            onConfirm = { title, type ->
                showNew = false
                vm.createItem(title, type, "") { newId -> onOpen(newId) }
            }
        )
    }
}

@Composable
private fun EmptyState(title: String, hint: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SectionLabel(title)
            Text(
                hint,
                modifier = Modifier.padding(top = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ItemCard(item: Item, done: Int, total: Int, next: String?, onClick: () -> Unit) {
    val finished = item.status == STATUS_DONE || item.status == STATUS_DROPPED
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TypeTag(item.type)
                SectionLabel(statusLabel(item.status))
                if (item.pinned) SectionLabel("Pinned", accent = true)
            }
            Text(
                item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (finished) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.status == STATUS_ACTIVE && item.nowText.isNotBlank()) {
                Text(
                    "▸ " + item.nowText,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (item.status == STATUS_ACTIVE && !next.isNullOrBlank()) {
                Text(
                    "Next: $next",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (total > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { done.toFloat() / total },
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                    Text(
                        "$done/$total",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
