package com.lambrk.camera.crash

import com.lambrk.camera.R
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lambrk.camera.MainActivity
import com.lambrk.camera.ui.theme.CameraTheme

class CrashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val trace = intent.getStringExtra(CrashHandler.EXTRA_TRACE).orEmpty()

        setContent {
            var copied by remember { mutableStateOf(false) }
            CameraTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.systemBarsPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Something went wrong", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "The app ran into an unexpected problem and had to stop. " +
                                "Your photos and videos are safe.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Surface(
                            tonalElevation = 2.dp,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            Text(
                                trace, fontSize = 11.sp, lineHeight = 15.sp,
                                modifier = Modifier.verticalScroll(rememberScrollState()).padding(12.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(modifier = Modifier.weight(1f), onClick = {
                                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                    .setPrimaryClip(ClipData.newPlainText("crash", trace))
                                copied = true
                            }) {
                                if (copied) Icon(painterResource(R.drawable.ic_check_circle), null, Modifier.size(18.dp))
                                Text(if (copied) " Copied" else "Copy details")
                            }
                            Button(modifier = Modifier.weight(1f), onClick = { restart() }) { Text("Restart app") }
                        }
                    }
                }
            }
        }
    }

    private fun restart() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }
}
