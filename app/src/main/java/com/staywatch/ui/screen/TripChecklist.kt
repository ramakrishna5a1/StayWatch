package com.staywatch.ui.screen

import android.database.SQLException
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.staywatch.data.local.ChecklistItem
import com.staywatch.data.local.TripDao
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

@Composable
internal fun TripChecklist(dao: TripDao, tripId: Long) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    val flow = remember(dao, tripId) { dao.observeChecklist(tripId).catch { e ->
        if (e is SQLException) error = "Could not load the checklist." else throw e
    } }
    val items by flow.collectAsState(initial = null)
    var expanded by rememberSaveable(tripId) { mutableStateOf(false) }
    var visible by rememberSaveable(tripId) { mutableIntStateOf(10) }
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ChecklistItem?>(null) }
    var deleting by remember { mutableStateOf<ChecklistItem?>(null) }
    var saving by remember { mutableStateOf(false) }

    fun write(operation: suspend () -> Boolean, done: () -> Unit = {}) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                if (operation()) { error = null; done() }
                else error = "The checklist item or trip no longer exists."
            } catch (_: SQLException) {
                error = "Could not update the checklist. Please try again."
            } finally { saving = false }
        }
    }

    if (editorOpen) {
        ChecklistEditor(editing, saving, error, onDismiss = { if (!saving) { editorOpen = false; error = null } }) { title ->
            val item = editing
            write({
                if (item == null) { dao.insertChecklistItem(ChecklistItem(tripId = tripId, title = title)); true }
                else dao.updateChecklistItem(item.copy(title = title)) == 1
            }) { editorOpen = false }
        }
    }
    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { if (!saving) deleting = null },
            title = { Text("Delete checklist item?") },
            text = {
                Column {
                    Text(item.title)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { TextButton(enabled = !saving, onClick = {
                write({ dao.deleteChecklistItem(item.id, tripId) == 1 }) { deleting = null }
            }) { Text("Delete") } },
            dismissButton = { TextButton(enabled = !saving, onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Ride readiness", style = MaterialTheme.typography.titleMedium)
            Text("Starter suggestions—customize them for your trip.", style = MaterialTheme.typography.bodySmall)
            val current = items
            Text(when {
                current != null -> "${current.count { it.isChecked }} of ${current.size} checked"
                error != null -> "Checklist unavailable"
                else -> "Loading checklist…"
            }, style = MaterialTheme.typography.bodyMedium)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row {
                TextButton(onClick = { editing = null; error = null; editorOpen = true }) { Text("Add item") }
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide checklist" else "View checklist") }
            }
            if (expanded && current != null) {
                if (current.isEmpty()) Text("No items yet. Add what you need for this trip.")
                current.take(visible).forEach { item ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = item.isChecked, enabled = !saving,
                            onCheckedChange = { checked -> write({ dao.updateChecklistItem(item.copy(isChecked = checked)) == 1 }) },
                            modifier = Modifier.semantics { contentDescription = item.title }
                        )
                        Text(item.title, modifier = Modifier.weight(1f))
                        TextButton(enabled = !saving, onClick = { editing = item; error = null; editorOpen = true },
                            modifier = Modifier.semantics { contentDescription = "Edit ${item.title}" }) { Text("Edit") }
                        TextButton(enabled = !saving, onClick = { deleting = item },
                            modifier = Modifier.semantics { contentDescription = "Delete ${item.title}" }) { Text("Delete") }
                    }
                }
                if (current.size > visible) TextButton(onClick = { visible += 10 }) { Text("Show more items") }
            }
        }
    }
}

@Composable
private fun ChecklistEditor(item: ChecklistItem?, saving: Boolean, saveError: String?, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var title by rememberSaveable(item?.id) { mutableStateOf(item?.title.orEmpty()) }
    var validationError by rememberSaveable(item?.id) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Add checklist item" else "Edit checklist item") },
        text = {
            Column {
                OutlinedTextField(title, { title = it }, label = { Text("Item") }, singleLine = true)
                (validationError ?: saveError)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(enabled = !saving, onClick = {
            val value = title.trim()
            validationError = if (value.isBlank() || value.length > 120) "Enter an item up to 120 characters." else null
            if (validationError == null) onSave(value)
        }) { Text("Save") } },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } }
    )
}
