package com.dia.record.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dia.record.AppLocale
import com.dia.record.R
import com.dia.record.RecordApp
import com.dia.record.audio.HeadsetButtons
import com.dia.record.audio.MicDevice
import com.dia.record.audio.MicKind
import com.dia.record.audio.kindLabel
import com.dia.record.audio.micsFlow
import com.dia.record.data.AudioFormatType
import com.dia.record.data.Engine
import com.dia.record.data.ThemeMode
import com.dia.record.data.speechLanguage
import com.dia.record.data.speechLanguages
import com.dia.record.data.speechLanguagesFor
import com.dia.record.data.languageFits
import com.dia.record.data.uiLanguages
import com.dia.record.transcribe.Groq
import com.dia.record.transcribe.Vosk
import com.dia.record.ui.theme.DiaRadius
import com.dia.record.ui.theme.DiaSize
import com.dia.record.ui.theme.DiaSpace
import com.dia.record.ui.theme.DiaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Вариант в диалоге выбора: значение, подпись и необязательная пометка справа. */
private data class Option(val value: String, val label: String, val badge: String? = null)

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val c = DiaTheme.colors
    val s by RecordApp.settings.state.collectAsState()
    val ctx = LocalContext.current
    var pickSpeech by remember { mutableStateOf(false) }
    var pickUi by remember { mutableStateOf(false) }
    val uiLang = remember { AppLocale.current(ctx) }
    val systemLabel = stringResource(R.string.ui_lang_system)
    val autoLabel = stringResource(R.string.lang_auto)

    // У каждого движка свой список языков. Если выбранный язык новому движку не подходит
    // (автоопределение или язык без модели Vosk), берём язык системы, а если и его нет — английский.
    LaunchedEffect(s.engine, s.language) {
        if (!languageFits(s.engine, s.language)) {
            val sys = java.util.Locale.getDefault().language
            val fallback = when {
                s.engine == Engine.GROQ -> ""
                languageFits(Engine.LOCAL, sys) -> sys
                else -> "en"
            }
            RecordApp.settings.update { it.copy(language = fallback) }
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().imePadding()
            .padding(horizontal = DiaSpace.s5).padding(top = DiaSpace.s4, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(DiaSpace.s4),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.settings), style = DiaTheme.type.h2, color = c.text)
        }

        DiaCard { RecordSettingsContent(onRequestBluetooth = null) }

        DiaCard {
            SectionLabel(stringResource(R.string.sec_headset))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.headset_switch), style = DiaTheme.type.body, color = c.text, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(DiaSpace.s3))
                Switch(checked = s.headsetButton, onCheckedChange = { on ->
                    RecordApp.settings.update { it.copy(headsetButton = on) }
                    HeadsetButtons.refresh(ctx)
                })
            }
            Text(stringResource(R.string.headset_hint), style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(top = DiaSpace.s2))
        }

        DiaCard {
            SectionLabel(stringResource(R.string.sec_transcription))
            Segmented(
                listOf(Engine.GROQ to "Groq API", Engine.LOCAL to stringResource(R.string.engine_local)), s.engine,
                { e -> RecordApp.settings.update { it.copy(engine = e) } },
            )
            Spacer(Modifier.height(DiaSpace.s4))
            PickerRow(
                Icons.Rounded.Translate, stringResource(R.string.speech_lang),
                speechLanguage(s.language)?.name ?: autoLabel,
            ) { pickSpeech = true }
            Spacer(Modifier.height(DiaSpace.s4))
            if (s.engine == Engine.GROQ) GroqSettings() else VoskSettings()
        }

        DiaCard {
            SectionLabel(stringResource(R.string.sec_appearance))
            Segmented(
                listOf(
                    ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                    ThemeMode.LIGHT to stringResource(R.string.theme_light),
                    ThemeMode.DARK to stringResource(R.string.theme_dark),
                ),
                s.theme, { t -> RecordApp.settings.update { it.copy(theme = t) } },
            )
            Spacer(Modifier.height(DiaSpace.s4))
            PickerRow(
                Icons.Rounded.Translate, stringResource(R.string.sec_app_language),
                uiLanguages.firstOrNull { it.first == uiLang }?.second ?: systemLabel,
            ) { pickUi = true }
        }

        Text(
            stringResource(R.string.storage_hint, "Android/data/${ctx.packageName}/files/Recordings"),
            style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(horizontal = DiaSpace.s1),
        )
    }
        BackCorner(Modifier.align(Alignment.BottomEnd), onBack)
    }

    if (pickSpeech) OptionDialog(
        title = stringResource(R.string.speech_lang),
        options = (if (s.engine == Engine.GROQ) listOf(Option("", autoLabel)) else emptyList()) +
            speechLanguagesFor(s.engine).map { Option(it.code, it.name) },
        selected = s.language,
        onDismiss = { pickSpeech = false },
    ) { code -> RecordApp.settings.update { it.copy(language = code) }; pickSpeech = false }

    if (pickUi) OptionDialog(
        title = stringResource(R.string.sec_app_language),
        options = uiLanguages.map { (code, name) -> Option(code, name ?: systemLabel) },
        selected = uiLang,
        onDismiss = { pickUi = false },
    ) { code -> pickUi = false; AppLocale.set(ctx as Activity, code) }
}

