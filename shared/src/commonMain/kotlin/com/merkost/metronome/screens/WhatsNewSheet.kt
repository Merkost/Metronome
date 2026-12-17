package com.merkost.metronome.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Timer
import com.composables.icons.lucide.AudioLines
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Languages
import com.merkost.metronome.components.AppBottomSheet
import com.merkost.metronome.ui.appearIn
import com.merkost.metronome.whatsnew.RELEASE_NOTES_VERSION
import com.merkost.metronome.ui.sheetButtonHeight
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.whats_new_dismiss
import metronome.shared.generated.resources.whats_new_timer_body
import metronome.shared.generated.resources.whats_new_timer_title
import metronome.shared.generated.resources.whats_new_languages_body
import metronome.shared.generated.resources.whats_new_languages_title
import metronome.shared.generated.resources.whats_new_accents_body
import metronome.shared.generated.resources.whats_new_accents_title
import metronome.shared.generated.resources.whats_new_subtitle
import metronome.shared.generated.resources.whats_new_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private data class ReleaseHighlight(
    val icon: ImageVector,
    val title: StringResource,
    val body: StringResource,
)

private val RELEASE_HIGHLIGHTS = listOf(
    ReleaseHighlight(Lucide.Languages, Res.string.whats_new_languages_title, Res.string.whats_new_languages_body),
    ReleaseHighlight(Lucide.AudioLines, Res.string.whats_new_accents_title, Res.string.whats_new_accents_body),
    ReleaseHighlight(Lucide.Timer, Res.string.whats_new_timer_title, Res.string.whats_new_timer_body),
)

private const val HIGHLIGHT_STAGGER_MILLIS = 55

@Composable
fun WhatsNewSheet(onDismiss: () -> Unit, onBack: (() -> Unit)? = null) {
    AppBottomSheet(title = stringResource(Res.string.whats_new_title), onDismiss = onDismiss, onBack = onBack) { dismissAnimated ->
        Column(verticalArrangement = Arrangement.spacedBy(spacingMedium)) {
            Text(
                text = stringResource(Res.string.whats_new_subtitle, RELEASE_NOTES_VERSION),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.appearIn(),
            )
            RELEASE_HIGHLIGHTS.forEachIndexed { index, highlight ->
                HighlightRow(
                    highlight = highlight,
                    modifier = Modifier.appearIn(delayMillis = HIGHLIGHT_STAGGER_MILLIS * (index + 1)),
                )
            }
            Button(
                onClick = dismissAnimated,
                shape = CircleShape,
                modifier = Modifier
                    .appearIn(delayMillis = HIGHLIGHT_STAGGER_MILLIS * (RELEASE_HIGHLIGHTS.size + 1))
                    .fillMaxWidth()
                    .heightIn(min = sheetButtonHeight),
            ) {
                Text(stringResource(Res.string.whats_new_dismiss), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun HighlightRow(
    highlight: ReleaseHighlight,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacingMedium),
    ) {
        Icon(
            imageVector = highlight.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp).size(20.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacingSmall / 2),
        ) {
            Text(
                text = stringResource(highlight.title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(highlight.body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
