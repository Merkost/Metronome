package com.merkost.metronome.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Minus
import com.composables.icons.lucide.Plus
import com.merkost.metronome.model.MAX_BPM
import com.merkost.metronome.model.MIN_BPM
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.TEMPO_RANGE
import com.merkost.metronome.model.TEMPO_STEPS
import com.merkost.metronome.model.TempoDialScale
import com.merkost.metronome.model.asString
import com.merkost.metronome.model.countInWord
import com.merkost.metronome.ui.cornerRadiusMedium
import com.merkost.metronome.ui.defaultIconButtonSize
import com.merkost.metronome.ui.isAppMotionReduced
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.pressableSurface
import com.merkost.metronome.ui.rememberAppHaptics
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.tempoDisplaySize
import com.merkost.metronome.ui.theme.controlTextAutoSize
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.main_click_resting
import metronome.shared.generated.resources.main_exact_tempo_description
import metronome.shared.generated.resources.main_hint_faster
import metronome.shared.generated.resources.main_hint_slower
import metronome.shared.generated.resources.main_listen
import metronome.shared.generated.resources.main_tempo_label
import metronome.shared.generated.resources.main_tempo_slider_description
import metronome.shared.generated.resources.tempo_dial
import metronome.shared.generated.resources.tempo_down_one
import metronome.shared.generated.resources.tempo_options
import metronome.shared.generated.resources.tempo_up_one
import metronome.shared.generated.resources.tempo_with_caption
import metronome.shared.generated.resources.trainer_bpm
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal val preferredDialWidth = 216.dp
internal val sliderControlsHeight = (minimumTouchTargetSize + spacingSmall) * 2

internal fun tempoButtonSize(width: Dp): Dp = (width * 0.18f).coerceIn(minimumTouchTargetSize, defaultIconButtonSize)
internal const val DialFaceRatio = 0.75f
private const val CenterRatio = 0.48f
private val edgeInset = 12.dp

