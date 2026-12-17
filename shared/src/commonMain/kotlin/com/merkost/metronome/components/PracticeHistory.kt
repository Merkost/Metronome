package com.merkost.metronome.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import com.merkost.metronome.model.PracticeLog
import com.merkost.metronome.model.PracticeWeek
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.focusRing
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.rememberAppHaptics
import com.merkost.metronome.ui.spacingLarge
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import metronome.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import kotlin.math.roundToInt

private val dayNames = listOf(
    Res.string.history_monday, Res.string.history_tuesday, Res.string.history_wednesday,
    Res.string.history_thursday, Res.string.history_friday, Res.string.history_saturday, Res.string.history_sunday,
)

@Composable
internal fun PracticeHistory(week: PracticeWeek, modifier: Modifier = Modifier) {
    val today = week.days.indexOfFirst { it.isToday }
    if (today < 0 || week.days.size != dayNames.size) return
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var selected by rememberSaveable(week.days[today].epochDay) { mutableIntStateOf(today) }
    val index = selected.coerceIn(0, today)
    val title = stringResource(if (index == today) Res.string.settings_today else dayNames[index])
    val duration = TimestampMillisecondsFormatter.formatHuman(week.days[index].millis)
    val weekTitle = stringResource(Res.string.history_week)
    val colors = MaterialTheme.colorScheme
    val haptics = rememberAppHaptics()
    val select by rememberUpdatedState<(Int) -> Unit> { day ->
        if (day in 0..today && index != day) {
            selected = day
            haptics.tick()
        }
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadiusLarge),
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(spacingMedium),
            verticalArrangement = Arrangement.spacedBy(spacingMedium),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AppIconButton(onClick = { select(index - 1) }, enabled = index > 0, modifier = Modifier.size(minimumTouchTargetSize)) {
                    Icon(if (rtl) Lucide.ChevronRight else Lucide.ChevronLeft, stringResource(Res.string.history_previous))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, color = colors.onSurfaceVariant)
                    Text(
                        duration,
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        autoSize = TextAutoSize.StepBased(12.sp, MaterialTheme.typography.headlineLarge.fontSize),
                        maxLines = 1,
                    )
                }
                AppIconButton(onClick = { select(index + 1) }, enabled = index < today, modifier = Modifier.size(minimumTouchTargetSize)) {
                    Icon(if (rtl) Lucide.ChevronLeft else Lucide.ChevronRight, stringResource(Res.string.history_next))
                }
            }
            val peak = week.days.maxOf { it.millis }.coerceAtLeast(1L)
            val count = week.days.size
            fun chooseAt(x: Float, width: Int) {
                if (width <= 0) return
                val column = (x / width * count).toInt().coerceIn(0, count - 1)
                select(if (rtl) count - 1 - column else column)
            }
            Row(
                Modifier.fillMaxWidth()
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                        val next = when (event.key) {
                            Key.DirectionLeft -> index + if (rtl) 1 else -1
                            Key.DirectionRight -> index + if (rtl) -1 else 1
                            Key.MoveHome -> 0
                            Key.MoveEnd -> today
                            else -> return@onKeyEvent false
                        }
                        select(next)
                        true
                    }
                    .focusRing()
                    .focusable(enabled = today > 0)
                    .clearAndSetSemantics {
                        contentDescription = weekTitle
                        stateDescription = "$title, $duration"
                        if (today > 0) {
                            progressBarRangeInfo = ProgressBarRangeInfo(index.toFloat(), 0f..today.toFloat(), today - 1)
                            setProgress { value ->
                                if (!value.isFinite()) return@setProgress false
                                val target = value.roundToInt().coerceIn(0, today)
                                select(target)
                                target != index
                            }
                        }
                    }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .pointerInput(rtl) { detectTapGestures { chooseAt(it.x, size.width) } }
                    .pointerInput(rtl) {
                        detectHorizontalDragGestures { change, _ -> chooseAt(change.position.x, size.width) }
                    },
            ) {
                week.days.forEachIndexed { position, day ->
                    val chosen = position == index
                    val color by animateColorAsState(
                        if (chosen) colors.primary else colors.primary.copy(alpha = 0.42f),
                        animationSpec = AppAnimations.standard(),
                        label = "practiceDay",
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacingSmall),
                    ) {
                        Box(
                            modifier = Modifier.height(minimumTouchTargetSize * 1.5f).width(spacingMedium).clip(CircleShape)
                                .background(colors.onSurface.copy(alpha = if (day.isFuture) 0.03f else 0.08f), CircleShape),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            if (day.millis > 0L) {
                                Box(
                                    Modifier.fillMaxWidth().fillMaxHeight((day.millis.toFloat() / peak).coerceIn(0.03f, 1f))
                                        .background(color, CircleShape),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier.size(spacingLarge)
                                .then(if (chosen) Modifier.background(colors.primary, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(weekDayInitials[position]),
                                color = if (chosen) colors.onPrimary else if (day.isFuture) colors.onSurface.copy(alpha = 0.45f) else colors.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                autoSize = TextAutoSize.StepBased(8.sp, MaterialTheme.typography.labelMedium.fontSize),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            if (week.totalMillis == 0L) {
                Text(stringResource(Res.string.settings_week_empty), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(weekTitle, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    Text(TimestampMillisecondsFormatter.formatHuman(week.totalMillis), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Preview
@Composable
private fun PracticeHistoryPreview() {
    MaterialTheme {
        PracticeHistory(PracticeLog.week(mapOf(4L to 600_000L, 5L to 900_000L, 7L to 420_000L), 7L))
    }
}
