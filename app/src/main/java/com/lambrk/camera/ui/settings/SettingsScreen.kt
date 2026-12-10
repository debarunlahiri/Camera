package com.lambrk.camera.ui.settings

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.chuckerteam.chucker.api.Chucker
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.lambrk.camera.R
import com.lambrk.camera.config.AppConfig
import com.lambrk.camera.data.AppSettings
import com.lambrk.camera.data.InspectionResult
import com.lambrk.camera.data.InspectionResults
import com.lambrk.camera.data.MediaStorage
import com.lambrk.camera.util.WatermarkSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by AppSettings.state.collectAsState()
    val tick by MediaStorage.changes.collectAsState()
    var name by remember { mutableStateOf(WatermarkSettings.userName(context)) }
    var server by remember { mutableStateOf(settings.serverUrl) }
    val results by InspectionResults.state.collectAsState()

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

            Section("Server")
            OutlinedTextField(
                value = server,
                onValueChange = { v -> server = v; AppSettings.update(context) { it.copy(serverUrl = v.trim()) } },
                singleLine = true,
                label = { Text("Server address") },
                placeholder = { Text(AppConfig.DEFAULT_SERVER_URL) },
                supportingText = { Text("Address of the inspection server. Ask your administrator if unsure.") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
            InfoRow("Account ID", AppConfig.ACCOUNT_ID)

            Section("Inspection results")
            if (results.isEmpty()) {
                Text(
                    "No results yet. After a photo uploads, the server marks it OK (no panel) or NG (panel found).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            } else {
                val ng = results.count { it.isNg }
                InfoRow("Recent uploads", "${results.size}  ·  NG $ng  ·  OK ${results.size - ng}")
                results.take(30).forEach { ResultRow(it) }
                TextButton(onClick = { InspectionResults.clear(context) }, modifier = Modifier.padding(start = 8.dp)) {
                    Text("Clear results")
                }
            }

            Section("Storage")
            InfoRow("Photos and videos", "${media.size}")
            InfoRow("Space used", Formatter.formatFileSize(context, usedBytes))
            InfoRow("Maximum per upload", "${MediaStorage.MAX_SELECTION} items")

            if (Chucker.isOp) { // debug builds only; the release no-op hides this
                Section("Developer")
                Row(
                    Modifier.fillMaxWidth()
                        .clickable { context.startActivity(Chucker.getLaunchIntent(context)) }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Network inspector (Chucker)", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "See every upload request and the server's OK/NG response",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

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

@Composable
private fun ResultRow(r: InspectionResult) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            r.result,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (r.isNg) Color(0xFFD92D20) else Color(0xFF12A150))
                .padding(horizontal = 10.dp, vertical = 2.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(r.fileName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                (if (r.isNg) "${r.panelCount} panel${if (r.panelCount == 1) "" else "s"} detected" else "No panel") +
                    " · " + DateUtils.getRelativeTimeSpanString(r.uploadedAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
