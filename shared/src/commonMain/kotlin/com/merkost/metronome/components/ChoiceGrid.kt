package com.merkost.metronome.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.cornerRadiusMedium
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.pressableSurface
import com.merkost.metronome.ui.rememberAppHaptics
import com.merkost.metronome.ui.spacingSmall
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun ChoiceGrid(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    maxColumns: Int = labels.size,
    description: (@Composable (Int) -> String)? = null,
    symbol: (@Composable (Int, Color) -> Unit)? = null,
) {
    if (labels.isEmpty()) return
    val haptics = rememberAppHaptics()
    val textStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, textDirection = TextDirection.ContentOrLtr)
    val shape = RoundedCornerShape(cornerRadiusMedium)
    ControlGrid(labels, textStyle, modifier.selectableGroup(), maxColumns) { index, cell ->
        val chosen = index == selectedIndex
        val spokenLabel = description?.invoke(index)
        val background by animateColorAsState(
            if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
            AppAnimations.standard(), label = "choiceBackground",
        )
        val foreground by animateColorAsState(
            if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            AppAnimations.standard(), label = "choiceForeground",
        )
        Surface(
            shape = shape,
            color = background,
            modifier = cell.clip(shape).semantics {
                selected = chosen
                if (spokenLabel != null) contentDescription = spokenLabel
            }
                .pressableSurface(
                    role = Role.RadioButton,
                    hoverShape = shape,
                    onClick = {
                        haptics.select()
                        onSelect(index)
                    },
                ),
        ) {
            Column(
                Modifier.heightIn(min = minimumTouchTargetSize).padding(spacingSmall)
                    .then(if (spokenLabel == null) Modifier else Modifier.clearAndSetSemantics {}),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacingSmall / 2, Alignment.CenterVertically),
            ) {
                symbol?.invoke(index, foreground)
                Text(labels[index], style = textStyle, color = foreground, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
internal fun ControlGrid(
    labels: List<String>,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    maxColumns: Int = labels.size,
    reverseWhenStacked: Boolean = false,
    content: @Composable (Int, Modifier) -> Unit,
) {
    if (labels.isEmpty()) return
    val measurer = rememberTextMeasurer()
    val longest = labels.maxOf { measurer.measure(it, style = textStyle).size.width }
    val minimum = maxOf(minimumTouchTargetSize, with(LocalDensity.current) { longest.toDp() } + spacingSmall * 2)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = (minOf(maxColumns, labels.size) downTo 2).firstOrNull { count ->
            labels.size % count == 0 && minimum * count + spacingSmall / 2 * (count - 1) <= maxWidth
        } ?: 1
        val gap = if (columns == 1 || minimum * columns + spacingSmall * (columns - 1) <= maxWidth) spacingSmall else spacingSmall / 2
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            val order = if (reverseWhenStacked && columns == 1) labels.indices.reversed() else labels.indices
            order.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { index -> content(index, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Preview
@Composable
private fun ControlGridPreview() {
    MaterialTheme {
        val labels = listOf("−5", "÷2", "×2", "+5")
        ControlGrid(labels, MaterialTheme.typography.labelLarge) { index, cell ->
            Text(labels[index], modifier = cell, textAlign = TextAlign.Center)
        }
    }
}

@Preview
@Composable
private fun ChoiceGridPreview() {
    MaterialTheme { ChoiceGrid(listOf("2/4", "3/4", "4/4", "5/4", "6/8", "7/8"), 2, {}) }
}
