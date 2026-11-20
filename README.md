# Camera

An offline-first Android camera app. It takes photos (with a diagonal watermark) and videos, keeps
them in an in-app gallery, and uploads up to 10 items at a time to your server. Uploads are queued,
so they work even when the phone is offline and are sent automatically once it is connected.

Built with Kotlin and Jetpack Compose. No third-party libraries are used, only Google's AndroidX.

---

## Table of contents

1. [Features](#features)
2. [Requirements and compatibility](#requirements-and-compatibility)
3. [Getting started](#getting-started)
4. [Configuration](#configuration)
5. [How it works](#how-it-works)
6. [Server contract](#server-contract)
7. [Project structure](#project-structure)
8. [Permissions](#permissions)
9. [Dependencies](#dependencies)
10. [Known limitations](#known-limitations)
11. [Troubleshooting](#troubleshooting)

---

## Features

### Camera
- Photo and video capture with CameraX, front and back camera.
- Swipe left on the preview for VIDEO, swipe right for PHOTO (or tap the mode chips).
- Shutter animations: press feedback, white capture flash, spinner while the photo is processed,
  and a pulsing red ring while recording.
- Recording indicator with a blinking dot, elapsed time and the recording time left based on the free
  storage on the phone. The recording stops by itself before the storage runs out.
- The gallery button shows a thumbnail of your latest photo or video.
- Status bar and navigation bar icons switch to white on the camera screen so they stay visible.

### Watermark
- Every new photo gets a diagonal, repeating, semi-transparent text watermark with a dark outline,
  so it is readable on both bright and dark pictures.
- The text is dynamic: `<name>  <date and time>`. The name defaults to `CAMERA` and can be set from
  Settings or from code, for example to the logged-in user's name.
- Can be turned off in Settings.
- Videos are not watermarked (see [Known limitations](#known-limitations)).

### Gallery
- Grid of all photos and videos with video play badges.
- Header showing the number of photos and videos, for example "6 photos, 3 videos".
- Long-press to select (up to 10 items), then Upload or Delete. Deleting asks for confirmation.
- Full-screen viewer:
  - Swipe left and right between photos and videos.
  - Pinch to zoom (up to 5x), drag to pan while zoomed, double-tap to zoom in and out.
  - Swipe down to close.
  - Video player with tap-to-play/pause, a seek bar and elapsed/total time. Videos start playing
    when you swipe to them and pause when you swipe away.
- Upload status on each thumbnail: "Waiting", a live percentage with a progress bar while uploading.

### Upload
- Select up to 10 photos and videos and upload them together.
- Offline safe: items are queued with WorkManager and uploaded when the rules below allow it.
- Pre-flight checks before and during upload:
  1. The phone is connected to a network.
  2. If "Wi-Fi only" is on, it is connected to a Wi-Fi network (the check does not require that the
     Wi-Fi has internet access).
  3. The upload server can be reached.
- If a check fails the files stay queued and the upload is retried automatically with increasing waits.
- After a successful upload the file is deleted from the phone automatically.
- A dialog tells you what will happen after you press Upload (started, queued, or skipped items).

### Dynamic media types
Which types of media are allowed is controlled by a policy: record photo, record video,
upload photo, upload video. For now video recording and video upload are switched off. See
[Configuration](#configuration).

### Settings screen
- Watermark on or off and the watermark name.
- Wi-Fi only uploads.
- Storage information (number of items, space used, upload limit) and an About section.

### Crash screen
If the app crashes, a crash screen opens instead of the app just closing. It shows the error details,
a Copy details button and a Restart app button. The screen runs in its own process so it still
opens after the main process has died.

### Animations
Screen transitions (slide and fade), shutter and mode changes, capture flash, recording ring and
timer, gallery item and selection animations, the action bar sliding in, upload progress and status
badges, and the viewer opening, closing and drag-to-dismiss.

### Dialogs
All messages are shown in one shared dialog style (round icon badge, title, message, buttons) with
info, success, warning and error variants. There are no toasts.

---

## Requirements and compatibility

| Item | Value |
| --- | --- |
| Minimum Android | 5.0 (API 21) |
| Target and compile SDK | 37 (Android 17) |
| Language | Kotlin 2.2 |
| Build tools | Android Gradle Plugin 9.4, Gradle wrapper included |
| UI | Jetpack Compose, Material 3 |
| Java | 11 |

Notes for older and newer Android versions:
- Library versions are chosen so that every dependency supports API 21. If you upgrade
  `core-ktx`, `lifecycle`, `activity-compose` or the Compose BOM, check that their minimum SDK still
  allows your minimum Android version.
- Runtime camera and microphone permissions are requested on Android 6 and above. On Android 5 they
  are granted at install and the app handles both cases.
- Raise `targetSdk` when a newer Android SDK is released and test the new behavior changes.

---

## Getting started

1. Open the project in Android Studio.
2. Let Gradle sync.
3. Set your upload URL in `config/AppConfig.kt` (see [Configuration](#configuration)).
4. Run the `app` configuration on a device or emulator.

Command line:

```bash
./gradlew assembleDebug
```

The camera works on an emulator (it uses a virtual scene), but real devices give a better picture
of camera, video and storage behavior.

---

## Configuration

All settings that developers change live in code, so editing them does not need a Gradle sync.

### `config/AppConfig.kt`

| Constant | Meaning |
| --- | --- |
| `UPLOAD_URL` | Endpoint that receives uploads (multipart/form-data). Also used for the server reachability check. |
| `DEFAULT_RECORD_PHOTO` | Allow taking photos. Default `true`. |
| `DEFAULT_RECORD_VIDEO` | Allow recording video. Default `false`. |
| `DEFAULT_UPLOAD_PHOTO` | Allow uploading photos. Default `true`. |
| `DEFAULT_UPLOAD_VIDEO` | Allow uploading videos. Default `false`. |

How the media rules behave:
- With video recording off, the Photo/Video chips are hidden, swiping to video does nothing and the
  camera stays in photo mode.
- With video upload off, videos can still be viewed and deleted, but they are skipped when you press
  Upload (a dialog tells you how many were skipped) and are dropped from the queue.
- If only one capture type is allowed, the mode chips are hidden.

To change the rules at runtime, for example from a server config or the user's plan:

```kotlin
MediaPolicyStore.update(MediaPolicy(recordVideo = true, uploadVideo = true))
```

The policy starts from the `AppConfig` defaults on every launch. The screens follow changes
immediately.

### Watermark name (for example the logged-in user)

```kotlin
WatermarkSettings.setUserName(context, user.name)
```

The user can also edit it in Settings. If it is empty, `CAMERA` is used.

### Watermark appearance (`util/Watermarker.kt`)

| Value | Where | Effect |
| --- | --- | --- |
| `min(w, h) * 0.035f` | text size | Size relative to the photo. |
| `alpha = 80` | white text | Text opacity (0 to 255). Lower is fainter. |
| `alpha = 35` | dark outline | Outline opacity. |
| `textSize * 7f` and `textSize * 11f` | `stepX`, `stepY` | Gap between repeats. Larger means fewer copies. |
| `-35f` | rotation | Angle of the diagonal. |

### Other values
- `MediaStorage.MAX_SELECTION` (10): items per upload.
- `STORAGE_RESERVE` (50 MB) and `DEFAULT_BYTES_PER_SEC` in `CameraScreen.kt`: free space kept back and
  the video size assumed per second when working out the recording time left.
- `SWIPE_THRESHOLD` in `CameraScreen.kt`: how far you swipe to change mode.

---

## How it works

### Storage and offline use
Photos and videos are saved in the app's own folder (`getExternalFilesDir(null)/media`, or internal
storage if that is not available). No storage permission is needed and nothing needs the network, so
the camera, watermark and gallery all work offline. Upload state is kept in SharedPreferences.

### Photo pipeline
1. CameraX saves the picture to a temporary file in the cache.
2. `Watermarker` decodes it (downscaled if larger than 3000 px on the long side), applies the EXIF
   rotation, draws the watermark and saves a JPEG into the media folder.
3. The temporary file is deleted and the gallery updates.

### Video recording
CameraX `Recorder` writes straight into the media folder. Before recording, the free space is read
and a file size limit is set so the recording ends before the storage is full. The time left is
worked out once at the start from the free space and a fixed size per second, then counts down one
second per second. The estimate can differ from the real file size.

### Thumbnails and images
`util/Thumbnails.kt` loads thumbnails off the main thread with Android's own decoders (and
`MediaMetadataRetriever` for the first frame of a video) and keeps them in an in-memory LRU cache.

### Upload flow
1. You select items and press Upload.
2. Items that the media policy allows are queued with `UploadWorker` (a WorkManager job that needs a
   network; with "Wi-Fi only" on it needs an unmetered network).
3. A dialog explains the result of the pre-flight check.
4. The worker checks network, Wi-Fi rule and server reachability, then uploads each file as
   multipart/form-data while publishing progress to the gallery.
5. After a successful upload the file and its records are deleted.
6. If anything fails the worker asks WorkManager to retry later; files are never lost.

### Viewer gestures
The pager only scrolls when a photo is not zoomed. At normal size a one-finger drag is left alone so
you can swipe to the next item, and a downward drag dismisses the viewer.

### Crash handling
`CameraApp` installs `CrashHandler` as the default uncaught exception handler. On a crash it starts
`CrashActivity` (declared with `android:process=":crash"`) with the stack trace, then ends the main
process. The handler is not installed inside the crash process, which avoids crash loops.

---

## Server contract

The app sends one request per file:

```
POST <UPLOAD_URL>
Content-Type: multipart/form-data; boundary=...

form field "file": the photo (image/jpeg) or video (video/mp4), with its file name
```

- Any `2xx` response means success and the local file is deleted.
- Any other status or a network error counts as a failure and the upload is retried.
- Add authentication (for example an `Authorization` header) in `UploadWorker.upload()`.
- The reachability check opens a plain TCP connection to the host and port of `UPLOAD_URL` (port 443
  for https, 80 for http by default). It does not make an HTTP request.

---

## Project structure

```
app/src/main/java/com/lambrk/camera
  CameraApp.kt                 Application class, installs crash handler and settings
  MainActivity.kt              Screen navigation (camera, gallery, settings) with transitions
  config/
    AppConfig.kt               Upload URL and default media rules
    MediaPolicy.kt             Which media types may be recorded and uploaded
  data/
    MediaItem.kt               A photo or video file
    MediaStorage.kt            Media folder, listing, deleting, upload records
    UploadProgress.kt          Live upload progress per file
    AppSettings.kt             User settings (watermark on/off, Wi-Fi only)
  worker/
    UploadWorker.kt            Background upload job
  util/
    Watermarker.kt             Draws the watermark and applies photo rotation
    WatermarkSettings.kt       Watermark text (name and date)
    Thumbnails.kt              Cached thumbnail loader
    NetworkChecker.kt          Network, Wi-Fi and server checks
  crash/
    CrashHandler.kt            Catches crashes
    CrashActivity.kt           Crash screen
  ui/
    camera/CameraScreen.kt     Camera preview, shutter, recording, swipe to change mode
    gallery/
      GalleryScreen.kt         Grid, selection, upload and delete
      MediaViewer.kt           Full-screen swipeable viewer
      ZoomableImage.kt         Pinch, pan and double-tap zoom
      VideoPage.kt             Video player with seek bar
      MediaImage.kt            Image or video frame in a composable
    settings/SettingsScreen.kt Settings
    components/AppDialog.kt    Shared dialog
    theme/                     Colors, theme, typography
app/src/main/res/drawable      Vector icons
```

---

## Permissions

| Permission | Why |
| --- | --- |
| `CAMERA` | Take photos and record video. |
| `RECORD_AUDIO` | Sound in videos. Optional: video is recorded without sound if denied. |
| `INTERNET` | Upload files. |
| `ACCESS_NETWORK_STATE` | Check the network and Wi-Fi before uploading. |

The camera hardware feature is declared as not required, so the app can be installed on devices
without a camera (it then shows an error dialog when opened).

---

## Dependencies

All from AndroidX or Compose. Versions are in `gradle/libs.versions.toml`.

- Compose (BOM), Material 3, activity-compose
- CameraX: core, camera2, lifecycle, video, view
- WorkManager (work-runtime-ktx)
- ExifInterface
- core-ktx, lifecycle-runtime-ktx

---

## Known limitations

- Videos are not watermarked. Burning a watermark into video needs a video transformation step
  (for example Media3 Transformer), which would add a library.
- The recording time left is an estimate based on a fixed video size per second.
- Photos are watermarked after capture, so a very large photo takes a moment to save.
- Files are deleted after upload with no undo.
- The server check only tests that a TCP connection can be opened, not that the server accepts the
  upload.
- Upload is sequential, one file at a time.
- Video playback uses Android's `VideoView`, so supported formats depend on the device.

---

## Troubleshooting

**"Pixel is already running as process ..." when running on the emulator**
A stale lock file is left in the emulator folder. Close any emulator windows, delete the `*.lock`
files in `~/.android/avd/<name>.avd/`, or use Device Manager and choose Cold Boot Now.

**Build error about a library needing a higher minSdk**
A dependency was upgraded past what Android 5 supports. Go back to a version that supports API 21,
or raise `minSdk` in `app/build.gradle.kts`.

**Uploads stay on "Waiting"**
Check that the phone is connected, that Wi-Fi is connected if "Wi-Fi only" is on, that `UPLOAD_URL`
points at a server that can be reached, and that the media policy allows the type of file.

**Camera preview is black on an emulator**
Check the emulator's camera setting (virtual scene or webcam) in the Advanced Settings of the AVD.
