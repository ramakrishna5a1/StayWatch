package com.staywatch.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DateRange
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun BookingLinkFields(
    links: BookingLinks,
    onChange: (BookingLinks) -> Unit,
    onExtract: ((String) -> Unit)? = null,
    isExtracting: Boolean = false,
    extractStatus: String? = null
) {
    Column {
        Text("Booking links", style = MaterialTheme.typography.titleSmall)
        Text(
            "Enter at least one link after selecting your dates and room on the site. Editing dates here does not update those links.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        if (onExtract != null) {
            Text(
                "Tap the wand beside a link to replace recognized hotel and stay details. Review the results.",
                style = MaterialTheme.typography.bodySmall
            )
            if (isExtracting) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            extractStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        BookingUrlField(
            value = links.primary,
            onValueChange = { onChange(links.copy(primary = it)) },
            label = "Other booking URL (optional)",
            onExtract = onExtract,
            isExtracting = isExtracting
        )
        BookingUrlField(
            value = links.bookingCom,
            onValueChange = { onChange(links.copy(bookingCom = it)) },
            label = "Booking.com URL (optional)",
            onExtract = onExtract,
            isExtracting = isExtracting
        )
        BookingUrlField(
            value = links.oyo,
            onValueChange = { onChange(links.copy(oyo = it)) },
            label = "OYO URL (optional)",
            onExtract = onExtract,
            isExtracting = isExtracting
        )
        BookingUrlField(
            value = links.makeMyTrip,
            onValueChange = { onChange(links.copy(makeMyTrip = it)) },
            label = "MakeMyTrip URL (optional)",
            onExtract = onExtract,
            isExtracting = isExtracting
        )
        BookingUrlField(
            value = links.agoda,
            onValueChange = { onChange(links.copy(agoda = it)) },
            label = "Agoda URL (optional)",
            onExtract = onExtract,
            isExtracting = isExtracting
        )
        BookingUrlField(
            value = links.goibibo,
            onValueChange = { onChange(links.copy(goibibo = it)) },
            label = "Goibibo URL (optional)",
            onExtract = onExtract,
            isExtracting = isExtracting
        )
    }
}

@Composable
private fun BookingUrlField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    onExtract: ((String) -> Unit)?,
    isExtracting: Boolean
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        trailingIcon = if (onExtract == null) null else {
            {
                IconButton(onClick = { onExtract(value) }, enabled = value.isNotBlank() && !isExtracting) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Fill details from $label")
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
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
