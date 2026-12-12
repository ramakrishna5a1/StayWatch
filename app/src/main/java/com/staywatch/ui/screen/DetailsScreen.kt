package com.staywatch.ui.screen

import android.app.Application
import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.staywatch.data.local.entity.PriceHistoryEntity
import com.staywatch.ui.components.DemoModeBanner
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
    val isRefreshing by viewModel.isRefreshing.collectAsState()

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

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
                onDismiss = { showEditDialog = false },
                onSave = { name, loc, checkIn, checkOut, guests, room, target, freq ->
                    viewModel.updateHotel(name, loc, checkIn, checkOut, guests, room, target, freq)
                    showEditDialog = false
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
                        IconButton(onClick = { viewModel.refreshPrice() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Price")
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )
                DemoModeBanner(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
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
            val lowestPrice = priceHistory.filter { it.isAvailable }.minOfOrNull { it.price }
            val sdfTime = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
            val lastCheckedStr = sdfTime.format(Date(h.lastCheckedTime))

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (isRefreshing) {
                    item {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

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
                                    color = if (h.isAvailable) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = if (h.isAvailable) "Available" else "Sold Out",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondary,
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
                                        text = "${h.currency} ${if (h.isAvailable) h.currentPrice else "N/A"}",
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

                // Action Buttons Row: Check Price Now & Open Booking Website
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { viewModel.refreshPrice() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Check Price Now")
                        }

                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(h.bookingUrl))
                                context.startActivity(intent)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Website")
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
                                Text("Every ${h.monitoringFrequencyMinutes} mins", fontWeight = FontWeight.Medium)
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
    onSave: (String, String, String, String, Int, String, Double, Int) -> Unit
) {
    var hotelName by remember { mutableStateOf(hotel.hotelName) }
    var location by remember { mutableStateOf(hotel.location) }
    var checkInDate by remember { mutableStateOf(hotel.checkInDate) }
    var checkOutDate by remember { mutableStateOf(hotel.checkOutDate) }
    var guests by remember { mutableStateOf(hotel.guests.toString()) }
    var roomPreference by remember { mutableStateOf(hotel.roomPreference) }
    var targetPrice by remember { mutableStateOf(hotel.targetPrice.toString()) }
    var frequency by remember { mutableStateOf(hotel.monitoringFrequencyMinutes.toString()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Hotel & Target") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                validationError?.let { error ->
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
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
                OutlinedTextField(
                    value = checkInDate,
                    onValueChange = { checkInDate = it },
                    label = { Text("Check-in Date (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = checkOutDate,
                    onValueChange = { checkOutDate = it },
                    label = { Text("Check-out Date (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = roomPreference,
                    onValueChange = { roomPreference = it },
                    label = { Text("Room Preference") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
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
                    label = { Text("Monitoring Frequency (Minutes)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    validationError = HotelInputValidator.validateStayDetails(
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
                            frequency.toInt()
                        )
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
