package com.staywatch.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.staywatch.data.local.TripStay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
internal fun TripCalendar(stays: List<TripStay>, selectedDate: String?, onSelect: (String?) -> Unit) {
    val now = remember { Calendar.getInstance() }
    var year by rememberSaveable { mutableIntStateOf(now.get(Calendar.YEAR)) }
    var month by rememberSaveable { mutableIntStateOf(now.get(Calendar.MONTH)) }
    val first = remember(year, month) {
        Calendar.getInstance().apply {
            clear()
            set(year, month, 1)
        }
    }
    val days = first.getActualMaximum(Calendar.DAY_OF_MONTH)
    val offset = (first.get(Calendar.DAY_OF_WEEK) - first.firstDayOfWeek + 7) % 7
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ROOT) }
    val title = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(first.time)
    Column {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = {
                if (month == 0) { year--; month = 11 } else month--
            }) { Text("Previous") }
            Text(title, modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = {
                if (month == 11) { year++; month = 0 } else month++
            }) { Text("Next") }
        }
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { index ->
                val weekday = (first.firstDayOfWeek - 1 + index) % 7 + 1
                val label = java.text.DateFormatSymbols.getInstance().shortWeekdays[weekday]
                Text(label, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
            }
        }
        repeat((offset + days + 6) / 7) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val day = week * 7 + column - offset + 1
                    if (day in 1..days) {
                        val date = (first.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
                        val value = dateFormat.format(date.time)
                        val hasStay = stays.any { value >= it.fromDate && value <= it.toDate }
                        val isSelected = selectedDate == value
                        val accessibleDate = java.text.DateFormat.getDateInstance(java.text.DateFormat.FULL).format(date.time)
                        TextButton(
                            modifier = Modifier.weight(1f).height(48.dp).semantics {
                                contentDescription = "$accessibleDate${if (hasStay) ", has a place" else ""}"
                                selected = isSelected
                            },
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.textButtonColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent,
                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                            ),
                            onClick = { onSelect(if (selectedDate == value) null else value) }
                        ) {
                            Text("$day${if (hasStay) "*" else ""}")
                        }
                    } else Spacer(Modifier.weight(1f))
                }
            }
        }
        Text("* indicates a place. Tap a date to filter.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (selectedDate != null) {
            TextButton(onClick = { onSelect(null) }) { Text("Show all places") }
        }
    }
}
