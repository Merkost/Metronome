package com.merkost.metronome.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Bookmark
import com.composables.icons.lucide.ChartNoAxesColumn
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Layers
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Maximize
import com.composables.icons.lucide.MicVocal
import com.composables.icons.lucide.Timer
import com.composables.icons.lucide.TrendingUp
import com.composables.icons.lucide.VolumeX
import com.merkost.metronome.components.AppBottomSheet
import com.merkost.metronome.components.LocalSessionBackup
import com.merkost.metronome.components.PracticeAgainRow
import com.merkost.metronome.components.SessionProgressTrack
import com.merkost.metronome.components.TimestampMillisecondsFormatter
import com.merkost.metronome.practiceSets.ActivePracticeSession
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.pressableSurface
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.theme.alignContentToStart
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.active
import metronome.shared.generated.resources.duration_minutes
import metronome.shared.generated.resources.gig_mode
import metronome.shared.generated.resources.gig_mode_description
import metronome.shared.generated.resources.hub_gap_trainer
import metronome.shared.generated.resources.hub_practice_data
import metronome.shared.generated.resources.hub_practice_data_caption
import metronome.shared.generated.resources.hub_practice_sets
import metronome.shared.generated.resources.hub_presets
import metronome.shared.generated.resources.hub_saved_setups
import metronome.shared.generated.resources.hub_tempo_trainer
import metronome.shared.generated.resources.hub_timer
import metronome.shared.generated.resources.hub_title
import metronome.shared.generated.resources.hub_today
import metronome.shared.generated.resources.hub_training_tools
import metronome.shared.generated.resources.music_stand
import metronome.shared.generated.resources.music_stand_description
import metronome.shared.generated.resources.practice_session_step
import metronome.shared.generated.resources.session_storage_notice
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

internal sealed interface PracticeHubAction {
    data object MusicStand : PracticeHubAction
    data object Gig : PracticeHubAction
    data object Presets : PracticeHubAction
    data object Sets : PracticeHubAction
    data object WarmUp : PracticeHubAction
    data class Again(val set: PracticeSet) : PracticeHubAction
}

internal enum class PracticeTool : PracticeHubAction { Timer, TempoTrainer, GapTrainer, Data, Session }

internal data class PracticeHubState(
    val presetCount: Int,
    val setCount: Int,
    val timerMinutes: Int,
    val todayMillis: Long,
    val recent: PracticeSet? = null,
    val session: ActivePracticeSession? = null,
    val timerActive: Boolean = false,
    val tempoActive: Boolean = false,
    val gapActive: Boolean = false,
    val gigActive: Boolean = false,
)

@Composable
internal fun PracticeHubSheet(state: PracticeHubState, onDismiss: (PracticeHubAction?) -> Unit) {
    var destination by remember { mutableStateOf<PracticeHubAction?>(null) }
    AppBottomSheet(title = stringResource(Res.string.hub_title), onDismiss = { onDismiss(destination) }) { dismiss ->
        PracticeHubContent(state) { action ->
            if (destination == null) {
                destination = action
                dismiss()
            }
        }
    }
}

@Composable
internal fun PracticeHubContent(state: PracticeHubState, onOpen: (PracticeHubAction) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacingMedium)) {
        when {
            state.session != null -> {
                val session = state.session
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(cornerRadiusLarge))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .pressableSurface({ onOpen(PracticeTool.Session) })
                        .padding(vertical = spacingSmall),
                    verticalArrangement = Arrangement.spacedBy(spacingSmall),
                ) {
                    PracticeHubRow(
                        Lucide.Layers, session.setName,
                        stringResource(Res.string.practice_session_step, session.currentStepIndex + 1, session.steps.size),
                        onClick = null,
                    )
                    SessionProgressTrack(session, Modifier.fillMaxWidth().padding(horizontal = hubRowInset).padding(bottom = spacingSmall))
                }
            }
            state.recent != null -> PracticeAgainRow(state.recent, { onOpen(PracticeHubAction.Again(state.recent)) })
            state.setCount == 0 -> PracticeStarterCard(onPreview = { onOpen(PracticeHubAction.WarmUp) })
        }
        GigHubCard(state.gigActive) { onOpen(PracticeHubAction.Gig) }
        Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
            PracticeHeading(stringResource(Res.string.hub_training_tools))
            PracticeToolGrid(state, onOpen)
        }
        Column {
            PracticeHeading(stringResource(Res.string.hub_saved_setups))
            if (LocalSessionBackup.current != null) {
                Text(
                    stringResource(Res.string.session_storage_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = spacingSmall),
                )
            }
            PracticeHubRow(Lucide.Layers, stringResource(Res.string.hub_practice_sets), value = state.setCount.toString()) {
                onOpen(PracticeHubAction.Sets)
            }
            PracticeHubRow(Lucide.Bookmark, stringResource(Res.string.hub_presets), value = state.presetCount.toString()) {
                onOpen(PracticeHubAction.Presets)
            }
        }
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val today = stringResource(Res.string.hub_today)
            val time = TimestampMillisecondsFormatter.formatHuman(state.todayMillis)
            PracticeHubRow(
                Lucide.ChartNoAxesColumn, stringResource(Res.string.hub_practice_data),
                stringResource(Res.string.hub_practice_data_caption),
                value = if (state.todayMillis > 0L) "$today · $time" else null,
            ) {
                onOpen(PracticeTool.Data)
            }
        }
    }
}

