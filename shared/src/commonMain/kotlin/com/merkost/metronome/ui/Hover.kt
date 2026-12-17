package com.merkost.metronome.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp

const val HoverTintLight = 0.06f
const val HoverTintDark = 0.08f
const val HoverTintPressed = 0.10f

fun hoverTintAlpha(hovered: Boolean, pressed: Boolean, dark: Boolean): Float = when {
    pressed -> HoverTintPressed
    hovered -> if (dark) HoverTintDark else HoverTintLight
    else -> 0f
}

@Composable
internal fun Modifier.onFocusVisibleChanged(onChange: (Boolean) -> Unit): Modifier {
    val latest by rememberUpdatedState(onChange)
    val state = remember { FocusVisibility() }
    fun publish(visible: Boolean) {
        if (state.visible != visible) {
            state.visible = visible
            latest(visible)
        }
    }
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                when (event.type) {
                    PointerEventType.Press -> {
                        state.pointerDown = true
                        publish(false)
                    }
                    PointerEventType.Release -> state.pointerDown = false
                }
            }
        }
    }.onFocusChanged {
        state.focused = it.isFocused
        publish(it.isFocused && !state.pointerDown)
    }.onPreviewKeyEvent {
        if (state.focused && it.type == KeyEventType.KeyDown) publish(true)
        false
    }
}

private class FocusVisibility {
    var focused = false
    var pointerDown = false
    var visible = false
}

@Composable
internal fun Modifier.focusRing(shape: Shape = RoundedCornerShape(cornerRadiusLarge)): Modifier {
    var focused by remember { mutableStateOf(false) }
    val target = onFocusVisibleChanged { focused = it }
    if (!focused) return target
    return target
        .border(1.5.dp, MaterialTheme.colorScheme.onSurface, shape)
        .border(3.dp, MaterialTheme.colorScheme.surface, shape)
}

@Composable
fun Modifier.hoverTint(
    interactionSource: InteractionSource,
    shape: Shape = RoundedCornerShape(cornerRadiusLarge),
    enabled: Boolean = true,
    includePressed: Boolean = true,
): Modifier {
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val alpha by animateFloatAsState(
        targetValue = if (enabled) hoverTintAlpha(hovered, pressed && includePressed, dark) else 0f,
        animationSpec = AppAnimations.quick(),
        label = "hoverTint",
    )
    val ink = MaterialTheme.colorScheme.onSurface
    return this
        .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
        .drawWithContent {
            drawContent()
            if (alpha > 0f) {
                drawOutline(shape.createOutline(size, layoutDirection, this), ink.copy(alpha = alpha))
            }
        }
}
