package com.merkost.metronome.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.merkost.metronome.ui.AppAnimations
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Lucide
import com.merkost.metronome.navigation.AppPresentation
import com.merkost.metronome.navigation.LocalAppPresentation
import com.merkost.metronome.ui.desktopContentWidth
import com.merkost.metronome.ui.horizontalPadding
import com.merkost.metronome.ui.maxContentWidth
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.spacingLarge
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.back
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun pageContentWidth(): Dp =
    if (LocalAppPresentation.current == AppPresentation.Desktop) desktopContentWidth else maxContentWidth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    snackbarHost: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (contentPadding: PaddingValues) -> Unit,
) {
    if (LocalAppPresentation.current == AppPresentation.Desktop) {
        Scaffold(modifier = modifier, snackbarHost = snackbarHost) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = desktopContentWidth)
                            .fillMaxWidth()
                            .padding(
                                start = horizontalPadding,
                                end = horizontalPadding,
                                top = spacingLarge,
                                bottom = spacingMedium,
                            ),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(spacingMedium),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacingSmall / 2)) {
                            Text(
                                title,
                                modifier = Modifier.semantics { heading() },
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            if (subtitle != null) {
                                Text(
                                    subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        actions()
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) { content(PaddingValues()) }
            }
        }
    } else {
        val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
        Scaffold(
            modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            snackbarHost = snackbarHost,
            topBar = { PageTopBar(title, onBack, actions = actions, scrolled = scrollBehavior.state.contentOffset < -0.5f) },
        ) { contentPadding -> content(contentPadding) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PageTopBar(
    title: String,
    onBack: () -> Unit,
    enabled: Boolean = true,
    scrolled: Boolean = false,
    actions: @Composable RowScope.() -> Unit,
) {
    val dividerAlpha by animateFloatAsState(if (scrolled) 1f else 0f, AppAnimations.standard(), label = "pageTopBarDivider")
    Box(
        Modifier.fillMaxWidth().windowInsetsPadding(TopAppBarDefaults.windowInsets),
        contentAlignment = Alignment.TopCenter,
    ) {
        NavigationHeader(
            title = title,
            onBack = onBack,
            enabled = enabled,
            modifier = Modifier.widthIn(max = maxContentWidth).padding(vertical = spacingSmall),
            actions = actions,
        )
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.dp)
                .graphicsLayer { alpha = dividerAlpha }
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
    }
}

@Composable
internal fun NavigationHeader(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconAction: Boolean = false,
    actions: @Composable RowScope.() -> Unit,
) {
    Layout(
        modifier = modifier.fillMaxWidth().heightIn(min = minimumTouchTargetSize),
        content = {
            Box {
                if (onBack != null) {
                    AppIconButton(onClick = onBack, enabled = enabled) {
                        Icon(
                            if (LocalLayoutDirection.current == LayoutDirection.Rtl) Lucide.ArrowRight else Lucide.ArrowLeft,
                            contentDescription = stringResource(Res.string.back),
                        )
                    }
                }
            }
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge.copy(lineHeight = 1.2.em),
                fontWeight = FontWeight.Bold,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = with(LocalDensity.current) { 28.dp.toSp().value.coerceAtMost(14f).sp },
                    maxFontSize = with(LocalDensity.current) { 40.dp.toSp().value.coerceAtMost(22f).sp },
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        },
    ) { (back, label, controls), constraints ->
        val width = constraints.maxWidth
        val gap = spacingSmall.roundToPx()
        val margin = horizontalPadding.roundToPx()
        val iconInset = gap / 2
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val navigation = back.measure(loose)
        val start = if (onBack == null) margin else navigation.width + iconInset * 2
        val end = if (iconAction) iconInset else margin
        val trailing = controls.measure(loose.copy(maxWidth = (width - start - end).coerceAtLeast(0)))
        val inline = (width - start - end - trailing.width - if (trailing.width > 0) gap else 0).coerceAtLeast(0)
        val stack = !iconAction && trailing.width > 0 && inline < label.minIntrinsicWidth(Constraints.Infinity)
        val titleWidth = if (stack) (width - margin * 2).coerceAtLeast(0) else inline
        val heading = label.measure(loose.copy(maxWidth = titleWidth))
        val controlsHeight = maxOf(navigation.height, trailing.height)
        val height = if (stack) controlsHeight + gap + heading.height else maxOf(controlsHeight, heading.height)
        val total = height.coerceIn(constraints.minHeight, constraints.maxHeight)
        val rowHeight = if (stack) controlsHeight else total
        layout(width, total) {
            navigation.placeRelative(iconInset, (rowHeight - navigation.height) / 2)
            if (stack) heading.placeRelative(margin, controlsHeight + gap)
            else heading.placeRelative(start, (total - heading.height) / 2)
            trailing.placeRelative(width - end - trailing.width, (rowHeight - trailing.height) / 2)
        }
    }
}

@Composable
internal fun PageTextAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.widthIn(min = minimumTouchTargetSize).heightIn(min = minimumTouchTargetSize),
        contentPadding = PaddingValues(vertical = spacingSmall),
        enabled = enabled,
    ) {
        Text(label, modifier = Modifier.widthIn(min = minimumTouchTargetSize), textAlign = TextAlign.End)
    }
}

@Preview
@Composable
private fun PageTextActionPreview() {
    MaterialTheme { PageTextAction(stringResource(Res.string.back), {}) }
}

@Preview
@Composable
private fun PageTopBarPreview() {
    MaterialTheme { PageTopBar(stringResource(Res.string.back), {}) {} }
}

@Preview
@Composable
private fun NavigationHeaderPreview() {
    MaterialTheme { NavigationHeader(stringResource(Res.string.back), {}) {} }
}
