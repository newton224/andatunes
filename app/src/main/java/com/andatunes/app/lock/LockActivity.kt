package com.andatunes.app.lock

import android.app.KeyguardManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import com.andatunes.app.data.Prefs
import com.andatunes.app.playback.PlayerService
import com.andatunes.app.ui.AndatunesTheme
import com.andatunes.app.ui.LockScreen

/** The full-screen player shown over the phone's lock screen. */
class LockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        setShowWhenLocked(true)
        if (Prefs.on("lockKeepOn", false)) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            AndatunesTheme {
                LockScreen(PlayerService.current) {
                    // Ask the phone to unlock, then leave.
                    getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, null)
                    finish()
                }
            }
        }
    }
}
