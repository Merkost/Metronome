package com.merkost.metronome.screens

import androidx.compose.ui.graphics.luminance
import com.merkost.metronome.platform.StageSystemBars
import com.merkost.metronome.gig.StageLook
import metronome.shared.generated.resources.gig_options_title
import metronome.shared.generated.resources.gig_options_open
import com.merkost.metronome.ui.WholeWordAutoSize
import com.merkost.metronome.ui.theme.AppColorScheme
import com.merkost.metronome.model.flashEnabledFor
import com.merkost.metronome.gig.StageFocus
import com.merkost.metronome.gig.StageFlash
import com.composables.icons.lucide.SlidersHorizontal
import androidx.compose.material3.TextButton
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.LockOpen
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Minimize
import com.composables.icons.lucide.X
import com.merkost.metronome.components.AppBottomSheet
import com.merkost.metronome.components.AppIconButton
import com.merkost.metronome.components.TimestampMillisecondsFormatter
import com.merkost.metronome.components.beatLabel
import com.merkost.metronome.gig.GigSettings
import com.merkost.metronome.model.Beat
import com.merkost.metronome.model.MetronomeState
import com.merkost.metronome.model.Subdivision
import com.merkost.metronome.model.asString
import com.merkost.metronome.model.countInWord
import com.merkost.metronome.navigation.AppPresentation
import com.merkost.metronome.navigation.InstrumentKeyAction
import com.merkost.metronome.navigation.instrumentKeyAction
import com.merkost.metronome.platform.currentTimeMillis
import com.merkost.metronome.practiceSets.ActivePracticeSession
import com.merkost.metronome.practiceSets.PracticeSessionState
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.cornerRadiusMedium
import com.merkost.metronome.ui.cornerRadiusXLarge
import com.merkost.metronome.ui.focusRing
import com.merkost.metronome.ui.horizontalPadding
import com.merkost.metronome.ui.isAppMotionReduced
import com.merkost.metronome.ui.maxContentWidth
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.spacingLarge
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.tempoDisplaySize
import com.merkost.metronome.ui.theme.alignContentToStart
import com.merkost.metronome.ui.theme.readableAccent
import kotlinx.coroutines.delay
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.gap_count_in
import metronome.shared.generated.resources.gig_cancel_cue
import metronome.shared.generated.resources.gig_count_in_label
import metronome.shared.generated.resources.gig_cued
import metronome.shared.generated.resources.gig_last_song
import metronome.shared.generated.resources.gig_lock
import metronome.shared.generated.resources.gig_locked
import metronome.shared.generated.resources.gig_paused_days
import metronome.shared.generated.resources.gig_paused_hours
import metronome.shared.generated.resources.gig_paused_recently
import metronome.shared.generated.resources.gig_ready
import metronome.shared.generated.resources.gig_running_order
import metronome.shared.generated.resources.gig_song_of
import metronome.shared.generated.resources.gig_stage_exit
import metronome.shared.generated.resources.gig_switching
import metronome.shared.generated.resources.gig_up_next
import metronome.shared.generated.resources.main_beat_number
import metronome.shared.generated.resources.tempo_with_caption
import metronome.shared.generated.resources.trainer_bpm
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal data class GigStageState(
    val metronome: MetronomeState,
    val practice: PracticeSessionState,
    val settings: GigSettings = GigSettings(),
    val beatIndex: Int = -1,
    val countIn: Int = 0,
    val countInEnabled: Boolean = false,
    val palette: AppColorScheme = AppColorScheme.BLACKNWHITE,
    val mobile: Boolean = true,
) {
    val session: ActivePracticeSession? get() = practice.session
    val counting get() = metronome.playing && countIn > 0
    val currentBeat get() = beatIndex.takeIf { metronome.playing && !counting && it in metronome.beats.indices }
}

internal data class GigStageActions(
    val onExit: () -> Unit = {},
    val onTogglePlayback: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onGoNow: () -> Unit = {},
    val onCancelCue: () -> Unit = {},
    val onSelect: (Int) -> Unit = {},
    val onFinish: () -> Unit = {},
    val onContinue: () -> Unit = {},
    val onRestartSet: () -> Unit = {},
    val onRetryStorage: () -> Unit = {},
    val onSettings: (GigSettings) -> Unit = {},
)

@Composable
private fun stageAccent(background: Color): Color {
    val colors = MaterialTheme.colorScheme
    return readableAccent(colors.primary, background, colors.onSurface)
}

