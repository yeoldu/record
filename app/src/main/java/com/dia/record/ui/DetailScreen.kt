package com.dia.record.ui

import com.dia.record.R
import androidx.compose.ui.res.stringResource
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.dia.record.RecordApp
import com.dia.record.data.Engine
import com.dia.record.data.Recording
import com.dia.record.transcribe.Transcriber
import com.dia.record.ui.theme.DiaRadius
import com.dia.record.ui.theme.DiaSize
import com.dia.record.ui.theme.DiaSpace
import com.dia.record.ui.theme.DiaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date

/** Расшифровки идут в своей области: уход с экрана записи их не прерывает. */
object TranscribeJobs {
    data class Job(val status: String, val progress: Float?, val error: String? = null)

    val jobs = MutableStateFlow<Map<String, Job>>(emptyMap())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start(ctx: Context, id: String) {
        if (jobs.value[id]?.error == null && jobs.value.containsKey(id)) return
        val r = RecordApp.library.get(id) ?: return
        val app = ctx.applicationContext
        jobs.update { it + (id to Job(app.getString(R.string.preparing), null)) }
        scope.launch {
            try {
                val res = Transcriber.run(ctx.applicationContext, RecordApp.library.file(r), r.durationMs, RecordApp.settings.value) { s, p ->
                    jobs.update { it + (id to Job(s, p)) }
                }
                RecordApp.library.update(id) { it.copy(transcript = res.text.ifBlank { app.getString(R.string.no_speech) }, transcriptSource = res.source) }
                jobs.update { it - id }
            } catch (e: Throwable) {
                jobs.update { it + (id to Job("", null, e.message ?: app.getString(R.string.transcribe_failed))) }
            }
        }
    }

    fun dismissError(id: String) = jobs.update { it - id }
}

@Composable
fun DetailScreen(id: String, onBack: () -> Unit) {
    val lib by RecordApp.library.state.collectAsState()
    val r = lib.recordings.firstOrNull { it.id == id }
    if (r == null) { LaunchedEffect(Unit) { onBack() }; return }
    val c = DiaTheme.colors
    val ctx = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    var folderPicker by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().imePadding()
                .padding(horizontal = DiaSpace.s5).padding(top = DiaSpace.s4, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(DiaSpace.s4),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Плашка с датой — тот же чёрный «пилюлей» заголовок, что и на главной.
                Column(
                    Modifier.clip(RoundedCornerShape(percent = 50)).background(inkColor())
                        .padding(horizontal = DiaSpace.s5, vertical = DiaSpace.s2),
                ) {
                    Text(
                        SimpleDateFormat("EEEE", appLocale).format(Date(r.createdAt)).uppercase(appLocale),
                        style = DiaTheme.type.caption.copy(letterSpacing = 0.2.em, fontSize = 10.sp), color = onInkColor().copy(alpha = 0.7f),
                    )
                    Text(
                        localDate("dMMMM", r.createdAt) + " · " + formatTime(r.createdAt),
                        style = DiaTheme.type.label.copy(fontSize = 15.sp), color = onInkColor(),
                    )
                }
                Spacer(Modifier.weight(1f))
                RoundIconButton(Icons.Rounded.Share, stringResource(R.string.share), { share(ctx, r) })
                Spacer(Modifier.width(DiaSpace.s2))
                RoundIconButton(Icons.Rounded.Delete, stringResource(R.string.delete), { confirmDelete = true })
            }

            TitleField(r)

            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(DiaSpace.s2), verticalAlignment = Alignment.CenterVertically,
            ) {
                Chip(lib.folders.firstOrNull { it.id == r.folderId }?.name ?: stringResource(R.string.no_folder), r.folderId != null, { folderPicker = true }, icon = Icons.Rounded.Folder)
                Text(
                    "${r.format.ext.uppercase()} · ${khz(ctx, r.sampleRate)} · ${stringResource(if (r.channels == 2) R.string.stereo else R.string.mono)} · ${formatBytes(ctx, RecordApp.library.file(r).length())}",
                    style = DiaTheme.type.caption, color = c.textSubtle,
                )
            }

            Player(r)

            DiaCard {
                SectionLabel(stringResource(R.string.note))
                NoteField(r)
            }

            TranscriptCard(r)

            Text(stringResource(R.string.recorded_with, r.deviceName), style = DiaTheme.type.caption, color = c.textSubtle)
        }

        BackCorner(Modifier.align(Alignment.BottomEnd), onBack)
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        containerColor = c.surface,
        title = { Text(stringResource(R.string.delete_q), style = DiaTheme.type.h3) },
        text = { Text(stringResource(R.string.delete_text, r.title), style = DiaTheme.type.body, color = c.textMuted) },
        confirmButton = {
            TextButton(onClick = { confirmDelete = false; onBack(); RecordApp.library.delete(r.id) }) { Text(stringResource(R.string.delete), color = c.danger) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )

    if (folderPicker) {
        var creating by remember { mutableStateOf(false) }
        if (creating) FolderNameDialog(stringResource(R.string.folder_new), "", onDismiss = { creating = false }) { name ->
            val f = RecordApp.library.addFolder(name)
            RecordApp.library.update(r.id) { it.copy(folderId = f.id) }
            creating = false; folderPicker = false
        } else AlertDialog(
            onDismissRequest = { folderPicker = false },
            containerColor = c.surface,
            title = { Text(stringResource(R.string.folder_title), style = DiaTheme.type.h3) },
            text = {
                Column {
                    (listOf(null to stringResource(R.string.no_folder)) + lib.folders.map { it.id to it.name }).forEach { (fid, name) ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = DiaSize.lg).clip(RoundedCornerShape(DiaRadius.md))
                                .background(if (r.folderId == fid) c.accentSoft else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable(role = Role.RadioButton) {
                                    RecordApp.library.update(r.id) { it.copy(folderId = fid) }; folderPicker = false
                                }
                                .padding(horizontal = DiaSpace.s3),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Folder, null, Modifier.size(18.dp), tint = if (r.folderId == fid) c.accent else c.textMuted)
                            Spacer(Modifier.width(DiaSpace.s3))
                            Text(name, style = DiaTheme.type.body, color = c.text)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { creating = true }) { Text(stringResource(R.string.folder_new)) } },
            dismissButton = { TextButton(onClick = { folderPicker = false }) { Text(stringResource(R.string.close)) } },
        )
    }
}

