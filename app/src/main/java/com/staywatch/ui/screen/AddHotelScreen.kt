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
import com.staywatch.ui.components.DemoModeBanner
import com.staywatch.ui.viewmodel.AddHotelUiState
import com.staywatch.ui.viewmodel.AddHotelViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddHotelScreen(
    viewModel: AddHotelViewModel = viewModel(),
    onNavigateBack: () -> Unit
) {
    val bookingUrl by viewModel.bookingUrl.collectAsState()
    val hotelName by viewModel.hotelName.collectAsState()
    val location by viewModel.location.collectAsState()
    val checkInDate by viewModel.checkInDate.collectAsState()
    val checkOutDate by viewModel.checkOutDate.collectAsState()
    val guests by viewModel.guests.collectAsState()
    val roomPreference by viewModel.roomPreference.collectAsState()
    val targetPrice by viewModel.targetPrice.collectAsState()
    val monitoringFrequency by viewModel.monitoringFrequency.collectAsState()
    val currency by viewModel.currency.collectAsState()

    val uiState by viewModel.uiState.collectAsState()

    var roomDropdownExpanded by remember { mutableStateOf(false) }
    val roomOptions = listOf("Mixed Dormitory", "Private Room", "Female Dormitory")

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
                DemoModeBanner(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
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

            OutlinedTextField(
                value = bookingUrl,
                onValueChange = viewModel::updateBookingUrl,
                label = { Text("Booking URL *") },
                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = checkInDate,
                    onValueChange = viewModel::updateCheckInDate,
                    label = { Text("Check-in (YYYY-MM-DD)") },
                    leadingIcon = { Icon(Icons.Rounded.DateRange, contentDescription = null) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = checkOutDate,
                    onValueChange = viewModel::updateCheckOutDate,
                    label = { Text("Check-out (YYYY-MM-DD)") },
                    leadingIcon = { Icon(Icons.Rounded.DateRange, contentDescription = null) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = guests,
                    onValueChange = viewModel::updateGuests,
                    label = { Text("Guests") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )

                ExposedDropdownMenuBox(
                    expanded = roomDropdownExpanded,
                    onExpandedChange = { roomDropdownExpanded = !roomDropdownExpanded },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = roomPreference,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Room Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roomDropdownExpanded) },
                        modifier = Modifier.menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = roomDropdownExpanded,
                        onDismissRequest = { roomDropdownExpanded = false }
                    ) {
                        roomOptions.forEach { selectionOption ->
                            DropdownMenuItem(
                                text = { Text(selectionOption) },
                                onClick = {
                                    viewModel.updateRoomPreference(selectionOption)
                                    roomDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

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
                label = { Text("Monitoring Frequency (Minutes)") },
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
                    enabled = uiState !is AddHotelUiState.Loading
                ) {
                    if (uiState is AddHotelUiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Save & Track")
                    }
                }
            }
        }
    }
}
