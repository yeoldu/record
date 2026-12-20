package com.dia.record.ui

import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePicker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.dia.record.R
import com.dia.record.RecordApp
import com.dia.record.data.Folder
import com.dia.record.data.Recording
import com.dia.record.ui.theme.DiaMotion
import com.dia.record.ui.theme.DiaRadius
import com.dia.record.ui.theme.DiaSize
import com.dia.record.ui.theme.DiaSpace
import com.dia.record.ui.theme.DiaTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onOpen: (String) -> Unit, onSettings: () -> Unit, onRecord: () -> Unit, onRequestBluetooth: () -> Unit) {
    val lib by RecordApp.library.state.collectAsState()
    val c = DiaTheme.colors
    var weekOffset by rememberSaveable { mutableIntStateOf(0) }
    var selectedDay by rememberSaveable { mutableStateOf<Int?>(null) }
    var folderFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var newFolder by remember { mutableStateOf(false) }
    var editFolder by remember { mutableStateOf<Folder?>(null) }
    var quickSettings by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }

    val weekDays = remember(weekOffset) { weekStart(weekOffset) }
    val daysWithRecords = remember(lib.recordings) { lib.recordings.map { dayKey(it.createdAt) }.toSet() }
    val visible = lib.recordings
        .filter { folderFilter == null || it.folderId == folderFilter }
        .filter { selectedDay == null || dayKey(it.createdAt) == selectedDay }

    if (pickDate) DayPickerDialog(
        initial = selectedDay?.let { dayStartFromKey(it) } ?: System.currentTimeMillis(),
        onDismiss = { pickDate = false },
    ) { day ->
        pickDate = false
        weekOffset = weekOffsetOf(day)
        selectedDay = dayKey(day)
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 168.dp),
        ) {
            item {
                Column(Modifier.statusBarsPadding().padding(horizontal = DiaSpace.s5).padding(top = DiaSpace.s4)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Месяц выбранного дня; без выбора — месяц сегодняшнего дня или четверга недели,
                        // к которому относится большая часть её дней.
                        MonthPill(
                            selectedDay?.let { dayStartFromKey(it) } ?: if (weekOffset == 0) System.currentTimeMillis() else weekDays[3],
                            onClick = { pickDate = true },
                        )
                        Spacer(Modifier.weight(1f))
                        RoundIconButton(Icons.Rounded.Settings, stringResource(R.string.settings), onSettings)
                    }
                    Spacer(Modifier.height(DiaSpace.s6))
                    WeekStrip(
                        days = weekDays, selected = selectedDay, marked = daysWithRecords,
                        onSelect = { selectedDay = if (selectedDay == it) null else it },
                        onPrev = { weekOffset-- }, onNext = { weekOffset++ },
                    )
                }
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = DiaSpace.s5, vertical = DiaSpace.s5),
                    horizontalArrangement = Arrangement.spacedBy(DiaSpace.s2),
                ) {
                    item { Chip(stringResource(R.string.all_recordings), folderFilter == null, { folderFilter = null }) }
                    items(lib.folders, key = { it.id }) { f ->
                        Chip(
                            f.name, folderFilter == f.id, { folderFilter = if (folderFilter == f.id) null else f.id },
                            icon = Icons.Rounded.Folder, onLongClick = { editFolder = f },
                        )
                    }
                    item { Chip(stringResource(R.string.folder_add), false, { newFolder = true }, icon = Icons.Rounded.Add) }
                }
            }
            if (selectedDay != null) item {
                Row(
                    Modifier.padding(horizontal = DiaSpace.s5).padding(bottom = DiaSpace.s3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(dayTitle(LocalContext.current, dayStartFromKey(selectedDay!!)), style = DiaTheme.type.h3, color = c.text, modifier = Modifier.weight(1f))
                    TextButton(onClick = { selectedDay = null }) { Text(stringResource(R.string.all_days), style = DiaTheme.type.label) }
                }
            }
            if (visible.isEmpty()) item { EmptyState(lib.recordings.isEmpty()) }

            var lastDay = -1
            visible.forEach { r ->
                val dk = dayKey(r.createdAt)
                if (selectedDay == null && dk != lastDay) {
                    lastDay = dk
                    item(key = "d$dk") {
                        SectionLabel(dayTitle(LocalContext.current, r.createdAt), Modifier.padding(start = DiaSpace.s5, top = DiaSpace.s3))
                    }
                }
                item(key = r.id) {
                    RecordingRow(r, lib.folders.firstOrNull { it.id == r.folderId }?.name, onClick = { onOpen(r.id) })
                }
            }
        }

        BottomRecordBar(Modifier.align(Alignment.BottomCenter), onRecord = onRecord, onSettings = { quickSettings = true })
    }

    if (newFolder) FolderNameDialog(stringResource(R.string.folder_new), "", onDismiss = { newFolder = false }) {
        RecordApp.library.addFolder(it); newFolder = false
    }
    editFolder?.let { f ->
        FolderNameDialog(
            stringResource(R.string.folder_title), f.name, onDismiss = { editFolder = null },
            onDelete = { RecordApp.library.deleteFolder(f.id); if (folderFilter == f.id) folderFilter = null; editFolder = null },
        ) { RecordApp.library.renameFolder(f.id, it); editFolder = null }
    }
    if (quickSettings) {
        ModalBottomSheet(onDismissRequest = { quickSettings = false }, containerColor = c.surface) {
            QuickRecordSettings(onRequestBluetooth)
        }
    }
}

