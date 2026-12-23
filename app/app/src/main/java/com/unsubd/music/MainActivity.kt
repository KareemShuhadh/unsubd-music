package com.unsubd.music

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.unsubd.music.ui.AppRoot
import com.unsubd.music.ui.theme.ThemeState
import com.unsubd.music.ui.theme.ThemeStore
import com.unsubd.music.ui.theme.UNSUBDTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ThemeState.current = ThemeStore.get(this)
        // heal the launcher icon if the app was killed mid-switch
        ThemeStore.applyLauncherIcon(this, ThemeState.current)
        setContent {
            UNSUBDTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val vm: MainViewModel = viewModel()
                    AppRoot(vm)
                }
            }
        }
    }
}
