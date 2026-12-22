package com.merkost.metronome.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.UIKit.UIApplication
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIWindow

@Composable
actual fun StageSystemBars(dark: Boolean) {
    DisposableEffect(dark) {
        val window = UIApplication.sharedApplication.keyWindow as UIWindow?
        val previous = window?.overrideUserInterfaceStyle
        window?.overrideUserInterfaceStyle =
            if (dark) UIUserInterfaceStyle.UIUserInterfaceStyleDark else UIUserInterfaceStyle.UIUserInterfaceStyleLight
        onDispose {
            if (previous != null) window.overrideUserInterfaceStyle = previous
        }
    }
}