/** Строка настройки, открывающая выбор: подпись слева, текущее значение и стрелка справа. */
@Composable
private fun PickerRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, onClick: () -> Unit) {
    val c = DiaTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = DiaSize.lg).clip(RoundedCornerShape(DiaRadius.md))
            .background(c.surfaceRaised).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = DiaSpace.s3, vertical = DiaSpace.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = c.textMuted)
        Spacer(Modifier.width(DiaSpace.s3))
        Text(label, style = DiaTheme.type.body, color = c.text, modifier = Modifier.weight(1f))
        Text(value, style = DiaTheme.type.label, color = c.accent, maxLines = 1)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.textSubtle)
    }
}

@Composable
private fun OptionDialog(title: String, options: List<Option>, selected: String, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    val c = DiaTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text(title, style = DiaTheme.type.h3) },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp)) {
                items(options, key = { it.value }) { o ->
                    val on = o.value == selected
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = DiaSize.lg).clip(RoundedCornerShape(DiaRadius.md))
                            .background(if (on) c.accentSoft else Color.Transparent)
                            .clickable(role = Role.RadioButton) { onSelect(o.value) }
                            .padding(horizontal = DiaSpace.s3),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(o.label, style = DiaTheme.type.body, color = c.text, modifier = Modifier.weight(1f))
                        if (o.badge != null) Text(
                            o.badge, style = DiaTheme.type.caption, color = c.textSubtle,
                            modifier = Modifier.padding(end = DiaSpace.s2),
                        )
                        if (on) Icon(Icons.Rounded.CheckCircle, null, Modifier.size(20.dp), tint = c.accent)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** Содержимое шторки с главной: те же настройки записи, что и на экране настроек. */
@Composable
fun QuickRecordSettings(onRequestBluetooth: () -> Unit) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = DiaSpace.s5).padding(bottom = DiaSpace.s8),
    ) {
        Text(stringResource(R.string.quick_title), style = DiaTheme.type.h2, color = DiaTheme.colors.text)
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

    SectionLabel(stringResource(R.string.sec_mic))
    MicRow(null, s.deviceKey.isEmpty()) { RecordApp.settings.update { it.copy(deviceKey = "") } }
    mics.forEach { m -> MicRow(m, s.deviceKey == m.key) { RecordApp.settings.update { it.copy(deviceKey = m.key) } } }
    if (s.deviceKey.isNotEmpty() && mics.none { it.key == s.deviceKey }) {
        Text(stringResource(R.string.mic_missing), style = DiaTheme.type.caption, color = c.warning)
    }
    val btGranted = Build.VERSION.SDK_INT < 31 || ctx.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED
    if (!btGranted && onRequestBluetooth != null) {
        TextButton(onClick = onRequestBluetooth) { Text(stringResource(R.string.bt_permission)) }
    }
    Text(
        stringResource(R.string.bt_hint),
        style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(top = DiaSpace.s1),
    )

    Spacer(Modifier.height(DiaSpace.s5))
    SectionLabel(stringResource(R.string.sec_format))
    Segmented(
        AudioFormatType.entries.filter { it.supported }.map { it to it.ext.uppercase() }, s.format,
        { f -> RecordApp.settings.update { it.copy(format = f, sampleRate = if (it.sampleRate in f.sampleRates) it.sampleRate else f.sampleRates.last()) } },
    )
    Text(
        stringResource(
            when (s.format) {
                AudioFormatType.M4A -> R.string.fmt_m4a_desc
                AudioFormatType.OGG -> R.string.fmt_ogg_desc
                AudioFormatType.WAV -> R.string.fmt_wav_desc
            }
        ),
        style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(top = DiaSpace.s2),
    )

    Spacer(Modifier.height(DiaSpace.s4))
    Text(stringResource(R.string.sample_rate), style = DiaTheme.type.label, color = c.text)
    Spacer(Modifier.height(DiaSpace.s2))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(DiaSpace.s2), verticalArrangement = Arrangement.spacedBy(DiaSpace.s2)) {
        s.format.sampleRates.forEach { r ->
            Chip(khz(ctx, r), s.sampleRate == r, { RecordApp.settings.update { it.copy(sampleRate = r) } })
        }
    }
    if (s.format.hasBitrate) {
        Spacer(Modifier.height(DiaSpace.s4))
        Text(stringResource(R.string.bitrate), style = DiaTheme.type.label, color = c.text)
        Spacer(Modifier.height(DiaSpace.s2))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(DiaSpace.s2), verticalArrangement = Arrangement.spacedBy(DiaSpace.s2)) {
            listOf(48, 64, 96, 128, 192, 256).forEach { b ->
                Chip(stringResource(R.string.kbps, b), s.bitrateKbps == b, { RecordApp.settings.update { it.copy(bitrateKbps = b) } })
            }
        }
    }

    Spacer(Modifier.height(DiaSpace.s5))
    SectionLabel(stringResource(R.string.sec_channels))
    Segmented(
        listOf(false to stringResource(R.string.mono_cap), true to stringResource(R.string.stereo_cap)), s.stereo,
        { st -> RecordApp.settings.update { it.copy(stereo = st) } },
    )
    Text(
        stringResource(R.string.stereo_hint),
        style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(top = DiaSpace.s2),
    )

    Spacer(Modifier.height(DiaSpace.s5))
    GainControl(s.gainDb) { g -> RecordApp.settings.update { it.copy(gainDb = g) } }
}