@Composable
internal fun PracticeHeading(title: String, modifier: Modifier = Modifier) {
    Text(
        title, modifier = modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium.alignContentToStart(), fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun GigHubCard(active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container = if (active) colors.primary else colors.primaryContainer
    val content = if (active) colors.onPrimary else colors.onPrimaryContainer
    Row(
        Modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize + spacingMedium)
            .clip(RoundedCornerShape(cornerRadiusLarge))
            .background(container)
            .pressableSurface(onClick)
            .padding(horizontal = spacingMedium - spacingSmall / 2, vertical = spacingSmall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacingMedium - spacingSmall / 2),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(content.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(Lucide.MicVocal, null, Modifier.size(22.dp), tint = content)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                stringResource(Res.string.gig_mode),
                style = MaterialTheme.typography.titleMedium.alignContentToStart(),
                fontWeight = FontWeight.Bold,
                color = content,
            )
            Text(
                stringResource(if (active) Res.string.active else Res.string.gig_mode_description),
                style = MaterialTheme.typography.bodySmall.alignContentToStart(),
                color = content.copy(alpha = 0.85f),
            )
        }
        Icon(
            if (LocalLayoutDirection.current == LayoutDirection.Rtl) Lucide.ChevronLeft else Lucide.ChevronRight,
            null,
            Modifier.size(18.dp),
            tint = content,
        )
    }
}

private val hubRowInset = spacingMedium - spacingSmall / 2
private val hubIconSize = 20.dp

@Composable
private fun PracticeToolGrid(state: PracticeHubState, onOpen: (PracticeHubAction) -> Unit) {
    val tools = listOf(
        PracticeShortcut(Lucide.Timer, stringResource(Res.string.hub_timer), PracticeTool.Timer, state.timerActive, stringResource(Res.string.duration_minutes, state.timerMinutes)),
        PracticeShortcut(Lucide.Maximize, stringResource(Res.string.music_stand), PracticeHubAction.MusicStand, detail = stringResource(Res.string.music_stand_description)),
        PracticeShortcut(Lucide.TrendingUp, stringResource(Res.string.hub_tempo_trainer), PracticeTool.TempoTrainer, state.tempoActive),
        PracticeShortcut(Lucide.VolumeX, stringResource(Res.string.hub_gap_trainer), PracticeTool.GapTrainer, state.gapActive),
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 300.dp && LocalDensity.current.fontScale < 1.3f) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
            tools.chunked(columns).forEach { pair ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                ) {
                    pair.forEach { tool ->
                        val shape = RoundedCornerShape(cornerRadiusLarge)
                        Row(
                            Modifier.weight(1f).fillMaxHeight().heightIn(min = minimumTouchTargetSize)
                                .clip(shape)
                                .background(if (tool.active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
                                .semantics { tool.detail?.let { stateDescription = it } }
                                .pressableSurface({ onOpen(tool.action) })
                                .padding(horizontal = hubRowInset, vertical = spacingSmall),
                            horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(tool.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(hubIconSize))
                            Column {
                                Text(tool.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                if (tool.active) Text(
                                    stringResource(Res.string.active), style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class PracticeShortcut(
    val icon: ImageVector,
    val title: String,
    val action: PracticeHubAction,
    val active: Boolean = false,
    val detail: String? = null,
)

@Composable
internal fun PracticeHubRow(
    icon: ImageVector,
    title: String,
    caption: String? = null,
    value: String? = null,
    onClick: (() -> Unit)?,
) {
    val titleStyle = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
    val valueStyle = MaterialTheme.typography.labelLarge.alignContentToStart()
    val supportingColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = minimumTouchTargetSize)
            .clip(RoundedCornerShape(cornerRadiusLarge))
            .then(if (onClick != null) Modifier.pressableSurface(onClick) else Modifier)
            .padding(horizontal = hubRowInset, vertical = spacingSmall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacingSmall),
    ) {
        Icon(icon, contentDescription = null, tint = supportingColor, modifier = Modifier.size(hubIconSize))
        BoxWithConstraints(Modifier.weight(1f)) {
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val captionStyle = MaterialTheme.typography.bodySmall
            val stackValue = value != null && run {
                val labelWidth = maxOf(
                    measurer.measure(title, style = titleStyle).size.width,
                    caption?.let { measurer.measure(it, style = captionStyle).size.width } ?: 0,
                )
                val valueWidth = measurer.measure(value, style = valueStyle).size.width
                labelWidth + with(density) { spacingSmall.roundToPx() } + valueWidth > constraints.maxWidth
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacingSmall / 2)) {
                    Text(title, style = titleStyle)
                    caption?.let { Text(it, style = captionStyle, color = supportingColor) }
                    if (value != null && stackValue) Text(value, style = valueStyle, color = supportingColor)
                }
                if (value != null && !stackValue) Text(value, style = valueStyle, color = supportingColor)
            }
        }
        Icon(if (LocalLayoutDirection.current == LayoutDirection.Rtl) Lucide.ChevronLeft else Lucide.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
    }
}

@Preview
@Composable
private fun PracticeHubContentPreview() {
    MaterialTheme { PracticeHubContent(PracticeHubState(0, 0, 15, 720_000L), {}) }
}

@Preview
@Composable
private fun PracticeHubSheetPreview() {
    MaterialTheme { PracticeHubSheet(PracticeHubState(4, 2, 15, 720_000L), {}) }
}

@Preview
@Composable
private fun PracticeHubRowPreview() {
    MaterialTheme { PracticeHubRow(Lucide.TrendingUp, stringResource(Res.string.hub_tempo_trainer), onClick = {}) }
}

@Preview
@Composable
private fun PracticeHeadingPreview() {
    MaterialTheme { PracticeHeading(stringResource(Res.string.hub_training_tools)) }
}

@Preview
@Composable
private fun PracticeToolGridPreview() {
    MaterialTheme { PracticeToolGrid(PracticeHubState(0, 0, 15, 0), {}) }
}