@Composable
internal fun TempoControl(
    state: MetronomeState,
    countIn: Int,
    resting: Boolean,
    dial: Boolean,
    onTempoChange: (Float) -> Unit,
    onExactTempo: () -> Unit,
    onOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val caption = when {
        countIn > 0 -> stringResource(Res.string.tempo_with_caption, state.rhythm, state.tempoName)
        resting -> stringResource(Res.string.main_click_resting)
        else -> stringResource(Res.string.trainer_bpm)
    }
    val value = when {
        countIn > 0 -> countInWord(countIn).asString()
        resting -> stringResource(Res.string.main_listen)
        else -> state.rhythm.toString()
    }
    val simple = state.subdivision == Subdivision.QUARTER
    val tempoLabel = if (simple) state.tempoName
    else stringResource(Res.string.main_tempo_label, state.tempoName, stringResource(state.subdivision.labelRes))
    val exact = stringResource(Res.string.main_exact_tempo_description, state.rhythm)
    val options = stringResource(Res.string.tempo_options, tempoLabel)
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val buttonSize = tempoButtonSize(maxWidth)
        val faceWidth = if (dial) minOf(maxWidth, (maxHeight - buttonSize) / DialFaceRatio).coerceAtLeast(1.dp) else maxWidth
        val typeSize = tempoDisplaySize * (faceWidth / 258.dp).coerceIn(0.9f, 1.55f)
        val centerHeight = if (dial) faceWidth * 0.43f
        else minOf(faceWidth * 0.5f, maxHeight - sliderControlsHeight).coerceAtLeast(buttonSize)
        val readout: @Composable (Modifier) -> Unit = { placement ->
            Column(
                placement.height(centerHeight)
                    .clip(RoundedCornerShape(cornerRadiusMedium))
                    .pressableSurface(onClick = onExactTempo, hoverShape = RoundedCornerShape(cornerRadiusMedium))
                    .clearAndSetSemantics {
                        contentDescription = exact
                        if (countIn > 0 || resting) stateDescription = "$value. $caption"
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = value,
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = typeSize,
                        lineHeight = 1.06.em,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    autoSize = TextAutoSize.StepBased(12.sp, typeSize),
                )
                Text(
                    text = caption,
                    modifier = Modifier.fillMaxWidth().heightIn(max = centerHeight * 0.34f),
                    style = MaterialTheme.typography.labelLarge.copy(lineHeight = 1.18.em),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (resting) 2 else 1,
                    textAlign = TextAlign.Center,
                    autoSize = controlTextAutoSize(14.sp),
                )
            }
        }
        val menu: @Composable (Modifier) -> Unit = { placement ->
            Row(
                placement.height(if (dial) buttonSize else minimumTouchTargetSize)
                    .clip(CircleShape)
                    .pressableSurface(onClick = onOptions, hoverShape = CircleShape)
                    .clearAndSetSemantics { contentDescription = options },
                horizontalArrangement = Arrangement.spacedBy(spacingSmall / 2, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (simple || !dial) tempoLabel else "${state.tempoName}\n${stringResource(state.subdivision.labelRes)}",
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleMedium.copy(lineHeight = 1.15.em),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (simple || !dial) 1 else 2,
                    textAlign = TextAlign.Center,
                    autoSize = controlTextAutoSize(18.sp),
                )
                Icon(Lucide.ChevronDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (dial) 0.dp else spacingSmall),
        ) {
            if (dial) {
                Box(Modifier.size(faceWidth, faceWidth * DialFaceRatio), contentAlignment = Alignment.TopCenter) {
                    TempoTrack(state.rhythm, onTempoChange, Modifier.matchParentSize())
                    val textWidth = faceWidth * if (faceWidth >= 275.dp && fontScale <= 1.3f) 0.52f else 0.60f
                    readout(Modifier.offset(y = faceWidth * CenterRatio - centerHeight / 2).width(textWidth))
                }
            } else {
                menu(Modifier.fillMaxWidth())
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacingSmall / 2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MyIconButton(
                    Lucide.Minus, stringResource(Res.string.tempo_down_one),
                    size = buttonSize, hint = stringResource(Res.string.main_hint_slower),
                    enabled = state.rhythm > MIN_BPM,
                    onClick = { onTempoChange(state.rhythm - 1f) },
                )
                if (dial) menu(Modifier.weight(1f)) else readout(Modifier.weight(1f))
                MyIconButton(
                    Lucide.Plus, stringResource(Res.string.tempo_up_one),
                    size = buttonSize, hint = stringResource(Res.string.main_hint_faster),
                    enabled = state.rhythm < MAX_BPM,
                    onClick = { onTempoChange(state.rhythm + 1f) },
                )
            }
            if (!dial) {
                AppSlider(
                    value = state.rhythm.toFloat(),
                    onValueChange = onTempoChange,
                    valueRange = TEMPO_RANGE,
                    steps = TEMPO_STEPS,
                    accessibilityLabel = stringResource(Res.string.main_tempo_slider_description, state.rhythm),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun TempoControlSample(bpm: Int, dial: Boolean, color: Color) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.size(84.dp, 38.dp)) {
        val stroke = 3.dp.toPx()
        val faint = color.copy(alpha = 0.26f)
        val mark = 4.dp.toPx()
        if (dial) {
            val radius = (size.height - mark * 2) / 1.5f
            val origin = Offset(center.x, mark + radius)
            val topLeft = origin - Offset(radius, radius)
            val bounds = Size(radius * 2, radius * 2)
            val style = Stroke(stroke, cap = StrokeCap.Round)
            val angle = TempoDialScale.angle(bpm)
            drawArc(faint, TempoDialScale.START, TempoDialScale.SWEEP, false, topLeft, bounds, style = style)
            drawArc(color, TempoDialScale.START, angle - TempoDialScale.START, false, topLeft, bounds, style = style)
            drawCircle(color, mark, origin + vector(angle) * radius)
        } else {
            val a = Offset(if (rtl) size.width - mark else mark, center.y)
            val b = Offset(size.width - a.x, center.y)
            val fraction = (bpm - MIN_BPM).toFloat() / (MAX_BPM - MIN_BPM)
            val thumb = a + (b - a) * fraction
            drawLine(faint, a, b, stroke, StrokeCap.Round)
            drawLine(color, a, thumb, stroke, StrokeCap.Round)
            drawCircle(color, mark * 1.5f, thumb)
        }
    }
}

@Preview
@Composable
private fun TempoControlSamplePreview() {
    MaterialTheme { TempoControlSample(110, dial = true, MaterialTheme.colorScheme.onSurface) }
}

private fun Offset.directionDegrees(): Float = (atan2(y, x) * 180 / PI).toFloat()

private fun vector(angle: Float): Offset {
    val radians = angle.toDouble() * PI / 180.0
    return Offset(cos(radians).toFloat(), sin(radians).toFloat())
}

@Composable
private fun TempoTrack(bpm: Int, onTempoChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val currentBpm by rememberUpdatedState(bpm)
    val change by rememberUpdatedState(onTempoChange)
    val haptics = rememberAppHaptics()
    val reduced = isAppMotionReduced()
    var dragging by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val animated = remember { Animatable(TempoDialScale.angle(bpm)) }
    LaunchedEffect(bpm, dragging, reduced) {
        val target = TempoDialScale.angle(bpm)
        if (dragging || reduced) animated.snapTo(target)
        else animated.animateTo(target, SpringSpec(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    }
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val surface = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outlineVariant
    val markings = MaterialTheme.colorScheme.onSurfaceVariant
    val label = stringResource(Res.string.tempo_dial)
    val unit = stringResource(Res.string.trainer_bpm)
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        color = markings, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum",
    )
    val measurer = rememberTextMeasurer()
    Spacer(
        modifier
            .semantics {
                contentDescription = label
                stateDescription = "$bpm $unit"
                progressBarRangeInfo = ProgressBarRangeInfo(bpm.toFloat(), TEMPO_RANGE, TEMPO_STEPS)
                setProgress { requested ->
                    if (!requested.isFinite()) return@setProgress false
                    val target = requested.roundToInt().coerceIn(MIN_BPM, MAX_BPM)
                    if (target == bpm) return@setProgress false
                    change(target.toFloat())
                    true
                }
            }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val next = when (event.key) {
                    Key.DirectionRight, Key.DirectionUp -> bpm + 1
                    Key.DirectionLeft, Key.DirectionDown -> bpm - 1
                    Key.MoveHome -> MIN_BPM
                    Key.MoveEnd -> MAX_BPM
                    else -> return@onKeyEvent false
                }
                change(next.coerceIn(MIN_BPM, MAX_BPM).toFloat())
                true
            }
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .pointerHoverIcon(PointerIcon.Hand)
            .pointerInput(haptics) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val center = Offset(size.width / 2f, size.width * CenterRatio)
                    val radius = size.width / 2f - edgeInset.toPx()
                    val press = down.position - center
                    val angle = press.directionDegrees()
                    val distance = press.getDistance()
                    val knob = vector(TempoDialScale.angle(currentBpm)) * radius
                    val onKnob = (press - knob).getDistance() <= 24.dp.toPx()
                    val hit = TempoDialScale.bpmAt(angle)
                    if (!onKnob && (hit == null || distance !in (radius - 36.dp.toPx())..(radius + edgeInset.toPx()))) {
                        return@awaitEachGesture
                    }
                    down.consume()
                    var last = currentBpm
                    val drag = TempoDialScale.Drag(angle, if (onKnob) last else hit ?: last)
                    var moved = false
                    try {
                        while (true) {
                            val pointer = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (pointer.isConsumed) break
                            val offset = pointer.position - center
                            pointer.consume()
                            if ((pointer.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                            if (moved && offset.getDistance() > radius * 0.4f) {
                                dragging = true
                                val next = drag.moveTo(offset.directionDegrees())
                                if (next != last) {
                                    if (next / 5 != last / 5) haptics.tick()
                                    change(next.toFloat())
                                    last = next
                                }
                            }
                            if (!pointer.pressed) {
                                if (!moved && !onKnob && hit != null && hit != last) {
                                    haptics.select()
                                    change(hit.toFloat())
                                }
                                break
                            }
                        }
                    } finally {
                        dragging = false
                    }
                }
            }
            .drawWithCache {
                val origin = Offset(size.width / 2f, size.width * CenterRatio)
                val radius = (size.width / 2f - edgeInset.toPx()).coerceAtLeast(1f)
                val topLeft = origin - Offset(radius, radius)
                val arcSize = Size(radius * 2, radius * 2)
                val track = Stroke((size.width * 0.019f).coerceIn(4.dp.toPx(), 7.dp.toPx()), cap = StrokeCap.Round)
                val outer = radius - 10.dp.toPx()
                val ticks = (MIN_BPM..MAX_BPM step 2).map { tempo ->
                    val direction = vector(TempoDialScale.angle(tempo))
                    val major = tempo % 10 == 0
                    val length = if (major) 10.dp else 5.dp
                    Triple(origin + direction * (outer - length.toPx()), origin + direction * outer, major)
                }
                val labels = if (size.width >= 275.dp.toPx() && fontScale <= 1.3f) {
                    (MIN_BPM..MAX_BPM step 30).map { tempo ->
                        val text = measurer.measure(tempo.toString(), labelStyle, maxLines = 1)
                        val direction = vector(TempoDialScale.angle(tempo))
                        val padding = (kotlin.math.abs(direction.x) * text.size.width + kotlin.math.abs(direction.y) * text.size.height) / 2
                        val anchor = origin + direction * (outer - 15.dp.toPx() - padding)
                        text to (anchor - Offset(text.size.width / 2f, text.size.height / 2f))
                    }
                } else emptyList()
                onDrawBehind {
                    val start = TempoDialScale.START
                    val sweep = TempoDialScale.SWEEP
                    val angle = if (dragging || reduced) TempoDialScale.angle(currentBpm)
                    else animated.value.coerceIn(start, start + sweep)
                    drawArc(outline, start, sweep, false, topLeft, arcSize, style = track)
                    drawArc(primary, start, angle - start, false, topLeft, arcSize, style = track)
                    ticks.forEachIndexed { index, (from, to, major) ->
                        val active = TempoDialScale.angle(MIN_BPM + index * 2) <= angle
                        val color = if (active) primary else markings
                        val opacity = if (major) 0.9f else if (active) 0.55f else 0.32f
                        drawLine(color.copy(alpha = opacity), from, to, if (major) 1.7.dp.toPx() else 1.dp.toPx(), StrokeCap.Round)
                    }
                    labels.forEach { (text, position) -> drawText(text, topLeft = position) }
                    val thumb = origin + vector(angle) * radius
                    if (focused) {
                        drawCircle(surface, 18.dp.toPx(), thumb)
                        drawCircle(primary, 16.dp.toPx(), thumb)
                    }
                    drawCircle(surface, 12.dp.toPx(), thumb)
                    drawCircle(primary, if (dragging) 11.dp.toPx() else 9.dp.toPx(), thumb)
                    drawCircle(onPrimary, 3.dp.toPx(), thumb)
                }
            },
    )
}

@Preview
@Composable
private fun TempoDialPreview() {
    MaterialTheme {
        TempoControl(MetronomeState(rhythm = 116), 0, false, true, {}, {}, {}, Modifier.width(340.dp))
    }
}

@Preview
@Composable
private fun TempoTrackPreview() {
    MaterialTheme { TempoTrack(90, {}, Modifier.size(320.dp, 240.dp)) }
}
