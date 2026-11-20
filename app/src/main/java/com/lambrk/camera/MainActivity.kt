package com.lambrk.camera

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.lambrk.camera.ui.camera.CameraScreen
import com.lambrk.camera.ui.gallery.GalleryScreen
import com.lambrk.camera.ui.settings.SettingsScreen
import com.lambrk.camera.ui.theme.CameraTheme

private enum class Screen { CAMERA, GALLERY, SETTINGS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CameraTheme {
                var screen by remember { mutableStateOf(Screen.CAMERA) }
                BackHandler(enabled = screen != Screen.CAMERA) { screen = Screen.CAMERA }
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        if (targetState.ordinal > initialState.ordinal) {
                            (slideInHorizontally(tween(300)) { it } + fadeIn(tween(300))) togetherWith
                                (slideOutHorizontally(tween(300)) { -it / 4 } + fadeOut(tween(300)))
                        } else {
                            (slideInHorizontally(tween(300)) { -it / 4 } + fadeIn(tween(300))) togetherWith
                                (slideOutHorizontally(tween(300)) { it } + fadeOut(tween(300)))
                        }
                    },
                    label = "screen"
                ) { current ->
                    when (current) {
                        Screen.CAMERA -> CameraScreen(
                            onOpenGallery = { screen = Screen.GALLERY },
                            onOpenSettings = { screen = Screen.SETTINGS }
                        )
                        Screen.GALLERY -> GalleryScreen(onBack = { screen = Screen.CAMERA })
                        Screen.SETTINGS -> SettingsScreen(onBack = { screen = Screen.CAMERA })
                    }
                }
            }
        }
    }
}