@Composable
private fun TitleField(r: Recording) {
    val c = DiaTheme.colors
    var text by remember(r.id) { mutableStateOf(r.title) }
    LaunchedEffect(text) {
        delay(400)
        if (text.isNotBlank() && text != r.title) RecordApp.library.update(r.id) { it.copy(title = text.trim()) }
    }
    BasicTextField(
        value = text, onValueChange = { text = it.replace("\n", "") },
        textStyle = DiaTheme.type.h1.copy(color = c.text),
        cursorBrush = SolidColor(c.accent),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun NoteField(r: Recording) {
    val c = DiaTheme.colors
    var text by remember(r.id) { mutableStateOf(r.note) }
    // Сохраняем через полсекунды после последней правки, чтобы не писать файл на каждую букву.
    LaunchedEffect(text) {
        delay(500)
        if (text != r.note) RecordApp.library.update(r.id) { it.copy(note = text) }
    }
    DisposableEffect(r.id) {
        onDispose { if (text != RecordApp.library.get(r.id)?.note) RecordApp.library.update(r.id) { it.copy(note = text) } }
    }
    Box(Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
        if (text.isEmpty()) Text(stringResource(R.string.note_placeholder), style = DiaTheme.type.body, color = c.textSubtle)
        BasicTextField(
            value = text, onValueChange = { text = it },
            textStyle = DiaTheme.type.body.copy(color = c.text),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Player(r: Recording) {
    val c = DiaTheme.colors
    val file = RecordApp.library.file(r)
    var playing by remember { mutableStateOf(false) }
    var pos by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val player = remember(r.id) {
        runCatching { MediaPlayer().apply { setDataSource(file.absolutePath); prepare() } }.getOrNull()
    }
    val duration = (player?.duration?.takeIf { it > 0 } ?: r.durationMs.toInt()).toFloat()
    DisposableEffect(player) {
        player?.setOnCompletionListener { playing = false; pos = 0f; it.seekTo(0) }
        onDispose { player?.release() }
    }
    LaunchedEffect(playing) {
        while (playing && player != null) {
            if (!dragging) pos = player.currentPosition.toFloat()
            delay(100)
        }
    }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(DiaRadius.lg)).background(inkColor()).padding(DiaSpace.s4),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(DiaSize.lg + 8.dp).clip(CircleShape).background(c.accent)
                    .clickable(enabled = player != null, role = Role.Button) {
                        if (playing) player?.pause() else player?.start()
                        playing = !playing
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (playing) R.string.pause else R.string.listen), Modifier.size(28.dp), tint = c.onAccent)
            }
            Spacer(Modifier.width(DiaSpace.s3))
            Column(Modifier.weight(1f)) {
                Slider(
                    value = pos.coerceIn(0f, duration), valueRange = 0f..duration.coerceAtLeast(1f),
                    onValueChange = { dragging = true; pos = it },
                    onValueChangeFinished = { player?.seekTo(pos.toInt()); dragging = false },
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = onInkColor(), activeTrackColor = c.accent, inactiveTrackColor = onInkColor().copy(alpha = 0.2f),
                    ),
                )
                Row {
                    Text(formatDuration(pos.toLong()), style = DiaTheme.type.mono.copy(fontSize = 12.sp), color = onInkColor().copy(alpha = 0.8f))
                    Spacer(Modifier.weight(1f))
                    Text(formatDuration(duration.toLong()), style = DiaTheme.type.mono.copy(fontSize = 12.sp), color = onInkColor().copy(alpha = 0.6f))
                }
            }
            Spacer(Modifier.width(DiaSpace.s2))
            Box(
                Modifier.size(DiaSize.lg).clip(CircleShape)
                    .clickable(enabled = player != null, role = Role.Button) {
                        val p = (player!!.currentPosition - 10_000).coerceAtLeast(0); player.seekTo(p); pos = p.toFloat()
                    },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Replay10, stringResource(R.string.back10), tint = onInkColor()) }
        }
        if (player == null) Text(stringResource(R.string.file_unreadable), style = DiaTheme.type.caption, color = c.danger)
    }
}

