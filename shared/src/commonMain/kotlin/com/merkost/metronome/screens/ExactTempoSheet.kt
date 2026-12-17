package com.merkost.metronome.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import com.merkost.metronome.components.AppBottomSheet
import com.merkost.metronome.components.AppTextField
import com.merkost.metronome.components.ControlGrid
import com.merkost.metronome.model.MAX_BPM
import com.merkost.metronome.model.MIN_BPM
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.PressedScaleSurface
import com.merkost.metronome.ui.cornerRadiusMedium
import com.merkost.metronome.ui.minimumTouchTargetSize
import com.merkost.metronome.ui.pressScale
import com.merkost.metronome.ui.sheetButtonHeight
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.exact_decrease_five
import metronome.shared.generated.resources.exact_double
import metronome.shared.generated.resources.exact_error
import metronome.shared.generated.resources.exact_halve
import metronome.shared.generated.resources.exact_increase_five
import metronome.shared.generated.resources.exact_label
import metronome.shared.generated.resources.exact_range
import metronome.shared.generated.resources.exact_set_tempo
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun ExactTempoSheet(currentBpm: Int, onApply: (Int) -> Unit, onDismiss: () -> Unit) {
    AppBottomSheet(title = stringResource(Res.string.exact_set_tempo), onDismiss = onDismiss) { dismissAnimated ->
        ExactTempoContent(currentBpm, onApply, dismissAnimated)
    }
}

internal fun sanitizeTempoInput(text: String): String = text.filter { it.isDigit() }.take(3)

internal fun tempoInputShowsError(text: String): Boolean {
    if (text.isEmpty()) return false
    val value = text.toIntOrNull()
    return value == null || value !in MIN_BPM..MAX_BPM
}

@Composable
internal fun ExactTempoContent(currentBpm: Int, onApply: (Int) -> Unit, onDismiss: () -> Unit) {
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(currentBpm.toString(), selection = TextRange(0, currentBpm.toString().length)))
    }
    val bpm = input.text.toIntOrNull()
    val valid = bpm != null && bpm in MIN_BPM..MAX_BPM
    val focusRequester = remember { FocusRequester() }
    val applyInteraction = remember { MutableInteractionSource() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val apply: () -> Unit = {
        if (valid) {
            onApply(bpm)
            keyboard?.hide()
            onDismiss()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(spacingMedium)) {
        Text(
            stringResource(Res.string.exact_range, MIN_BPM, MAX_BPM),
            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.ContentOrLtr),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppTextField(
            value = input,
            onValueChange = { input = it.copy(text = sanitizeTempoInput(it.text)) },
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            label = stringResource(Res.string.exact_label),
            isError = tempoInputShowsError(input.text),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { apply() }),
        )
        val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, textDirection = TextDirection.Ltr)
        ControlGrid(TempoAdjustment.entries.map { it.label }, style) { index, cell ->
            val adjustment = TempoAdjustment.entries[index]
            val adjusted = bpm?.let(adjustment::applyTo)
            val adjustmentDescription = stringResource(adjustment.description)
            TextButton(
                onClick = {
                    adjusted?.let { value ->
                        val text = value.toString()
                        input = TextFieldValue(text, selection = TextRange(text.length))
                    }
                },
                enabled = adjusted != null,
                shape = RoundedCornerShape(cornerRadiusMedium),
                contentPadding = PaddingValues(spacingSmall),
                colors = ButtonDefaults.textButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = cell.heightIn(min = minimumTouchTargetSize)
                    .semantics { contentDescription = adjustmentDescription },
            ) {
                Text(adjustment.label, style = style)
            }
        }
        AnimatedVisibility(visible = tempoInputShowsError(input.text), enter = AppAnimations.expandEnter, exit = AppAnimations.shrinkExit) {
            Text(
                stringResource(Res.string.exact_error, MIN_BPM, MAX_BPM),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Button(
            onClick = apply,
            enabled = valid,
            modifier = Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight).pressScale(applyInteraction, PressedScaleSurface),
            interactionSource = applyInteraction,
        ) {
            Text(stringResource(Res.string.exact_set_tempo))
        }
    }
}

internal enum class TempoAdjustment(val label: String, val description: StringResource) {
    MINUS_FIVE("−5", Res.string.exact_decrease_five),
    HALF("÷2", Res.string.exact_halve),
    DOUBLE("×2", Res.string.exact_double),
    PLUS_FIVE("+5", Res.string.exact_increase_five);

    fun applyTo(bpm: Int): Int? {
        if (bpm !in MIN_BPM..MAX_BPM) return null
        val result = when (this) {
            MINUS_FIVE -> bpm - 5
            HALF -> bpm / 2
            DOUBLE -> bpm * 2
            PLUS_FIVE -> bpm + 5
        }
        return result.takeIf { it in MIN_BPM..MAX_BPM }
    }
}

@Preview
@Composable
private fun ExactTempoSheetPreview() {
    MaterialTheme { ExactTempoSheet(80, {}, {}) }
}

@Preview
@Composable
private fun ExactTempoContentPreview() {
    MaterialTheme { ExactTempoContent(80, {}, {}) }
}
