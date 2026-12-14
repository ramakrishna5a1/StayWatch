package com.staywatch.ui.screen

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.database.SQLException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.staywatch.data.local.Ride
import com.staywatch.data.local.RideDatabase
import com.staywatch.data.local.RideStop
import com.staywatch.ride.RideTrackingService
import com.staywatch.ui.components.StayDateField
import com.staywatch.util.defaultStayDates
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RidesScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val dao = remember { RideDatabase.getDatabase(context).rideDao() }
    val scope = rememberCoroutineScope()
    val rides by dao.observeRides().collectAsState(initial = emptyList())
    val tracking by RideTrackingService.state.collectAsState()
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showNewRide by rememberSaveable { mutableStateOf(false) }
    var showNewStop by rememberSaveable { mutableStateOf(false) }
    var deleteRide by remember { mutableStateOf<Ride?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val selected = rides.find { it.id == selectedId }

    fun startRecording(id: Long) {
        try {
            ContextCompat.startForegroundService(
                context, Intent(context, RideTrackingService::class.java)
                    .putExtra(RideTrackingService.EXTRA_RIDE_ID, id)
            )
        } catch (_: SecurityException) {
            error = "Location permission is required to record a ride."
        } catch (_: IllegalStateException) {
            error = "Could not start recording. Open StayWatch and try again."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            selectedId?.let { startRecording(it) }
        } else {
            error = "Allow precise location to record your ride."
        }
    }

    if (showNewRide) {
        NewRideDialog(
            isSaving = isSaving,
            onDismiss = { if (!isSaving) showNewRide = false },
            onSave = { name, origin ->
                isSaving = true
                scope.launch {
                    try {
                        selectedId = dao.addRide(Ride(name = name, origin = origin))
                        showNewRide = false
                    } catch (_: SQLException) {
                        error = "Could not save the ride."
                        Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                    } finally {
                        isSaving = false
                    }
                }
            }
        )
    }
    selected?.let { ride ->
        if (showNewStop) {
            val stops by remember(ride.id) { dao.observeStops(ride.id) }.collectAsState(initial = emptyList())
            NewStopDialog(
                isSaving = isSaving,
                earliestArrival = stops.lastOrNull()?.departureDate,
                onDismiss = { if (!isSaving) showNewStop = false },
                onSave = { destination, arrival, departure ->
                    isSaving = true
                    scope.launch {
                        try {
                            dao.addStop(RideStop(rideId = ride.id, destination = destination, arrivalDate = arrival, departureDate = departure))
                            showNewStop = false
                        } catch (_: SQLException) {
                            error = "Could not save the destination."
                            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                        } finally {
                            isSaving = false
                        }
                    }
                }
            )
        }
    }
    deleteRide?.let { ride ->
        AlertDialog(
            onDismissRequest = { deleteRide = null },
            title = { Text("Delete ride?") },
            text = { Text("This deletes the destinations and recorded location history for ${ride.name}.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            dao.deleteRide(ride.id)
                            if (selectedId == ride.id) selectedId = null
                            deleteRide = null
                        } catch (_: SQLException) {
                            error = "Could not delete the ride."
                            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteRide = null }) { Text("Cancel") } }
        )
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(selected?.name ?: "My rides") },
            navigationIcon = {
                IconButton(onClick = {
                    if (selectedId != null) selectedId = null else onNavigateBack()
                }) { androidx.compose.material3.Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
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
                    Button(onClick = { showNewRide = true }) { Text("Create ride") }
                }
                if (rides.isEmpty()) item { Text("Create a ride, then add your destinations and stay dates.") }
                rides.forEach { ride ->
                    item(key = ride.id) {
                        Card(onClick = { selectedId = ride.id }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(ride.name, style = MaterialTheme.typography.titleMedium)
                                Text("Starting from ${ride.origin}")
                            }
                        }
                    }
                }
                error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
            }
        } else {
            val ride = selected
            val stops by remember(ride.id) { dao.observeStops(ride.id) }.collectAsState(initial = emptyList())
            val points by remember(ride.id) { dao.observeRecentPoints(ride.id) }.collectAsState(initial = emptyList())
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Text("Start: ${ride.origin}", style = MaterialTheme.typography.titleMedium) }
                item { Button(onClick = { showNewStop = true }) { Text("Add destination") } }
                stops.forEachIndexed { index, stop ->
                    val origin = if (index == 0) ride.origin else stops[index - 1].destination
                    item(key = stop.id) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${index + 1}. ${stop.destination}", style = MaterialTheme.typography.titleMedium)
                                Text("Stay: ${stop.arrivalDate} to ${stop.departureDate}")
                                TextButton(onClick = {
                                    openMaps(context, mapsUri("dir", "origin" to origin, "destination" to stop.destination))
                                }) { Text("Directions from $origin") }
                                TextButton(onClick = {
                                    openMaps(context, mapsUri("search", "query" to "hotels in ${stop.destination}"))
                                }) { Text("Find accommodation") }
                                TextButton(onClick = {
                                    scope.launch {
                                        try {
                                            dao.deleteStop(stop.id)
                                        } catch (_: SQLException) {
                                            error = "Could not remove the destination."
                                        }
                                    }
                                }) { Text("Remove destination") }
                            }
                        }
                    }
                }
                item {
                    HorizontalDivider()
                    Text("Ride recording", style = MaterialTheme.typography.titleMedium)
                    Text("Records location in the background until stopped. GPS, battery restrictions or Android may interrupt recording. Location history is stored on this device and is not backed up.")
                    if (tracking.rideId == ride.id) {
                        Text(if (tracking.starting) "Starting recording..." else "Recording is active. Check the latest location time below.")
                        Button(onClick = {
                            context.stopService(Intent(context, RideTrackingService::class.java))
                        }) { Text("Stop recording") }
                    } else {
                        Button(
                            enabled = tracking.rideId == null,
                            onClick = {
                                error = null
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                    startRecording(ride.id)
                                } else {
                                    permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                }
                            }
                        ) { Text("Start recording") }
                        if (tracking.rideId != null) Text("Another ride is being recorded.")
                    }
                    tracking.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
                item {
                    Text("Recent recorded locations", style = MaterialTheme.typography.titleMedium)
                    if (points.isEmpty()) Text("No locations recorded yet.")
                    points.forEach { point ->
                        Text("${DateFormat.getDateTimeInstance().format(Date(point.timestamp))}: ${point.latitude}, ${point.longitude}")
                    }
                    points.firstOrNull()?.let { point ->
                        TextButton(onClick = {
                            openMaps(context, mapsUri("search", "query" to "${point.latitude},${point.longitude}"))
                        }) { Text("Show latest location in Google Maps") }
                    }
                }
                item {
                    TextButton(
                        onClick = { deleteRide = ride },
                        enabled = tracking.rideId != ride.id
                    ) { Text("Delete ride", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

private fun mapsUri(action: String, vararg parameters: Pair<String, String>): Uri {
    val builder = Uri.Builder().scheme("https").authority("www.google.com")
        .appendPath("maps").appendPath(action).appendPath("")
        .appendQueryParameter("api", "1")
    parameters.forEach { (key, value) -> builder.appendQueryParameter(key, value) }
    return builder.build()
}

private fun openMaps(context: android.content.Context, uri: Uri) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.apps.maps"))
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app can open Google Maps.", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
private fun NewRideDialog(isSaving: Boolean, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var origin by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create ride") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Ride name") }, singleLine = true)
                OutlinedTextField(origin, { origin = it }, label = { Text("Starting point") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(enabled = !isSaving && name.isNotBlank() && origin.isNotBlank(), onClick = {
                onSave(name.trim(), origin.trim())
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun NewStopDialog(isSaving: Boolean, earliestArrival: String?, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    val dates = remember { defaultStayDates() }
    var destination by rememberSaveable { mutableStateOf("") }
    val initialArrival = maxOf(dates.checkIn, earliestArrival ?: dates.checkIn)
    var arrival by rememberSaveable { mutableStateOf(initialArrival) }
    var departure by rememberSaveable {
        mutableStateOf(
            if (initialArrival == dates.checkIn) dates.checkOut else {
                val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
                val calendar = Calendar.getInstance().apply {
                    time = requireNotNull(format.parse(initialArrival))
                    add(Calendar.DAY_OF_YEAR, 1)
                }
                format.format(calendar.time)
            }
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add destination") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(destination, { destination = it }, label = { Text("Destination") }, singleLine = true)
                StayDateField("Arrive", arrival, { arrival = it })
                StayDateField("Depart", departure, { departure = it })
                if (departure <= arrival) Text("Departure must be after arrival.", color = MaterialTheme.colorScheme.error)
                if (earliestArrival != null && arrival < earliestArrival) {
                    Text("Arrival must not be before the previous stop's departure.", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !isSaving && destination.isNotBlank() && departure > arrival && (earliestArrival == null || arrival >= earliestArrival), onClick = {
                onSave(destination.trim(), arrival, departure)
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
