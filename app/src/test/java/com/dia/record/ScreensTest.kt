package com.dia.record

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.NightMode
import com.dia.record.audio.RecState
import com.dia.record.audio.RecStatus
import com.dia.record.data.AudioFormatType
import com.dia.record.data.Library
import com.dia.record.data.Recording
import com.dia.record.data.SettingsStore
import com.dia.record.ui.DetailScreen
import com.dia.record.ui.HomeScreen
import com.dia.record.ui.RecordingScreen
import com.dia.record.ui.SettingsScreen
import com.dia.record.ui.theme.DiaTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import kotlin.math.abs
import kotlin.math.sin

/** Снимки основных экранов на тестовых данных — для проверки вёрстки без устройства. */
@RunWith(Parameterized::class)
class ScreensTest(private val locale: String) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun locales() = listOf("ru", "en", "ko", "ja")
    }

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6.copy(locale = locale), maxPercentDifference = 0.1)

    private fun setup() {
        val lib = Library(paparazzi.context)
        RecordApp.library = lib
        RecordApp.settings = SettingsStore(paparazzi.context)
        if (lib.state.value.recordings.isEmpty()) {
            val now = System.currentTimeMillis()
            val work = lib.addFolder("Работа")
            lib.addFolder("Идеи")
            listOf(
                Triple("Утренние мысли", "Хочу закончить проект до пятницы и наконец-то выспаться.", 0L),
                Triple("Звонок с Мариной", "", 3_600_000L * 3),
                Triple("Идея для приложения", "Диктофон с календарём — как дневник.", 86_400_000L),
                Triple("Запись 21:40", "", 86_400_000L * 2 + 3_000_000),
            ).forEachIndexed { i, (t, note, ago) ->
                val file = "test$i.m4a"
                java.io.File(lib.audioDir, file).writeBytes(ByteArray(1))
                lib.add(Recording("id$i", file, t, now - ago, 65_000L * (i + 1), AudioFormatType.M4A, 44100, 1, "Микрофон телефона",
                    folderId = if (i == 1) work.id else null, note = note,
                    transcript = if (i == 0) "Сегодня проснулся рано и решил записать, что хочу успеть за неделю." else ""))
            }
        }
    }

    @Composable
    private fun Themed(dark: Boolean, content: @Composable () -> Unit) =
        DiaTheme(darkTheme = dark) { Box(Modifier.fillMaxSize().background(DiaTheme.colors.bg)) { content() } }

    @Test fun home() { setup(); paparazzi.snapshot { Themed(false) { HomeScreen({}, {}, {}, {}) } } }
    @Test fun homeDark() { setup(); paparazzi.snapshot { Themed(true) { HomeScreen({}, {}, {}, {}) } } }
    @Test fun detail() { setup(); paparazzi.snapshot { Themed(false) { DetailScreen("id0") {} } } }
    @Test fun settings() { setup(); paparazzi.snapshot { Themed(false) { SettingsScreen {} } } }
    @Test fun recording() {
        setup()
        val levels = (0 until 120).map { abs(sin(it / 5.0)).toFloat() * 0.6f }
        paparazzi.snapshot {
            Themed(false) {
                RecordingScreen(
                    RecState(RecStatus.RECORDING, 83_000, levels, deviceName = "Galaxy Buds2 Pro", config = "M4A · 16 кГц · моно")
                )
            }
        }
    }
    @Test fun recordingStereo() {
        setup()
        val left = (0 until 120).map { abs(sin(it / 5.0)).toFloat() * 0.6f }
        val right = (0 until 120).map { abs(sin(it / 3.0 + 1)).toFloat() * 0.3f }
        paparazzi.snapshot {
            Themed(false) {
                RecordingScreen(
                    RecState(RecStatus.RECORDING, 83_000, left, right, deviceName = "DJI Mic Mini", config = "M4A · 48 кГц · стерео")
                )
            }
        }
    }
}