@Composable
private fun MonthPill(dayMs: Long, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val month = localDate("LLLLyyyy", dayMs).replaceFirstChar { it.uppercase(appLocale) }
    Column(
        modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(inkColor())
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.pick_date), onClick = onClick)
            .padding(horizontal = DiaSpace.s6, vertical = DiaSpace.s3),
    ) {
        Text(stringResource(R.string.home_caption), style = DiaTheme.type.caption.copy(letterSpacing = 0.24.em, fontSize = 10.sp), color = onInkColor().copy(alpha = 0.7f))
        Text(month, style = DiaTheme.type.h3, color = onInkColor(), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun WeekStrip(days: List<Long>, selected: Int?, marked: Set<Int>, onSelect: (Int) -> Unit, onPrev: () -> Unit, onNext: () -> Unit) {
    val c = DiaTheme.colors
    val today = dayKey(System.currentTimeMillis())
    Row(verticalAlignment = Alignment.CenterVertically) {
        StripArrow(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.prev_week), onPrev)
        days.forEach { d ->
            val key = dayKey(d)
            val isSel = key == selected
            val isToday = key == today
            val bg by animateColorAsState(if (isSel) c.accent else Color.Transparent, tween(DiaMotion.BASE), label = "day")
            val size by animateDpAsState(if (isSel) 44.dp else 36.dp, tween(DiaMotion.ENTER, easing = DiaMotion.EaseOut), label = "daySize")
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(DiaRadius.md))
                    .clickable(role = Role.Button) { onSelect(key) }
                    .padding(vertical = DiaSpace.s1),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    SimpleDateFormat("EE", appLocale).format(Date(d)).replaceFirstChar { it.uppercase(appLocale) },
                    style = DiaTheme.type.caption, color = if (isToday) c.text else c.textSubtle,
                )
                Spacer(Modifier.height(DiaSpace.s1))
                Box(Modifier.height(44.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(size).clip(CircleShape).background(bg)
                            .then(if (isToday && !isSel) Modifier.border(1.5.dp, c.text, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            Calendar.getInstance().apply { timeInMillis = d }.get(Calendar.DAY_OF_MONTH).toString(),
                            style = if (isSel) DiaTheme.type.h3.copy(fontSize = 20.sp) else DiaTheme.type.label.copy(fontSize = 15.sp),
                            color = if (isSel) c.onAccent else c.text,
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Box(Modifier.size(5.dp).clip(CircleShape).background(if (key in marked) c.text else Color.Transparent))
            }
        }
        StripArrow(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.next_week), onNext)
    }
}

@Composable
private fun StripArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 28.dp, height = DiaSize.lg).clip(RoundedCornerShape(DiaRadius.md))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = DiaTheme.colors.textSubtle) }
}

