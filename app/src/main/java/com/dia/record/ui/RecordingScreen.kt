package com.dia.record.ui

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.dia.record.R
import com.dia.record.RecordApp
import com.dia.record.audio.RecState
import com.dia.record.audio.RecStatus
import com.dia.record.audio.Recorder
import com.dia.record.ui.theme.DiaRadius
import com.dia.record.ui.theme.DiaSpace
import com.dia.record.ui.theme.DiaTheme
import kotlin.math.max
import kotlin.math.sqrt

@Composable
fun RecordingScreen(rec: RecState) {
    val c = DiaTheme.colors
    val settings by RecordApp.settings.state.collectAsState()
    val paused = rec.status == RecStatus.PAUSED
    val blink by rememberInfiniteTransition(label = "blink").animateFloat(
        1f, 0.25f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse), label = "blink",
    )

    Column(
        Modifier.fillMaxSize().background(c.bg)
            // Перехватываем касания, чтобы под экраном записи ничего не нажималось.
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = DiaSpace.s5, vertical = DiaSpace.s4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(percent = 50)).background(inkColor()).padding(horizontal = DiaSpace.s5, vertical = DiaSpace.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(10.dp).alpha(if (paused) 1f else blink).clip(CircleShape)
                    .background(if (paused) c.warning else c.danger)
            )
            Spacer(Modifier.width(DiaSpace.s2))
            Text(
                stringResource(if (rec.status == RecStatus.STARTING) R.string.rec_connecting else if (paused) R.string.rec_paused else R.string.rec_live),
                style = DiaTheme.type.caption.copy(letterSpacing = 0.2.em), color = onInkColor(),
            )
        }
        Spacer(Modifier.height(DiaSpace.s4))
        Text(rec.deviceName.ifEmpty { " " }, style = DiaTheme.type.body, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(rec.config.ifEmpty { " " }, style = DiaTheme.type.caption, color = c.textSubtle)

        Spacer(Modifier.weight(1f))
        if (rec.status == RecStatus.STARTING) {
            CircularProgressIndicator(color = c.accent)
        } else {
            Text(
                formatDuration(rec.elapsedMs),
                style = DiaTheme.type.mono.copy(fontSize = 64.sp, lineHeight = 72.sp),
                color = if (paused) c.textMuted else c.text,
            )
        }
        Spacer(Modifier.height(DiaSpace.s6))
        if (rec.levelsRight.isEmpty()) {
            Waveform(rec.levels, Modifier.fillMaxWidth().height(120.dp))
        } else {
            // Стерео: своя волна у каждого канала, например у двух передатчиков приёмника.
            ChannelWave("L", rec.levels)
            Spacer(Modifier.height(DiaSpace.s3))
            ChannelWave("R", rec.levelsRight)
        }
        Spacer(Modifier.height(DiaSpace.s3))
        Text(
            if (rec.clipping) stringResource(R.string.rec_clipping) else " ",
            style = DiaTheme.type.label, color = c.danger,
        )
        Spacer(Modifier.weight(1f))

        DiaCard {
            GainControl(settings.gainDb) { g ->
                RecordApp.settings.update { it.copy(gainDb = g) }
                Recorder.setGainDb(g)
            }
        }
        Spacer(Modifier.height(DiaSpace.s6))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DiaSpace.s8)) {
            RoundIconButton(
                if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                stringResource(if (paused) R.string.resume else R.string.pause),
                { if (paused) Recorder.resume() else Recorder.pause() },
                size = 56.dp, enabled = rec.status != RecStatus.STARTING,
            )
            Box(
                Modifier.size(80.dp).clip(CircleShape).background(c.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(c.accent)
                        .clickable(role = Role.Button, onClickLabel = stringResource(R.string.stop_save)) { Recorder.stop() },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(22.dp).clip(RoundedCornerShape(DiaRadius.sm)).background(c.onAccent))
                }
            }
            Spacer(Modifier.size(56.dp))
        }
        Spacer(Modifier.height(DiaSpace.s2))
        Text(stringResource(R.string.stop_hint), style = DiaTheme.type.caption, color = c.textSubtle)
    }
}

@Composable
private fun ChannelWave(label: String, levels: List<Float>) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = DiaTheme.type.caption, color = DiaTheme.colors.textSubtle, modifier = Modifier.width(20.dp))
        Waveform(levels, Modifier.weight(1f).height(56.dp))
    }
}

/** Живая волна: столбики по уровням последних 6 секунд, новые справа. */
@Composable
private fun Waveform(levels: List<Float>, modifier: Modifier) {
    val c = DiaTheme.colors
    val bar = c.text
    val hot = c.danger
    val idle = c.border
    Canvas(modifier) {
        val count = 60
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (count - 1)) / count
        val recent = levels.takeLast(count * 2).chunked(2).map { it.max() }
        val pad = count - recent.size
        for (i in 0 until count) {
            val v = if (i < pad) 0f else recent[i - pad]
            // Корень делает тихую речь заметнее, иначе столбики почти плоские.
            val h = max(4.dp.toPx(), sqrt(v) * size.height)
            val x = i * (w + gap)
            drawRoundRect(
                color = if (i < pad) idle else if (v > 0.98f) hot else bar,
                topLeft = Offset(x, (size.height - h) / 2), size = Size(w, h),
                cornerRadius = CornerRadius(w / 2),
            )
        }
    }
}
