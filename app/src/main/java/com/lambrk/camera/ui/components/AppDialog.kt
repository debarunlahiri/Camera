package com.lambrk.camera.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lambrk.camera.R

enum class DialogKind(@DrawableRes val icon: Int) {
    INFO(R.drawable.ic_info),
    SUCCESS(R.drawable.ic_check_circle),
    WARNING(R.drawable.ic_warning),
    ERROR(R.drawable.ic_error)
}

/** Everything a dialog needs. Set [onConfirm] to make it a confirm/cancel dialog. */
data class DialogInfo(
    val kind: DialogKind,
    val title: String,
    val message: String,
    val confirmLabel: String = "OK",
    val dismissLabel: String? = null,
    @DrawableRes val iconRes: Int? = null,
    val onConfirm: (() -> Unit)? = null
)

@Composable
fun AppDialog(info: DialogInfo, onDismiss: () -> Unit) {
    val (container, content) = when (info.kind) {
        DialogKind.INFO -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        DialogKind.SUCCESS -> Color(0xFFDDF3E0) to Color(0xFF1B7A34)
        DialogKind.WARNING -> Color(0xFFFFEBC8) to Color(0xFF9A5B00)
        DialogKind.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                Modifier.size(64.dp).clip(CircleShape).background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(info.iconRes ?: info.kind.icon), null, Modifier.size(32.dp), tint = content)
            }
        },
        title = { Text(info.title, textAlign = TextAlign.Center) },
        text = {
            Text(
                info.message, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = { info.onConfirm?.invoke(); onDismiss() },
                colors = if (info.kind == DialogKind.ERROR || (info.kind == DialogKind.WARNING && info.onConfirm != null))
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                else ButtonDefaults.buttonColors()
            ) { Text(info.confirmLabel) }
        },
        dismissButton = info.dismissLabel?.let { label ->
            { TextButton(onClick = onDismiss) { Text(label) } }
        }
    )
}
