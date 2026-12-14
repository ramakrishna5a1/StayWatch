package com.staywatch.ui.screen

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.staywatch.data.local.entity.PriceHistoryEntity
import com.staywatch.ui.components.BookingLinkFields
import com.staywatch.ui.components.RoomPreferenceField
import com.staywatch.ui.components.StayDateField
import com.staywatch.util.BookingLinks
import com.staywatch.util.bookingLinks
import com.staywatch.util.HotelInputValidator
import com.staywatch.ui.viewmodel.DetailsViewModel
import java.text.SimpleDateFormat
import java.util.*

internal enum class PriceTrend {
    UP, DOWN, UNCHANGED
}

internal fun priceTrend(history: List<PriceHistoryEntity>): PriceTrend? {
    if (history.lastOrNull()?.isAvailable != true) return null
    val availablePrices = history.asReversed().asSequence()
        .filter { it.isAvailable }
        .take(2)
        .map { it.price }
        .toList()
    if (availablePrices.size < 2) return null
    return when {
        availablePrices[0] > availablePrices[1] -> PriceTrend.UP
        availablePrices[0] < availablePrices[1] -> PriceTrend.DOWN
        else -> PriceTrend.UNCHANGED
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsScreen(
    hotelId: Long,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: DetailsViewModel = viewModel(
        factory = DetailsViewModel.Factory(application, hotelId)
    )

    val hotel by viewModel.hotel.collectAsState(initial = null)
    val priceHistory by viewModel.priceHistory.collectAsState(initial = emptyList())

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var editSaveError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Hotel") },
            text = { Text("Are you sure you want to stop tracking this hotel?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteHotel(onNavigateBack)
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    hotel?.let { h ->
        if (showEditDialog) {
            EditHotelDialog(
                hotel = h,
                onDismiss = { if (!isSaving) { showEditDialog = false; editSaveError = null } },
                saveError = editSaveError,
                isSaving = isSaving,
                onSave = { name, loc, checkIn, checkOut, guests, room, target, freq, links ->
                    isSaving = true
                    editSaveError = null
                    viewModel.updateHotel(
                        name, loc, checkIn, checkOut, guests, room, target, freq, links,
                        onSuccess = { isSaving = false; showEditDialog = false },
                        onError = { isSaving = false; editSaveError = it }
                    )
                }
            )
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(hotel?.hotelName ?: "Hotel Details", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Details")
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            }
        }
    ) { innerPadding ->
        if (hotel == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            val h = hotel!!
            val hasPrice = h.isVerifiedPrice && h.isAvailable
            val lowestPrice = priceHistory.filter { it.isAvailable }.minOfOrNull { it.price }
            val sdfTime = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
            val lastCheckedStr = if (hasPrice) sdfTime.format(Date(h.lastCheckedTime)) else "Not checked"

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Card with Prices & Availability
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = h.hotelName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = h.location,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                                // Availability Badge
                                Surface(
                                    color = if (hasPrice) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = if (hasPrice) "Price found" else "Price unavailable",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hasPrice) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "Current Price",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                    )
                                    Text(
                                        text = if (hasPrice) "${h.currency} ${h.currentPrice}" else "Unavailable",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Target Price",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                    )
                                    Text(
                                        text = "${h.currency} ${h.targetPrice}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Lowest Recorded: ${lowestPrice?.let { "${h.currency} $it" } ?: "N/A"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = "Checked: $lastCheckedStr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Automatic price checks are paused. Open a booking link and confirm your dates and guests on the site; links do not update when you edit this stay.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (priceHistory.isEmpty()) {
                    item {
                        Text(
                            text = "No verified price history yet. Earlier simulated history is hidden.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val links = h.bookingLinks()
                val allLinks = (listOf("Other website" to links.primary) + links.additionalLinks())
                    .filter { it.second.isNotBlank() }
                if (allLinks.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            allLinks.forEach { (source, url) ->
                                OutlinedButton(
                                    onClick = {
                                        try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        } catch (_: ActivityNotFoundException) {
                                            Toast.makeText(context, "No app can open this link.", Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open $source")
                                }
                            }
                        }
                    }
                }

                // Booking & Trip Details Card
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Trip & Room Details",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            HorizontalDivider()
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Check-in / Out:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${h.checkInDate} to ${h.checkOutDate}", fontWeight = FontWeight.Medium)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Room Preference:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(h.roomPreference, fontWeight = FontWeight.Medium)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Guests:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${h.guests}", fontWeight = FontWeight.Medium)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Monitoring Frequency:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Paused (${h.monitoringFrequencyMinutes} mins saved)", fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                // Price History Header with Trend Indicator
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Price History (${priceHistory.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val trend = priceTrend(priceHistory)
                        if (trend != null) {
                            val trendColor = when (trend) {
                                PriceTrend.DOWN -> MaterialTheme.colorScheme.secondary
                                PriceTrend.UP -> MaterialTheme.colorScheme.error
                                PriceTrend.UNCHANGED -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when (trend) {
                                        PriceTrend.DOWN -> Icons.AutoMirrored.Rounded.TrendingDown
                                        PriceTrend.UP -> Icons.AutoMirrored.Rounded.TrendingUp
                                        PriceTrend.UNCHANGED -> Icons.AutoMirrored.Rounded.TrendingFlat
                                    },
                                    contentDescription = null,
                                    tint = trendColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = when (trend) {
                                        PriceTrend.DOWN -> "Trending Down"
                                        PriceTrend.UP -> "Trending Up"
                                        PriceTrend.UNCHANGED -> "Unchanged"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = trendColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                items(priceHistory) { history ->
                    PriceHistoryRow(history = history, currency = h.currency)
                }
            }
        }
    }
}

@Composable
fun PriceHistoryRow(history: PriceHistoryEntity, currency: String) {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    val timeStr = sdf.format(Date(history.timestamp))

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = timeStr,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = if (history.isAvailable) "Available" else "Sold Out",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (history.isAvailable) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                )
            }
            Text(
                text = "$currency ${if (history.isAvailable) history.price else "N/A"}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun EditHotelDialog(
    hotel: com.staywatch.data.local.entity.TrackedHotelEntity,
    onDismiss: () -> Unit,
    saveError: String?,
    isSaving: Boolean,
    onSave: (String, String, String, String, Int, String, Double, Int, BookingLinks) -> Unit
) {
    var links by remember { mutableStateOf(hotel.bookingLinks()) }
    var linkDraft by rememberSaveable { mutableStateOf("") }
    var hotelName by remember { mutableStateOf(hotel.hotelName) }
    var location by remember { mutableStateOf(hotel.location) }
    var checkInDate by remember { mutableStateOf(hotel.checkInDate) }
    var checkOutDate by remember { mutableStateOf(hotel.checkOutDate) }
    var guests by remember { mutableStateOf(hotel.guests.toString()) }
    var roomPreference by remember { mutableStateOf(hotel.roomPreference) }
    var targetPrice by remember { mutableStateOf(hotel.targetPrice.toString()) }
    var frequency by remember { mutableStateOf(hotel.monitoringFrequencyMinutes.toString()) }
    var validationError by remember { mutableStateOf<String?>(null) }
    val scrollState = rememberScrollState()
    LaunchedEffect(validationError, saveError) {
        if (validationError != null || saveError != null) scrollState.animateScrollTo(0)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Hotel & Target") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                (validationError ?: saveError)?.let { error ->
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                BookingLinkFields(
                    links, onChange = { links = it },
                    draft = linkDraft, onDraftChange = { linkDraft = it }
                )
                OutlinedTextField(
                    value = hotelName,
                    onValueChange = { hotelName = it },
                    label = { Text("Hotel Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = targetPrice,
                    onValueChange = { targetPrice = it },
                    label = { Text("Target Price (${hotel.currency})") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                StayDateField("Check-in", checkInDate, { checkInDate = it }, Modifier.fillMaxWidth())
                StayDateField("Check-out", checkOutDate, { checkOutDate = it }, Modifier.fillMaxWidth())
                RoomPreferenceField(roomPreference, { roomPreference = it }, Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = guests,
                    onValueChange = { guests = it },
                    label = { Text("Guests") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = frequency,
                    onValueChange = { frequency = it },
                    label = { Text("Monitoring Frequency (Minutes, paused)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    validationError = (if (linkDraft.isNotBlank()) {
                        "Add the pasted booking link or clear the field before saving."
                    } else null) ?: links.validationError() ?: HotelInputValidator.validateStayDetails(
                        hotelName = hotelName,
                        location = location,
                        checkInDate = checkInDate,
                        checkOutDate = checkOutDate,
                        guests = guests,
                        targetPrice = targetPrice,
                        monitoringFrequency = frequency
                    ) ?: if (roomPreference.isBlank()) "Enter a room preference." else null

                    if (validationError == null) {
                        onSave(
                            hotelName.trim(),
                            location.trim(),
                            checkInDate,
                            checkOutDate,
                            guests.toInt(),
                            roomPreference.trim(),
                            targetPrice.toDouble(),
                            frequency.toInt(),
                            links.trimmed()
                        )
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel")
            }
        }
    )
}