@Composable
internal fun GigStage(
    state: GigStageState,
    locked: Boolean,
    onLockedChange: (Boolean) -> Unit,
    actions: GigStageActions,
    modifier: Modifier = Modifier,
    now: () -> Long = ::currentTimeMillis,
) {
    val session = state.session ?: return
    val large = LocalDensity.current.fontScale >= 1.4f
    val recovered = state.practice.isRecovered
    var showOrder by remember(session.id) { mutableStateOf(false) }
    var showOptions by remember(session.id) { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(showOrder, showOptions, locked, recovered) {
        if (!showOrder && !showOptions) focus.requestFocus()
    }
    val songFirst = state.settings.focus == StageFocus.Song
    BoxWithConstraints(
        modifier.fillMaxSize()
            .onKeyEvent { event -> onStageKey(event, state, locked, actions) }
            .focusRequester(focus)
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        val wide = maxWidth >= 600.dp && maxWidth > maxHeight
        val short = maxHeight < 680.dp
        val gap = if (short) spacingSmall else spacingMedium
        Column(
            Modifier.widthIn(max = if (wide) maxContentWidth * 2 else maxContentWidth)
                .fillMaxSize().padding(horizontal = horizontalPadding, vertical = spacingSmall),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            StageHeader(state, session, locked, large, now, onLockedChange, actions.onExit) { showOrder = true }
            if (state.practice.persistenceWarning && !state.practice.finishing) {
                SessionStorageWarning(onRetry = actions.onRetryStorage)
            }
            SetlistTrack(session)
            val crowded = recovered && large
            val song: @Composable (Modifier) -> Unit = {
                StageSong(state, session, short || large, large, it, showNote = !crowded, hero = songFirst)
            }
            val upcoming: @Composable (Modifier) -> Unit = {
                if (session.cuedStepIndex != null) StageCue(session, locked, actions.onCancelCue, it)
                else StageUpNext(state, session, large, it)
            }
            val controls: @Composable (Modifier) -> Unit = {
                if (recovered) StageResumeActions(actions, it)
                else {
                    val notStarted = session.setStartedAtEpochMillis == 0L && !state.metronome.playing
                    if (notStarted && !locked && !large) {
                        TextButton({ showOptions = true }, it.heightIn(min = minimumTouchTargetSize)) {
                            Icon(Lucide.SlidersHorizontal, null, Modifier.padding(end = spacingSmall).size(18.dp))
                            Text(stringResource(Res.string.gig_options_open))
                        }
                    }
                    StageControls(state, session, locked, onLockedChange, actions, it)
                }
            }
            if (wide) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(spacingLarge)) {
                    if (songFirst) {
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                            song(Modifier.weight(1f).fillMaxWidth())
                            if (!recovered) upcoming(Modifier.fillMaxWidth())
                            else if (!crowded) StagePosition(session, Modifier.fillMaxWidth())
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                            StageTempo(state, Modifier.weight(1f).fillMaxWidth())
                            controls(Modifier.fillMaxWidth())
                        }
                    } else {
                        StageTempo(state, Modifier.weight(1f).fillMaxHeight())
                        Column(
                            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
                        ) {
                            song(Modifier.fillMaxWidth())
                            if (!recovered) upcoming(Modifier.fillMaxWidth())
                            else if (!crowded) StagePosition(session, Modifier.fillMaxWidth())
                            controls(Modifier.fillMaxWidth())
                        }
                    }
                }
            } else {
                if (songFirst) {
                    song(Modifier.weight(1f).fillMaxWidth())
                    if (recovered && !crowded) StagePosition(session, Modifier.fillMaxWidth())
                    StageTempo(state, Modifier.fillMaxWidth().height(if (short || large) 160.dp else 220.dp))
                } else {
                    song(Modifier.fillMaxWidth())
                    if (recovered && !crowded) StagePosition(session, Modifier.fillMaxWidth())
                    StageTempo(state, Modifier.weight(1f).fillMaxWidth())
                }
                if (!recovered) upcoming(Modifier.fillMaxWidth())
                controls(Modifier.fillMaxWidth())
            }
        }
    }
    if (showOptions) {
        AppBottomSheet(title = stringResource(Res.string.gig_options_title), onDismiss = { showOptions = false }) {
            StageSheetBars(state.settings.look)
            GigStageOptionsContent(state.settings, state.palette, state.mobile, actions.onSettings)
        }
    }
    if (showOrder) {
        var chosen by remember { mutableStateOf<(() -> Unit)?>(null) }
        AppBottomSheet(
            title = session.setName,
            onDismiss = {
                showOrder = false
                chosen?.invoke()
            },
        ) { dismiss ->
            val choose: (() -> Unit) -> Unit = { action ->
                if (chosen == null) {
                    chosen = action
                    dismiss()
                }
            }
            StageSheetBars(state.settings.look)
            GigRunningOrderContent(
                session = session,
                onSelect = { index -> choose { actions.onSelect(index) } },
                onFinish = { choose(actions.onFinish) },
                onCustomize = { choose { showOptions = true } },
            )
        }
    }
}

