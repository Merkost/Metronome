package com.merkost.metronome.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Flag
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Square
import com.merkost.metronome.components.MyIconButton
import com.merkost.metronome.ui.rememberAppHaptics
import com.merkost.metronome.practiceSets.ActivePracticeSession
import com.merkost.metronome.ui.focusRing
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.sheetButtonHeight
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.gig_continue_set
import metronome.shared.generated.resources.gig_finish_confirm
import metronome.shared.generated.resources.gig_from_start
import metronome.shared.generated.resources.gig_go_now
import metronome.shared.generated.resources.gig_hold_to_unlock
import metronome.shared.generated.resources.gig_next_song
import metronome.shared.generated.resources.gig_previous_song
import metronome.shared.generated.resources.gig_start
import metronome.shared.generated.resources.gig_stop
import metronome.shared.generated.resources.gig_unlock
import org.jetbrains.compose.resources.stringResource

private const val UnlockHoldMillis = 1_000

private val stageActionHeight = 72.dp

private enum class StageControlMode { Locked, Cued, Stopped, Playing }

@Composable
internal fun StageControls(
    state: GigStageState,
    session: ActivePracticeSession,
    locked: Boolean,
    onLockedChange: (Boolean) -> Unit,
    actions: GigStageActions,
    modifier: Modifier = Modifier,
) {
    val mode = when {
        locked -> StageControlMode.Locked
        session.cuedStepIndex != null -> StageControlMode.Cued
        !state.metronome.playing -> StageControlMode.Stopped
        else -> StageControlMode.Playing
    }
    Box(modifier.heightIn(min = 96.dp), contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = { com.merkost.metronome.ui.AppAnimations.fadeThrough },
            label = "gigControls",
        ) { shown ->
            when (shown) {
                StageControlMode.Locked -> Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StageAction(
                        stringResource(if (state.metronome.playing) Res.string.gig_stop else Res.string.gig_start),
                        if (state.metronome.playing) Lucide.Square else Lucide.Play,
                        actions.onTogglePlayback,
                        Modifier.weight(1f),
                    )
                    HoldToUnlock(onUnlock = { onLockedChange(false) }, Modifier.weight(1.4f))
                }
                StageControlMode.Cued -> Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StageAction(
                        stringResource(Res.string.gig_stop),
                        Lucide.Square,
                        actions.onTogglePlayback,
                        Modifier.weight(1f),
                        primary = false,
                    )
                    StageAction(
                        stringResource(Res.string.gig_go_now),
                        if (LocalLayoutDirection.current == LayoutDirection.Rtl) Lucide.ArrowLeft else Lucide.ArrowRight,
                        actions.onGoNow,
                        Modifier.weight(1.3f),
                        enabled = session.pendingStepIndex == null,
                    )
                }
                StageControlMode.Stopped -> StageTransport(state, session, actions) {
                    StageAction(
                        stringResource(Res.string.gig_start),
                        Lucide.Play,
                        actions.onTogglePlayback,
                        Modifier.weight(1f),
                    )
                }
                StageControlMode.Playing -> StageTransport(state, session, actions) {
                    StageAction(
                        stringResource(Res.string.gig_stop),
                        Lucide.Square,
                        actions.onTogglePlayback,
                        Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StageTransport(
    state: GigStageState,
    session: ActivePracticeSession,
    actions: GigStageActions,
    center: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val ready = session.pendingStepIndex == null && !state.practice.finishing
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacingMedium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MyIconButton(
            if (rtl) Lucide.ArrowRight else Lucide.ArrowLeft,
            stringResource(Res.string.gig_previous_song),
            size = minimumTouchTargetSize + spacingMedium,
            enabled = ready && session.currentStepIndex > 0,
            onClick = actions.onPrevious,
        )
        center()
        MyIconButton(
            if (session.isLastStep) Lucide.Flag else if (rtl) Lucide.ArrowLeft else Lucide.ArrowRight,
            stringResource(if (session.isLastStep) Res.string.gig_finish_confirm else Res.string.gig_next_song),
            size = minimumTouchTargetSize + spacingMedium,
            enabled = session.isLastStep || ready,
            onClick = if (session.isLastStep) actions.onFinish else actions.onNext,
        )
    }
}

@Composable
private fun StageAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
    height: androidx.compose.ui.unit.Dp = stageActionHeight,
) {
    val haptics = rememberAppHaptics()
    val press = {
        haptics.confirm()
        onClick()
    }
    val large = LocalDensity.current.fontScale >= 1.4f
    val content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        Icon(icon, null, Modifier.padding(end = spacingSmall).size(22.dp))
        Text(
            label,
            style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    val sized = modifier.heightIn(min = height).focusRing(CircleShape)
    val padding = PaddingValues(horizontal = spacingMedium, vertical = spacingSmall)
    if (primary) {
        Button(press, sized, enabled = enabled, shape = CircleShape, contentPadding = padding, content = content)
    } else {
        OutlinedButton(
            press,
            sized,
            enabled = enabled,
            shape = CircleShape,
            colors = secondaryActionColors(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            contentPadding = padding,
            content = content,
        )
    }
}

@Composable
private fun secondaryActionColors() = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)

@Composable
internal fun StageResumeActions(actions: GigStageActions, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacingSmall),
    ) {
        StageAction(stringResource(Res.string.gig_continue_set), Lucide.Play, actions.onContinue, Modifier.fillMaxWidth())
        OutlinedButton(
            actions.onRestartSet,
            Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight),
            shape = CircleShape,
            colors = secondaryActionColors(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Text(stringResource(Res.string.gig_from_start), textAlign = TextAlign.Center)
        }
        androidx.compose.material3.TextButton(
            actions.onFinish,
            Modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize),
        ) {
            Text(stringResource(Res.string.gig_finish_confirm), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun HoldToUnlock(onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var hold by remember { mutableStateOf<Job?>(null) }
    val begin = {
        if (hold?.isActive != true) {
            hold = scope.launch {
                progress.animateTo(1f, tween(UnlockHoldMillis, easing = LinearEasing))
                onUnlock()
            }
        }
    }
    val release = {
        hold?.cancel()
        scope.launch { progress.animateTo(0f, SpringSpec(stiffness = Spring.StiffnessMedium)) }
        Unit
    }
    val label = stringResource(Res.string.gig_hold_to_unlock)
    val unlock = stringResource(Res.string.gig_unlock)
    Box(
        modifier
            .height(stageActionHeight)
            .focusRing(CircleShape)
            .onKeyEvent { event ->
                if (event.key != Key.Enter && event.key != Key.NumPadEnter && event.key != Key.Spacebar) {
                    false
                } else {
                    if (event.type == KeyEventType.KeyDown) begin() else if (event.type == KeyEventType.KeyUp) release()
                    true
                }
            }
            .focusable(interactionSource = remember { MutableInteractionSource() })
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
            .semantics {
                role = Role.Button
                contentDescription = label
                onLongClick(unlock) { onUnlock(); true }
                customActions = listOf(CustomAccessibilityAction(unlock) { onUnlock(); true })
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        begin()
                        tryAwaitRelease()
                        release()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(progress.value)
                .background(colors.primary.copy(alpha = 0.28f)),
        )
        Row(
            Modifier.padding(horizontal = spacingMedium).clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(spacingSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Lucide.Lock, null, Modifier.size(22.dp), tint = colors.primary)
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
