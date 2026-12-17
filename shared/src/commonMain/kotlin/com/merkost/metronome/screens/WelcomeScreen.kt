package com.merkost.metronome.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Headphones
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.SlidersHorizontal
import com.composables.icons.lucide.Timer
import com.composables.icons.lucide.Volume2
import com.merkost.metronome.components.MetronomeMark
import com.merkost.metronome.components.OnboardingIllustration
import com.merkost.metronome.components.PageTextAction
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.PressedScaleSurface
import com.merkost.metronome.ui.horizontalPadding
import com.merkost.metronome.ui.maxContentWidth
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.pressScale
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.app_name
import metronome.shared.generated.resources.welcome_get_started
import metronome.shared.generated.resources.welcome_getting_ready
import metronome.shared.generated.resources.welcome_headline
import metronome.shared.generated.resources.welcome_hear_bar
import metronome.shared.generated.resources.welcome_listening
import metronome.shared.generated.resources.welcome_pace_body
import metronome.shared.generated.resources.welcome_pace_title
import metronome.shared.generated.resources.welcome_practice_body
import metronome.shared.generated.resources.welcome_practice_title
import metronome.shared.generated.resources.welcome_skip
import metronome.shared.generated.resources.welcome_sound_body
import metronome.shared.generated.resources.welcome_sound_title
import metronome.shared.generated.resources.welcome_tagline
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WelcomeScreen(
    isSaving: Boolean,
    error: String?,
    onComplete: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    hearing: Boolean = false,
    onHearBar: (() -> Unit)? = null,
) {
    val accessibilityLayout = LocalDensity.current.fontScale > 1.4f
    var completionPending by remember { mutableStateOf(false) }
    var lastError by remember { mutableStateOf(error) }
    val busy = isSaving || completionPending
    LaunchedEffect(error, isSaving) {
        if (error != null) {
            lastError = error
            if (!isSaving) completionPending = false
        }
    }
    val complete: (() -> Unit) -> Unit = { action ->
        if (!isSaving && !completionPending) {
            completionPending = true
            action()
        }
    }
    Scaffold(
        modifier = modifier,
        topBar = {
            Box(
                Modifier.fillMaxWidth().windowInsetsPadding(TopAppBarDefaults.windowInsets),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier.widthIn(max = maxContentWidth).fillMaxWidth()
                        .padding(horizontal = horizontalPadding, vertical = spacingSmall),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacingSmall),
                ) {
                    val brand = stringResource(Res.string.app_name)
                    MetronomeMark(
                        Modifier.size(28.dp).testTag("welcomeBrandMark").semantics {
                            if (accessibilityLayout) {
                                contentDescription = brand
                                heading()
                            }
                        },
                        MaterialTheme.colorScheme.primary,
                    )
                    if (accessibilityLayout) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        Text(
                            brand,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.weight(1f).testTag("welcomeWordmark").semantics { heading() },
                        )
                    }
                    PageTextAction(stringResource(Res.string.welcome_skip), { complete(onSkip) }, enabled = !busy)
                }
            }
        },
        bottomBar = {
            Box(
                Modifier.fillMaxWidth().windowInsetsPadding(
                    ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.widthIn(max = maxContentWidth).fillMaxWidth()
                        .padding(horizontal = horizontalPadding, vertical = spacingMedium),
                    verticalArrangement = Arrangement.spacedBy(spacingSmall),
                ) {
                    AnimatedVisibility(error != null, enter = AppAnimations.expandEnter, exit = AppAnimations.shrinkExit) {
                        Text(
                            (error ?: lastError).orEmpty(), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    if (onHearBar != null) {
                        OutlinedButton(
                            onClick = onHearBar,
                            enabled = !busy,
                            shape = CircleShape,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("welcomeHear"),
                        ) {
                            Icon(Lucide.Volume2, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(spacingSmall))
                            Text(stringResource(if (hearing) Res.string.welcome_listening else Res.string.welcome_hear_bar), fontWeight = FontWeight.SemiBold)
                        }
                    }
                    WelcomeAction(
                        label = stringResource(if (busy) Res.string.welcome_getting_ready else Res.string.welcome_get_started),
                        busy = busy,
                        onClick = { complete(onComplete) },
                    )
                }
            }
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.Center) {
            BoxWithConstraints(Modifier.widthIn(max = maxContentWidth).fillMaxSize()) {
                val compact = maxHeight < 360.dp
                val gap = if (compact) spacingSmall else spacingMedium
                val heroLimit = minOf(210.dp, maxHeight * if (accessibilityLayout) 0.22f else 0.30f)
                val headlineStyle = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge
                val feature = Modifier.heightIn(min = if (compact) minimumTouchTargetSize - spacingSmall else minimumTouchTargetSize)
                Layout(
                    modifier = Modifier.fillMaxSize().testTag("welcomeContent").verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPadding, vertical = gap),
                    content = {
                        OnboardingIllustration(Modifier.fillMaxWidth().testTag("welcomeGraphic"))
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (compact) spacingSmall / 2 else spacingSmall),
                        ) {
                            Text(
                                stringResource(Res.string.welcome_headline),
                                style = headlineStyle.copy(fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().semantics { heading() },
                            )
                            Text(
                                stringResource(Res.string.welcome_tagline),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
                            WelcomeFeature(Lucide.SlidersHorizontal, stringResource(Res.string.welcome_pace_title), stringResource(Res.string.welcome_pace_body), "pace", feature)
                            WelcomeFeature(Lucide.Headphones, stringResource(Res.string.welcome_sound_title), stringResource(Res.string.welcome_sound_body), "sound", feature)
                            WelcomeFeature(Lucide.Timer, stringResource(Res.string.welcome_practice_title), stringResource(Res.string.welcome_practice_body), "practice", feature)
                        }
                    },
                ) { (illustration, intro, list), constraints ->
                    val loose = constraints.copy(minHeight = 0)
                    val headline = intro.measure(loose)
                    val features = list.measure(loose)
                    val space = gap.roundToPx()
                    val textHeight = headline.height + features.height + space * 2
                    val remaining = (constraints.minHeight - textHeight).coerceAtLeast(minimumTouchTargetSize.roundToPx())
                    val heroHeight = minOf(remaining, heroLimit.roundToPx()).let {
                        if (accessibilityLayout && it < AccessibilityHeroMinimum.roundToPx()) 0 else it
                    }
                    val art = illustration.measure(loose.copy(minHeight = heroHeight, maxHeight = heroHeight))
                    val contentHeight = textHeight + art.height
                    val height = maxOf(constraints.minHeight, contentHeight)
                    layout(constraints.maxWidth, height) {
                        val top = (height - contentHeight) / 2
                        art.placeRelative(0, top)
                        headline.placeRelative(0, top + art.height + space)
                        features.placeRelative(0, top + contentHeight - features.height)
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeFeature(icon: ImageVector, title: String, description: String, tag: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().testTag("welcomeFeature-$tag")
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacingMedium),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WelcomeAction(label: String, busy: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
    val labelCandidates = listOf(stringResource(Res.string.welcome_get_started), stringResource(Res.string.welcome_getting_ready))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val textWidth = with(density) { (maxWidth - spacingMedium * 2 - spacingSmall - 24.dp).roundToPx().coerceAtLeast(1) }
        val textHeight = with(density) {
            labelCandidates.maxOf {
                measurer.measure(AnnotatedString(it), style, constraints = Constraints(maxWidth = textWidth)).size.height
            }.toDp()
        }
        Button(
            onClick = onClick, enabled = !busy, interactionSource = interaction, shape = CircleShape,
            contentPadding = PaddingValues(horizontal = spacingMedium, vertical = spacingSmall),
            modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).testTag("welcomeAction").pressScale(interaction, PressedScaleSurface),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacingSmall)) {
                AnimatedContent(label, modifier = Modifier.weight(1f).height(textHeight), transitionSpec = { AppAnimations.fadeThroughFixedSize }, label = "welcomeActionLabel") {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                        Text(it, style = style)
                    }
                }
                Box(Modifier.size(24.dp).testTag("welcomeActionIndicator"), contentAlignment = Alignment.Center) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                    else Icon(if (LocalLayoutDirection.current == LayoutDirection.Rtl) Lucide.ArrowLeft else Lucide.ArrowRight, contentDescription = null)
                }
            }
        }
    }
}

@Preview
@Composable
private fun WelcomeScreenPreview() {
    MaterialTheme { WelcomeScreen(false, null, {}, {}) }
}

private val AccessibilityHeroMinimum = 112.dp