@Composable
private fun StageSheetBars(look: StageLook) {
    if (look != StageLook.Theme) StageSystemBars(dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f)
}

private fun onStageKey(event: KeyEvent, state: GigStageState, locked: Boolean, actions: GigStageActions): Boolean {
    val session = state.session ?: return false
    val action = instrumentKeyAction(
        presentation = AppPresentation.Desktop,
        key = event.key,
        type = event.type,
        modified = event.isAltPressed || event.isCtrlPressed || event.isMetaPressed || event.isShiftPressed,
    )
    val canChange = !locked && !state.practice.isRecovered && !state.practice.finishing && session.pendingStepIndex == null
    return when (action) {
        InstrumentKeyAction.TogglePlayback -> {
            if (!state.practice.isRecovered) actions.onTogglePlayback()
            true
        }
        InstrumentKeyAction.PreviousStep -> {
            if (canChange && session.targetStepIndex > 0) actions.onPrevious()
            true
        }
        InstrumentKeyAction.NextStep -> {
            if (canChange && session.targetStepIndex < session.steps.lastIndex) actions.onNext()
            true
        }
        InstrumentKeyAction.IncreaseTempo, InstrumentKeyAction.DecreaseTempo, null -> false
    }
}

@Composable
private fun StageHeader(
    state: GigStageState,
    session: ActivePracticeSession,
    locked: Boolean,
    large: Boolean,
    now: () -> Long,
    onLockedChange: (Boolean) -> Unit,
    onExit: () -> Unit,
    onOrder: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val recovered = state.practice.isRecovered
    val started = session.setStartedAtEpochMillis
    var time by remember { mutableStateOf(now()) }
    LaunchedEffect(started) {
        while (started > 0L) {
            time = now()
            delay(1_000L)
        }
    }
    val ready = !recovered && started == 0L && !state.metronome.playing && session.currentStepIndex == 0
    val caption = when {
        recovered -> pausedLabel(now() - (state.practice.pausedAtEpochMillis ?: now()))
        ready -> pluralStringResource(Res.plurals.gig_ready, session.steps.size, session.steps.size)
        else -> stringResource(Res.string.gig_song_of, session.currentStepIndex + 1, session.steps.size)
    }
    val setTime = if (recovered || started == 0L || !state.settings.showSetTime) null
    else TimestampMillisecondsFormatter.format((time - started).coerceAtLeast(0L))
    val orderEnabled = !locked && !recovered
    Row(
        Modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacingSmall),
    ) {
        AppIconButton(onClick = onExit, enabled = !locked, modifier = Modifier.size(minimumTouchTargetSize)) {
            Icon(Lucide.Minimize, stringResource(Res.string.gig_stage_exit), tint = colors.onSurface.copy(alpha = if (locked) 0.32f else 1f))
        }
        Column(
            Modifier.weight(1f).clip(RoundedCornerShape(cornerRadiusMedium))
                .focusRing(RoundedCornerShape(cornerRadiusMedium))
                .clickable(
                    enabled = orderEnabled,
                    onClickLabel = stringResource(Res.string.gig_running_order),
                    role = Role.Button,
                    onClick = onOrder,
                )
                .heightIn(min = minimumTouchTargetSize),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (!large) Row(horizontalArrangement = Arrangement.spacedBy(spacingSmall / 2), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    session.setName,
                    modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (orderEnabled) Icon(Lucide.ChevronDown, null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacingSmall / 2), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    caption,
                    modifier = Modifier.weight(1f, fill = false),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
                if (setTime != null && !large) Text(
                    "· $setTime",
                    modifier = Modifier.clearAndSetSemantics { },
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                )
                if (large && orderEnabled) Icon(Lucide.ChevronDown, null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
            }
        }
        if (recovered) {
            Spacer(Modifier.size(minimumTouchTargetSize))
        } else {
            AppIconButton(onClick = { onLockedChange(true) }, enabled = !locked, modifier = Modifier.size(minimumTouchTargetSize)) {
                Icon(
                    if (locked) Lucide.Lock else Lucide.LockOpen,
                    stringResource(if (locked) Res.string.gig_locked else Res.string.gig_lock),
                    tint = if (locked) stageAccent(colors.surface) else colors.onSurface,
                )
            }
        }
    }
}

