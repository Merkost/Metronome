package com.merkost.metronome.components

import com.merkost.metronome.ui.theme.alignContentToStart
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.merkost.metronome.ui.focusRing
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.PressedScaleSurface
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.pressScale
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.statusStripHeight
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.main_stop
import org.jetbrains.compose.resources.stringResource

data class StatusStripAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
)

@Composable
fun StatusStrip(
    icon: ImageVector,
    title: String,
    caption: String,
    progress: Float,
    accent: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onStop: (() -> Unit)? = null,
    titleModifier: Modifier = Modifier,
    description: String? = null,
    onClickLabel: String? = null,
    stopLabel: String = stringResource(Res.string.main_stop),
    action: StatusStripAction? = null,
) {
    val textSemantics = if (description != null) Modifier.clearAndSetSemantics {} else Modifier
    val interactionSource = remember { MutableInteractionSource() }
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = AppAnimations.Calm,
        label = "stripProgress"
    )

    Surface(
        shape = RoundedCornerShape(cornerRadiusLarge),
        color = accent.copy(alpha = 0.10f),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = statusStripHeight)
            .pressScale(interactionSource, pressedScale = PressedScaleSurface)
            .clip(RoundedCornerShape(cornerRadiusLarge))
            .drawBehind {
                val width = size.width * animatedProgress.coerceIn(0f, 1f)
                drawRect(
                    color = accent.copy(alpha = 0.13f),
                    topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f, 0f),
                    size = size.copy(width = width),
                )
            }
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .then(
                if (onClick != null) {
                    Modifier.focusRing().clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClickLabel = onClickLabel,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = spacingMedium, end = spacingSmall)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(spacingSmall))
            Column(Modifier.weight(1f).padding(vertical = spacingSmall)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.alignContentToStart().copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    modifier = titleModifier.then(textSemantics),
                )
                AnimatedContent(
                    targetState = caption,
                    transitionSpec = { AppAnimations.fadeThrough },
                    label = "stripCaption",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall.alignContentToStart(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = textSemantics,
                    )
                }
            }
            if (action != null) {
                Spacer(Modifier.width(spacingSmall / 2))
                AppIconButton(onClick = action.onClick, modifier = Modifier.size(minimumTouchTargetSize)) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = action.label,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (onStop != null) {
                Spacer(Modifier.width(spacingSmall / 2))
                AppIconButton(onClick = onStop, modifier = Modifier.size(minimumTouchTargetSize)) {
                    Icon(
                        imageVector = Lucide.X,
                        contentDescription = stopLabel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                Spacer(Modifier.width(spacingSmall))
            }
        }
    }
}
