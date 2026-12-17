package com.merkost.metronome.components

import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.BeatPulse
import com.merkost.metronome.model.beatRowSizes
import com.merkost.metronome.model.strikePeakFor
import com.merkost.metronome.model.strikeVisible
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.BallSize
import com.merkost.metronome.ui.CircleSize
import com.merkost.metronome.ui.CircleWeight
import com.merkost.metronome.ui.PressedScaleControl
import com.merkost.metronome.ui.isAppMotionReduced
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.pressScale
import com.merkost.metronome.ui.rememberAppHaptics
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.theme.controlTextAutoSize
import kotlinx.coroutines.launch
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.main_beat_accented
import metronome.shared.generated.resources.main_beat_change_to
import metronome.shared.generated.resources.main_beat_muted
import metronome.shared.generated.resources.main_beat_normal
import metronome.shared.generated.resources.main_beat_number
import metronome.shared.generated.resources.main_beat_set_to
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import kotlin.math.roundToInt

private const val INDICATOR_ARRIVAL_ALPHA = 0.35f

@Composable
fun MetronomeBalls(
    selectedIndex: Int,
    beats: List<Beat>,
    isPlaying: Boolean,
    animSpec: AnimationSpec<Float>,
    arrangementSpacing: Dp = 32.dp,
    indicatorSize: Dp = CircleSize,
    ballSize: Dp = BallSize,
    beatPulse: BeatPulse? = null,
    crossfade: Boolean = false,
    modifier: Modifier = Modifier,
    onBallClicked: (index: Int, Beat) -> Unit,
    onSetBeat: ((index: Int, Beat) -> Unit)? = null,
    numbered: Boolean = false,
) {
    val reducedMotion = isAppMotionReduced()
    val indicatorIndex = remember { Animatable(selectedIndex.coerceAtLeast(0).toFloat()) }
    val arrival = remember { Animatable(1f) }
    val wasVisible = remember { booleanArrayOf(false) }
    LaunchedEffect(selectedIndex, isPlaying, beats.size, crossfade, reducedMotion) {
        val visible = isPlaying && selectedIndex in beats.indices
        val continuing = wasVisible[0]
        wasVisible[0] = visible
        if (visible) {
            if (continuing && !crossfade && !reducedMotion) {
                indicatorIndex.animateTo(selectedIndex.toFloat(), animSpec)
            } else {
                indicatorIndex.snapTo(selectedIndex.toFloat())
                if (continuing && !reducedMotion) {
                    arrival.snapTo(INDICATOR_ARRIVAL_ALPHA)
                    arrival.animateTo(1f, AppAnimations.quick())
                }
            }
        }
    }

    val strikes = remember(beats.size) { List(beats.size) { Animatable(1f) } }
    val strikeScope = rememberCoroutineScope()
    LaunchedEffect(beatPulse) {
        val beat = beats.getOrNull(selectedIndex)
        if (beatPulse != null && beat != null && strikeVisible(isPlaying, reducedMotion, beat)) {
            val strike = strikes[selectedIndex]
            strikeScope.launch {
                strike.animateTo(strikePeakFor(beat), AppAnimations.press())
                strike.animateTo(1f, AppAnimations.standard())
            }
        }
    }

    val indicatorAlpha by animateFloatAsState(
        targetValue = if (isPlaying && selectedIndex in beats.indices) 1f else 0f,
        animationSpec = AppAnimations.Standard,
        label = "indicatorAlpha"
    )

    val primaryColor = MaterialTheme.colorScheme.primary

    Layout(
        modifier = modifier,
        content = {
            beats.forEachIndexed { index, beat ->
                Box(Modifier.layoutId("ball")) {
                    Ball(
                        index = index,
                        beat = beat,
                        ballSize = ballSize,
                        numbered = numbered,
                        strike = strikes[index],
                        onClick = { onBallClicked(index, beat) },
                        onSetBeat = { target ->
                            if (onSetBeat != null) {
                                onSetBeat(index, target)
                            } else {
                                var current = beat
                                repeat(beat.clicksTo(target)) {
                                    onBallClicked(index, current)
                                    current = current.next()
                                }
                            }
                        },
                    )
                }
            }
            Spacer(
                modifier = Modifier
                    .layoutId("indicator")
                    .size(maxOf(indicatorSize, minimumTouchTargetSize))
                    .graphicsLayer { alpha = indicatorAlpha * arrival.value }
                    .border(CircleWeight, primaryColor, CircleShape)
            )
        }
    ) { measurables, constraints ->
        val indicatorMeasurable = measurables.first { it.layoutId == "indicator" }
        val ballMeasurables = measurables.filter { it.layoutId == "ball" }

        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val ballPlaceables = ballMeasurables.map { it.measure(looseConstraints) }
        val indicatorPlaceable = indicatorMeasurable.measure(looseConstraints)

        if (ballPlaceables.isEmpty()) return@Layout layout(0, 0) {}

        val ballW = ballPlaceables.first().width
        val ballH = ballPlaceables.first().height
        val indW = indicatorPlaceable.width
        val indH = indicatorPlaceable.height
        val availableWidth = constraints.maxWidth
        val beatCount = ballPlaceables.size
        val perRow = (availableWidth / ballW.coerceAtLeast(1)).coerceIn(1, beatCount)
        val rows = beatRowSizes(beats, perRow)
        val rowCount = rows.size
        val largestRow = rows.max()
        val freeSpace = (availableWidth - largestRow * ballW).coerceAtLeast(0)
        val inset = if (beatCount > 5) minOf(spacingSmall.roundToPx(), freeSpace / 2) else 0
        val spacingPx = minOf(arrangementSpacing.toPx(), (freeSpace - inset * 2).toFloat() / (largestRow - 1).coerceAtLeast(1))

        val cellOffsetX = (indW - ballW) / 2
        val cellOffsetY = (indH - ballH) / 2

        val rowSpacingPx = minOf(arrangementSpacing.roundToPx(), spacingSmall.roundToPx())
        val rowHeight = indH
        val totalHeight = rowHeight * rowCount + rowSpacingPx * (rowCount - 1).coerceAtLeast(0)

        data class BallPos(val x: Int, val y: Int)
        val positions = mutableListOf<BallPos>()

        for ((row, countInRow) in rows.withIndex()) {
            val rowContentWidth = ballW * countInRow + spacingPx * (countInRow - 1)
            val rowStartX = (availableWidth - rowContentWidth) / 2f
            val rowY = row * (rowHeight + rowSpacingPx)

            for (col in 0 until countInRow) {
                val x = (rowStartX + col * (ballW + spacingPx)).roundToInt()
                positions.add(BallPos(x, rowY + cellOffsetY))
            }
        }

        layout(availableWidth, totalHeight) {
            val animIdx = indicatorIndex.value.coerceIn(0f, (ballPlaceables.size - 1).toFloat())
            val fromIdx = animIdx.toInt().coerceIn(positions.indices)
            val toIdx = (fromIdx + 1).coerceIn(positions.indices)
            val fraction = animIdx - fromIdx

            val fromPos = positions[fromIdx]
            val toPos = positions[toIdx]
            val indX = (fromPos.x + (toPos.x - fromPos.x) * fraction - cellOffsetX).toInt()
            val indY = (fromPos.y + (toPos.y - fromPos.y) * fraction - cellOffsetY).toInt()
            indicatorPlaceable.placeRelative(x = indX, y = indY)

            ballPlaceables.forEachIndexed { index, placeable ->
                val pos = positions[index]
                placeable.placeRelative(x = pos.x, y = pos.y)
            }
        }
    }
}

