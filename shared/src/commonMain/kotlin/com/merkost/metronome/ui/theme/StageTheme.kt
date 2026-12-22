package com.merkost.metronome.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.merkost.metronome.gig.StageLook
import com.merkost.metronome.platform.resolveDynamicColorScheme

@Composable
internal fun stageColorScheme(look: StageLook, palette: AppColorScheme): ColorScheme = when (look) {
    StageLook.Theme -> MaterialTheme.colorScheme
    StageLook.Dark -> {
        val dynamic = if (palette == AppColorScheme.MATERIAL3) resolveDynamicColorScheme(true) else null
        dynamic ?: brandedColorScheme(palette, palette.darkColor, darkTheme = true)
    }
    StageLook.Contrast -> brandedColorScheme(AppColorScheme.BLACKNWHITE, AppColorScheme.BLACKNWHITE.darkColor, darkTheme = true)
}

@Composable
internal fun StageTheme(look: StageLook, palette: AppColorScheme, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = stageColorScheme(look, palette), typography = MaterialTheme.typography, content = content)
}
