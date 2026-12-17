package com.merkost.metronome.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.staticCompositionLocalOf
import com.merkost.metronome.model.UiText
import com.merkost.metronome.model.resolve
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.backup_copy
import metronome.shared.generated.resources.session_storage_short
import org.jetbrains.compose.resources.getString

internal fun interface SessionBackup {
    suspend fun copy(): UiText
}

internal val LocalSessionBackup = staticCompositionLocalOf<SessionBackup?> { null }

internal suspend fun SnackbarHostState.showPracticeMessage(
    message: String,
    backup: SessionBackup?,
    saved: Boolean,
) {
    if (!saved || backup == null) {
        showSnackbar(message)
        return
    }
    val result = showSnackbar(
        message = getString(Res.string.session_storage_short),
        actionLabel = getString(Res.string.backup_copy),
        duration = SnackbarDuration.Long,
    )
    if (result == SnackbarResult.ActionPerformed) showSnackbar(backup.copy().resolve())
}
