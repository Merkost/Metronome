package com.merkost.metronome.components

import com.merkost.metronome.ui.theme.alignContentToStart
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.merkost.metronome.ui.pressableSurface
import com.merkost.metronome.ui.focusRing
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.Flag
import com.composables.icons.lucide.GripVertical
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MicVocal
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Trash2
import com.merkost.metronome.model.asString
import com.merkost.metronome.practiceSets.ActivePracticeSession
import com.merkost.metronome.practiceSets.PracticePlaybackIntent
import com.merkost.metronome.practiceSets.PracticeSet
import com.merkost.metronome.practiceSets.PracticeSetStep
import com.merkost.metronome.practiceSets.PracticeStepTarget
import com.merkost.metronome.presets.PracticePreset
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.PressedScaleControl
import com.merkost.metronome.ui.PressedScaleSurface
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.cornerRadiusMedium
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.pressScale
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import metronome.shared.generated.resources.*
import metronome.shared.generated.resources.session_again_description
import metronome.shared.generated.resources.session_bar_progress
import metronome.shared.generated.resources.set_step_count
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun PracticeAgainRow(
    practiceSet: PracticeSet,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = pluralStringResource(
        Res.plurals.session_again_description,
        practiceSet.steps.size,
        practiceSet.name,
        practiceSet.steps.size,
    )
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource, PressedScaleSurface)
            .semantics(mergeDescendants = true) { contentDescription = description },
        shape = RoundedCornerShape(cornerRadiusLarge),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(
            modifier = Modifier.clearAndSetSemantics {}
                .fillMaxWidth()
                .heightIn(min = minimumTouchTargetSize)
                .padding(spacingMedium),
            horizontalArrangement = Arrangement.spacedBy(spacingMedium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Lucide.RotateCcw,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(Res.string.practice_again),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = practiceSet.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pluralStringResource(Res.plurals.set_step_count, practiceSet.steps.size, practiceSet.steps.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Icon(
                imageVector = Lucide.Play,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun StepDots(
    count: Int,
    modifier: Modifier = Modifier,
    activeIndex: Int = -1,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count.coerceAtMost(MAX_VISIBLE_STEP_DOTS)) { index ->
            val active = index == activeIndex
            Box(
                modifier = Modifier
                    .size(if (active) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = if (active) 1f else 0.32f))
            )
        }
        if (count > MAX_VISIBLE_STEP_DOTS) {
            Text(
                text = "+${count - MAX_VISIBLE_STEP_DOTS}",
                style = MaterialTheme.typography.labelSmall,
                color = tint.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun SetPlayButton(
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .size(minimumTouchTargetSize)
            .pressScale(interactionSource, PressedScaleControl)
            .semantics { contentDescription = description },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Lucide.Play, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

private const val MAX_VISIBLE_STEP_DOTS = 6

@Composable
fun PracticeSetRow(
    practiceSet: PracticeSet,
    missingPresetCount: Int,
    isActive: Boolean,
    isReordering: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onStart: () -> Unit,
    onResume: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    modifier: Modifier = Modifier,
    tempos: List<Int> = emptyList(),
    onStartGig: (() -> Unit)? = null,
) {
    var actionsExpanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val surfaceColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = AppAnimations.standard(),
        label = "practiceSetRowSurface",
    )
    Surface(
        onClick = if (isActive) onResume else onStart,
        enabled = !isReordering && missingPresetCount == 0,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource, PressedScaleSurface),
        shape = RoundedCornerShape(cornerRadiusLarge),
        color = surfaceColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = spacingSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(
                visible = isReordering,
                enter = AppAnimations.revealEnter,
                exit = AppAnimations.concealExit,
            ) {
                Icon(
                    imageVector = Lucide.GripVertical,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacingSmall),
                )
            }
            Column(
                modifier = Modifier.weight(1f).padding(start = spacingSmall),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = practiceSet.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (tempos.size == practiceSet.steps.size && tempos.isNotEmpty()) {
                    val sequence = tempos.joinToString(" → ", limit = 4, truncated = "…")
                    Text(
                        stringResource(Res.string.practice_tempo_sequence, sequence),
                        style = MaterialTheme.typography.bodyMedium.alignContentToStart(),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(spacingSmall / 2))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                ) {
                    StepDots(
                        count = practiceSet.steps.size,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val detail = when {
                        missingPresetCount > 0 -> stringResource(Res.string.practice_step_missing)
                        isActive -> stringResource(Res.string.practice_set_active)
                        else -> pluralStringResource(Res.plurals.set_step_count, practiceSet.steps.size, practiceSet.steps.size)
                    }
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (missingPresetCount > 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            AnimatedContent(
                targetState = isReordering,
                transitionSpec = { AppAnimations.fadeThrough },
                label = "practiceSetRowActions",
            ) { reordering ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (reordering) {
                        SetIconButton(
                            icon = Lucide.ChevronUp,
                            description = stringResource(Res.string.move_up, practiceSet.name),
                            enabled = canMoveUp,
                            onClick = onMoveUp,
                        )
                        SetIconButton(
                            icon = Lucide.ChevronDown,
                            description = stringResource(Res.string.move_down, practiceSet.name),
                            enabled = canMoveDown,
                            onClick = onMoveDown,
                        )
                    } else {
                        if (missingPresetCount == 0) {
                            SetPlayButton(
                                onClick = if (isActive) onResume else onStart,
                                description = stringResource(
                                    if (isActive) Res.string.practice_set_resume else Res.string.practice_set_start,
                                ),
                            )
                            Spacer(Modifier.width(spacingSmall / 2))
                        }
                        Box {
                            SetIconButton(
                                icon = Lucide.EllipsisVertical,
                                description = stringResource(Res.string.practice_set_actions, practiceSet.name),
                                onClick = { actionsExpanded = true },
                            )
                            AppDropdownMenu(
                                expanded = actionsExpanded,
                                onDismissRequest = { actionsExpanded = false },
                            ) {
                                if (onStartGig != null && missingPresetCount == 0 && !isActive) {
                                    AppMenuItem(
                                        icon = Lucide.MicVocal,
                                        label = stringResource(Res.string.gig_play_on_stage),
                                        onClick = {
                                            actionsExpanded = false
                                            onStartGig()
                                        },
                                    )
                                }
                                AppMenuItem(
                                    icon = Lucide.Pencil,
                                    label = stringResource(Res.string.practice_set_edit),
                                    onClick = {
                                        actionsExpanded = false
                                        onEdit()
                                    },
                                )
                                AppMenuItem(
                                    icon = Lucide.Trash2,
                                    label = stringResource(Res.string.delete),
                                    destructive = true,
                                    onClick = {
                                        actionsExpanded = false
                                        onDelete()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun stepTargetLabel(target: PracticeStepTarget): String = when (target) {
    PracticeStepTarget.None -> stringResource(Res.string.practice_target_none_summary)
    is PracticeStepTarget.Duration -> stringResource(Res.string.practice_target_minutes_summary, target.minutes)
    is PracticeStepTarget.Bars -> pluralStringResource(Res.plurals.set_target_bars_summary, target.count, target.count)
}

@Composable
private fun PracticeStepDetails(preset: PracticePreset?, target: PracticeStepTarget) {
    val style = MaterialTheme.typography.bodySmall.alignContentToStart()
    if (preset == null) {
        Text(stringResource(Res.string.practice_step_missing_body), style = style, color = MaterialTheme.colorScheme.error)
        return
    }
    val summary = preset.rhythmSummary.asString()
    val meter = stringResource(Res.string.tempo_with_caption, preset.bpm, preset.timeSignature.label)
    val rhythm = when (preset.name) {
        summary -> null
        meter -> stringResource(preset.subdivision.labelRes)
        else -> summary
    }
    val goal = stepTargetLabel(target)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints {
        val details = if (rhythm == null) goal else {
            val inline = "$rhythm · $goal"
            if (measurer.measure(inline, style = style).size.width <= constraints.maxWidth) inline else "$rhythm\n$goal"
        }
        Text(details, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PracticeSetStepRow(
    index: Int,
    step: PracticeSetStep,
    preset: PracticePreset?,
    isReordering: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onTargetChange: (PracticeStepTarget) -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onEditTempo: (() -> Unit)? = null,
    onNoteChange: ((String) -> Unit)? = null,
) {
    val open = expanded && !isReordering
    val stepLabel = stringResource(Res.string.practice_step_number, index + 1)
    val name = preset?.name ?: stringResource(Res.string.practice_step_missing)
    val shape = RoundedCornerShape(cornerRadiusLarge)
    val toggleState = stringResource(if (open) Res.string.common_expanded else Res.string.common_collapsed)
    val heading = if (isReordering) Modifier else Modifier
        .semantics { stateDescription = toggleState }
        .pressableSurface(onToggle)
    val large = LocalDensity.current.fontScale >= 1.4f
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().clip(shape).then(heading)
                    .padding(horizontal = spacingMedium, vertical = spacingSmall + spacingSmall / 2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacingSmall),
            ) {
                if (!large) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape)
                            .background(if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clearAndSetSemantics { contentDescription = stepLabel },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            (index + 1).toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                            color = if (open) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacingSmall / 2)) {
                    if (large) Text(stepLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(name, style = MaterialTheme.typography.titleMedium.alignContentToStart(), fontWeight = FontWeight.SemiBold)
                    PracticeStepDetails(preset, step.target)
                    if (step.note.isNotBlank()) {
                        Text(
                            step.note,
                            style = MaterialTheme.typography.bodySmall.alignContentToStart(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (isReordering) {
                    Row {
                        SetIconButton(Lucide.ChevronUp, stringResource(Res.string.move_up, name), onMoveUp, canMoveUp)
                        SetIconButton(Lucide.ChevronDown, stringResource(Res.string.move_down, name), onMoveDown, canMoveDown)
                    }
                } else {
                    Icon(if (open) Lucide.ChevronUp else Lucide.ChevronDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            AnimatedVisibility(visible = open, enter = AppAnimations.expandEnter, exit = AppAnimations.shrinkExit) {
                Column(
                    Modifier.padding(horizontal = spacingMedium).padding(bottom = spacingMedium),
                    verticalArrangement = Arrangement.spacedBy(spacingSmall),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (preset != null && onEditTempo != null) {
                            val editLabel = stringResource(Res.string.practice_step_edit_tempo, index + 1)
                            Row(
                                Modifier.weight(1f).heightIn(min = minimumTouchTargetSize)
                                    .clip(RoundedCornerShape(cornerRadiusMedium))
                                    .semantics { contentDescription = editLabel }
                                    .pressableSurface(onEditTempo),
                                horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Lucide.Pencil, null, modifier = Modifier.size(18.dp))
                                Text(
                                    stringResource(Res.string.exact_set_tempo),
                                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                                )
                            }
                        } else Spacer(Modifier.weight(1f))
                        SetIconButton(
                            Lucide.Trash2,
                            stringResource(Res.string.practice_step_remove, preset?.name ?: stepLabel),
                            onRemove,
                        )
                    }
                    PracticeTargetEditor(target = step.target, onTargetChange = onTargetChange)
                    if (onNoteChange != null) {
                        AppTextField(
                            value = step.note,
                            onValueChange = onNoteChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = stringResource(Res.string.practice_step_note),
                            supportingText = stringResource(Res.string.practice_step_note_hint),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PracticeTargetEditor(
    target: PracticeStepTarget,
    onTargetChange: (PracticeStepTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
        Text(
            text = stringResource(Res.string.practice_target),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChoiceGrid(
            labels = listOf(
                stringResource(Res.string.practice_target_none),
                stringResource(Res.string.practice_target_time),
                stringResource(Res.string.practice_target_bars),
            ),
            selectedIndex = when (target) {
                PracticeStepTarget.None -> 0
                is PracticeStepTarget.Duration -> 1
                is PracticeStepTarget.Bars -> 2
            },
            onSelect = { index ->
                onTargetChange(when (index) {
                    1 -> target as? PracticeStepTarget.Duration ?: PracticeStepTarget.Duration(5)
                    2 -> target as? PracticeStepTarget.Bars ?: PracticeStepTarget.Bars(8)
                    else -> PracticeStepTarget.None
                })
            },
        )
        AnimatedContent(
            targetState = target,
            contentKey = { when (it) { PracticeStepTarget.None -> 0; is PracticeStepTarget.Duration -> 1; is PracticeStepTarget.Bars -> 2 } },
            transitionSpec = { AppAnimations.fadeScaleTransform },
            label = "practiceTargetFields",
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) { shownTarget ->
            val requester = remember { BringIntoViewRequester() }
            val visible = transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible
            LaunchedEffect(visible) {
                if (visible && shownTarget != PracticeStepTarget.None) {
                    withFrameNanos { }
                    requester.bringIntoView()
                }
            }
            val stepper = Modifier.bringIntoViewRequester(requester).padding(bottom = spacingSmall)
            when (shownTarget) {
                PracticeStepTarget.None -> Unit
                is PracticeStepTarget.Duration -> ValueStepper(
                    modifier = stepper,
                    value = shownTarget.minutes,
                    onValueChange = { onTargetChange(PracticeStepTarget.Duration(it)) },
                    range = 1..PracticeSet.MAX_DURATION_MINUTES,
                    label = stringResource(Res.string.minutes),
                )
                is PracticeStepTarget.Bars -> ValueStepper(
                    modifier = stepper,
                    value = shownTarget.count,
                    onValueChange = { onTargetChange(PracticeStepTarget.Bars(it)) },
                    range = 1..PracticeSet.MAX_BARS,
                    label = stringResource(Res.string.bars),
                )
            }
        }
    }
}

@Composable
internal fun sessionCaption(
    session: ActivePracticeSession,
    isRecovered: Boolean,
    autoAdvance: Boolean,
    finalLabel: String = session.currentStep.preset.name,
): String {
    val upcoming = session.steps.getOrNull(session.currentStepIndex + 1)?.preset
    val next = when {
        isRecovered -> stringResource(Res.string.practice_session_recovered)
        session.pendingStepIndex != null -> stringResource(Res.string.practice_session_pending)
        session.cuedStepIndex != null -> listOf(
            stringResource(Res.string.gig_cued),
            session.steps[session.targetStepIndex].preset.name,
        ).joinToString(" · ")
        session.currentStepEdited -> stringResource(Res.string.practice_session_edited)
        upcoming != null -> stringResource(Res.string.practice_step_next_setup, upcoming.bpm, upcoming.timeSignature.label)
        else -> finalLabel
    }
    return if (autoAdvance && !isRecovered) {
        listOf(next, stringResource(Res.string.practice_auto_short)).joinToString(" · ")
    } else next
}

@Composable
fun PracticeSessionStrip(
    session: ActivePracticeSession,
    isRecovered: Boolean,
    autoAdvance: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onFinish: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val details = stringResource(Res.string.practice_session_details)
    val step = stringResource(Res.string.practice_session_step, session.currentStepIndex + 1, session.steps.size)
    val progress = sessionProgressLabel(session)
    val caption = sessionCaption(session, isRecovered, autoAdvance)
    val expanded = LocalDensity.current.fontScale >= 1.3f
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadiusLarge),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().focusRing()
                .clickable(onClickLabel = details, role = Role.Button, onClick = onOpen)
                .padding(spacingSmall),
            verticalArrangement = Arrangement.spacedBy(spacingSmall / 2),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SetIconButton(
                    icon = if (rtl) Lucide.ArrowRight else Lucide.ArrowLeft,
                    description = stringResource(Res.string.practice_session_previous),
                    enabled = session.currentStepIndex > 0 && session.pendingStepIndex == null,
                    onClick = onPrevious,
                )
                Column(
                    modifier = Modifier.weight(1f).heightIn(min = minimumTouchTargetSize),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacingSmall / 2, Alignment.CenterVertically),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacingSmall / 2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (expanded) step else listOf(step, progress).joinToString(" · "),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(Lucide.ChevronUp, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (expanded) Text(progress, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        maxLines = if (expanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SetIconButton(
                    icon = if (session.isLastStep) Lucide.Flag else if (rtl) Lucide.ArrowLeft else Lucide.ArrowRight,
                    description = stringResource(if (session.isLastStep) Res.string.practice_session_finish else Res.string.practice_session_next),
                    enabled = session.isLastStep || session.pendingStepIndex == null,
                    onClick = if (session.isLastStep) onFinish else onNext,
                )
            }
            SessionProgressTrack(session, Modifier.padding(horizontal = spacingSmall))
        }
    }
}

@Composable
internal fun SessionProgressTrack(session: ActivePracticeSession, modifier: Modifier = Modifier) {
    val fraction = when (val target = session.currentStep.target) {
        is PracticeStepTarget.Bars -> session.completedBars.toFloat() / target.count
        is PracticeStepTarget.Duration -> session.elapsedMillis.toFloat() / (target.minutes * 60_000L)
        PracticeStepTarget.None -> 0f
    }.coerceIn(0f, 1f)
    val fill by animateFloatAsState(fraction, AppAnimations.standard(), label = "stepGoal")
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(spacingSmall / 2),
    ) {
        session.steps.indices.forEach { index ->
            val current = index == session.currentStepIndex
            val value = when {
                index < session.currentStepIndex -> 1f
                current -> fill.coerceIn(0f, 1f)
                else -> 0f
            }
            Box(
                Modifier.weight(1f).height(spacingSmall / 2).clip(CircleShape)
                    .background(if (current) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f) else MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(Modifier.fillMaxWidth(value).height(spacingSmall / 2).background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}

@Composable
fun sessionProgressLabel(session: ActivePracticeSession): String {
    if (session.targetReached) return stringResource(Res.string.practice_session_target_reached)
    return when (val target = session.currentStep.target) {
        PracticeStepTarget.None -> stringResource(Res.string.practice_session_open_ended)
        is PracticeStepTarget.Duration -> stringResource(
            Res.string.practice_time_progress,
            TimestampMillisecondsFormatter.format(session.elapsedMillis),
            TimestampMillisecondsFormatter.format(target.minutes * 60_000L),
        )
        is PracticeStepTarget.Bars -> pluralStringResource(
            Res.plurals.session_bar_progress,
            target.count,
            session.completedBars,
            target.count,
        )
    }
}

@Composable
private fun SetIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    AppIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(minimumTouchTargetSize)
            .semantics { contentDescription = description },
    ) {
        Icon(icon, contentDescription = null)
    }
}

@Preview
@Composable
private fun PracticeAgainRowPreview() {
    MaterialTheme {
        PracticeAgainRow(
            practiceSet = previewSet().copy(lastCompletedAtEpochMillis = 100L),
            onClick = {},
        )
    }
}

@Preview
@Composable
private fun PracticeAgainRowLargeTextPreview() {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
        MaterialTheme {
            PracticeAgainRow(
                practiceSet = previewSet().copy(
                    name = "Daily foundations and repertoire transitions",
                    lastCompletedAtEpochMillis = 100L,
                ),
                onClick = {},
            )
        }
    }
}

@Preview
@Composable
private fun PracticeSetRowPreview() {
    MaterialTheme {
        PracticeSetRow(
            practiceSet = previewSet(),
            missingPresetCount = 0,
            isActive = false,
            isReordering = false,
            canMoveUp = false,
            canMoveDown = true,
            onStart = {},
            onResume = {},
            onEdit = {},
            onDelete = {},
            onMoveUp = {},
            onMoveDown = {},
        )
    }
}

@Preview
@Composable
private fun PracticeStepDetailsPreview() {
    MaterialTheme { PracticeStepDetails(previewPreset(), PracticeStepTarget.Duration(2)) }
}

@Preview
@Composable
private fun PracticeSetStepRowPreview() {
    MaterialTheme {
        PracticeSetStepRow(
            index = 0,
            step = previewSet().steps.first(),
            expanded = false,
            onToggle = {},
            preset = previewPreset(),
            isReordering = false,
            canMoveUp = false,
            canMoveDown = false,
            onTargetChange = {},
            onRemove = {},
            onMoveUp = {},
            onMoveDown = {},
        )
    }
}

@Preview
@Composable
private fun PracticeSessionStripPreview() {
    MaterialTheme {
        PracticeSessionStrip(
            session = ActivePracticeSession(
                id = "session-1",
                sourceSetId = "set-1",
                setName = "Daily foundations",
                steps = listOf(
                    com.merkost.metronome.practiceSets.ResolvedPracticeStep(
                        "step-1",
                        previewPreset(),
                        PracticeStepTarget.Bars(8),
                    ),
                ),
                currentStepIndex = 0,
                pendingStepIndex = null,
                elapsedMillis = 60_000L,
                completedBars = 4,
                playbackIntent = PracticePlaybackIntent.Running,
                targetReached = false,
                currentStepEdited = false,
                startedAtEpochMillis = 0L,
                lastCheckpointAtEpochMillis = 0L,
            ),
            isRecovered = false,
            onPrevious = {},
            autoAdvance = true,
            onFinish = {},
            onNext = {},
            onOpen = {},
        )
    }
}

private fun previewSet() = PracticeSet(
    id = "set-1",
    name = "Daily foundations",
    createdAtEpochMillis = 0L,
    updatedAtEpochMillis = 0L,
    lastStartedAtEpochMillis = null,
    lastCompletedAtEpochMillis = null,
    sortPosition = 0,
    steps = listOf(PracticeSetStep("step-1", "preset-1", PracticeStepTarget.Bars(8))),
)

private fun previewPreset() = PracticePreset(
    id = "preset-1",
    name = "Slow accents",
    createdAtEpochMillis = 0L,
    lastUsedAtEpochMillis = null,
    isFavourite = false,
    sortPosition = 0,
    bpm = 72,
    timeSignature = com.merkost.metronome.model.TimeSignature.FOUR_FOUR,
    subdivision = com.merkost.metronome.model.Subdivision.QUARTER,
    beats = com.merkost.metronome.model.TimeSignature.FOUR_FOUR.defaultBeats,
    countInEnabled = true,
)
