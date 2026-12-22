package com.andatunes.app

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
    }
}
