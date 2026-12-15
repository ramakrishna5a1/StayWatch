package com.staywatch.ui.screen

import android.content.ActivityNotFoundException
import android.content.Intent
import android.database.SQLException
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.staywatch.data.local.Trip
import com.staywatch.data.local.TripDao
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.Locale

internal fun expenseAmount(paise: Long): String = String.format(Locale.ROOT, "₹%d.%02d", paise / 100, paise % 100)

@Composable
internal fun FuelTrackingControls(dao: TripDao, trips: List<Trip>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    val flow = remember(dao) { dao.observeFuelReview().catch { e ->
        if (e is SQLException) error = "Could not load fuel reviews." else throw e
    } }
    val reviews by flow.collectAsState(initial = null)
    val placesFlow = remember(dao) { dao.observeAllStays().catch { e ->
        if (e is SQLException) error = "Could not load places for fuel review." else throw e
    } }
    val places by placesFlow.collectAsState(initial = null)
    var reviewId by rememberSaveable { mutableStateOf<Long?>(null) }
    var visibleCount by rememberSaveable { mutableIntStateOf(5) }
    var saving by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, context) {
        fun refresh() { enabled = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context) }
        refresh()
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    fun change(action: suspend () -> Int, onSuccess: () -> Unit = {}) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                if (action() != 1) error = "This transaction or place no longer exists."
                else { error = null; onSuccess() }
            } catch (_: SQLException) {
                error = "Could not update the fuel expense."
            } finally {
                saving = false
            }
        }
    }
    val reviewing = reviews?.find { it.id == reviewId }
    if (reviewing != null) {
        var search by rememberSaveable(reviewing.id) { mutableStateOf("") }
        val tripNames = remember(trips) { trips.associate { it.id to it.name } }
        val choices = remember(places, tripNames, search, reviewing.date) {
            places.orEmpty().filter {
                it.place.contains(search, ignoreCase = true) ||
                    tripNames[it.tripId].orEmpty().contains(search, ignoreCase = true)
            }.sortedWith(compareByDescending<com.staywatch.data.local.TripStay> {
                reviewing.date >= it.fromDate && reviewing.date <= it.toDate
            }.thenBy { tripNames[it.tripId].orEmpty() }.thenBy { it.place })
        }
        AlertDialog(
            onDismissRequest = { if (!saving) reviewId = null },
            title = { Text("Choose a place") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${reviewing.date} · ${expenseAmount(reviewing.amountPaise)}")
                    OutlinedTextField(search, { search = it }, label = { Text("Search trips or places") }, singleLine = true)
                    if (places == null && error == null) Text("Loading places…")
                    else if (choices.isEmpty()) Text("No matching places.")
                    LazyColumn(Modifier.heightIn(max = 300.dp)) {
                        items(choices, key = { it.id }) { place ->
                            val matches = reviewing.date >= place.fromDate && reviewing.date <= place.toDate
                            TextButton(enabled = !saving, onClick = {
                                change({ dao.confirmFuelExpense(reviewing.id, place.id) }) { reviewId = null }
                            }) {
                                Text("${tripNames[place.tripId].orEmpty()} · ${place.place}\n${place.fromDate} to ${place.toDate}${if (matches) " · date match" else ""}")
                            }
                        }
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(enabled = !saving, onClick = { reviewId = null }) { Text("Cancel") } }
        )
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Fuel tracking", style = MaterialTheme.typography.titleMedium)
            Text("Optional notification access lets StayWatch see notifications from all apps. It processes only new HDFC messages from your default SMS app locally. Recognized OTP messages are ignored.", style = MaterialTheme.typography.bodySmall)
            Text("Payments above ₹1,200 are matched to a place using the notification date. Fuel keywords save automatically when exactly one place matches; other payments need review. Patterns are experimental and may miss messages or misclassify them.", style = MaterialTheme.typography.bodySmall)
            Text("Identical messages on the same day may be treated as duplicates. Removed expenses keep a message fingerprint to prevent them being added again.", style = MaterialTheme.typography.bodySmall)
            Text(if (enabled) "Notification access enabled" else "Notification access off")
            OutlinedButton(onClick = {
                try { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                catch (_: ActivityNotFoundException) { error = "Open notification access in Android settings." }
            }) { Text(if (enabled) "Manage access" else "Enable notification access") }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (reviews == null && error == null) Text("Loading fuel reviews…")
            if (!reviews.isNullOrEmpty()) Text("Review transactions (${reviews!!.size})", style = MaterialTheme.typography.titleSmall)
            reviews.orEmpty().take(visibleCount).forEach { expense ->
                HorizontalDivider()
                Text("${expense.date} · ${expenseAmount(expense.amountPaise)}")
                Row {
                    TextButton(enabled = !saving, onClick = { reviewId = expense.id; error = null }) { Text("Choose place") }
                    TextButton(enabled = !saving, onClick = { change({ dao.deleteFuelExpense(expense.id) }) }) { Text("Discard") }
                }
            }
            if (reviews.orEmpty().size > visibleCount) {
                TextButton(onClick = { visibleCount += 5 }) { Text("Show more reviews") }
            }
        }
    }
}

@Composable
internal fun FuelExpensesForTrip(dao: TripDao, tripId: Long, date: String?) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    val flow = remember(dao, tripId) { dao.observeFuelExpenses(tripId).catch { e ->
        if (e is SQLException) error = "Could not load fuel expenses." else throw e
    } }
    val all by flow.collectAsState(initial = null)
    val expenses = remember(all, date) { all?.filter { date == null || it.date == date } }
    var visibleCount by rememberSaveable(tripId, date) { mutableIntStateOf(5) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (date == null) "Trip fuel expenses" else "Trip fuel on $date", style = MaterialTheme.typography.titleMedium)
            Text(if (expenses == null) {
                if (error == null) "Loading fuel expenses…" else "Total unavailable"
            } else "Total: ${expenseAmount(expenses!!.sumOf { it.amountPaise })}")
            Text("Assigned fuel is also included in the place totals below.", style = MaterialTheme.typography.bodySmall)
            if (expenses?.isEmpty() == true) Text("No fuel expenses.")
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            expenses.orEmpty().take(visibleCount).forEach { expense ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${expense.date} · ${expenseAmount(expense.amountPaise)}${if (expense.stayId == null) " · choose place in review" else ""}")
                    TextButton(onClick = {
                        scope.launch {
                            try {
                                if (dao.deleteFuelExpense(expense.id) != 1) error = "Expense no longer exists."
                            } catch (_: SQLException) { error = "Could not delete the expense." }
                        }
                    }) { Text("Remove") }
                }
            }
            if (expenses.orEmpty().size > visibleCount) {
                TextButton(onClick = { visibleCount += 5 }) { Text("Show more fuel expenses") }
            }
        }
    }
}
