package com.merkost.metronome.ui

import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.app_name
import metronome.shared.generated.resources.practice_sets
import metronome.shared.generated.resources.settings
import metronome.shared.generated.resources.shell_destination_hint
import metronome.shared.generated.resources.shell_keyboard_hint
import metronome.shared.generated.resources.shell_presets
import metronome.shared.generated.resources.shell_sets
import metronome.shared.generated.resources.shell_tempo
import org.jetbrains.compose.resources.stringResource
import com.merkost.metronome.components.HintTooltip
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Bookmark
import com.composables.icons.lucide.Layers
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Timer
import com.merkost.metronome.components.MetronomeMark
import com.merkost.metronome.navigation.AppPresentation
import com.merkost.metronome.navigation.LocalAppViewportSize
import com.merkost.metronome.navigation.LocalWindowTitleInset
import com.merkost.metronome.navigation.MainDestination
import com.merkost.metronome.navigation.usesDesktopSidebar
import com.merkost.metronome.ui.theme.readableThemeColor
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private data class DesktopDestination(
    val destination: MainDestination,
    val label: StringResource,
    val compactLabel: StringResource,
    val icon: ImageVector,
    val shortcut: String,
)

private val desktopDestinations = listOf(
    DesktopDestination(MainDestination.Main, Res.string.app_name, Res.string.shell_tempo, Lucide.Timer, "⌘1"),
    DesktopDestination(MainDestination.PracticePresets, Res.string.shell_presets, Res.string.shell_presets, Lucide.Bookmark, "⌘2"),
    DesktopDestination(MainDestination.PracticeSets, Res.string.practice_sets, Res.string.shell_sets, Lucide.Layers, "⌘3"),
    DesktopDestination(MainDestination.Settings, Res.string.settings, Res.string.settings, Lucide.Settings, "⌘,"),
)

@Composable
fun DesktopAppShell(
    selectedDestination: MainDestination,
    onNavigate: (MainDestination) -> Unit,
    playing: Boolean = false,
    content: @Composable () -> Unit,
) {
    val titleInset = LocalWindowTitleInset.current
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        val wide = usesDesktopSidebar(AppPresentation.Desktop, maxWidth.value)
        CompositionLocalProvider(LocalAppViewportSize provides DpSize(maxWidth, maxHeight)) {
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.width(200.dp).fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(top = titleInset)
                            .padding(horizontal = horizontalPadding, vertical = spacingMedium),
                        verticalArrangement = Arrangement.spacedBy(spacingSmall),
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = spacingMedium),
                            horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MetronomeMark(Modifier.size(28.dp), MaterialTheme.colorScheme.onSurface, swinging = playing)
                            if (LocalDensity.current.fontScale <= 1.4f) {
                                Text("Metronome", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).selectableGroup(), verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                            desktopDestinations.forEach { item ->
                                DesktopNavigationItem(
                                    item = item,
                                    selected = selectedDestination == item.destination,
                                    compact = false,
                                    onClick = { onNavigate(item.destination) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (selectedDestination == MainDestination.Main) {
                            Text(
                                stringResource(Res.string.shell_keyboard_hint),
                                modifier = Modifier.padding(top = spacingLarge, bottom = spacingSmall),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    VerticalDivider(Modifier.fillMaxHeight(), color = MaterialTheme.colorScheme.outlineVariant)
                    Box(Modifier.weight(1f).fillMaxHeight()) { content() }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(top = titleInset)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().selectableGroup()
                            .padding(horizontal = spacingSmall, vertical = spacingSmall),
                        horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                    ) {
                        desktopDestinations.forEach { item ->
                            DesktopNavigationItem(
                                item = item,
                                selected = selectedDestination == item.destination,
                                compact = true,
                                onClick = { onNavigate(item.destination) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(Modifier.fillMaxWidth().weight(1f)) { content() }
                }
            }
        }
    }
}

@Composable
private fun DesktopNavigationItem(
    item: DesktopDestination,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(item.label)
    val interactionSource = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    val background by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0f)
        },
        animationSpec = AppAnimations.standard(),
        label = "desktopNavigationBackground",
    )
    val foreground = readableThemeColor(
        foreground = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        background = background.compositeOver(if (compact) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow),
        first = MaterialTheme.colorScheme.onSurface,
        second = MaterialTheme.colorScheme.inverseOnSurface,
    )
    val shape = RoundedCornerShape(cornerRadiusMedium)
    val container = Modifier.fillMaxWidth().clip(shape).background(background)
        .hoverTint(interactionSource, shape, enabled = !selected)
        .then(if (focused) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
        .onFocusVisibleChanged { focused = it }
        .selectable(selected = selected, role = Role.Tab, interactionSource = interactionSource, indication = null, onClick = onClick)
        .semantics { contentDescription = label }
        .heightIn(min = minimumTouchTargetSize)
    HintTooltip(stringResource(Res.string.shell_destination_hint, label, item.shortcut), modifier = modifier) {
    if (compact) {
        Column(
            modifier = container.padding(horizontal = spacingSmall / 2, vertical = spacingSmall),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacingSmall / 2),
        ) {
            Icon(item.icon, null, tint = foreground, modifier = Modifier.size(20.dp))
            Text(stringResource(item.compactLabel), color = foreground, style = MaterialTheme.typography.labelMedium, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
        }
    } else {
        Row(
            modifier = container.padding(horizontal = spacingSmall),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacingSmall),
        ) {
            Icon(item.icon, null, tint = foreground, modifier = Modifier.size(20.dp))
            Text(label, color = foreground, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
        }
    }
    }
}

@Preview(widthDp = 1000, heightDp = 720)
@Composable
private fun DesktopAppShellWidePreview() {
    MaterialTheme { DesktopAppShell(MainDestination.Main, {}) { Box(Modifier.fillMaxSize(), Alignment.Center) { Text("80 BPM") } } }
}

@Preview(widthDp = 520, heightDp = 720)
@Composable
private fun DesktopAppShellCompactPreview() {
    MaterialTheme { DesktopAppShell(MainDestination.Settings, {}) { Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Settings") } } }
}
