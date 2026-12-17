package com.merkost.metronome.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.merkost.metronome.ui.cornerRadiusLarge
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.spacingMedium
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.practice_session_storage_warning
import metronome.shared.generated.resources.retry
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun SessionStorageWarning(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onRetry,
        modifier = modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize)
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(cornerRadiusLarge),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(spacingMedium),
            horizontalArrangement = Arrangement.spacedBy(spacingMedium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.practice_session_storage_warning),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(stringResource(Res.string.retry), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Preview
@Composable
private fun SessionStorageWarningPreview() {
    MaterialTheme { SessionStorageWarning(onRetry = {}) }
}
