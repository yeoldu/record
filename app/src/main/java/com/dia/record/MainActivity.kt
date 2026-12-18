package com.dia.record

import android.content.Context
import android.os.Bundle
import com.dia.record.audio.HeadsetButtons
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.dia.record.data.ThemeMode
import com.dia.record.ui.AppRoot
import com.dia.record.ui.theme.DiaTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLocale.wrap(newBase))

    // Пока экран виден, кнопка гарнитуры может начать запись.
    override fun onStart() {
        super.onStart()
        HeadsetButtons.appVisible = true
        HeadsetButtons.acquire(this)
    }

    override fun onStop() {
        HeadsetButtons.appVisible = false
        HeadsetButtons.release()
        super.onStop()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by RecordApp.settings.state.collectAsState()
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            DiaTheme(darkTheme = dark) { AppRoot() }
        }
    }
}
