package com.dia.record.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.dia.record.R
import com.dia.record.audio.RecStatus
import com.dia.record.audio.Recorder
import com.dia.record.audio.RecorderService
import com.dia.record.ui.theme.DiaMotion
import com.dia.record.ui.theme.DiaTheme

/** Экран записывается строкой, чтобы переживать поворот: "home", "settings" или "rec:<id>". */
@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    var screen by rememberSaveable { mutableStateOf("home") }
    val rec by Recorder.state.collectAsState()

    val permissions = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.RECORD_AUDIO] == true) RecorderService.start(ctx)
        else Toast.makeText(ctx, ctx.getString(R.string.mic_denied), Toast.LENGTH_LONG).show()
    }
    val startRecording = {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            RecorderService.start(ctx)
        } else launcher.launch(permissions.toTypedArray())
    }

    // После остановки сразу открываем запись: в дневнике обычно хочется дописать заметку.
    LaunchedEffect(rec.savedId) {
        rec.savedId?.let { screen = "rec:$it"; Recorder.clearSaved() }
    }
    LaunchedEffect(rec.error) {
        rec.error?.let { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show(); Recorder.clearSaved() }
    }

    BackHandler(enabled = screen != "home") { screen = "home" }

    Box(Modifier.fillMaxSize().background(DiaTheme.colors.bg)) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                fadeIn(tween(DiaMotion.ENTER, easing = DiaMotion.EaseOut)) togetherWith fadeOut(tween(DiaMotion.EXIT))
            },
            label = "screen",
        ) { s ->
            when {
                s == "home" -> HomeScreen(
                    onOpen = { screen = "rec:$it" },
                    onSettings = { screen = "settings" },
                    onRecord = startRecording,
                    onRequestBluetooth = { launcher.launch(permissions.toTypedArray()) },
                )
                s == "settings" -> SettingsScreen(onBack = { screen = "home" })
                s.startsWith("rec:") -> DetailScreen(id = s.removePrefix("rec:"), onBack = { screen = "home" })
            }
        }

        val active = rec.status != RecStatus.IDLE
        AnimatedVisibility(
            visible = active,
            enter = slideInVertically(tween(DiaMotion.ENTER, easing = DiaMotion.EaseOut)) { it / 6 } + fadeIn(tween(DiaMotion.ENTER)),
            exit = slideOutVertically(tween(DiaMotion.EXIT, easing = DiaMotion.EaseIn)) { it / 6 } + fadeOut(tween(DiaMotion.EXIT)),
        ) {
            BackHandler { /* запись останавливается только кнопкой «Стоп» */ }
            RecordingScreen(rec)
        }
    }
}
