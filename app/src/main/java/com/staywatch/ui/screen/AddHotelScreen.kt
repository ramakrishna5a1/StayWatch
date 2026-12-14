package com.staywatch.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.staywatch.ui.components.BookingLinkFields
import com.staywatch.ui.components.RoomPreferenceField
import com.staywatch.ui.components.StayDateField
import com.staywatch.ui.viewmodel.AddHotelUiState
import com.staywatch.ui.viewmodel.AddHotelViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddHotelScreen(
    viewModel: AddHotelViewModel = viewModel(),
    onNavigateBack: () -> Unit
) {
    val bookingLinks by viewModel.bookingLinks.collectAsState()
    val bookingLinkDraft by viewModel.bookingLinkDraft.collectAsState()
    val hotelName by viewModel.hotelName.collectAsState()
    val location by viewModel.location.collectAsState()
    val checkInDate by viewModel.checkInDate.collectAsState()
    val checkOutDate by viewModel.checkOutDate.collectAsState()
    val guests by viewModel.guests.collectAsState()
    val roomPreference by viewModel.roomPreference.collectAsState()
    val targetPrice by viewModel.targetPrice.collectAsState()
    val monitoringFrequency by viewModel.monitoringFrequency.collectAsState()
    val currency by viewModel.currency.collectAsState()
    val isExtracting by viewModel.isExtracting.collectAsState()
    val extractStatus by viewModel.extractStatus.collectAsState()

    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Track New Hotel", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Automatic price checks are paused until a verified source is connected.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (uiState is AddHotelUiState.Error) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = (uiState as AddHotelUiState.Error).message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            BookingLinkFields(
                bookingLinks,
                viewModel::updateBookingLinks,
                draft = bookingLinkDraft,
                onDraftChange = viewModel::updateBookingLinkDraft,
                onExtract = viewModel::extractBookingDetails,
                isExtracting = isExtracting,
                extractStatus = extractStatus
            )

            OutlinedTextField(
                value = hotelName,
                onValueChange = viewModel::updateHotelName,
                label = { Text("Hotel / Hostel Name *") },
                leadingIcon = { Icon(Icons.Rounded.Hotel, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = location,
                onValueChange = viewModel::updateLocation,
                label = { Text("Location (City / Area) *") },
                leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            StayDateField("Check-in", checkInDate, viewModel::updateCheckInDate, Modifier.fillMaxWidth())
            StayDateField("Check-out", checkOutDate, viewModel::updateCheckOutDate, Modifier.fillMaxWidth())

            OutlinedTextField(
                    value = guests,
                    onValueChange = viewModel::updateGuests,
                    label = { Text("Guests") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
            )
            RoomPreferenceField(roomPreference, viewModel::updateRoomPreference, Modifier.fillMaxWidth())

            OutlinedTextField(
                value = targetPrice,
                onValueChange = viewModel::updateTargetPrice,
                label = { Text("Target Price ($currency) *") },
                leadingIcon = { Icon(Icons.Rounded.AttachMoney, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = monitoringFrequency,
                onValueChange = viewModel::updateMonitoringFrequency,
                label = { Text("Monitoring Frequency (Minutes, paused)") },
                leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }

                Button(
                    onClick = { viewModel.saveHotel(onNavigateBack) },
                    modifier = Modifier.weight(1f),
                    enabled = uiState !is AddHotelUiState.Loading && !isExtracting
                ) {
                    if (uiState is AddHotelUiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Save Hotel")
                    }
                }
            }
        }
    }
}
