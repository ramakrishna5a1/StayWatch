package com.staywatch.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.staywatch.data.provider.BookingDetailsExtractor
import com.staywatch.util.BookingLinks
import com.staywatch.util.BookingSource
import com.staywatch.util.HotelInputValidator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun BookingLinkFields(
    links: BookingLinks,
    onChange: (BookingLinks) -> Unit,
    draft: String,
    onDraftChange: (String) -> Unit,
    onExtract: ((String) -> Unit)? = null,
    isExtracting: Boolean = false,
    extractStatus: String? = null
) {
    var error by remember { mutableStateOf<String?>(null) }
    var pendingReplacement by remember { mutableStateOf<Pair<BookingSource, String>?>(null) }
    fun addLink(source: BookingSource, url: String) {
        onChange(links.with(source, url))
        onDraftChange("")
        error = null
        onExtract?.invoke(url)
    }

    pendingReplacement?.let { (source, url) ->
        AlertDialog(
            onDismissRequest = { pendingReplacement = null },
            title = { Text("Replace ${source.label} link?") },
            text = { Text("Only one link per source can be saved. The existing ${source.label} link will be replaced.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingReplacement = null
                    addLink(source, url)
                }) { Text("Replace") }
            },
            dismissButton = {
                TextButton(onClick = { pendingReplacement = null }) { Text("Cancel") }
            }
        )
    }

    Column {
        Text("Booking links", style = MaterialTheme.typography.titleSmall)
        Text(
            "Paste a link and add it. The source is detected automatically. Editing dates here does not update saved links.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        if (onExtract != null) {
            Text(
                "Adding a link also tries to fill hotel and stay details. Review the results.",
                style = MaterialTheme.typography.bodySmall
            )
            if (isExtracting) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            extractStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        OutlinedTextField(
            value = draft,
            onValueChange = { onDraftChange(it); error = null },
            label = { Text("Booking URL") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isExtracting,
            singleLine = true,
            isError = error != null,
            supportingText = error?.let { message -> { Text(message) } }
        )
        Button(
            onClick = {
                val url = draft.trim()
                error = HotelInputValidator.validateBookingUrl(url)
                if (error == null) {
                    val source = BookingSource.fromUrl(url)
                    if (links.get(source).isNotBlank() && links.get(source) != url) {
                        pendingReplacement = source to url
                    } else {
                        addLink(source, url)
                    }
                }
            },
            enabled = draft.isNotBlank() && !isExtracting,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (onExtract == null) "Add link" else "Add link & fill details") }

        BookingSource.entries.filter { links.get(it).isNotBlank() }.forEach { source ->
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(source.label, style = MaterialTheme.typography.labelLarge)
                    Text(links.get(source), style = MaterialTheme.typography.bodySmall, maxLines = 2)
                }
                IconButton(
                    onClick = { onChange(links.with(source, "")) },
                    enabled = !isExtracting
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Remove ${source.label} link")
                }
            }
        }
    }
}

@Composable
fun StayDateField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    OutlinedButton(
        modifier = modifier,
        onClick = {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }
            val calendar = Calendar.getInstance()
            val parsed = try {
                format.parse(value)
            } catch (_: java.text.ParseException) {
                null
            }
            if (parsed != null) calendar.time = parsed
            DatePickerDialog(
                context,
                { _, year, month, day ->
                    val selected = Calendar.getInstance().apply { set(year, month, day) }
                    onChange(format.format(selected.time))
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).show()
        }
    ) {
        Icon(Icons.Rounded.DateRange, contentDescription = null)
        Text("$label: $value", modifier = Modifier.padding(start = 4.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomPreferenceField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val options = BookingDetailsExtractor.roomOptions
    val displayedOptions = if (value.isNotBlank() && value !in options) options + value else options
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text("Room preference") },
            supportingText = { Text("Standard options; not live availability") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            displayedOptions.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onChange(option)
                        expanded = false
                    }
                )
            }
        }
    }
}
