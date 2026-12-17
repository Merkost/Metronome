package com.merkost.metronome.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Bookmark
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Headphones
import com.composables.icons.lucide.ListMusic
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import com.merkost.metronome.components.AppIconButton
import com.merkost.metronome.components.MetronomeMark
import com.merkost.metronome.components.PillChip
import com.merkost.metronome.ui.horizontalPadding
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.theme.controlTextAutoSize
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.app_name
import metronome.shared.generated.resources.hub_presets
import metronome.shared.generated.resources.main_open_rhythm
import metronome.shared.generated.resources.main_shortcut_practice
import metronome.shared.generated.resources.main_shortcut_sound
import metronome.shared.generated.resources.settings
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun InstrumentHeader(
    sessionName: String?,
    meter: String,
    desktop: Boolean,
    toolsInHeader: Boolean,
    onRhythm: () -> Unit,
    onPractice: () -> Unit,
    onSound: () -> Unit,
    onPresets: () -> Unit,
    onSettings: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = instrumentHeaderHeight)
            .padding(start = horizontalPadding, end = if (desktop && !toolsInHeader) horizontalPadding else spacingSmall / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (desktop) {
            Spacer(Modifier.weight(1f))
        } else {
            BoxWithConstraints(Modifier.weight(1f).padding(end = spacingSmall)) {
                val title = sessionName ?: stringResource(Res.string.app_name)
                val style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, lineHeight = 1.2.em)
                val labelWidth = rememberTextMeasurer().measure(title, style = style.copy(fontSize = 12.sp)).size.width
                val markOnly = sessionName == null && constraints.maxWidth < labelWidth
                val withMark = !toolsInHeader && constraints.maxWidth >= labelWidth + with(LocalDensity.current) { (28.dp + spacingSmall).roundToPx() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                    modifier = Modifier.heightIn(max = instrumentHeaderHeight),
                ) {
                    if (markOnly || withMark) {
                        MetronomeMark(
                            Modifier.size(28.dp).semantics {
                                if (markOnly) {
                                    contentDescription = title
                                    heading()
                                }
                            },
                            MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (!markOnly) {
                        Text(
                            title,
                            style = style,
                            modifier = Modifier.semantics { heading() },
                            maxLines = if (sessionName == null) 1 else 2,
                            overflow = if (sessionName == null) TextOverflow.Clip else TextOverflow.Ellipsis,
                            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = if (sessionName == null) 22.sp else 16.sp),
                        )
                    }
                }
            }
        }
        PillChip(onClick = onRhythm, showDropdownIcon = false) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    meter,
                    style = MaterialTheme.typography.labelLarge.copy(lineHeight = 1.2.em),
                    modifier = Modifier.heightIn(max = minimumTouchTargetSize),
                    maxLines = 1,
                    autoSize = controlTextAutoSize(MaterialTheme.typography.labelLarge.fontSize),
                )
                Icon(Lucide.ChevronDown, contentDescription = stringResource(Res.string.main_open_rhythm), modifier = Modifier.size(16.dp))
            }
        }
        if (toolsInHeader) {
            AppIconButton(onClick = onPractice) {
                Icon(Lucide.ListMusic, stringResource(Res.string.main_shortcut_practice))
            }
            AppIconButton(onClick = onSound) {
                Icon(Lucide.Headphones, stringResource(Res.string.main_shortcut_sound))
            }
        } else if (!desktop) {
            AppIconButton(onClick = onPresets) {
                Icon(Lucide.Bookmark, stringResource(Res.string.hub_presets))
            }
        }
        if (!desktop) {
            AppIconButton(onClick = onSettings) {
                Icon(Lucide.Settings, stringResource(Res.string.settings))
            }
        }
    }
}

@Preview
@Composable
private fun InstrumentHeaderPreview() {
    MaterialTheme { InstrumentHeader(null, "4/4", false, false, {}, {}, {}, {}, {}) }
}
