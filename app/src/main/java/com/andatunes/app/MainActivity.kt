package com.andatunes.app

import android.content.Intent
import com.andatunes.app.data.Prefs
import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.andatunes.app.ui.AndatunesTheme
import com.andatunes.app.account.AccountViewModel
import com.andatunes.app.ui.Root

class MainActivity : ComponentActivity() {
    private val vm: PlayerViewModel by viewModels()

    private val account: AccountViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        enableEdgeToEdge(
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent { AndatunesTheme { Root(vm, account) } }
        if (savedInstanceState == null) open(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        open(intent)
    }

    override fun onResume() {
        super.onResume()
        // A widget may have changed the favourites.
        vm.reloadSaved()
    }

    private fun open(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) intent.data?.let(vm::playFile)
    }
}
