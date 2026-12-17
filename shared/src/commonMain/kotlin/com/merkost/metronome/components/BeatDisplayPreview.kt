package com.merkost.metronome.components

import androidx.compose.foundation.border
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.merkost.metronome.model.BeatDisplayStyle
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.isAppMotionReduced
import kotlinx.coroutines.delay

private const val PreviewBeats = 4
private const val PreviewBeatMillis = 625L

@Composable
fun BeatDisplayPreview(style: BeatDisplayStyle, modifier: Modifier = Modifier) {
    val reducedMotion = isAppMotionReduced()
    var beat by remember { mutableIntStateOf(0) }
    LaunchedEffect(reducedMotion) {
        beat = 0
        if (!reducedMotion) {
            while (true) {
                delay(PreviewBeatMillis)
                beat = (beat + 1) % PreviewBeats
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(88.dp)
            .clip(RoundedCornerShape(cornerRadiusLarge))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        when (style) {
            BeatDisplayStyle.DOTS, BeatDisplayStyle.NUMBERS -> Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(PreviewBeats) { index ->
                    val colors = MaterialTheme.colorScheme
                    val restColor = beatRestColor()
                    val ring by animateFloatAsState(if (index == beat) 1f else 0f, AppAnimations.quick(), label = "previewDot")
                    Box(
                        Modifier.size(36.dp)
                            .border(2.dp, colors.primary.copy(alpha = ring.coerceIn(0f, 1f)), CircleShape)
                            .padding(5.dp)
                            .background(if (index == 0) colors.primary else restColor, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (style == BeatDisplayStyle.NUMBERS) {
                            Text(
                                (index + 1).toString(),
                                color = if (index == 0) colors.onPrimary else colors.onPrimaryContainer,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, lineHeight = 1.em),
                                autoSize = TextAutoSize.StepBased(8.sp, 14.sp),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            BeatDisplayStyle.PENDULUM -> {
                val angle by animateFloatAsState(
                    targetValue = if (beat % 2 == 0) -AppAnimations.PendulumSwingDegrees else AppAnimations.PendulumSwingDegrees,
                    animationSpec = AppAnimations.emphasized(),
                    label = "previewPendulum",
                )
                val ink = MaterialTheme.colorScheme.onSurface
                val track = MaterialTheme.colorScheme.outlineVariant
                Canvas(Modifier.size(width = 120.dp, height = 72.dp)) {
                    val pivot = Offset(size.width / 2f, size.height - 6.dp.toPx())
                    drawLine(track, Offset(pivot.x - 28.dp.toPx(), pivot.y), Offset(pivot.x + 28.dp.toPx(), pivot.y), 2.dp.toPx(), StrokeCap.Round)
                    rotate(angle, pivot) {
                        drawLine(ink, pivot, Offset(pivot.x, pivot.y - 56.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
                        drawCircle(ink, 7.dp.toPx(), Offset(pivot.x, pivot.y - 40.dp.toPx()))
                    }
                }
            }
        }
    }
}
