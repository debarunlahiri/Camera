package com.lambrk.camera.ui.gallery

import com.lambrk.camera.ui.components.DialogKind
import com.lambrk.camera.ui.components.DialogInfo
import com.lambrk.camera.ui.components.AppDialog
import com.lambrk.camera.util.NetworkChecker
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.lambrk.camera.R
import com.lambrk.camera.config.MediaPolicyStore
import com.lambrk.camera.data.MediaItem
import com.lambrk.camera.data.MediaStorage
import com.lambrk.camera.data.UploadProgress
import com.lambrk.camera.worker.UploadControl
import com.lambrk.camera.worker.UploadWorker

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val policy by MediaPolicyStore.policy.collectAsState()
    val scope = rememberCoroutineScope()
    val progress by UploadProgress.state.collectAsState()
    val tick by MediaStorage.changes.collectAsState()
    val media = remember(tick) { MediaStorage.list(context) }
    val uploaded = remember(tick) { MediaStorage.uploaded(context) }
    val queued = remember(tick) { MediaStorage.queued(context) }

    var selected by remember { mutableStateOf(setOf<String>()) }
    var previewIndex by remember { mutableStateOf<Int?>(null) }
    val selecting = selected.isNotEmpty()

    val photoCount = media.count { !it.isVideo }
    val videoCount = media.count { it.isVideo }

    var dialog by remember { mutableStateOf<DialogInfo?>(null) }

    fun toggle(item: MediaItem) {
        selected = when {
            item.name in selected -> selected - item.name
            selected.size >= MediaStorage.MAX_SELECTION -> {
                dialog = DialogInfo(
                    DialogKind.INFO, "Selection limit",
                    "You can select up to ${MediaStorage.MAX_SELECTION} items at a time."
                )
                selected
            }
            else -> selected + item.name
        }
    }

    /** Queue photos for upload (works offline) and tell the user what will happen. */
    fun startUpload(chosen: List<MediaItem>) {
        val allowed = chosen.filter { policy.canUpload(it) }
        val skipped = chosen.size - allowed.size
        if (allowed.isNotEmpty()) UploadWorker.enqueue(context, allowed.map { it.name })
        scope.launch {
            val readiness = if (allowed.isNotEmpty()) NetworkChecker.readiness(context) else null
            val message = buildString {
                readiness?.let { append(it.message) }
                if (skipped > 0) {
                    if (isNotEmpty()) append("\n\n")
                    append(
                        if (skipped == 1) "1 item was skipped because this type can't be uploaded right now."
                        else "$skipped items were skipped because this type can't be uploaded right now."
                    )
                }
            }
            dialog = when {
                readiness == null -> DialogInfo(DialogKind.WARNING, "Nothing to upload", message)
                readiness.canUploadNow -> DialogInfo(
                    DialogKind.SUCCESS, "Upload started", message, iconRes = R.drawable.ic_upload
                )
                else -> DialogInfo(DialogKind.WARNING, "Queued for upload", message)
            }
        }
    }

    // Photos not yet sent and not already waiting, and how many are on their way.
    val readyToUpload = media.filter { it.name !in uploaded && it.name !in queued && policy.canUpload(it) }
    val uploadingCount = media.count { it.name in queued }
    val barMode = when {
        selecting -> BarMode.SELECT
        uploadingCount > 0 -> BarMode.UPLOADING
        readyToUpload.isNotEmpty() -> BarMode.READY
        else -> BarMode.NONE
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (selecting) "${selected.size} of ${MediaStorage.MAX_SELECTION} selected" else "Gallery")
                },
                navigationIcon = {
                    IconButton(onClick = { if (selecting) selected = emptySet() else onBack() }) {
                        Icon(
                            painterResource(if (selecting) R.drawable.ic_close else R.drawable.ic_back),
                            contentDescription = if (selecting) "Clear selection" else "Back"
                        )
                    }
                }
            )
        },
        bottomBar = {
            AnimatedContent(
                targetState = barMode,
                transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { it } + fadeOut()) },
                label = "bottomBar"
            ) { mode ->
                when (mode) {
                BarMode.NONE -> Box(Modifier.fillMaxWidth())
                BarMode.READY -> Surface(tonalElevation = 3.dp) {
                    Button(
                        onClick = { startUpload(readyToUpload) },
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_upload), null, Modifier.size(18.dp))
                        Text("  Upload all (${readyToUpload.size})")
                    }
                }
                BarMode.UPLOADING -> Surface(tonalElevation = 3.dp) {
                    val current = progress.values.firstOrNull()
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (current != null) "Uploading · $uploadingCount left · ${(current * 100).toInt()}%"
                                else "Waiting to upload · $uploadingCount left",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (current != null) LinearProgressIndicator(
                                progress = { current }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                            ) else LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
                        }
                        OutlinedButton(onClick = {
                            dialog = DialogInfo(
                                kind = DialogKind.WARNING,
                                title = "Cancel all uploads?",
                                message = "Photos that haven't been sent yet will stay on this phone. You can upload them again later.",
                                confirmLabel = "Cancel uploads",
                                dismissLabel = "Keep uploading",
                                iconRes = R.drawable.ic_close,
                                onConfirm = { UploadControl.cancelAll(context) }
                            )
                        }) {
                            Icon(painterResource(R.drawable.ic_close), null, Modifier.size(18.dp))
                            Text("  Cancel all")
                        }
                    }
                }
                BarMode.SELECT -> Surface(tonalElevation = 3.dp) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(modifier = Modifier.weight(1f), onClick = {
                            val count = selected.size
                            dialog = DialogInfo(
                                kind = DialogKind.WARNING,
                                title = if (count == 1) "Delete 1 item?" else "Delete $count items?",
                                message = "They will be permanently removed from this device. This can't be undone.",
                                confirmLabel = "Delete",
                                dismissLabel = "Cancel",
                                iconRes = R.drawable.ic_delete,
                                onConfirm = {
                                    MediaStorage.delete(context, media.filter { it.name in selected })
                                    selected = emptySet()
                                }
                            )
                        }) {
                            Icon(painterResource(R.drawable.ic_delete), null, Modifier.size(18.dp))
                            Text("  Delete")
                        }
                        Button(modifier = Modifier.weight(1f), onClick = {
                            startUpload(media.filter { it.name in selected })
                            selected = emptySet()
                        }) {
                            Icon(painterResource(R.drawable.ic_upload), null, Modifier.size(18.dp))
                            Text("  Upload (${selected.size})")
                        }
                    }
                }
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Text(
                "$photoCount ${if (photoCount == 1) "photo" else "photos"}, " +
                    "$videoCount ${if (videoCount == 1) "video" else "videos"}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            if (media.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("No photos or videos yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(media, key = { it.name }) { item ->
                        val isSelected = item.name in selected
                        val itemScale by animateFloatAsState(if (isSelected) 0.9f else 1f, label = "itemScale")
                        Box(
                            Modifier.animateItem().aspectRatio(1f)
                                .graphicsLayer { scaleX = itemScale; scaleY = itemScale }
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .combinedClickable(
                                    onClick = { if (selecting) toggle(item) else previewIndex = media.indexOf(item) },
                                    onLongClick = { toggle(item) }
                                )
                        ) {
                            MediaImage(item, 300, ContentScale.Crop, Modifier.fillMaxSize())

                            if (item.isVideo) {
                                Box(
                                    Modifier.align(Alignment.Center).size(34.dp).clip(CircleShape)
                                        .background(Color(0x99000000)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(painterResource(R.drawable.ic_play), null, Modifier.size(22.dp), tint = Color.White)
                                }
                            }
                            val status = when {
                                item.name in uploaded -> UploadStatus.UPLOADED
                                item.name in queued -> UploadStatus.QUEUED
                                else -> UploadStatus.NONE
                            }
                            AnimatedContent(
                                targetState = status,
                                modifier = Modifier.align(Alignment.BottomStart),
                                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.6f)) togetherWith fadeOut() },
                                label = "uploadStatus"
                            ) { st -> StatusBadge(st, progress[item.name]) }
                            progress[item.name]?.let { p ->
                                // Big per-file percentage in the middle of the thumbnail while it uploads.
                                Box(
                                    Modifier.align(Alignment.Center).size(52.dp).clip(CircleShape)
                                        .background(Color(0x99000000)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        progress = { p },
                                        modifier = Modifier.fillMaxSize().padding(3.dp),
                                        color = Color(0xFF4CAF50), trackColor = Color(0x33FFFFFF),
                                        strokeWidth = 3.dp
                                    )
                                    Text(
                                        "${(p * 100).toInt()}%",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { p },
                                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                                    color = Color(0xFF4CAF50), trackColor = Color(0x66000000)
                                )
                            }
                            if (status == UploadStatus.QUEUED && !selecting) {
                                // Cancel just this photo (stops it even mid-upload).
                                Box(
                                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp).clip(CircleShape)
                                        .background(Color(0xAA000000))
                                        .combinedClickable(onClick = { UploadControl.cancel(context, item.name) }),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(painterResource(R.drawable.ic_close), "Cancel upload", Modifier.size(16.dp), tint = Color.White)
                                }
                            }
                            if (selecting) {
                                if (isSelected) Box(Modifier.fillMaxSize().background(Color(0x553366FF)))
                                Box(
                                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp)
                                        .then(
                                            if (isSelected) Modifier
                                            else Modifier.clip(CircleShape).border(2.dp, Color.White, CircleShape)
                                                .background(Color(0x33000000))
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) Icon(
                                        painterResource(R.drawable.ic_check_circle), null,
                                        Modifier.fillMaxSize(), tint = Color(0xFF3366FF)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    dialog?.let { AppDialog(it) { dialog = null } }

    previewIndex?.let { index ->
        MediaViewer(items = media, startIndex = index, onClose = { previewIndex = null })
    }
}

private enum class UploadStatus { NONE, QUEUED, UPLOADED }

private enum class BarMode { NONE, READY, UPLOADING, SELECT }

/** Queued = spinning progress while waiting/uploading; Uploaded = green check that pops in. */
@Composable
private fun StatusBadge(status: UploadStatus, progress: Float?) {
    if (status == UploadStatus.NONE) { Box(Modifier.size(0.dp)); return }
    Row(
        Modifier.padding(4.dp).clip(RoundedCornerShape(10.dp))
            .background(Color(0x99000000)).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (status == UploadStatus.QUEUED) {
            if (progress != null) CircularProgressIndicator(
                progress = { progress }, modifier = Modifier.size(10.dp), color = Color.White, strokeWidth = 1.5.dp
            ) else CircularProgressIndicator(Modifier.size(10.dp), color = Color.White, strokeWidth = 1.5.dp)
        } else {
            Icon(painterResource(R.drawable.ic_check_circle), null, Modifier.size(12.dp), tint = Color(0xFF4CAF50))
        }
        Text(
            when {
                status == UploadStatus.UPLOADED -> "  Uploaded"
                progress != null -> "  ${(progress * 100).toInt()}%"
                else -> "  Waiting"
            },
            color = Color.White, style = MaterialTheme.typography.labelSmall
        )
    }
}
