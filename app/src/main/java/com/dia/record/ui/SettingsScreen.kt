package com.dia.record.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dia.record.RecordApp
import com.dia.record.audio.MicDevice
import com.dia.record.audio.micsFlow
import com.dia.record.data.AudioFormatType
import com.dia.record.data.Engine
import com.dia.record.data.ThemeMode
import com.dia.record.transcribe.Groq
import com.dia.record.transcribe.Vosk
import com.dia.record.ui.theme.DiaRadius
import com.dia.record.ui.theme.DiaSpace
import com.dia.record.ui.theme.DiaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

val languages = listOf("" to "Авто", "ru" to "Русский", "en" to "English", "ko" to "한국어")

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val c = DiaTheme.colors
    val s by RecordApp.settings.state.collectAsState()
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().imePadding()
            .padding(horizontal = DiaSpace.s5, vertical = DiaSpace.s4),
        verticalArrangement = Arrangement.spacedBy(DiaSpace.s4),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Назад", onBack)
            Spacer(Modifier.width(DiaSpace.s4))
            Text("Настройки", style = DiaTheme.type.h2, color = c.text)
        }

        DiaCard { RecordSettingsContent(onRequestBluetooth = null) }

        DiaCard {
            SectionLabel("Расшифровка")
            Segmented(listOf(Engine.GROQ to "Groq API", Engine.LOCAL to "На телефоне"), s.engine, { e -> RecordApp.settings.update { it.copy(engine = e) } })
            Spacer(Modifier.height(DiaSpace.s4))
            Text("Язык речи", style = DiaTheme.type.label, color = c.text)
            Spacer(Modifier.height(DiaSpace.s2))
            Segmented(languages, s.language, { l -> RecordApp.settings.update { it.copy(language = l, voskModel = l.ifEmpty { it.voskModel }) } })
            Spacer(Modifier.height(DiaSpace.s5))
            if (s.engine == Engine.GROQ) GroqSettings() else VoskSettings()
        }

        DiaCard {
            SectionLabel("Оформление")
            Segmented(ThemeMode.entries.map { it to it.label }, s.theme, { t -> RecordApp.settings.update { it.copy(theme = t) } })
        }

        Text(
            "Записи хранятся в памяти телефона: Android/data/${ctx.packageName}/files/Recordings",
            style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(horizontal = DiaSpace.s1),
        )
        Spacer(Modifier.height(DiaSpace.s4))
    }
}

