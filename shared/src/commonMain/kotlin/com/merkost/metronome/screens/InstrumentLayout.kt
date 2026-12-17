package com.merkost.metronome.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.merkost.metronome.components.DialFaceRatio
import com.merkost.metronome.components.MainButtonsRow
import com.merkost.metronome.components.MainShortcuts
import com.merkost.metronome.components.MetronomeBalls
import com.merkost.metronome.components.TempoControl
import com.merkost.metronome.components.preferredDialWidth
import com.merkost.metronome.components.sliderControlsHeight
import com.merkost.metronome.components.tempoButtonSize
import com.merkost.metronome.model.ClickSound
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.model.StopWatchState
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.horizontalPadding
import com.merkost.metronome.ui.maxContentWidth
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.spacingLarge
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import org.jetbrains.compose.ui.tooling.preview.Preview
import kotlin.math.roundToInt

private enum class InstrumentPart { Beats, Tempo, Shortcuts }

internal val instrumentHeaderHeight = minimumTouchTargetSize + spacingSmall * 2

@Composable
internal fun InstrumentLayout(
    beats: @Composable () -> Unit,
    tempo: @Composable () -> Unit,
    shortcuts: @Composable (availableHeight: Dp) -> Unit,
    transport: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    topBar: (@Composable () -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val availableHeight = if (topBar == null) maxHeight else maxHeight - instrumentHeaderHeight
        val wide = maxWidth >= 560.dp && (availableHeight < 540.dp || maxWidth >= 800.dp)
        val limit = if (wide) maxContentWidth * 2 else maxContentWidth
        val contentWidth = minOf(maxWidth, limit)
        Column(Modifier.width(contentWidth).fillMaxHeight()) {
            topBar?.invoke()
            if (wide) {
                val controlsWidth = (minimumTouchTargetSize * 7 + spacingSmall * 2).coerceIn(contentWidth / 2, contentWidth * 0.6f)
                Row(
                    Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.weight(1f).fillMaxHeight().padding(horizontal = horizontalPadding, vertical = spacingSmall),
                        contentAlignment = Alignment.Center,
                    ) { tempo() }
                    VerticalDivider(Modifier.fillMaxHeight(0.8f))
                    Column(Modifier.width(controlsWidth).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                        MainScrollableContent(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                            beats()
                            shortcuts(Dp.Infinity)
                        }
                        transport()
                    }
                }
            } else {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val viewport = constraints.maxHeight
                    SubcomposeLayout(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { bounds ->
                        val width = bounds.maxWidth
                        val loose = Constraints(maxWidth = width)
                        val regularGap = spacingSmall.roundToPx()
                        val dialWidth = (width - horizontalPadding.roundToPx() * 2).coerceAtLeast(1)
                        val button = tempoButtonSize(dialWidth.toDp()).roundToPx()
                        val preferredHeight = (preferredDialWidth.toPx() * DialFaceRatio).roundToInt() + button
                        val minimumHeight = sliderControlsHeight.roundToPx() + button
                        val rhythm = subcompose(InstrumentPart.Beats) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { beats() }
                        }.single().measure(loose)
                        val tempoPanel = subcompose(InstrumentPart.Tempo) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { tempo() }
                        }.single()
                        val available = viewport - rhythm.height
                        val maxToolsHeight = (available - regularGap * 4 - preferredHeight).coerceAtLeast(0).toDp()
                        val tools = subcompose(InstrumentPart.Shortcuts) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { shortcuts(maxToolsHeight) }
                        }.single().measure(loose)
                        val room = available - tools.height
                        val gap = if (room < preferredHeight + regularGap * 4) (spacingSmall / 2).roundToPx() else regularGap
                        val height = (room - gap * 4).coerceAtLeast(minimumHeight)
                        val instrument = tempoPanel.measure(Constraints.fixed(dialWidth, height))
                        val total = rhythm.height + instrument.height + tools.height + gap * 4
                        val endSpace = if (total > viewport) spacingLarge.roundToPx() - gap else 0
                        layout(width, total + endSpace) {
                            rhythm.placeRelative(0, gap)
                            instrument.placeRelative((width - instrument.width) / 2, gap * 2 + rhythm.height)
                            tools.placeRelative(0, total - gap - tools.height)
                        }
                    }
                }
                transport()
            }
        }
    }
}

@Composable
internal fun MainScrollableContent(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier) {
        val compact = maxHeight < 330.dp
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(vertical = if (compact) spacingSmall else spacingLarge),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) spacingMedium else spacingLarge, Alignment.CenterVertically),
            content = content,
        )
    }
}

@Preview
@Composable
private fun InstrumentLayoutPreview() {
    MaterialTheme {
        val state = MetronomeState(rhythm = 116)
        InstrumentLayout(
            beats = { MetronomeBalls(0, state.beats, false, AppAnimations.standard(), onBallClicked = { _, _ -> }) },
            tempo = { TempoControl(state, 0, false, true, {}, {}, {}, Modifier.fillMaxSize()) },
            shortcuts = { MainShortcuts(ClickSound.WOOD, {}, {}, Modifier.padding(horizontal = horizontalPadding), it) },
            transport = { MainButtonsRow(Modifier.padding(horizontal = horizontalPadding), false, StopWatchState(), null, 0L, onPlayPause = {}, onTempoTap = {}, onTimerClick = {}) },
            modifier = Modifier.size(360.dp, 520.dp),
        )
    }
}

@Preview
@Composable
private fun MainScrollableContentPreview() {
    MaterialTheme { MainScrollableContent(Modifier.size(360.dp, 320.dp)) { MainShortcuts(ClickSound.WOOD, {}, {}) } }
}
