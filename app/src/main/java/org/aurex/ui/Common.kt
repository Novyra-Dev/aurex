package org.aurex.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.aurex.R
import org.aurex.data.ItemType
import org.aurex.data.STATUS_ACTIVE
import org.aurex.data.STATUS_DONE
import org.aurex.data.STATUS_DROPPED
import org.aurex.data.STATUS_PAUSED
import org.aurex.data.STATUS_PLANNED
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale

fun formatDate(ms: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(ms))

// A due day (days since 1970-01-01) in the phone's own date style.
fun formatDay(day: Long): String =
    LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

// Translated name of a status. An unknown status is shown as it is.
@Composable
fun statusText(status: String): String {
    val res = when (status) {
        STATUS_ACTIVE -> R.string.status_active
        STATUS_PLANNED -> R.string.status_planned
        STATUS_PAUSED -> R.string.status_paused
        STATUS_DONE -> R.string.status_done
        STATUS_DROPPED -> R.string.status_dropped
        else -> null
    }
    return if (res != null) stringResource(res) else status
}

// Small spaced capital label, like WORKING NOW or REMAINING.
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = if (accent) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 2.sp
    )
}

// Outlined tag with no fill, used for a card's type.
@Composable
fun TypeTag(text: String, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        text = text.uppercase(),
        modifier = modifier
            .border(1.dp, color, RoundedCornerShape(2.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        color = color,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.5.sp
    )
}

// New card and edit card share this dialog.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemDialog(
    heading: String,
    confirmLabel: String,
    initialTitle: String,
    initialType: String,
    types: List<ItemType>,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var type by rememberSaveable { mutableStateOf(initialType) }
    val typeNames = types.map { it.name }.let { names ->
        if (initialType.isNotBlank() && initialType !in names) names + initialType else names
    }
    val chosen = if (type.isNotBlank()) type else (typeNames.firstOrNull() ?: "General")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(heading) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                SectionLabel(stringResource(R.string.type_label))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    typeNames.forEach { name ->
                        FilterChip(
                            selected = chosen == name,
                            onClick = { type = name },
                            label = { Text(name) }
                        )
                    }
                }
                if (typeNames.isEmpty()) {
                    Text(
                        stringResource(R.string.no_types_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title.trim(), chosen) },
                enabled = title.isNotBlank()
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
