package com.staywatch.ui.screen

import android.database.SQLException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.squareup.moshi.JsonDataException
import com.staywatch.data.local.TripBackup
import com.staywatch.data.local.TripDatabase
import com.staywatch.data.local.TripExport
import com.staywatch.worker.TripReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.ExecutionException

@Composable
internal fun TripBackupControls(database: TripDatabase, onRestored: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<List<TripExport>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val trips = database.exportTrips()
                    val json = withContext(Dispatchers.Default) { TripBackup.encode(trips) }
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri)
                            ?: throw IOException("Could not open the selected file.")
                        output.bufferedWriter(Charsets.UTF_8).use { it.write(json) }
                    }
                    message = "Trip backup exported. Keep the file private."
                } catch (_: IOException) {
                    message = "Could not write the backup file."
                } catch (_: SQLException) {
                    message = "Could not read trips for export."
                } catch (_: IllegalArgumentException) {
                    message = "Trips contain invalid data or exceed the backup size limit."
                } catch (_: SecurityException) {
                    message = "Permission to write the selected file was denied."
                } finally {
                    busy = false
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val json = withContext(Dispatchers.IO) {
                        val input = context.contentResolver.openInputStream(uri)
                            ?: throw IOException("Could not open the selected file.")
                        val decoder = Charsets.UTF_8.newDecoder()
                            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                        java.io.InputStreamReader(input, decoder).buffered().use { reader ->
                            val text = StringBuilder()
                            val buffer = CharArray(8192)
                            while (true) {
                                val count = reader.read(buffer)
                                if (count < 0) break
                                if (text.length + count > 5_000_000) throw IOException("File is too large.")
                                text.append(buffer, 0, count)
                            }
                            text.toString()
                        }
                    }
                    pending = withContext(Dispatchers.Default) { TripBackup.decode(json) }
                    message = null
                } catch (_: IOException) {
                    message = "Could not read the backup, or the file is too large."
                } catch (_: JsonDataException) {
                    message = "The selected file is not a valid trip backup."
                } catch (_: IllegalArgumentException) {
                    message = "The selected file contains invalid or unsupported trip data."
                } catch (_: SecurityException) {
                    message = "Permission to read the selected file was denied."
                } finally {
                    busy = false
                }
            }
        }
    }
    pending?.let { imported ->
        AlertDialog(
            onDismissRequest = { if (!busy) pending = null },
            title = { Text("Replace all trips?") },
            text = { Text("This permanently replaces all current trips, checklists, place expenses and saved fuel expenses with ${imported.size} imported trip(s). Pending fuel reviews are kept but may need a new place. Hotel tracking is unaffected.") },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            val previous = database.tripDao().getAllStays()
                            val restored = database.replaceTrips(imported)
                            pending = null
                            onRestored()
                            try {
                                previous.forEach { TripReminderScheduler.cancel(context, it.id) }
                                restored.forEach { TripReminderScheduler.update(context, it) }
                                message = "Trips restored. Past-due reminders are not scheduled."
                            } catch (_: ExecutionException) {
                                message = "Trips were restored, but some reminders could not be scheduled."
                            } catch (_: SQLException) {
                                message = "Trips were restored, but some reminders could not be scheduled."
                            } catch (_: IllegalStateException) {
                                message = "Trips were restored, but some reminders could not be scheduled."
                            }
                        } catch (_: SQLException) {
                            message = "Restore failed. Existing trips were not replaced."
                        } finally {
                            busy = false
                        }
                    }
                }) { Text("Replace all") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { pending = null }) { Text("Cancel") } }
        )
    }
    Column {
        Text("Backup files are unencrypted and can contain booking links, confirmation numbers and expenses. Unconfirmed fuel transactions and transactions without a trip are not included.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !busy, onClick = { exportLauncher.launch("staywatch-trips.json") }) { Text("Export") }
            OutlinedButton(enabled = !busy, onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }) { Text("Restore") }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
