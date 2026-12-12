package com.staywatch.ui.screen

import android.Manifest
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.staywatch.util.NotificationHelper
import com.staywatch.data.local.entity.MonitoringSettingsEntity
import com.staywatch.ui.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onNavigateBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current

    var notificationEnabled by remember(settings) {
        mutableStateOf(
            (settings?.notificationEnabled ?: true) &&
                NotificationHelper.hasNotificationPermission(context)
        )
    }
    var notificationPermissionDenied by remember { mutableStateOf(false) }
    var currency by remember(settings) { mutableStateOf(settings?.currency ?: "INR") }
    var defaultFrequency by remember(settings) { mutableStateOf(settings?.defaultFrequencyMinutes?.toString() ?: "60") }
    var thresholdPercent by remember(settings) { mutableStateOf(settings?.priceDropThresholdPercent?.toString() ?: "10.0") }
    var darkMode by remember(settings) { mutableStateOf(settings?.darkMode ?: false) }

    val currencies = listOf("INR", "USD", "EUR", "GBP", "AUD", "CAD")
    val frequencies = listOf("15" to "15 mins", "30" to "30 mins", "60" to "1 hour", "120" to "2 hours", "360" to "6 hours", "720" to "12 hours")
    val thresholds = listOf("5.0" to "5%", "10.0" to "10%", "15.0" to "15%", "20.0" to "20%")

    var currencyExpanded by remember { mutableStateOf(false) }
    var frequencyExpanded by remember { mutableStateOf(false) }
    var thresholdExpanded by remember { mutableStateOf(false) }

    fun saveSettings(
        notif: Boolean = notificationEnabled,
        curr: String = currency,
        freq: String = defaultFrequency,
        thresh: String = thresholdPercent,
        dark: Boolean = darkMode
    ) {
        val f = freq.toIntOrNull() ?: 60
        val t = thresh.toDoubleOrNull() ?: 10.0
        viewModel.updateSettings(
            MonitoringSettingsEntity(
                id = 1,
                notificationEnabled = notif,
                currency = curr,
                defaultFrequencyMinutes = f,
                priceDropThresholdPercent = t,
                darkMode = dark
            )
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationEnabled = granted
        notificationPermissionDenied = !granted
        saveSettings(notif = granted)
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Settings", fontWeight = FontWeight.Bold) },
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
                text = "Monitoring Preferences",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Automatic price checks and alerts are paused until a verified source is connected. Preferences are saved for later.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable Notifications", fontWeight = FontWeight.Bold)
                        Text(
                            "Receive alerts when prices drop below your targets",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = notificationEnabled,
                        onCheckedChange = {
                            notificationPermissionDenied = false
                            if (!it) {
                                notificationEnabled = false
                                saveSettings(notif = false)
                            } else if (
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !NotificationHelper.hasNotificationPermission(context)
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                notificationEnabled = true
                                saveSettings(notif = true)
                            }
                        }
                    )
                }
            }
            if (notificationPermissionDenied) {
                Text(
                    text = "Notification permission was denied. Allow it in Android app settings to receive alerts.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Currency Selector Dropdown
            ExposedDropdownMenuBox(
                expanded = currencyExpanded,
                onExpandedChange = { currencyExpanded = !currencyExpanded }
            ) {
                OutlinedTextField(
                    value = currency,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Default Currency") },
                    leadingIcon = { Icon(Icons.Rounded.AttachMoney, contentDescription = null) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = currencyExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = currencyExpanded,
                    onDismissRequest = { currencyExpanded = false }
                ) {
                    currencies.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c) },
                            onClick = {
                                currency = c
                                currencyExpanded = false
                                saveSettings(curr = c)
                            }
                        )
                    }
                }
            }
            Text(
                text = "Used for new tracked stays; existing prices are not converted.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Default Frequency Dropdown
            ExposedDropdownMenuBox(
                expanded = frequencyExpanded,
                onExpandedChange = { frequencyExpanded = !frequencyExpanded }
            ) {
                val currentFreqLabel = frequencies.find { it.first == defaultFrequency }?.second ?: defaultFrequency
                OutlinedTextField(
                    value = currentFreqLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Default Monitoring Frequency") },
                    leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = frequencyExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = frequencyExpanded,
                    onDismissRequest = { frequencyExpanded = false }
                ) {
                    frequencies.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                defaultFrequency = value
                                frequencyExpanded = false
                                saveSettings(freq = value)
                            }
                        )
                    }
                }
            }
            Text(
                text = "This default is used for new tracked stays. Existing stays keep their own frequency.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Price Drop Threshold Dropdown
            ExposedDropdownMenuBox(
                expanded = thresholdExpanded,
                onExpandedChange = { thresholdExpanded = !thresholdExpanded }
            ) {
                val currentThreshLabel = thresholds.find { it.first == thresholdPercent }?.second ?: "$thresholdPercent%"
                OutlinedTextField(
                    value = currentThreshLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Significant Price Drop Threshold") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.TrendingDown, contentDescription = null) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = thresholdExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = thresholdExpanded,
                    onDismissRequest = { thresholdExpanded = false }
                ) {
                    thresholds.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                thresholdPercent = value
                                thresholdExpanded = false
                                saveSettings(thresh = value)
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dark Mode", fontWeight = FontWeight.Bold)
                        Text(
                            "Use dark color theme across the app",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = darkMode,
                        onCheckedChange = {
                            darkMode = it
                            saveSettings(dark = it)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    saveSettings()
                    onNavigateBack()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save & Return")
            }
        }
    }
}