@Composable
private fun TranscriptCard(r: Recording) {
    val c = DiaTheme.colors
    val ctx = LocalContext.current
    val s by RecordApp.settings.state.collectAsState()
    val jobs by TranscribeJobs.jobs.collectAsState()
    val job = jobs[r.id]

    DiaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.sec_transcription), Modifier.weight(1f))
            if (r.transcriptSource.isNotEmpty()) {
                Text(
                    if (r.transcriptSource.startsWith("groq")) "Groq" else stringResource(R.string.engine_local),
                    style = DiaTheme.type.caption, color = c.textSubtle, modifier = Modifier.padding(bottom = DiaSpace.s2),
                )
            }
        }
        when {
            job != null && job.error == null -> {
                Text(job.status, style = DiaTheme.type.bodySm, color = c.textMuted)
                Spacer(Modifier.height(DiaSpace.s2))
                if (job.progress != null) LinearProgressIndicator(progress = { job.progress }, Modifier.fillMaxWidth())
                else LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            r.transcript.isNotEmpty() -> {
                SelectionContainer { Text(r.transcript, style = DiaTheme.type.body, color = c.text) }
                Spacer(Modifier.height(DiaSpace.s3))
                Row(horizontalArrangement = Arrangement.spacedBy(DiaSpace.s2)) {
                    Chip(stringResource(R.string.copy), false, {
                        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(r.title, r.transcript))
                        Toast.makeText(ctx, ctx.getString(R.string.copied), Toast.LENGTH_SHORT).show()
                    }, icon = Icons.Rounded.ContentCopy)
                    Chip(stringResource(R.string.redo), false, { TranscribeJobs.start(ctx, r.id) }, icon = Icons.Rounded.Refresh)
                }
            }
            else -> {
                Text(
                    stringResource(R.string.transcript_invite),
                    style = DiaTheme.type.bodySm, color = c.textMuted,
                )
                Spacer(Modifier.height(DiaSpace.s3))
                Segmented(
                    listOf(Engine.GROQ to "Groq API", Engine.LOCAL to stringResource(R.string.engine_local)), s.engine,
                    { e -> RecordApp.settings.update { it.copy(engine = e) } },
                )
                Spacer(Modifier.height(DiaSpace.s3))
                Button(
                    onClick = { TranscribeJobs.start(ctx, r.id) },
                    modifier = Modifier.fillMaxWidth().height(DiaSize.lg),
                    shape = RoundedCornerShape(DiaRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(DiaSpace.s2))
                    Text(stringResource(R.string.transcribe), style = DiaTheme.type.label.copy(fontWeight = FontWeight.W600))
                }
            }
        }
        job?.error?.let { err ->
            Spacer(Modifier.height(DiaSpace.s3))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(DiaRadius.md)).background(c.dangerSoft).padding(DiaSpace.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(err, style = DiaTheme.type.bodySm, color = c.danger, modifier = Modifier.weight(1f))
                TextButton(onClick = { TranscribeJobs.dismissError(r.id) }) { Text("OK") }
            }
        }
    }
}

/** Чёрная четверть круга с кнопкой «Назад» в правом нижнем углу, как в референсе. Общая для всех экранов, кроме главного. */
@Composable
internal fun BackCorner(modifier: Modifier, onBack: () -> Unit) {
    Box(
        modifier
            .size(112.dp)
            .clip(RoundedCornerShape(topStartPercent = 100))
            .background(inkColor())
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.back), onClick = onBack)
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(start = 28.dp, top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), tint = onInkColor())
            Text(stringResource(R.string.back_caps), style = DiaTheme.type.caption.copy(letterSpacing = 0.16.em, fontSize = 10.sp), color = onInkColor())
        }
    }
}

private fun share(ctx: Context, r: Recording) {
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", RecordApp.library.file(r))
    val text = listOf(r.note, r.transcript).filter { it.isNotBlank() }.joinToString("\n\n")
    val send = Intent(Intent.ACTION_SEND).apply {
        type = r.format.mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, r.title)
        if (text.isNotEmpty()) putExtra(Intent.EXTRA_TEXT, text)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(send, r.title))
}
