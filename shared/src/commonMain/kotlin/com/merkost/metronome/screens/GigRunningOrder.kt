package com.merkost.metronome.screens

import metronome.shared.generated.resources.gig_options_open
import com.composables.icons.lucide.SlidersHorizontal
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Flag
import com.composables.icons.lucide.Lucide
import com.merkost.metronome.components.MySecondaryButton
import com.merkost.metronome.practiceSets.ActivePracticeSession
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.focusRing
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.sheetButtonHeight
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.theme.alignContentToStart
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.gig_finish_confirm
import metronome.shared.generated.resources.gig_status_cued
import metronome.shared.generated.resources.gig_status_now
import metronome.shared.generated.resources.gig_status_played
import metronome.shared.generated.resources.tempo_with_caption
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun GigRunningOrderContent(
    session: ActivePracticeSession,
    onSelect: (Int) -> Unit,
    onFinish: () -> Unit,
    onCustomize: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
        session.steps.forEachIndexed { index, step ->
            val current = index == session.currentStepIndex
            val status = when {
                index == session.cuedStepIndex || index == session.pendingStepIndex -> stringResource(Res.string.gig_status_cued)
                current -> stringResource(Res.string.gig_status_now)
                index < session.currentStepIndex -> stringResource(Res.string.gig_status_played)
                else -> null
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize + spacingSmall)
                    .clip(RoundedCornerShape(cornerRadiusLarge))
                    .background(if (current) colors.primaryContainer else colors.surfaceContainerLow)
                    .focusRing(RoundedCornerShape(cornerRadiusLarge))
                    .clickable(role = Role.Button) { onSelect(index) }
                    .padding(horizontal = spacingMedium, vertical = spacingSmall),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacingMedium - spacingSmall / 2),
            ) {
                val content = if (current) colors.onPrimaryContainer else colors.onSurface
                Text(
                    "${index + 1}",
                    modifier = Modifier.widthIn(min = 20.dp),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = content.copy(alpha = 0.72f),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        step.preset.name,
                        style = MaterialTheme.typography.titleMedium.alignContentToStart(),
                        fontWeight = FontWeight.Bold,
                        color = content,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOf(
                            stringResource(Res.string.tempo_with_caption, step.preset.bpm, step.preset.timeSignature.label),
                            step.note,
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall.alignContentToStart(),
                        color = content.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (status != null) {
                    Text(status, style = MaterialTheme.typography.labelMedium, color = content.copy(alpha = 0.72f))
                }
            }
        }
        SheetAction(stringResource(Res.string.gig_options_open), Lucide.SlidersHorizontal, onCustomize)
        SheetAction(stringResource(Res.string.gig_finish_confirm), Lucide.Flag, onFinish)
    }
}

@Composable
internal fun SheetAction(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    MySecondaryButton(
        modifier = modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize),
        onClick = onClick,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight).padding(horizontal = spacingMedium, vertical = spacingSmall),
            horizontalArrangement = Arrangement.spacedBy(spacingSmall, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = colors.primary)
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
