package com.merkost.metronome.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.spacingSmall
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun ProgressTrack(progress: Float, modifier: Modifier = Modifier) {
    val fill by animateFloatAsState(progress.coerceIn(0f, 1f), AppAnimations.standard(), label = "progressTrack")
    Box(
        modifier.fillMaxWidth().height(spacingSmall / 2).clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.24f))
            .clearAndSetSemantics {},
    ) {
        Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    }
}

@Preview
@Composable
private fun ProgressTrackPreview() {
    MaterialTheme { ProgressTrack(0.4f) }
}
