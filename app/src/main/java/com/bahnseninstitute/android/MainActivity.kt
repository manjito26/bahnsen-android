package com.bahnseninstitute.android

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.graphics.Color as AndroidColor
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableStateOf
import com.bahnseninstitute.android.ui.BahnsenRoot
import com.bahnseninstitute.android.ui.theme.BahnsenTheme

class MainActivity : AppCompatActivity() {
    private val openNowPlaying = mutableStateOf(false)
    private val permission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* playback still works without the notification on API 33+ */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        consumeNowPlayingExtra(intent)
        if (Build.VERSION.SDK_INT >= 33) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val app = application as BahnsenApplication
        setContent {
            BahnsenTheme {
                BahnsenRoot(
                    container = app.container,
                    openNowPlaying = openNowPlaying.value,
                    onNowPlayingConsumed = { openNowPlaying.value = false },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as BahnsenApplication).notifyForeground()
    }

    override fun onResume() {
        super.onResume()
        (application as BahnsenApplication).notifyForeground()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeNowPlayingExtra(intent)
    }

    private fun consumeNowPlayingExtra(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_NOW_PLAYING, false) == true) {
            openNowPlaying.value = true
        }
    }

    companion object {
        const val EXTRA_OPEN_NOW_PLAYING = "open_now_playing"
    }
}
