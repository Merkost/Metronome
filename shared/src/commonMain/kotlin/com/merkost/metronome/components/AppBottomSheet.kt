package com.merkost.metronome.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.merkost.metronome.navigation.AppPresentation
import com.merkost.metronome.navigation.LocalAppPresentation
import com.merkost.metronome.navigation.LocalAppViewportSize
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.cornerRadiusXLarge
import com.merkost.metronome.ui.horizontalPadding
import com.merkost.metronome.ui.isAppMotionReduced
import com.merkost.metronome.ui.maxContentWidth
import com.merkost.metronome.ui.spacingLarge
import com.merkost.metronome.ui.spacingSmall
import kotlinx.coroutines.launch
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.back
import metronome.shared.generated.resources.common_close_named
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import kotlin.math.roundToInt

@Composable
fun AppBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.(dismissAnimated: () -> Unit) -> Unit,
) {
    if (LocalAppPresentation.current == AppPresentation.Desktop) {
        DesktopAppSheet(title, onDismiss, onBack, content)
    } else {
        AppBottomSheetUi(title, onDismiss, onBack = onBack, content = content)
    }
}

@Composable
private fun DesktopAppSheet(
    title: String,
    onDismiss: () -> Unit,
    onBack: (() -> Unit)?,
    content: @Composable ColumnScope.(dismissAnimated: () -> Unit) -> Unit,
) {
    val viewport = LocalAppViewportSize.current
    val availableWidth = if (viewport.width.value.isFinite()) viewport.width else 720.dp
    val availableHeight = if (viewport.height.value.isFinite()) viewport.height else 784.dp
    val width = (availableWidth - horizontalPadding * 2).coerceIn(200.dp, maxContentWidth)
    val height = (availableHeight - spacingLarge * 2).coerceIn(200.dp, 720.dp)
    val reduced = isAppMotionReduced()
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    var closing by remember { mutableStateOf(false) }
    val initialFocus = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { progress.animateTo(1f, AppAnimations.emphasized()) }
    val dismissAnimated: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                progress.animateTo(0f, AppAnimations.quick())
                currentOnDismiss()
            }
        }
    }
    Dialog(onDismissRequest = onBack ?: dismissAnimated, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LaunchedEffect(Unit) { if (!hasFocus) initialFocus.requestFocus() }
        Surface(
            modifier = Modifier.width(width).heightIn(max = height)
                .onKeyEvent {
                    if (it.key == Key.Escape && it.type == KeyEventType.KeyDown &&
                        !it.isAltPressed && !it.isCtrlPressed && !it.isMetaPressed && !it.isShiftPressed
                    ) {
                        (onBack ?: dismissAnimated)()
                        true
                    } else false
                }
                .onFocusChanged { hasFocus = it.hasFocus }
                .focusRequester(initialFocus).focusable()
                .semantics { paneTitle = title }.graphicsLayer {
                alpha = progress.value
                scaleX = if (reduced) 1f else 0.97f + progress.value * 0.03f
                scaleY = scaleX
            },
            shape = RoundedCornerShape(cornerRadiusXLarge),
            color = MaterialTheme.colorScheme.surface,
            border = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            } else null,
        ) {
            Column {
                SheetHeader(title, dismissAnimated, onBack, enabled = !closing, modifier = Modifier.padding(vertical = spacingSmall))
                AppBottomSheetBody(
                    title = title,
                    onDismissAnimated = dismissAnimated,
                    modifier = Modifier.weight(1f, fill = false),
                    showTitle = false,
                    content = content,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppBottomSheetUi(
    title: String,
    onDismiss: () -> Unit,
    safeInsets: @Composable () -> WindowInsets = { WindowInsets.safeDrawing },
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.(dismissAnimated: () -> Unit) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val onClose by rememberUpdatedState(onDismiss)
    val dismissAnimated: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                try {
                    sheetState.hide()
                    onClose()
                } finally {
                    closing = false
                }
            }
        }
    }
    val sheetShape = RoundedCornerShape(topStart = cornerRadiusXLarge, topEnd = cornerRadiusXLarge)
    val darkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    ModalBottomSheet(
        modifier = Modifier.appBottomSheetSafeArea(safeInsets()) {
            if (sheetState.hasExpandedState) sheetState.requireOffset() else 0f
        },
        onDismissRequest = { if (!closing) (onBack ?: onDismiss)() },
        sheetState = sheetState,
        sheetMaxWidth = maxContentWidth,
        shape = sheetShape,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            val edge = MaterialTheme.colorScheme.outlineVariant
            Box(
                Modifier.fillMaxWidth().then(if (darkSurface) Modifier.sheetTopEdge(sheetShape, edge) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                BottomSheetDefaults.DragHandle()
            }
        },
        contentWindowInsets = { safeInsets().only(WindowInsetsSides.Bottom) },
    ) {
        AppBottomSheetBody(
            title, dismissAnimated, modifier = Modifier.weight(1f, fill = false),
            onBack = onBack, content = content,
        )
    }
}

internal fun Modifier.appBottomSheetSafeArea(insets: WindowInsets, rawOffset: () -> Float): Modifier =
    windowInsetsPadding(insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        .offset { IntOffset(0, -rawOffset().roundToInt().coerceAtMost(0)) }

@Composable
internal fun AppBottomSheetBody(
    title: String,
    onDismissAnimated: () -> Unit,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.(dismissAnimated: () -> Unit) -> Unit,
) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = maxContentWidth).fillMaxWidth()) {
            if (showTitle) {
                SheetHeader(title, onDismissAnimated, onBack, modifier = Modifier.padding(bottom = spacingSmall))
            }
            Column(
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = horizontalPadding, end = horizontalPadding, bottom = spacingLarge),
            ) {
                content(onDismissAnimated)
            }
        }
    }
}

@Composable
private fun SheetHeader(
    title: String,
    onClose: () -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    NavigationHeader(
        title = title,
        onBack = onBack,
        enabled = enabled,
        iconAction = true,
        modifier = modifier,
    ) {
        AppIconButton(onClick = onClose, enabled = enabled) {
            Icon(Lucide.X, stringResource(Res.string.common_close_named, title))
        }
    }
}

@Preview
@Composable
private fun SheetHeaderPreview() {
    MaterialTheme { SheetHeader(stringResource(Res.string.back), {}, {}) }
}

@Preview
@Composable
private fun AppBottomSheetBodyPreview() {
    MaterialTheme { AppBottomSheetBody("Pick your click.", {}) { Text("Preview a sound to find your rhythm.") } }
}

private fun Modifier.sheetTopEdge(shape: Shape, color: Color): Modifier = drawWithContent {
    drawContent()
    val stroke = 2.dp.toPx()
    val outline = shape.createOutline(Size(size.width, size.height * 100f), layoutDirection, this)
    drawOutline(outline, color, style = Stroke(stroke))
}