@Composable
internal fun beatLabel(beat: Beat): String = when (beat) {
    Beat.HIGH -> stringResource(Res.string.main_beat_accented)
    Beat.LOW -> stringResource(Res.string.main_beat_normal)
    Beat.MUTE -> stringResource(Res.string.main_beat_muted)
}

@Composable
private fun Ball(
    index: Int,
    beat: Beat,
    ballSize: Dp = BallSize,
    numbered: Boolean,
    strike: Animatable<Float, AnimationVector1D>,
    onClick: () -> Unit,
    onSetBeat: (Beat) -> Unit,
) {
    val primaryColor = MaterialTheme.colorScheme.primary

    val color by animateColorAsState(
        targetValue = when (beat) {
            Beat.HIGH -> MaterialTheme.colorScheme.primary
            Beat.LOW -> beatRestColor()
            Beat.MUTE -> Color.Transparent
        },
        animationSpec = AppAnimations.standard(),
        label = "ballColor"
    )

    val outlineAlpha by animateFloatAsState(
        targetValue = if (beat == Beat.MUTE) 1f else 0f,
        animationSpec = AppAnimations.Standard,
        label = "ballOutlineAlpha"
    )
    val outlineColor = MaterialTheme.colorScheme.onSurfaceVariant

    val interactionSource = remember { MutableInteractionSource() }
    val haptics = rememberAppHaptics()
    val beatLabels = Beat.entries.associateWith { beatLabel(it) }
    val beatDescription = beatLabels.getValue(beat)
    val changeLabel = stringResource(Res.string.main_beat_change_to, beatLabels.getValue(beat.next()))
    val beatName = stringResource(Res.string.main_beat_number, index + 1)
    val setActions = Beat.entries.filter { it != beat }.map { target ->
        target to stringResource(Res.string.main_beat_set_to, index + 1, beatLabels.getValue(target))
    }

    Box(
        modifier = Modifier
            .size(maxOf(ballSize, minimumTouchTargetSize))
            .pressScale(interactionSource, PressedScaleControl)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClickLabel = changeLabel,
            ) {
                haptics.select()
                onClick()
            }
            .semantics {
                contentDescription = beatName
                stateDescription = beatDescription
                role = Role.Button
                customActions = setActions.map { (target, actionLabel) ->
                    CustomAccessibilityAction(actionLabel) {
                        onSetBeat(target)
                        true
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(ballSize)
                .graphicsLayer {
                    scaleX = strike.value
                    scaleY = strike.value
                }
                .padding(2.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.5.dp, outlineColor.copy(alpha = outlineAlpha * 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (beat == Beat.MUTE) {
                Icon(Lucide.X, null, tint = outlineColor, modifier = Modifier.size(ballSize / 2))
            } else if (numbered) {
                Text(
                    text = (index + 1).toString(),
                    color = if (beat == Beat.HIGH) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, lineHeight = 1.em),
                    modifier = Modifier.padding(3.dp).clearAndSetSemantics {},
                    maxLines = 1,
                    autoSize = controlTextAutoSize(16.sp),
                )
            }
        }
    }
}

@Composable
fun OutlinedCircle(color: Color, size: Dp = CircleSize) {
    Spacer(
        modifier = Modifier
            .size(size)
            .border(CircleWeight, color, CircleShape)
    )
}

@Preview
@Composable
private fun MetronomeBallsPreview() {
    MaterialTheme { MetronomeBalls(1, listOf(Beat.HIGH, Beat.LOW, Beat.MUTE, Beat.LOW), true, AppAnimations.Standard, onBallClicked = { _, _ -> }) }
}

@Composable
internal fun beatRestColor(): Color {
    val colors = MaterialTheme.colorScheme
    return remember(colors.primaryContainer, colors.primary, colors.surface) {
        val base = colors.primaryContainer.compositeOver(colors.surface)
        val surfaceLuminance = colors.surface.luminance()
        fun contrast(color: Color): Float {
            val a = color.luminance()
            return (maxOf(a, surfaceLuminance) + 0.05f) / (minOf(a, surfaceLuminance) + 0.05f)
        }
        var step = 0f
        var candidate = base
        while (contrast(candidate) < MinimumRestBeatContrast && step < 1f) {
            step += 0.05f
            candidate = lerp(base, colors.primary, step)
        }
        candidate
    }
}

private const val MinimumRestBeatContrast = 1.25f
