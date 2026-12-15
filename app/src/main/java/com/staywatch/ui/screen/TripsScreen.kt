package com.staywatch.ui.screen

import android.content.ActivityNotFoundException
import android.Manifest
import android.content.Context
import android.content.Intent
import android.database.SQLException
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.staywatch.data.local.Trip
import com.staywatch.data.local.TripDatabase
import com.staywatch.data.local.TripStay
import com.staywatch.ui.components.StayDateField
import com.staywatch.util.NotificationHelper
import com.staywatch.util.validateBookingDetails
import com.staywatch.util.validateTripStay
import com.staywatch.worker.TripReminderScheduler
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutionException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripsScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val database = remember { TripDatabase.getDatabase(context) }
    val dao = remember { database.tripDao() }
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    val tripsFlow = remember(dao) {
        dao.observeTrips().catch { exception ->
            if (exception is SQLException) error = "Could not load trips. Reopen this screen to retry."
            else throw exception
        }
    }
    val trips by tripsFlow.collectAsState(initial = null)
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showTripEditor by remember { mutableStateOf(false) }
    var editingTrip by remember { mutableStateOf<Trip?>(null) }
    var showStayEditor by remember { mutableStateOf(false) }
    var editingStay by remember { mutableStateOf<TripStay?>(null) }
    var tripToDelete by remember { mutableStateOf<Trip?>(null) }
    var stayToDelete by remember { mutableStateOf<TripStay?>(null) }
    var saving by remember { mutableStateOf(false) }
    var selectedDate by rememberSaveable { mutableStateOf<String?>(null) }
    var notificationGranted by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationGranted = NotificationHelper.hasNotificationPermission(context) &&
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationGranted = granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!notificationGranted) error = "Notification permission is needed for booking reminders."
    }
    val selected = trips?.find { it.id == selectedId }

    fun write(message: String, operation: suspend () -> Boolean, onSuccess: () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                if (operation()) {
                    error = null
                    onSuccess()
                } else {
                    error = message
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
            } catch (_: SQLException) {
                error = message
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            } finally {
                saving = false
            }
        }
    }

    if (showTripEditor) {
        TripEditor(
            trip = editingTrip,
            saving = saving,
            onDismiss = { if (!saving) showTripEditor = false },
            onSave = { name ->
                val old = editingTrip
                write("Could not save the trip.", {
                    if (old == null) {
                        selectedId = database.createTrip(name)
                        true
                    } else dao.updateTrip(old.copy(name = name)) == 1
                }) { showTripEditor = false }
            }
        )
    }
    if (showStayEditor && selected != null) {
        StayEditor(
            tripId = selected.id,
            stay = editingStay,
            saving = saving,
            onDismiss = { if (!saving) showStayEditor = false },
            onSave = { stay ->
                write("Could not save this entry.", {
                    val saved = if (stay.id == 0L) stay.copy(id = dao.insertStay(stay))
                        else if (dao.updateStay(stay) == 1) stay else null
                    if (saved == null) false else {
                        try {
                            TripReminderScheduler.update(context, saved)
                            if (!saved.isBooked && saved.reminderEnabled &&
                                TripReminderScheduler.reminderTime(saved) <= System.currentTimeMillis()
                            ) {
                                Toast.makeText(context, "Entry saved, but its reminder time has passed.", Toast.LENGTH_LONG).show()
                            }
                        } catch (_: ExecutionException) {
                            Toast.makeText(context, "Entry saved, but its reminder could not be scheduled.", Toast.LENGTH_LONG).show()
                        } catch (_: SQLException) {
                            Toast.makeText(context, "Entry saved, but its reminder could not be scheduled.", Toast.LENGTH_LONG).show()
                        } catch (_: IllegalStateException) {
                            Toast.makeText(context, "Entry saved, but its reminder could not be scheduled.", Toast.LENGTH_LONG).show()
                        }
                        true
                    }
                }) { showStayEditor = false }
            }
        )
    }
    tripToDelete?.let { trip ->
        DeleteConfirmation(
            title = "Delete trip?",
            message = "Delete ${trip.name}, its checklist, places and manual expenses? Fuel expenses will move to review.",
            saving = saving,
            onDismiss = { if (!saving) tripToDelete = null },
            onDelete = {
                write("Could not delete the trip.", {
                    val oldStays = dao.getStays(trip.id)
                    val deleted = dao.deleteTrip(trip.id) == 1
                    if (deleted) {
                        try {
                            oldStays.forEach { TripReminderScheduler.cancel(context, it.id) }
                        } catch (_: ExecutionException) {
                            Toast.makeText(context, "Trip deleted, but old reminder cleanup failed.", Toast.LENGTH_LONG).show()
                        } catch (_: IllegalStateException) {
                            Toast.makeText(context, "Trip deleted, but old reminder cleanup failed.", Toast.LENGTH_LONG).show()
                        }
                    }
                    deleted
                }) {
                    selectedId = null
                    tripToDelete = null
                }
            }
        )
    }
    stayToDelete?.let { stay ->
        DeleteConfirmation(
            title = "Delete place?",
            message = "Delete ${stay.place} and its manual expenses? Fuel expenses will move to review.",
            saving = saving,
            onDismiss = { if (!saving) stayToDelete = null },
            onDelete = {
                write("Could not delete the entry.", {
                    val deleted = dao.deleteStay(stay.id) == 1
                    if (deleted) {
                        try {
                            TripReminderScheduler.cancel(context, stay.id)
                        } catch (_: ExecutionException) {
                            Toast.makeText(context, "Entry deleted, but reminder cleanup failed.", Toast.LENGTH_LONG).show()
                        } catch (_: IllegalStateException) {
                            Toast.makeText(context, "Entry deleted, but reminder cleanup failed.", Toast.LENGTH_LONG).show()
                        }
                    }
                    deleted
                }) {
                    stayToDelete = null
                }
            }
        )
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(selected?.name ?: "Trips", fontWeight = FontWeight.Bold) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            navigationIcon = {
                IconButton(onClick = {
                    if (selectedId != null) {
                        selectedId = null
                        error = null
                    } else onNavigateBack()
                }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            }
        )
    }) { padding ->
        if (selected == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Luggage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Plan your places", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Each place can span multiple days. Keep dates, expenses and stay details together.", style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = { editingTrip = null; showTripEditor = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Create trip")
                            }
                        }
                    }
                }
                item {
                    Text("Your trips", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
                if (trips == null && error == null) item { CircularProgressIndicator() }
                if (trips?.isEmpty() == true && error == null) {
                    item { Text("No trips yet. Create one to start planning.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(trips.orEmpty(), key = { it.id }) { trip ->
                    Card(onClick = { selectedId = trip.id; selectedDate = null }, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Luggage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(trip.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                }
                item { FuelTrackingControls(dao, trips.orEmpty()) }
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Backup & reminders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Trips are stored on this device. Export a file to back them up.", style = MaterialTheme.typography.bodySmall)
                            TripBackupControls(database) { selectedId = null }
                            Text("Unbooked-stay reminders are separate from price alerts and may be delayed by Android.", style = MaterialTheme.typography.bodySmall)
                    if (!notificationGranted) {
                        Text("Notifications are disabled; reminders cannot be shown.", color = MaterialTheme.colorScheme.error)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
                            TextButton(onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Allow notifications") }
                        }
                        TextButton(onClick = {
                            try {
                                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, "Open notification settings for StayWatch on your device.", Toast.LENGTH_LONG).show()
                            }
                        }) { Text("Notification settings") }
                    }
                        }
                    }
                }
            }
        } else {
            val trip = selected
            val staysFlow = remember(dao, trip.id) {
                dao.observeStays(trip.id).catch { exception ->
                    if (exception is SQLException) error = "Could not load entries. Reopen this trip to retry."
                    else throw exception
                }
            }
            val stays by staysFlow.collectAsState(initial = null)
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    if (!notificationGranted) Text("Notifications are disabled. Enable them from the Trips screen.", color = MaterialTheme.colorScheme.error)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { editingStay = null; showStayEditor = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Add place")
                        }
                        TextButton(onClick = { editingTrip = trip; showTripEditor = true }) { Text("Rename trip") }
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Trip calendar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            TripCalendar(stays.orEmpty(), selectedDate) { selectedDate = it }
                        }
                    }
                }
                item { TripChecklist(dao, trip.id) }
                item { TripCostInsights(dao, trip.id, stays) }
                item { FuelExpensesForTrip(dao, trip.id, selectedDate) }
                item {
                    Text(
                        if (selectedDate == null) "Places" else "Places on $selectedDate",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
                if (stays?.isEmpty() == true && error == null) item { Text("No places yet.") }
                if (selectedDate != null && stays != null &&
                    stays!!.none { selectedDate!! >= it.fromDate && selectedDate!! <= it.toDate }
                ) item { Text("No places on $selectedDate.") }
                items(stays.orEmpty().filter {
                    selectedDate == null || (selectedDate!! >= it.fromDate && selectedDate!! <= it.toDate)
                }, key = { it.id }) { stay ->
                    TripStayCard(
                        stay = stay,
                        onBooking = { openTripLink(context, stay.bookingUrl) },
                        onMap = { openTripLink(context, stay.mapUrl) },
                        onEdit = { editingStay = stay; showStayEditor = true },
                        onDelete = { stayToDelete = stay },
                        extraContent = { PlaceExpenses(dao, stay) }
                    )
                }
                item {
                    TextButton(onClick = { tripToDelete = trip }) {
                        Text("Delete trip", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TripStayCard(stay: TripStay, onBooking: () -> Unit, onMap: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, extraContent: @Composable ColumnScope.() -> Unit = {}) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(stay.place, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text("${stay.fromDate} to ${stay.toDate}", style = MaterialTheme.typography.bodyMedium)
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (stay.isBooked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer
            ) {
                Text(
                    if (stay.isBooked) "Stay booked" else "Stay not booked",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    color = if (stay.isBooked) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            if (stay.confirmationNumber.isNotBlank()) Text("Confirmation: ${stay.confirmationNumber}")
            if (stay.checkInTime.isNotBlank()) Text("Check-in: ${stay.checkInTime}")
            if (!stay.isBooked) Text(
                if (stay.reminderEnabled) "Reminder: ${stay.reminderDays} day(s) before at 9:00 AM" else "Reminder off",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (stay.notes.isNotBlank()) Text(stay.notes, style = MaterialTheme.typography.bodyMedium)
            if (stay.bookingUrl.isNotBlank()) {
                TextButton(onClick = onBooking) { Text("Open booking link") }
            }
            if (stay.mapUrl.isNotBlank()) {
                TextButton(onClick = onMap) { Text("Open stay location") }
            }
            extraContent()
            HorizontalDivider()
            Row {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

private fun openTripLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No app can open this link.", Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun TripEditor(trip: Trip?, saving: Boolean, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable(trip?.id) { mutableStateOf(trip?.name.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (trip == null) "Create trip" else "Rename trip") },
        text = {
            OutlinedTextField(name, { name = it }, label = { Text("Trip name") }, singleLine = true)
        },
        confirmButton = {
            TextButton(enabled = !saving && name.isNotBlank(), onClick = { onSave(name.trim()) }) { Text("Save") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun StayEditor(tripId: Long, stay: TripStay?, saving: Boolean, onDismiss: () -> Unit, onSave: (TripStay) -> Unit) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date()) }
    var place by rememberSaveable(stay?.id) { mutableStateOf(stay?.place.orEmpty()) }
    var from by rememberSaveable(stay?.id) { mutableStateOf(stay?.fromDate ?: today) }
    var to by rememberSaveable(stay?.id) { mutableStateOf(stay?.toDate ?: today) }
    var booked by rememberSaveable(stay?.id) { mutableStateOf(stay?.isBooked ?: false) }
    var bookingUrl by rememberSaveable(stay?.id) { mutableStateOf(stay?.bookingUrl.orEmpty()) }
    var mapUrl by rememberSaveable(stay?.id) { mutableStateOf(stay?.mapUrl.orEmpty()) }
    var notes by rememberSaveable(stay?.id) { mutableStateOf(stay?.notes.orEmpty()) }
    var confirmationNumber by rememberSaveable(stay?.id) { mutableStateOf(stay?.confirmationNumber.orEmpty()) }
    var checkInTime by rememberSaveable(stay?.id) { mutableStateOf(stay?.checkInTime.orEmpty()) }
    var reminderEnabled by rememberSaveable(stay?.id) { mutableStateOf(stay?.reminderEnabled ?: true) }
    var reminderDays by rememberSaveable(stay?.id) { mutableStateOf((stay?.reminderDays ?: 1).toString()) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (stay == null) "Add place" else "Edit place") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(place, { place = it }, label = { Text("Visiting place") }, singleLine = true)
                StayDateField("From", from, { from = it })
                StayDateField("To", to, { to = it })
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = booked, onCheckedChange = { booked = it })
                    Text("Stay booked")
                }
                OutlinedTextField(bookingUrl, { bookingUrl = it }, label = { Text("Booking link (optional)") }, singleLine = true)
                OutlinedTextField(mapUrl, { mapUrl = it }, label = { Text("Google Maps link (optional)") }, singleLine = true)
                OutlinedTextField(confirmationNumber, { confirmationNumber = it }, label = { Text("Confirmation number (optional)") }, singleLine = true)
                OutlinedTextField(checkInTime, { checkInTime = it }, label = { Text("Check-in time HH:MM (optional)") }, singleLine = true)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                    Text("Remind me if not booked")
                }
                if (reminderEnabled) {
                    OutlinedTextField(
                        reminderDays, { reminderDays = it }, label = { Text("Days before (0–365)") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    )
                    Text("At approximately 9:00 AM. Past reminder times are skipped.", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") })
                validationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                val days = if (reminderEnabled) reminderDays.toIntOrNull() else reminderDays.toIntOrNull() ?: 1
                validationError = validateTripStay(place, from, to, bookingUrl, mapUrl)
                    ?: if (days == null) "Enter a valid number of reminder days." else validateBookingDetails(checkInTime.trim(), days)
                if (validationError == null) {
                    onSave(TripStay(
                        id = stay?.id ?: 0,
                        tripId = tripId,
                        place = place.trim(),
                        fromDate = from,
                        toDate = to,
                        isBooked = booked,
                        bookingUrl = bookingUrl.trim(),
                        mapUrl = mapUrl.trim(),
                        notes = notes.trim(),
                        confirmationNumber = confirmationNumber.trim(),
                        checkInTime = checkInTime.trim(),
                        reminderEnabled = reminderEnabled,
                        reminderDays = requireNotNull(days)
                    ))
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DeleteConfirmation(title: String, message: String, saving: Boolean, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(enabled = !saving, onClick = onDelete) { Text("Delete") } },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } }
    )
}