@Composable
fun GainControl(gainDb: Float, onChange: (Float) -> Unit) {
    val c = DiaTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionLabel(stringResource(R.string.sec_gain), Modifier.weight(1f))
        Text(
            stringResource(R.string.db, (if (gainDb > 0) "+" else "") + String.format(Locale.US, "%.0f", gainDb)),
            style = DiaTheme.type.mono, color = if (gainDb > 18) c.warning else c.text,
        )
    }
    Slider(value = gainDb, onValueChange = { onChange(Math.round(it).toFloat()) }, valueRange = -12f..30f)
    Text(stringResource(R.string.gain_hint), style = DiaTheme.type.caption, color = c.textSubtle)
}

@Composable
private fun MicRow(m: MicDevice?, selected: Boolean, onClick: () -> Unit) {
    val c = DiaTheme.colors
    val ctx = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(DiaRadius.md))
            .background(if (selected) c.accentSoft else Color.Transparent)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = DiaSpace.s3, vertical = DiaSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = when (m?.kind) {
            MicKind.BLUETOOTH, MicKind.BLE -> Icons.Rounded.Bluetooth
            MicKind.USB -> Icons.Rounded.Usb
            MicKind.WIRED -> Icons.Rounded.Headset
            else -> Icons.Rounded.Mic
        }
        Icon(icon, null, Modifier.size(20.dp), tint = if (selected) c.accent else c.textMuted)
        Spacer(Modifier.width(DiaSpace.s3))
        Column(Modifier.weight(1f)) {
            Text(m?.name ?: stringResource(R.string.mic_auto), style = DiaTheme.type.body, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(m?.let { kindLabel(ctx, it.kind) } ?: stringResource(R.string.mic_auto_desc), style = DiaTheme.type.caption, color = c.textSubtle)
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
    Text(stringResource(R.string.groq_key), style = DiaTheme.type.label, color = c.text)
    Spacer(Modifier.height(DiaSpace.s2))
    OutlinedTextField(
        value = s.groqKey, onValueChange = { k -> RecordApp.settings.update { it.copy(groqKey = k.trim()) } },
        modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("gsk_…") },
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { show = !show }) {
                Icon(
                    if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    stringResource(if (show) R.string.hide_key else R.string.show_key),
                )
            }
        },
    )
    TextButton(onClick = { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Groq.KEYS_URL))) }) {
        Text(stringResource(R.string.get_key))
    }
    Spacer(Modifier.height(DiaSpace.s2))
    Text(stringResource(R.string.model), style = DiaTheme.type.label, color = c.text)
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
            Text(stringResource(label), style = DiaTheme.type.body, color = c.text)
        }
    }
    Text(stringResource(R.string.groq_hint), style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(top = DiaSpace.s2))
}