@Composable
private fun RecordingRow(r: Recording, folderName: String?, onClick: () -> Unit) {
    val c = DiaTheme.colors
    Row(
        Modifier
            .padding(horizontal = DiaSpace.s5, vertical = 5.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(DiaRadius.lg))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(DiaRadius.lg))
            .clickable(onClick = onClick)
            .padding(DiaSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Чёрный квадрат со временем — как плашки с числами в референсе.
        Box(
            Modifier.size(DiaSize.lg).clip(RoundedCornerShape(DiaRadius.md)).background(inkColor()),
            contentAlignment = Alignment.Center,
        ) { Text(formatTime(r.createdAt), style = DiaTheme.type.mono.copy(fontSize = 12.sp), color = onInkColor()) }
        Spacer(Modifier.width(DiaSpace.s3))
        Column(Modifier.weight(1f)) {
            Text(r.title, style = DiaTheme.type.body.copy(fontWeight = FontWeight.W600), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val preview = r.note.ifBlank { r.transcript }.replace('\n', ' ')
            if (preview.isNotBlank()) {
                Text(preview, style = DiaTheme.type.bodySm, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    buildString {
                        append(formatDuration(r.durationMs)); append(" · "); append(r.format.ext.uppercase())
                        if (folderName != null) { append(" · "); append(folderName) }
                    },
                    style = DiaTheme.type.caption, color = c.textSubtle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (r.note.isNotBlank()) Icon(Icons.AutoMirrored.Rounded.Notes, stringResource(R.string.has_note), Modifier.size(14.dp), tint = c.textSubtle)
                if (r.transcript.isNotBlank()) Icon(Icons.AutoMirrored.Rounded.TextSnippet, stringResource(R.string.has_transcript), Modifier.size(14.dp), tint = c.accent)
            }
        }
    }
}

@Composable
private fun EmptyState(noRecordings: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = DiaSpace.s8, vertical = DiaSpace.s12),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(if (noRecordings) R.string.empty_title_first else R.string.empty_title),
            style = DiaTheme.type.h3, color = DiaTheme.colors.text,
        )
        Spacer(Modifier.height(DiaSpace.s2))
        Text(
            stringResource(if (noRecordings) R.string.empty_text_first else R.string.empty_text),
            style = DiaTheme.type.bodySm, color = DiaTheme.colors.textMuted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun BottomRecordBar(modifier: Modifier, onRecord: () -> Unit, onSettings: () -> Unit) {
    val c = DiaTheme.colors
    val s by RecordApp.settings.state.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val mics by remember { com.dia.record.audio.micsFlow(ctx) }.collectAsState(initial = emptyList())
    val mic = mics.firstOrNull { it.key == s.deviceKey }
    Box(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(c.bg.copy(alpha = 0f), c.bg, c.bg)))
            .navigationBarsPadding()
            .padding(top = DiaSpace.s8, bottom = DiaSpace.s5),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Слева — текущий микрофон и формат; нажатие открывает быстрые настройки записи.
            Row(
                Modifier.width(120.dp).clip(RoundedCornerShape(DiaRadius.md)).clickable(onClick = onSettings).padding(DiaSpace.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (mic?.isBluetooth == true) Icons.Rounded.Bluetooth else Icons.Rounded.Tune, null, Modifier.size(18.dp), tint = c.textMuted)
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(mic?.name ?: stringResource(R.string.mic_auto_short), style = DiaTheme.type.caption, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${s.format.ext.uppercase()} · ${stringResource(if (s.stereo) R.string.stereo else R.string.mono)}",
                        style = DiaTheme.type.caption, color = c.textSubtle, maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(DiaSpace.s4))
            Box(
                Modifier.size(80.dp).clip(CircleShape).background(c.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(c.accent)
                        .clickable(role = Role.Button, onClickLabel = stringResource(R.string.start_recording), onClick = onRecord),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Mic, stringResource(R.string.start_recording), Modifier.size(30.dp), tint = c.onAccent) }
            }
            Spacer(Modifier.width(DiaSpace.s4))
            Spacer(Modifier.width(120.dp))
        }
    }
}

@Composable
fun FolderNameDialog(title: String, initial: String, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DiaTheme.colors.surface,
        title = { Text(if (confirmDelete) stringResource(R.string.folder_delete_q, initial) else title, style = DiaTheme.type.h3) },
        text = {
            if (confirmDelete) Text(stringResource(R.string.folder_delete_text), style = DiaTheme.type.body, color = DiaTheme.colors.textMuted)
            else OutlinedTextField(name, { name = it }, singleLine = true, placeholder = { Text(stringResource(R.string.folder_placeholder)) })
        },
        confirmButton = {
            if (confirmDelete) TextButton(onClick = { onDelete?.invoke() }) { Text(stringResource(R.string.delete), color = DiaTheme.colors.danger) }
            else TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null && !confirmDelete) TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.delete), color = DiaTheme.colors.danger) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

/** Начала семи дней недели (с понедельника), сдвинутой на [offset] недель от текущей. */
private fun weekStart(offset: Int): List<Long> {
    val cal = Calendar.getInstance().apply {
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        add(Calendar.WEEK_OF_YEAR, offset)
    }
    return (0 until 7).map { i -> (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }.timeInMillis }
}

/** На сколько недель неделя с днём [t] отстоит от текущей: то же значение, что принимает [weekStart]. */
private fun weekOffsetOf(t: Long): Int {
    val monday = { ms: Long ->
        Calendar.getInstance().apply {
            timeInMillis = ms
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }.timeInMillis
    }
    // Округление сглаживает переход на летнее время: между понедельниками бывает на час больше или меньше.
    return Math.round((monday(t) - monday(System.currentTimeMillis())) / (7 * 24 * 3600_000.0)).toInt()
}

/**
 * Календарь для выбора дня. DatePicker работает с полночью по UTC, поэтому
 * местную дату переводим в UTC и обратно по полям года, месяца и дня.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPickerDialog(initial: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val utc = java.util.TimeZone.getTimeZone("UTC")
    val initialUtc = remember(initial) {
        val local = Calendar.getInstance().apply { timeInMillis = initial }
        Calendar.getInstance(utc).apply {
            clear(); set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }
    val state = rememberDatePickerState(initialSelectedDateMillis = initialUtc)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(enabled = state.selectedDateMillis != null, onClick = {
                val u = Calendar.getInstance(utc).apply { timeInMillis = state.selectedDateMillis!! }
                onPick(Calendar.getInstance().apply {
                    clear(); set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH), 12, 0)
                }.timeInMillis)
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        DatePicker(state = state, showModeToggle = false)
    }
}

private fun dayStartFromKey(key: Int): Long = Calendar.getInstance().apply {
    set(Calendar.YEAR, key / 1000); set(Calendar.DAY_OF_YEAR, key % 1000); set(Calendar.HOUR_OF_DAY, 12)
}.timeInMillis
