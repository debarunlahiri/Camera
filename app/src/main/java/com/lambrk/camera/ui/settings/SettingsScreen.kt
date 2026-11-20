package com.lambrk.camera.ui.settings

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.lambrk.camera.R
import com.lambrk.camera.data.AppSettings
import com.lambrk.camera.data.MediaStorage
import com.lambrk.camera.util.WatermarkSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by AppSettings.state.collectAsState()
    val tick by MediaStorage.changes.collectAsState()
    var name by remember { mutableStateOf(WatermarkSettings.userName(context)) }

    val media = remember(tick) { MediaStorage.list(context) }
    val usedBytes = remember(tick) { media.sumOf { it.file.length() } }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Settings") },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "Back") }
            }
        )
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Section("Watermark")
            SwitchRow("Add watermark to photos", "Diagonal text across new photos", settings.watermarkEnabled) { on ->
                AppSettings.update(context) { it.copy(watermarkEnabled = on) }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; WatermarkSettings.setUserName(context, it) },
                enabled = settings.watermarkEnabled,
                singleLine = true,
                label = { Text("Watermark name") },
                placeholder = { Text("CAMERA") },
                supportingText = { Text("Shown with the date, e.g. the logged-in user's name") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )

            Section("Upload")
            SwitchRow("Wi-Fi only", "Don't upload on mobile data", settings.uploadWifiOnly) { on ->
                AppSettings.update(context) { it.copy(uploadWifiOnly = on) }
            }

            Section("Storage")
            InfoRow("Photos and videos", "${media.size}")
            InfoRow("Space used", Formatter.formatFileSize(context, usedBytes))
            InfoRow("Maximum per upload", "${MediaStorage.MAX_SELECTION} items")

            Section("About")
            InfoRow("Version", "1.0")
            Text(
                "Photos and videos are stored on this device and work fully offline. " +
                    "Uploads are queued and sent automatically when you're online.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Composable
private fun Section(title: String) {
    HorizontalDivider(Modifier.padding(top = 8.dp))
    Text(
        title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