/** Содержимое шторки с главной: те же настройки записи, что и на экране настроек. */
@Composable
fun QuickRecordSettings(onRequestBluetooth: () -> Unit) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = DiaSpace.s5).padding(bottom = DiaSpace.s8),
    ) {
        Text("Запись", style = DiaTheme.type.h2, color = DiaTheme.colors.text)
        Spacer(Modifier.height(DiaSpace.s4))
        RecordSettingsContent(onRequestBluetooth)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordSettingsContent(onRequestBluetooth: (() -> Unit)?) {
    val c = DiaTheme.colors
    val s by RecordApp.settings.state.collectAsState()
    val ctx = LocalContext.current
    val mics by remember { micsFlow(ctx) }.collectAsState(initial = emptyList())

    SectionLabel("Микрофон")
    MicRow(null, s.deviceKey.isEmpty()) { RecordApp.settings.update { it.copy(deviceKey = "") } }
    mics.forEach { m -> MicRow(m, s.deviceKey == m.key) { RecordApp.settings.update { it.copy(deviceKey = m.key) } } }
    if (s.deviceKey.isNotEmpty() && mics.none { it.key == s.deviceKey }) {
        Text("Выбранный микрофон отключён — запись пойдёт с микрофона по умолчанию.", style = DiaTheme.type.caption, color = c.warning)
    }
    val btGranted = Build.VERSION.SDK_INT < 31 || ctx.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED
    if (!btGranted && onRequestBluetooth != null) {
        TextButton(onClick = onRequestBluetooth) { Text("Разрешить доступ к Bluetooth-гарнитурам") }
    }
    Text(
        "Bluetooth-гарнитура появится в списке, когда подключена. Она пишет моно 16 кГц — так устроен Bluetooth.",
        style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(top = DiaSpace.s1),
    )

    Spacer(Modifier.height(DiaSpace.s5))
    SectionLabel("Формат файла")
    Segmented(
        AudioFormatType.entries.filter { it.supported }.map { it to it.ext.uppercase() }, s.format,
        { f -> RecordApp.settings.update { it.copy(format = f, sampleRate = if (it.sampleRate in f.sampleRates) it.sampleRate else f.sampleRates.last()) } },
    )
    Text(
        when (s.format) {
            AudioFormatType.M4A -> "AAC: хорошее качество и небольшой размер, открывается везде."
            AudioFormatType.OGG -> "Opus: лучший звук голоса при самом маленьком размере."
            AudioFormatType.WAV -> "Без сжатия: максимум качества для монтажа, но около 5 МБ за минуту."
        },
        style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(top = DiaSpace.s2),
    )

    Spacer(Modifier.height(DiaSpace.s4))
    Text("Частота", style = DiaTheme.type.label, color = c.text)
    Spacer(Modifier.height(DiaSpace.s2))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(DiaSpace.s2), verticalArrangement = Arrangement.spacedBy(DiaSpace.s2)) {
        s.format.sampleRates.forEach { r ->
            Chip(khz(r), s.sampleRate == r, { RecordApp.settings.update { it.copy(sampleRate = r) } })
        }
    }
    if (s.format.hasBitrate) {
        Spacer(Modifier.height(DiaSpace.s4))
        Text("Битрейт", style = DiaTheme.type.label, color = c.text)
        Spacer(Modifier.height(DiaSpace.s2))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(DiaSpace.s2), verticalArrangement = Arrangement.spacedBy(DiaSpace.s2)) {
            listOf(48, 64, 96, 128, 192, 256).forEach { b ->
                Chip("$b кбит/с", s.bitrateKbps == b, { RecordApp.settings.update { it.copy(bitrateKbps = b) } })
            }
        }
    }

    Spacer(Modifier.height(DiaSpace.s5))
    SectionLabel("Каналы")
    Segmented(listOf(false to "Моно", true to "Стерео"), s.stereo, { st -> RecordApp.settings.update { it.copy(stereo = st) } })
    Text(
        "Стерео пишется, если у микрофона два канала. Для голоса хватает моно, и файл вдвое меньше.",
        style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(top = DiaSpace.s2),
    )

    Spacer(Modifier.height(DiaSpace.s5))
    GainControl(s.gainDb) { g -> RecordApp.settings.update { it.copy(gainDb = g) } }
}

@Composable
fun GainControl(gainDb: Float, onChange: (Float) -> Unit) {
    val c = DiaTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionLabel("Усиление", Modifier.weight(1f))
        Text(
            (if (gainDb > 0) "+" else "") + String.format(Locale.US, "%.0f дБ", gainDb),
            style = DiaTheme.type.mono, color = if (gainDb > 18) c.warning else c.text,
        )
    }
    Slider(value = gainDb, onValueChange = { onChange(Math.round(it).toFloat()) }, valueRange = -12f..30f)
    Text(
        "Тихий микрофон или запись издалека — прибавьте. Если индикатор краснеет, звук перегружен.",
        style = DiaTheme.type.caption, color = c.textSubtle,
    )
}

@Composable
private fun MicRow(m: MicDevice?, selected: Boolean, onClick: () -> Unit) {
    val c = DiaTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(DiaRadius.md))
            .background(if (selected) c.accentSoft else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = DiaSpace.s3, vertical = DiaSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = when {
            m == null -> Icons.Rounded.Mic
            m.isBluetooth -> Icons.Rounded.Bluetooth
            m.kind == "USB" -> Icons.Rounded.Usb
            m.kind.startsWith("Проводная") -> Icons.Rounded.Headset
            else -> Icons.Rounded.Mic
        }
        Icon(icon, null, Modifier.size(20.dp), tint = if (selected) c.accent else c.textMuted)
        Spacer(Modifier.width(DiaSpace.s3))
        Column(Modifier.weight(1f)) {
            Text(m?.name ?: "Автоматически", style = DiaTheme.type.body, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(m?.kind ?: "Тот, что выберет система", style = DiaTheme.type.caption, color = c.textSubtle)
        }
        Icon(
            if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
            Modifier.size(20.dp), tint = if (selected) c.accent else c.borderStrong,
        )
    }
}

