package com.dia.record.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dia.record.ui.theme.DiaMotion
import com.dia.record.ui.theme.DiaRadius
import com.dia.record.ui.theme.DiaSize
import com.dia.record.ui.theme.DiaSpace
import com.dia.record.ui.theme.DiaTheme
import android.content.Context
import com.dia.record.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Язык форматирования дат: текущий язык приложения. */
val appLocale: Locale get() = Locale.getDefault()

/** Дата по шаблону-«скелету» ICU: порядок и падежи подбираются под язык (LLLLyyyy → «Декабрь 2026», «2026년 12월»). */
fun localDate(skeleton: String, t: Long): String =
    SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(appLocale, skeleton), appLocale).format(Date(t))

/** «Чернильный» цвет плашек из референса: чёрный на светлой теме и светлый на тёмной. */
@Composable
fun inkColor(): Color = DiaTheme.colors.text

@Composable
fun onInkColor(): Color = DiaTheme.colors.bg

@Composable
fun DiaCard(modifier: Modifier = Modifier, padding: Dp = DiaSpace.s4, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(DiaRadius.lg),
        color = DiaTheme.colors.surface,
        border = BorderStroke(1.dp, DiaTheme.colors.border),
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(appLocale), style = DiaTheme.type.caption, color = DiaTheme.colors.textSubtle,
        modifier = modifier.padding(bottom = DiaSpace.s2),
    )
}

/** Сегментный переключатель DIA: выбранный сегмент на surface с тенью-рамкой. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = DiaTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DiaRadius.md))
            .background(c.surfaceRaised)
            .border(1.dp, c.border, RoundedCornerShape(DiaRadius.md))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            val bg by animateColorAsState(if (on) c.surface else Color.Transparent, tween(DiaMotion.BASE), label = "seg")
            Box(
                Modifier
                    .weight(1f)
                    .height(DiaSize.sm + 2.dp)
                    .clip(RoundedCornerShape(DiaRadius.sm))
                    .background(bg)
                    .then(if (on) Modifier.border(1.dp, c.border, RoundedCornerShape(DiaRadius.sm)) else Modifier)
                    .clickable(role = Role.Tab) { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, style = DiaTheme.type.label, color = if (on) c.text else c.textMuted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, onLongClick: (() -> Unit)? = null) {
    val c = DiaTheme.colors
    val bg by animateColorAsState(if (selected) c.text else c.surface, tween(DiaMotion.BASE), label = "chip")
    val fg = if (selected) c.bg else c.textMuted
    Row(
        modifier
            .height(DiaSize.sm + 4.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, if (selected) c.text else c.border, CircleShape)
            .longClickable(onClick, onLongClick)
            .padding(horizontal = DiaSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = fg)
        Text(text, style = DiaTheme.type.label, color = fg, maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.longClickable(onClick: () -> Unit, onLongClick: (() -> Unit)?): Modifier =
    combinedClickable(onClick = onClick, onLongClick = onLongClick)

/** Круглая кнопка-иконка размера control-lg (минимальная зона нажатия на Android). */
@Composable
fun RoundIconButton(
    icon: ImageVector, contentDescription: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, filled: Boolean = false, size: Dp = DiaSize.lg, enabled: Boolean = true,
) {
    val c = DiaTheme.colors
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (filled) c.text else c.surface)
            .then(if (filled) Modifier else Modifier.border(1.dp, c.border, CircleShape))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, Modifier.size(size * 0.46f), tint = if (filled) c.bg else if (enabled) c.text else c.textSubtle)
    }
}

fun formatDuration(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatTime(t: Long): String = SimpleDateFormat("HH:mm", appLocale).format(Date(t))

fun dayKey(t: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = t }
    return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
}

fun dayTitle(ctx: Context, t: Long): String {
    val today = dayKey(System.currentTimeMillis())
    val yesterday = dayKey(System.currentTimeMillis() - 86_400_000L)
    return when (dayKey(t)) {
        today -> ctx.getString(R.string.today)
        yesterday -> ctx.getString(R.string.yesterday)
        else -> localDate("dMMMMEEEE", t)
    }
}

/** Размер файла системными единицами («1,2 МБ», «1.2 MB»). */
fun formatBytes(ctx: Context, b: Long): String = android.text.format.Formatter.formatShortFileSize(ctx, b)

/** 44100 → «44.1 кГц», 22050 → «22.05 кГц», 16000 → «16 кГц». */
fun khz(ctx: Context, rate: Int): String =
    ctx.getString(R.string.khz, java.math.BigDecimal(rate).divide(java.math.BigDecimal(1000)).stripTrailingZeros().toPlainString())
