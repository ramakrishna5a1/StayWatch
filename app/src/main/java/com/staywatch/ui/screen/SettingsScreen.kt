package com.staywatch.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.staywatch.data.local.entity.MonitoringSettingsEntity
import com.staywatch.ui.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onNavigateBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()

    var notificationEnabled by remember(settings) { mutableStateOf(settings?.notificationEnabled ?: true) }
    var currency by remember(settings) { mutableStateOf(settings?.currency ?: "INR") }
    var defaultFrequency by remember(settings) { mutableStateOf(settings?.defaultFrequencyMinutes?.toString() ?: "60") }
    var thresholdPercent by remember(settings) { mutableStateOf(settings?.priceDropThresholdPercent?.toString() ?: "10.0") }
    var darkMode by remember(settings) { mutableStateOf(settings?.darkMode ?: false) }

    fun saveSettings() {
        val freq = defaultFrequency.toIntOrNull() ?: 60
        val threshold = thresholdPercent.toDoubleOrNull() ?: 10.0
        viewModel.updateSettings(
            MonitoringSettingsEntity(
                id = 1,
                notificationEnabled = notificationEnabled,
                currency = currency,
                defaultFrequencyMinutes = freq,
                priceDropThresholdPercent = threshold,
                darkMode = darkMode
            )
        )
    }

    Scaffold(
        topBar = {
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
                            "Receive alerts when prices drop below your target",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = notificationEnabled,
                        onCheckedChange = {
                            notificationEnabled = it
                            saveSettings()
                        }
                    )
                }
            }

            OutlinedTextField(
                value = currency,
                onValueChange = {
                    currency = it
                    saveSettings()
                },
                label = { Text("Default Currency") },
                leadingIcon = { Icon(Icons.Rounded.AttachMoney, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = defaultFrequency,
                onValueChange = {
                    defaultFrequency = it
                    saveSettings()
                },
                label = { Text("Default Monitoring Frequency (Minutes)") },
                leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = thresholdPercent,
                onValueChange = {
                    thresholdPercent = it
                    saveSettings()
                },
                label = { Text("Significant Price Drop Threshold (%)") },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.TrendingDown, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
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
                            saveSettings()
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