@Composable
private fun pausedLabel(age: Long): String {
    val hours = (age / 3_600_000L).toInt()
    return when {
        hours < 1 -> stringResource(Res.string.gig_paused_recently)
        hours < 24 -> pluralStringResource(Res.plurals.gig_paused_hours, hours, hours)
        else -> pluralStringResource(Res.plurals.gig_paused_days, hours / 24, hours / 24)
    }
}

@Composable
private fun StagePosition(session: ActivePracticeSession, modifier: Modifier = Modifier) {
    Text(
        stringResource(Res.string.gig_song_of, session.currentStepIndex + 1, session.steps.size),
        modifier = modifier,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun StageCue(session: ActivePracticeSession, locked: Boolean, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val cued = session.cuedStepIndex?.let { session.steps.getOrNull(it) } ?: return
    Row(
        modifier.clip(RoundedCornerShape(cornerRadiusLarge)).background(colors.secondaryContainer)
            .heightIn(min = minimumTouchTargetSize + spacingMedium)
            .padding(start = spacingMedium, end = spacingSmall / 2, top = spacingSmall, bottom = spacingSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(
                stringResource(Res.string.gig_cued),
                style = MaterialTheme.typography.labelMedium.alignContentToStart(),
                color = colors.onSecondaryContainer.copy(alpha = 0.76f),
            )
            Text(
                cued.preset.name,
                style = MaterialTheme.typography.titleLarge.alignContentToStart(),
                fontWeight = FontWeight.Bold,
                color = colors.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(Res.string.tempo_with_caption, cued.preset.bpm, cued.preset.timeSignature.label),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum").alignContentToStart(),
                color = colors.onSecondaryContainer.copy(alpha = 0.76f),
                maxLines = 1,
            )
        }
        if (!locked) {
            AppIconButton(onClick = onCancel, modifier = Modifier.size(minimumTouchTargetSize)) {
                Icon(Lucide.X, stringResource(Res.string.gig_cancel_cue), tint = colors.onSecondaryContainer)
            }
        }
    }
}

@Composable
private fun SetlistTrack(session: ActivePracticeSession, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val reduced = isAppMotionReduced()
    Row(
        modifier.fillMaxWidth().height(4.dp).clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        session.steps.indices.forEach { index ->
            val color by animateColorAsState(
                when {
                    index == session.currentStepIndex -> colors.primary
                    index < session.currentStepIndex -> colors.primary.copy(alpha = 0.4f)
                    index == session.pendingStepIndex -> colors.tertiary
                    else -> colors.onSurface.copy(alpha = 0.14f)
                },
                animationSpec = if (reduced) tween(0) else SpringSpec(stiffness = Spring.StiffnessMedium),
                label = "setlistSegment",
            )
            Spacer(Modifier.weight(if (index == session.currentStepIndex) 2.4f else 1f).fillMaxHeight().background(color, CircleShape))
        }
    }
}

@Composable
private fun StageSong(
    state: GigStageState,
    session: ActivePracticeSession,
    compact: Boolean,
    large: Boolean,
    modifier: Modifier = Modifier,
    showNote: Boolean = true,
    hero: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val step = session.currentStep
    val note = step.note.takeIf { showNote && state.settings.showNotes && it.isNotBlank() }
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacingSmall / 2, Alignment.CenterVertically),
    ) {
        AnimatedContent(
            targetState = step.preset.name,
            modifier = Modifier.fillMaxWidth().then(if (hero) Modifier.weight(1f, fill = false) else Modifier),
            transitionSpec = { com.merkost.metronome.ui.AppAnimations.fadeThrough },
            contentAlignment = Alignment.Center,
            label = "gigSongTitle",
        ) { title ->
            Text(
                title,
                modifier = Modifier.fillMaxWidth().then(
                    if (hero) Modifier else Modifier.heightIn(max = if (compact) 48.dp else 96.dp),
                ),
                color = colors.onSurface,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold, lineHeight = 1.1.em, textDirection = TextDirection.ContentOrLtr,
                ),
                autoSize = WholeWordAutoSize(16, if (hero) 84 else 40),
                textAlign = TextAlign.Center,
                maxLines = if (hero) 3 else if (compact) 1 else 2,
                overflow = TextOverflow.Clip,
            )
        }
        if (note != null) {
            Text(
                note,
                color = colors.onSurfaceVariant,
                style = if (hero && !compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = if (compact && !large) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StageTempo(state: GigStageState, modifier: Modifier = Modifier) {
    val model = state.metronome
    val colors = MaterialTheme.colorScheme
    val index = state.currentBeat
    val reduced = isAppMotionReduced()
    val pulse = remember { Animatable(0f) }
    val flash = state.settings.flash
    LaunchedEffect(index, flash) {
        val beat = index?.let { model.beats.getOrNull(it) }
        val strength = when {
            index == null || beat == null || reduced || flash == StageFlash.Off -> 0f
            beat == Beat.HIGH -> 1f
            flash == StageFlash.Beat && beat != Beat.MUTE && flashEnabledFor(model.rhythm, index, model.beats.size) -> 0.6f
            else -> null
        }
        if (strength == 0f) {
            pulse.snapTo(0f)
        } else if (strength != null) {
            pulse.snapTo(strength)
            pulse.animateTo(0f, SpringSpec(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow))
        }
    }
    val value = if (state.counting) countInWord(state.countIn).asString() else model.rhythm.toString()
    val subdivision = model.subdivision.takeIf { it != Subdivision.QUARTER }?.let { stringResource(it.labelRes) }
    val label = if (state.counting) stringResource(Res.string.gap_count_in, state.countIn)
    else listOfNotNull(
        stringResource(Res.string.trainer_bpm),
        model.timeSignature.label,
        subdivision,
        stringResource(Res.string.gig_count_in_label).takeIf { state.countInEnabled && !model.playing },
    ).joinToString(" · ")
    val description = when {
        state.counting -> label
        index != null -> listOf(stringResource(Res.string.main_beat_number, index + 1), beatLabel(model.beats[index])).joinToString(", ")
        else -> stringResource(Res.string.tempo_with_caption, model.rhythm, model.timeSignature.label)
    }
    val container = lerp(colors.primaryContainer, colors.primary, pulse.value * if (flash == StageFlash.Beat) 0.45f else 0.3f)
    BoxWithConstraints(modifier.clip(RoundedCornerShape(cornerRadiusXLarge)).background(container)) {
        val tight = maxHeight < 200.dp
        Column(
            Modifier.fillMaxSize().padding(horizontal = spacingMedium, vertical = if (tight) spacingSmall else spacingMedium),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacingSmall),
        ) {
            StageBeatRow(model.beats, index, state.settings.beats, compact = tight)
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    value,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = description },
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.ExtraBold, lineHeight = 1.em, fontFeatureSettings = "tnum",
                    ),
                    color = colors.onPrimaryContainer,
                    autoSize = TextAutoSize.StepBased(16.sp, tempoDisplaySize * 7, stepSize = 2.sp),
                    maxLines = 1,
                )
            }
            Text(
                label,
                color = colors.onPrimaryContainer.copy(alpha = 0.72f),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp, textDirection = TextDirection.ContentOrLtr),
                autoSize = TextAutoSize.StepBased(12.sp, 22.sp),
                maxLines = 1,
                modifier = Modifier.heightIn(max = minimumTouchTargetSize),
            )
        }
    }
}

@Composable
private fun StageUpNext(state: GigStageState, session: ActivePracticeSession, large: Boolean, modifier: Modifier = Modifier) {
    if (!state.settings.showUpNext) return
    val colors = MaterialTheme.colorScheme
    val switching = session.pendingStepIndex
    val incoming = switching?.let { session.steps.getOrNull(it) } ?: session.steps.getOrNull(session.currentStepIndex + 1)
    val accent = stageAccent(colors.surface)
    Column(
        modifier.heightIn(min = minimumTouchTargetSize),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (incoming == null) {
            Text(
                stringResource(Res.string.gig_last_song),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacingSmall, Alignment.CenterHorizontally)) {
                Text(
                    stringResource(if (switching != null) Res.string.gig_switching else Res.string.gig_up_next),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (switching != null) accent else colors.onSurfaceVariant,
                )
                if (!large) Text(
                    stringResource(Res.string.tempo_with_caption, incoming.preset.bpm, incoming.preset.timeSignature.label),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", textDirection = TextDirection.ContentOrLtr),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Text(
                incoming.preset.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                maxLines = if (large) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
