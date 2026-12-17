package com.merkost.metronome.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Headphones
import com.composables.icons.lucide.ListMusic
import com.composables.icons.lucide.Lucide
import com.merkost.metronome.model.ClickSound
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.pressableSurface
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.theme.controlTextAutoSize
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.main_shortcut_practice
import metronome.shared.generated.resources.main_shortcut_practice_caption
import metronome.shared.generated.resources.main_shortcut_sound
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import kotlin.math.ceil

private val ShortcutIconSize = 20.dp
private val ShortcutTextGap = spacingSmall / 4
private val ShortcutHorizontalPadding = spacingSmall * 1.5f
private val ShortcutVerticalPadding = spacingSmall

private data class ShortcutMetrics(val titleStyle: TextStyle, val titleHeight: Dp, val captionHeight: Dp, val height: Dp, val iconsAbove: Boolean, val iconBesideTitle: Boolean, val titleLine: Dp)

@Composable
internal fun MainShortcuts(
    selectedSound: ClickSound,
    onPractice: () -> Unit,
    onSound: () -> Unit,
    modifier: Modifier = Modifier,
    availableHeight: Dp = Dp.Infinity,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val titleStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    val captionStyle = MaterialTheme.typography.bodySmall
    val practiceTitle = stringResource(Res.string.main_shortcut_practice)
    val soundTitle = stringResource(Res.string.main_shortcut_sound)
    val practiceCaption = stringResource(Res.string.main_shortcut_practice_caption)
    val soundNames = ClickSound.entries.map { stringResource(it.nameRes) }
    val selectedSoundName = stringResource(selectedSound.nameRes)
    val captions = remember(practiceCaption, soundNames) { listOf(practiceCaption) + soundNames }
    val titleWidth = remember(measurer, density, titleStyle, practiceTitle, soundTitle) {
        with(density) { listOf(practiceTitle, soundTitle).maxOf { measurer.measure(it, style = titleStyle).size.width }.toDp() }
    }
    val captionWidth = remember(measurer, density, captionStyle, captions) {
        val widest = captions.maxOf { measurer.measure(AnnotatedString(it), captionStyle).multiParagraph.intrinsics.minIntrinsicWidth }
        with(density) { ceil(widest).toInt().toDp() }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val minimum = maxOf(titleWidth, captionWidth)
        val halfWidth = (maxWidth - spacingSmall) / 2
        val sideBySide = halfWidth >= minimum + ShortcutHorizontalPadding * 2
        val cardWidth = if (sideBySide) halfWidth else maxWidth
        val horizontalExtras = ShortcutIconSize + spacingSmall
        val iconsAbove = sideBySide && cardWidth < minimum + ShortcutHorizontalPadding * 2 + horizontalExtras
        val textWidth = with(density) { (cardWidth - ShortcutHorizontalPadding * 2 - if (iconsAbove) 0.dp else horizontalExtras).toPx().toInt().coerceAtLeast(1) }
        val metrics = remember(measurer, density, titleStyle, captionStyle, textWidth, iconsAbove, practiceTitle, soundTitle, captions) {
            val constraints = Constraints(maxWidth = textWidth)
            val titleHeight = with(density) { listOf(practiceTitle, soundTitle).maxOf { measurer.measure(AnnotatedString(it), titleStyle, constraints = constraints).size.height }.toDp() }
            val captionHeight = with(density) { captions.maxOf { measurer.measure(AnnotatedString(it), captionStyle, constraints = constraints).size.height }.toDp() }
            val singleTitle = with(density) { measurer.measure(AnnotatedString(practiceTitle), titleStyle).size.height.toDp() }
            val singleCaption = with(density) { measurer.measure(AnnotatedString(practiceCaption), captionStyle).size.height.toDp() }
            val textHeight = titleHeight + ShortcutTextGap + captionHeight
            val contentHeight = if (iconsAbove) ShortcutIconSize + spacingSmall + textHeight else maxOf(ShortcutIconSize, textHeight)
            val wrapped = titleHeight > singleTitle + 1.dp || captionHeight > singleCaption + 1.dp
            ShortcutMetrics(titleStyle, titleHeight, captionHeight, maxOf(minimumTouchTargetSize, contentHeight + ShortcutVerticalPadding * 2), iconsAbove, wrapped, singleTitle)
        }
        val fullHeight = if (sideBySide) metrics.height else metrics.height * 2 + spacingSmall
        if (fullHeight > availableHeight) {
            val showIcons = halfWidth >= titleWidth + spacingSmall * 2 + horizontalExtras
            val textRoom = halfWidth - spacingSmall * 2 - if (showIcons) horizontalExtras else 0.dp
            val scale = (textRoom / titleWidth).coerceIn(0f, 1f)
            val sizing = controlTextAutoSize((titleStyle.fontSize.value * scale).coerceAtLeast(8f).sp)
            Row(Modifier.fillMaxWidth().height(minimumTouchTargetSize), horizontalArrangement = Arrangement.spacedBy(spacingSmall)) {
                CompactShortcut(practiceTitle, practiceCaption, Lucide.ListMusic.takeIf { showIcons }, sizing, onPractice, Modifier.weight(1f))
                CompactShortcut(soundTitle, selectedSoundName, Lucide.Headphones.takeIf { showIcons }, sizing, onSound, Modifier.weight(1f))
            }
        } else if (sideBySide) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacingSmall)) {
                MainShortcut(Lucide.ListMusic, practiceTitle, practiceCaption, onPractice, metrics, Modifier.weight(1f))
                MainShortcut(Lucide.Headphones, soundTitle, selectedSoundName, onSound, metrics, Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                MainShortcut(Lucide.ListMusic, practiceTitle, practiceCaption, onPractice, metrics, Modifier.fillMaxWidth())
                MainShortcut(Lucide.Headphones, soundTitle, selectedSoundName, onSound, metrics, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun CompactShortcut(
    title: String,
    detail: String,
    icon: ImageVector?,
    sizing: TextAutoSize,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(cornerRadiusLarge)
    Row(
        modifier.fillMaxHeight()
            .clip(shape).background(MaterialTheme.colorScheme.surfaceContainerLow)
            .semantics { stateDescription = detail }
            .pressableSurface(onClick, hoverShape = shape)
            .padding(horizontal = spacingSmall, vertical = spacingSmall / 2),
        horizontalArrangement = Arrangement.spacedBy(spacingSmall, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(ShortcutIconSize))
        Text(
            title,
            style = MaterialTheme.typography.labelLarge.copy(lineHeight = 1.2.em),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            autoSize = sizing,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Preview
@Composable
private fun CompactShortcutPreview() {
    MaterialTheme { MainShortcuts(ClickSound.WOOD, {}, {}, availableHeight = minimumTouchTargetSize) }
}

@Composable
private fun MainShortcut(icon: ImageVector, title: String, caption: String, onClick: () -> Unit, metrics: ShortcutMetrics, modifier: Modifier = Modifier) {
    val container = modifier.height(metrics.height).clip(RoundedCornerShape(cornerRadiusLarge))
        .background(MaterialTheme.colorScheme.surfaceContainerLow).pressableSurface(onClick)
        .padding(horizontal = ShortcutHorizontalPadding, vertical = ShortcutVerticalPadding)
    if (metrics.iconsAbove) {
        Column(container, verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(ShortcutIconSize))
            ShortcutText(title, caption, metrics)
        }
    } else {
        val iconOffset = if (metrics.iconBesideTitle) ((metrics.titleLine - ShortcutIconSize) / 2).coerceAtLeast(0.dp) else 0.dp
        Row(container, verticalAlignment = if (metrics.iconBesideTitle) Alignment.Top else Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacingSmall)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = iconOffset).size(ShortcutIconSize))
            ShortcutText(title, caption, metrics, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ShortcutText(title: String, caption: String, metrics: ShortcutMetrics, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ShortcutTextGap)) {
        Text(title, modifier = Modifier.fillMaxWidth().height(metrics.titleHeight), style = metrics.titleStyle, color = MaterialTheme.colorScheme.onSurface)
        AnimatedContent(caption, modifier = Modifier.fillMaxWidth().height(metrics.captionHeight), transitionSpec = { AppAnimations.fadeThroughFixedSize }, contentAlignment = Alignment.TopStart, label = "mainShortcutCaption") { text ->
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Preview
@Composable
private fun MainShortcutsPreview() {
    MaterialTheme { MainShortcuts(ClickSound.WOOD, {}, {}) }
}

@Preview
@Composable
private fun MainShortcutPreview() {
    MaterialTheme { MainShortcuts(ClickSound.STUDIO, {}, {}) }
}

@Preview
@Composable
private fun ShortcutTextPreview() {
    MaterialTheme { MainShortcuts(ClickSound.CLICK, {}, {}) }
}