/**
 * Офлайн-модель для выбранного языка речи и список уже скачанных моделей других языков,
 * чтобы их можно было удалить и освободить место.
 */
@Composable
private fun VoskSettings() {
    val c = DiaTheme.colors
    val s by RecordApp.settings.state.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val progress = remember { mutableStateMapOf<String, Float>() }
    val errors = remember { mutableStateMapOf<String, String>() }
    var tick by remember { mutableIntStateOf(0) } // перечитать «установлена ли модель» после скачивания
    val downloadError = stringResource(R.string.download_error)

    Text(stringResource(R.string.vosk_title), style = DiaTheme.type.label, color = c.text)
    Text(
        stringResource(R.string.vosk_hint),
        style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(top = DiaSpace.s1, bottom = DiaSpace.s2),
    )
    val current = speechLanguage(s.language)
    when {
        current == null -> Text(stringResource(R.string.vosk_need_lang), style = DiaTheme.type.bodySm, color = c.warning)
        current.vosk == null -> Text(stringResource(R.string.vosk_unsupported), style = DiaTheme.type.bodySm, color = c.warning)
    }
    val installed = remember(tick) { speechLanguages.filter { it.vosk != null && Vosk.isInstalled(ctx, it.code) } }
    val shown = (listOfNotNull(current?.takeIf { it.vosk != null }) + installed).distinctBy { it.code }

    shown.forEach { m ->
        val isInstalled = m in installed
        val p = progress[m.code]
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(DiaRadius.md))
                .background(if (m.code == s.language) c.accentSoft else Color.Transparent)
                .padding(DiaSpace.s3),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(m.name, style = DiaTheme.type.body, color = c.text)
                    Text(
                        when {
                            p != null -> stringResource(R.string.vosk_downloading, (p * 100).toInt())
                            isInstalled -> stringResource(R.string.vosk_installed)
                            else -> stringResource(R.string.mb, m.voskMb)
                        },
                        style = DiaTheme.type.caption, color = if (isInstalled) c.success else c.textSubtle,
                    )
                }
                if (p == null) {
                    if (isInstalled) IconButton(onClick = { Vosk.delete(ctx, m.code); tick++ }) {
                        Icon(Icons.Rounded.Delete, stringResource(R.string.vosk_delete), tint = c.textMuted)
                    } else IconButton(onClick = {
                        errors.remove(m.code)
                        progress[m.code] = 0f
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { Vosk.download(ctx, m.code) { v -> progress[m.code] = v } } }
                                .onFailure { errors[m.code] = it.message ?: downloadError }
                            progress.remove(m.code); tick++
                        }
                    }) { Icon(Icons.Rounded.Download, stringResource(R.string.vosk_download), tint = c.accent) }
                }
            }
            if (p != null) LinearProgressIndicator(progress = { p }, Modifier.fillMaxWidth().padding(top = DiaSpace.s2))
            errors[m.code]?.let { Text(it, style = DiaTheme.type.caption, color = c.danger) }
        }
    }
}