@Composable
private fun GroqSettings() {
    val c = DiaTheme.colors
    val s by RecordApp.settings.state.collectAsState()
    val ctx = LocalContext.current
    var show by remember { mutableStateOf(false) }
    Text("Ключ Groq API", style = DiaTheme.type.label, color = c.text)
    Spacer(Modifier.height(DiaSpace.s2))
    OutlinedTextField(
        value = s.groqKey, onValueChange = { k -> RecordApp.settings.update { it.copy(groqKey = k.trim()) } },
        modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("gsk_…") },
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { show = !show }) {
                Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (show) "Скрыть ключ" else "Показать ключ")
            }
        },
    )
    TextButton(onClick = { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Groq.KEYS_URL))) }) {
        Text("Получить ключ на console.groq.com")
    }
    Spacer(Modifier.height(DiaSpace.s2))
    Text("Модель", style = DiaTheme.type.label, color = c.text)
    Spacer(Modifier.height(DiaSpace.s2))
    Groq.models.forEach { (id, label) ->
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(DiaRadius.md))
                .clickable(role = Role.RadioButton) { RecordApp.settings.update { it.copy(groqModel = id) } }
                .padding(vertical = DiaSpace.s2, horizontal = DiaSpace.s1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (s.groqModel == id) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                Modifier.size(20.dp), tint = if (s.groqModel == id) c.accent else c.borderStrong,
            )
            Spacer(Modifier.width(DiaSpace.s3))
            Text(label, style = DiaTheme.type.body, color = c.text)
        }
    }
    Text(
        "Запись отправляется в Groq и расшифровывается за секунды. Файлы больше 24 МБ приложение само пережимает и делит на части.",
        style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(top = DiaSpace.s2),
    )
}

@Composable
private fun VoskSettings() {
    val c = DiaTheme.colors
    val s by RecordApp.settings.state.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val progress = remember { mutableStateMapOf<String, Float>() }
    val errors = remember { mutableStateMapOf<String, String>() }
    var tick by remember { mutableStateOf(0) } // перечитать «установлена ли модель» после скачивания

    Text("Модели Vosk", style = DiaTheme.type.label, color = c.text)
    Text(
        "Работает без интернета, звук не покидает телефон. Точность ниже, чем у Groq, знаков препинания нет.",
        style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(top = DiaSpace.s1, bottom = DiaSpace.s2),
    )
    Vosk.models.forEach { m ->
        val installed = remember(tick) { Vosk.isInstalled(ctx, m.code) }
        val p = progress[m.code]
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(DiaRadius.md))
                .background(if (s.voskModel == m.code) c.accentSoft else androidx.compose.ui.graphics.Color.Transparent)
                .clickable(role = Role.RadioButton) { RecordApp.settings.update { it.copy(voskModel = m.code) } }
                .padding(DiaSpace.s3),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (s.voskModel == m.code) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                    Modifier.size(20.dp), tint = if (s.voskModel == m.code) c.accent else c.borderStrong,
                )
                Spacer(Modifier.width(DiaSpace.s3))
                Column(Modifier.weight(1f)) {
                    Text(m.label, style = DiaTheme.type.body, color = c.text)
                    Text(
                        when { p != null -> "Скачивание… ${(p * 100).toInt()}%"; installed -> "Установлена"; else -> "${m.sizeMb} МБ" },
                        style = DiaTheme.type.caption, color = if (installed) c.success else c.textSubtle,
                    )
                }
                if (p == null) {
                    if (installed) IconButton(onClick = { Vosk.delete(ctx, m.code); tick++ }) {
                        Icon(Icons.Rounded.Delete, "Удалить модель", tint = c.textMuted)
                    } else IconButton(onClick = {
                        errors.remove(m.code)
                        progress[m.code] = 0f
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { Vosk.download(ctx, m.code) { v -> progress[m.code] = v } } }
                                .onFailure { errors[m.code] = it.message ?: "Ошибка загрузки" }
                            progress.remove(m.code); tick++
                        }
                    }) { Icon(Icons.Rounded.Download, "Скачать модель", tint = c.accent) }
                }
            }
            if (p != null) LinearProgressIndicator(progress = { p }, Modifier.fillMaxWidth().padding(top = DiaSpace.s2))
            errors[m.code]?.let { Text(it, style = DiaTheme.type.caption, color = c.danger) }
        }
    }
}

