package com.lambrk.camera.ui.camera

import com.lambrk.camera.ui.components.DialogKind
import com.lambrk.camera.ui.components.DialogInfo
import com.lambrk.camera.ui.components.AppDialog
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.mutableLongStateOf
import android.os.StatFs
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.lambrk.camera.R
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.lambrk.camera.config.MediaPolicyStore
import com.lambrk.camera.data.AppSettings
import com.lambrk.camera.data.MediaStorage
import com.lambrk.camera.ui.gallery.MediaImage
import com.lambrk.camera.util.WatermarkSettings
import com.lambrk.camera.util.Watermarker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val SWIPE_THRESHOLD = 80f
private const val STORAGE_RESERVE = 50L * 1024 * 1024        // always keep 50 MB free
private const val DEFAULT_BYTES_PER_SEC = 1_500_000.0          // ~12 Mbps assumed for the time-left estimate

@SuppressLint("MissingPermission")
@Composable
fun CameraScreen(onOpenGallery: () -> Unit, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val executor = remember { ContextCompat.getMainExecutor(context) }

    // Camera screen is black, so the status/navigation bar icons must be light (white) to be visible.
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as Activity).window
        val controller = WindowCompat.getInsetsController(window, view)
        val prevStatus = controller.isAppearanceLightStatusBars
        val prevNav = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = prevStatus
            controller.isAppearanceLightNavigationBars = prevNav
        }
    }

    fun granted(p: String) =
        ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    var hasCamera by remember { mutableStateOf(granted(Manifest.permission.CAMERA)) }
    var hasMic by remember { mutableStateOf(granted(Manifest.permission.RECORD_AUDIO)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCamera = result[Manifest.permission.CAMERA] == true || hasCamera
        hasMic = result[Manifest.permission.RECORD_AUDIO] == true || hasMic
    }
    LaunchedEffect(Unit) {
        if (!hasCamera) permissionLauncher.launch(
            startupPermissions()
        ) else if (android.os.Build.VERSION.SDK_INT >= 33 &&
            !granted(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            // Camera already allowed (e.g. existing install): still ask for upload-progress notifications.
            permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
        }
    }

    var videoMode by remember { mutableStateOf(false) }
    var frontLens by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<DialogInfo?>(null) }
    var recordedMs by remember { mutableLongStateOf(0L) }
    var remainingSec by remember { mutableLongStateOf(0L) }
    val shutterSource = remember { MutableInteractionSource() }
    val shutterPressed by shutterSource.collectIsPressedAsState()
    val shutterScale by animateFloatAsState(if (shutterPressed) 0.88f else 1f, label = "shutterScale")
    val shutterColor by animateColorAsState(if (videoMode) Color.Red else Color.White, label = "shutterColor")
    val flash = remember { Animatable(0f) }
    var flashTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(flashTrigger) {
        if (flashTrigger > 0) { flash.snapTo(0.85f); flash.animateTo(0f, tween(250)) }
    }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }
    val policy by MediaPolicyStore.policy.collectAsState()
    // Keep the mode valid when the policy changes (e.g. video recording switched off).
    LaunchedEffect(policy) {
        if (!policy.recordVideo) videoMode = false
        else if (!policy.recordPhoto) videoMode = true
    }
    val tick by MediaStorage.changes.collectAsState()
    val allMedia = remember(tick) { MediaStorage.list(context) }
    val latest = allMedia.firstOrNull()
    // Thumbnail "pops" whenever a new photo/video is saved.
    val pop = remember { Animatable(1f) }
    LaunchedEffect(latest?.name) {
        if (latest != null) {
            pop.snapTo(0.6f)
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    // (Re)bind the camera when permission, mode or lens changes.
    LaunchedEffect(hasCamera, videoMode, frontLens) {
        if (!hasCamera) return@LaunchedEffect
        try {
            val provider = suspendCancellableCoroutine<ProcessCameraProvider> { cont ->
                val future = ProcessCameraProvider.getInstance(context)
                future.addListener({
                    try { cont.resume(future.get()) } catch (e: Exception) { cont.resumeWithException(e) }
                }, executor)
            }
            provider.unbindAll()
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
            val selector = if (frontLens) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            if (videoMode) {
                imageCapture = null
                val recorder = Recorder.Builder()
                    .setQualitySelector(
                        QualitySelector.from(Quality.HD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))
                    ).build()
                val vc = VideoCapture.withOutput(recorder)
                provider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                videoCapture = vc
            } else {
                videoCapture = null
                val ic = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, ic)
                imageCapture = ic
            }
        } catch (e: Exception) {
            dialog = DialogInfo(DialogKind.ERROR, "Camera unavailable", e.message ?: "The camera could not be started.")
        }
    }

    fun takePhoto() {
        val ic = imageCapture ?: return
        if (saving) return
        saving = true
        flashTrigger++
        val temp = File(context.cacheDir, "tmp_${System.currentTimeMillis()}.jpg")
        ic.takePicture(
            ImageCapture.OutputFileOptions.Builder(temp).build(), executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    scope.launch {
                        withContext(Dispatchers.Default) {
                            try {
                                Watermarker.apply(temp, MediaStorage.newFile(context, "jpg"), if (AppSettings.state.value.watermarkEnabled) WatermarkSettings.label(context) else null)
                            } finally {
                                temp.delete()
                            }
                        }
                        MediaStorage.notifyChanged()
                        saving = false
                    }
                }

                override fun onError(e: ImageCaptureException) {
                    temp.delete()
                    saving = false
                    dialog = DialogInfo(DialogKind.ERROR, "Capture failed", e.message ?: "The photo could not be saved. Please try again.")
                }
            }
        )
    }

    fun toggleRecording() {
        val active = recording
        if (active != null) { active.stop(); return }
        val vc = videoCapture ?: return
        val file = MediaStorage.newFile(context, "mp4")
        val folder = file.parentFile?.path ?: context.filesDir.path
        val limit = StatFs(folder).availableBytes - STORAGE_RESERVE
        if (limit < 10L * 1024 * 1024) {
            dialog = DialogInfo(DialogKind.WARNING, "Not enough storage", "Free up some space on your device to record a video.")
            return
        }
        recordedMs = 0
        val totalSec = (limit / DEFAULT_BYTES_PER_SEC).toLong()
        remainingSec = totalSec
        // The size limit makes the recording stop by itself before storage runs out.
        var pending = vc.output.prepareRecording(
            context, FileOutputOptions.Builder(file).setFileSizeLimit(limit).build()
        )
        if (hasMic) pending = pending.withAudioEnabled()
        recording = pending.start(executor) { event ->
            when (event) {
                is VideoRecordEvent.Status -> {
                    val stats = event.recordingStats
                    recordedMs = stats.recordedDurationNanos / 1_000_000
                    // Fixed budget computed once at start, so the countdown is steady (1 s per second).
                    remainingSec = (totalSec - recordedMs / 1000).coerceAtLeast(0)
                }
                is VideoRecordEvent.Finalize -> {
                    recording = null
                    if (event.hasError() && event.error != VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED) {
                        file.delete()
                    }
                    MediaStorage.notifyChanged()
                }
                else -> Unit
            }
        }
    }

    dialog?.let { AppDialog(it) { dialog = null } }

    Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        if (!hasCamera) {
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Camera permission is required", color = Color.White)
                Button(onClick = {
                    permissionLauncher.launch(startupPermissions())
                }, modifier = Modifier.padding(16.dp)) { Text("Grant permission") }
                TextButton(onClick = onOpenGallery) { Text("Open gallery") }
            }
        } else {
            // Preview sits between the system bars and the controls, never underneath them.
            Box(
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .pointerInput(recording != null, policy) {
                        // Swipe left -> VIDEO, swipe right -> PHOTO (locked while recording).
                        var total = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { total = 0f },
                            onDragEnd = {
                                if (recording == null && policy.recordVideo && policy.recordPhoto) {
                                    if (total < -SWIPE_THRESHOLD) videoMode = true
                                    else if (total > SWIPE_THRESHOLD) videoMode = false
                                }
                            },
                            onHorizontalDrag = { change, amount -> change.consume(); total += amount }
                        )
                    }
            ) {
                AndroidView({ previewView }, Modifier.fillMaxSize())
                // Brief white flash on capture.
                Box(Modifier.matchParentSize().graphicsLayer { alpha = flash.value }.background(Color.White))
                AnimatedContent(
                    targetState = recording != null,
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInVertically(tween(220)) { -it / 2 }) togetherWith
                            (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 2 })
                    },
                    label = "topBar"
                ) { isRecording ->
                    Box(Modifier.fillMaxWidth()) {
                        if (isRecording) {
                            RecordingTimer(
                                recordedMs, remainingSec,
                                Modifier.align(Alignment.TopCenter).padding(12.dp)
                            )
                        } else {
                            Row(
                                Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                // Chips only appear when more than one capture type is allowed.
                                if (policy.recordPhoto && policy.recordVideo) {
                                    ModeChip("PHOTO", !videoMode, enabled = true) { videoMode = false }
                                    ModeChip("VIDEO", videoMode, enabled = true) { videoMode = true }
                                }
                            }
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(12.dp).size(40.dp).clip(CircleShape)
                                    .background(Color(0x66000000)).clickable(onClick = onOpenSettings),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(painterResource(R.drawable.ic_settings), "Settings", Modifier.size(22.dp), tint = Color.White)
                            }
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Gallery (outer box is not clipped so the badge can overhang the circle)
                Box(Modifier.size(52.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }) {
                    Box(
                        Modifier.fillMaxSize().clip(CircleShape).background(Color(0x33FFFFFF))
                            .clickable(onClick = onOpenGallery),
                        contentAlignment = Alignment.Center
                    ) {
                        if (latest != null) MediaImage(latest, 150, ContentScale.Crop, Modifier.fillMaxSize())
                        else Icon(painterResource(R.drawable.ic_gallery), "Gallery", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                }

                // Shutter (pulsing red ring while recording)
                Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                    if (recording != null) PulseRing()
                    Box(
                        Modifier.size(78.dp)
                            .graphicsLayer { scaleX = shutterScale; scaleY = shutterScale }
                            .clip(CircleShape)
                            .border(4.dp, Color.White, CircleShape)
                            .padding(7.dp).clip(CircleShape)
                            .background(shutterColor)
                            .clickable(interactionSource = shutterSource, indication = null) {
                                if (videoMode) toggleRecording() else takePhoto()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.animation.AnimatedVisibility(recording != null, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                            Box(Modifier.size(24.dp).clip(RoundedCornerShape(5.dp)).background(Color.White))
                        }
                        androidx.compose.animation.AnimatedVisibility(saving && recording == null, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                            CircularProgressIndicator(Modifier.size(34.dp), color = Color.DarkGray, strokeWidth = 3.dp)
                        }
                    }
                }

                // Flip camera
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Color(0x33FFFFFF))
                        .clickable(enabled = recording == null) { frontLens = !frontLens },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_flip_camera), "Flip camera", tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Color.White else Color(0x66000000), label = "chipBg")
    val fg by animateColorAsState(if (selected) Color.Black else Color.White, label = "chipFg")
    Text(
        label,
        color = fg,
        modifier = Modifier.padding(horizontal = 6.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}


/** Samsung-style recording indicator: blinking dot, elapsed time, and time left on storage. */
@Composable
private fun RecordingTimer(recordedMs: Long, remainingSec: Long, modifier: Modifier = Modifier) {
    val blink by rememberInfiniteTransition(label = "blink").animateFloat(
        initialValue = 1f, targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "dot"
    )
    Row(
        modifier.clip(CircleShape).background(Color(0x99000000)).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).graphicsLayer { alpha = blink }.clip(CircleShape).background(Color.Red))
        Text("  ${formatTime(recordedMs / 1000)}", color = Color.White)
        Text("  |  ${formatTime(remainingSec)} left", color = Color(0xCCFFFFFF))
    }
}

private fun formatTime(totalSec: Long): String {
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

@Composable
private fun PulseRing() {
    val t = rememberInfiniteTransition(label = "pulse")
    val scale by t.animateFloat(1f, 1.4f, infiniteRepeatable(tween(900), RepeatMode.Restart), label = "ringScale")
    val alpha by t.animateFloat(0.7f, 0f, infiniteRepeatable(tween(900), RepeatMode.Restart), label = "ringAlpha")
    Box(
        Modifier.size(78.dp).graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }
            .border(3.dp, Color.Red, CircleShape)
    )
}

/** Camera + mic, plus notifications on Android 13+ (upload progress and Chucker). */
private fun startupPermissions(): Array<String> = buildList {
    add(Manifest.permission.CAMERA)
    add(Manifest.permission.RECORD_AUDIO)
    if (android.os.Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()
