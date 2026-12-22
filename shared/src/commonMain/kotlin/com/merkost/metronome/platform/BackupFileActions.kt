package com.merkost.metronome.platform

import androidx.compose.runtime.Composable
import com.merkost.metronome.backup.BackupExport
import com.merkost.metronome.model.UiText

@Composable
expect fun BackupFileActions(
    enabled: Boolean,
    export: suspend () -> BackupExport,
    onImport: (String) -> Unit,
    onMessage: (UiText) -> Unit,
)
