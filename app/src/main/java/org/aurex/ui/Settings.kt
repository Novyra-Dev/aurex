package org.aurex.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.aurex.MainViewModel
import org.aurex.R
import org.aurex.data.backupFileName

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val types by vm.types.collectAsStateWithLifecycle()
    var message by remember { mutableStateOf("") }
    var confirmDeleteAll by rememberSaveable { mutableStateOf(false) }
    var newType by rememberSaveable { mutableStateOf("") }

    BackHandler { onBack() }

    val version = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                message = try {
                    val json = vm.exportJson()
                    withContext(Dispatchers.IO) {
                        // "wt" cuts the file to zero first, so an older, longer file leaves no leftovers.
                        val out = context.contentResolver.openOutputStream(uri, "wt")
                            ?: throw IllegalStateException(context.getString(R.string.could_not_open_file))
                        out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    }
                    context.getString(R.string.backup_saved)
                } catch (e: Exception) {
                    context.getString(R.string.export_failed, e.message ?: context.getString(R.string.unknown_error))
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                message = try {
                    val text = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use {
                            it.readBytes().toString(Charsets.UTF_8)
                        } ?: ""
                    }
                    when (val added = vm.importJson(text)) {
                        0 -> context.getString(R.string.import_none)
                        1 -> context.getString(R.string.import_one)
                        else -> context.getString(R.string.import_many, added)
                    }
                } catch (e: Exception) {
                    context.getString(R.string.import_failed, e.message ?: context.getString(R.string.unknown_error))
                }
            }
        }
    }

    fun addType() {
        val clean = newType.trim()
        if (clean.isNotEmpty()) {
            vm.addType(clean)
            newType = ""
        }
    }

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
            Text(
                stringResource(R.string.settings_title).uppercase(),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp
            )
        }

        SectionLabel(stringResource(R.string.your_types))
        Text(
            stringResource(R.string.types_explain),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )
        types.forEach { t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    t.name,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(onClick = {
                    vm.deleteType(t.name) { ok ->
                        message = if (ok) context.getString(R.string.type_deleted) else context.getString(R.string.type_in_use, t.name)
                    }
                }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.delete_type_desc),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        OutlinedTextField(
            value = newType,
            onValueChange = { newType = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.new_type)) },
            trailingIcon = {
                IconButton(onClick = { addType() }) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_type_desc))
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { addType() })
        )

        SectionLabel(stringResource(R.string.backup))
        Text(
            stringResource(R.string.backup_explain),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )
        Button(
            onClick = { exportLauncher.launch(backupFileName(System.currentTimeMillis())) },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.export_backup)) }
        OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.import_backup)) }
        Text(
            stringResource(R.string.import_explain),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp
        )
        if (message.isNotEmpty()) {
            Text(message, color = MaterialTheme.colorScheme.primary)
        }

        SectionLabel(stringResource(R.string.data))
        OutlinedButton(
            onClick = { confirmDeleteAll = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.tertiary)
        ) { Text(stringResource(R.string.delete_all_button)) }

        SectionLabel(stringResource(R.string.about))
        Text("Aurex", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        if (version.isNotEmpty()) {
            Text(
                stringResource(R.string.version_format, version),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        }
        Text(
            stringResource(R.string.about_text),
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(24.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                stringResource(R.string.from_label),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
            Text(
                "NOVYRA",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text(stringResource(R.string.delete_all_title)) },
            text = { Text(stringResource(R.string.delete_all_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAll = false
                    vm.deleteAllData()
                    message = context.getString(R.string.all_deleted)
                }) { Text(stringResource(R.string.delete_all_confirm), color = MaterialTheme.colorScheme.tertiary) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
