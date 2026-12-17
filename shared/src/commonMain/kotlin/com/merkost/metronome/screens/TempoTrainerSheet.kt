package com.merkost.metronome.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import com.composables.icons.lucide.ArrowDownUp
import com.composables.icons.lucide.Lucide
import com.merkost.metronome.components.AppBottomSheet
import com.merkost.metronome.components.AppIconButton
import com.merkost.metronome.components.ChoiceGrid
import com.merkost.metronome.components.ControlGrid
import com.merkost.metronome.components.MySecondaryButton
import com.merkost.metronome.components.ProgressTrack
import com.merkost.metronome.components.ValueStepper
import com.merkost.metronome.components.valueStepperWidth
import com.merkost.metronome.model.GapTrainerConfig
import com.merkost.metronome.model.GradualTempoConfig
import com.merkost.metronome.model.MAX_BPM
import com.merkost.metronome.model.MIN_BPM
import com.merkost.metronome.model.TempoStepMode
import com.merkost.metronome.model.asString
import com.merkost.metronome.model.trainerProgressCaption
import com.merkost.metronome.model.trainerRuleCaption
import com.merkost.metronome.model.trainerSummaryFor
import com.merkost.metronome.ui.AnimatedNumberText
import com.merkost.metronome.ui.AppAnimations
import com.merkost.metronome.ui.sheetButtonHeight
import com.merkost.metronome.ui.spacingMedium
import com.merkost.metronome.ui.spacingSmall
import com.merkost.metronome.ui.theme.alignContentToStart
import metronome.shared.generated.resources.Res
import metronome.shared.generated.resources.gap_title
import metronome.shared.generated.resources.hub_tempo_trainer
import metronome.shared.generated.resources.trainer_bars_count
import metronome.shared.generated.resources.trainer_bpm
import metronome.shared.generated.resources.trainer_different_tempos
import metronome.shared.generated.resources.trainer_edit_settings
import metronome.shared.generated.resources.trainer_every
import metronome.shared.generated.resources.trainer_gap_hint
import metronome.shared.generated.resources.trainer_gap_mute
import metronome.shared.generated.resources.trainer_gap_play
import metronome.shared.generated.resources.trainer_gap_start
import metronome.shared.generated.resources.trainer_gap_start_and_play
import metronome.shared.generated.resources.trainer_gap_stop
import metronome.shared.generated.resources.trainer_reset_to
import metronome.shared.generated.resources.trainer_start
import metronome.shared.generated.resources.trainer_start_and_play
import metronome.shared.generated.resources.trainer_start_button
import metronome.shared.generated.resources.trainer_step
import metronome.shared.generated.resources.trainer_stop_keep
import metronome.shared.generated.resources.trainer_swap
import metronome.shared.generated.resources.trainer_target
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private val INCREMENT_OPTIONS = listOf(1, 2, 3, 5)
private val BARS_OPTIONS = listOf(1, 2, 4, 8)
private val GAP_PLAY_OPTIONS = listOf(2, 4, 8)
private val GAP_MUTE_OPTIONS = listOf(1, 2, 4)

@Composable
internal fun TempoTrainerSheet(
    currentBpm: Int,
    beatsPerBar: Int,
    isPlaying: Boolean,
    activeConfig: GradualTempoConfig?,
    currentBar: Int,
    lastConfig: GradualTempoConfig?,
    activeGapConfig: GapTrainerConfig?,
    onStartTrainer: (GradualTempoConfig) -> Unit,
    onStopTrainer: (resetToStart: Boolean) -> Unit,
    onStepTrainerForward: () -> Unit,
    onStepTrainerBack: () -> Unit,
    onDismiss: () -> Unit,
    onBack: (() -> Unit)?,
) {
    AppBottomSheet(stringResource(Res.string.hub_tempo_trainer), onDismiss, onBack) { dismissAnimated ->
        var lastActiveConfig by remember { mutableStateOf(activeConfig) }
        LaunchedEffect(activeConfig) {
            activeConfig?.let { lastActiveConfig = it }
        }

        var editing by remember { mutableStateOf(false) }
        AnimatedContent(
            targetState = activeConfig != null && !editing,
            transitionSpec = { AppAnimations.fadeScaleTransform },
            label = "trainerSectionMode"
        ) { active ->
            val shownConfig = activeConfig ?: lastActiveConfig
            if (active && shownConfig != null) {
                ActiveTrainerContent(
                    config = shownConfig,
                    currentBpm = currentBpm,
                    currentBar = currentBar,
                    isPlaying = isPlaying,
                    gapRunning = activeGapConfig != null,
                    onStepForward = onStepTrainerForward,
                    onStepBack = onStepTrainerBack,
                    onStopKeep = {
                        onStopTrainer(false)
                        dismissAnimated()
                    },
                    onStopReset = {
                        onStopTrainer(true)
                        dismissAnimated()
                    },
                    onEdit = { editing = true },
                )
            } else {
                TrainerConfigContent(
                    currentBpm = currentBpm,
                    beatsPerBar = beatsPerBar,
                    isPlaying = isPlaying,
                    seedConfig = activeConfig ?: lastConfig,
                    gapCycleBars = activeGapConfig?.cycleBars,
                    onStartTrainer = {
                        onStartTrainer(it)
                        dismissAnimated()
                    },
                )
            }
        }
    }
}

@Composable
internal fun GapTrainerSheet(
    isPlaying: Boolean,
    activeGapConfig: GapTrainerConfig?,
    lastGapConfig: GapTrainerConfig?,
    onStartGapTrainer: (GapTrainerConfig) -> Unit,
    onUpdateGapTrainer: (GapTrainerConfig) -> Unit,
    onStopGapTrainer: () -> Unit,
    onDismiss: () -> Unit,
    onBack: (() -> Unit)?,
) {
    AppBottomSheet(stringResource(Res.string.gap_title), onDismiss, onBack) { dismissAnimated ->
        GapTrainerContent(
            isPlaying = isPlaying,
            activeConfig = activeGapConfig,
            seedConfig = lastGapConfig,
            onUpdate = onUpdateGapTrainer,
            onStartAndDismiss = {
                onStartGapTrainer(it)
                dismissAnimated()
            },
            onStop = onStopGapTrainer,
        )
    }
}

@Composable
private fun SectionCaption(text: String, centered: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.alignContentToStart(),
        textAlign = if (centered) TextAlign.Center else null,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun AnimatedSectionCaption(text: String) {
    AnimatedContent(
        targetState = text,
        transitionSpec = { AppAnimations.fadeThrough },
        label = "sectionCaption",
    ) { caption ->
        SectionCaption(caption, centered = true)
    }
}

@Composable
private fun OptionChipsRow(
    label: String,
    options: List<Int>,
    selected: Int,
    display: @Composable (Int) -> String,
    onSelect: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ChoiceGrid(
            labels = options.map { display(it) },
            selectedIndex = options.indexOf(selected),
            onSelect = { onSelect(options[it]) },
        )
    }
}

@Composable
internal fun TrainerConfigContent(
    currentBpm: Int,
    beatsPerBar: Int,
    isPlaying: Boolean,
    seedConfig: GradualTempoConfig?,
    gapCycleBars: Int? = null,
    onStartTrainer: (GradualTempoConfig) -> Unit,
) {
    var startBpm by remember { mutableStateOf(seedConfig?.startBpm ?: currentBpm) }
    var endBpm by remember {
        mutableStateOf(seedConfig?.endBpm ?: if (currentBpm == MAX_BPM) currentBpm - 40 else (currentBpm + 40).coerceAtMost(MAX_BPM))
    }
    var increment by remember { mutableStateOf(seedConfig?.increment ?: 2) }
    var barsPerStep by remember { mutableStateOf(seedConfig?.barsPerStep ?: 4) }
    var stepMode by remember { mutableStateOf(seedConfig?.stepMode ?: TempoStepMode.BARS) }

    var editingStart by remember { mutableStateOf<Boolean?>(null) }
    editingStart?.let { start ->
        ExactTempoSheet(
            currentBpm = if (start) startBpm else endBpm,
            onApply = { if (start) startBpm = it else endBpm = it },
            onDismiss = { editingStart = null },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(spacingMedium)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacingSmall),
        ) {
            TrainerTempoFields(
                startBpm = startBpm,
                endBpm = endBpm,
                onStartChange = { startBpm = it },
                onEndChange = { endBpm = it },
                onEnterTempo = { editingStart = it },
                modifier = Modifier.weight(1f),
            )
            AppIconButton(
                onClick = {
                    val previous = startBpm
                    startBpm = endBpm
                    endBpm = previous
                },
                enabled = startBpm != endBpm,
            ) {
                Icon(Lucide.ArrowDownUp, contentDescription = stringResource(Res.string.trainer_swap))
            }
        }

        OptionChipsRow(
            label = stringResource(Res.string.trainer_step),
            options = INCREMENT_OPTIONS,
            selected = increment,
            display = { if (endBpm >= startBpm) "+$it" else "−$it" },
            onSelect = { increment = it },
        )
        TrainerStepModeRow(
            selected = stepMode,
            gapRunning = gapCycleBars != null,
            barsPerStep = barsPerStep,
            onSelect = { mode ->
                stepMode = mode
                when (mode) {
                    TempoStepMode.BARS -> if (barsPerStep !in BARS_OPTIONS) barsPerStep = 4
                    TempoStepMode.GAP_CYCLE -> barsPerStep = gapCycleBars ?: barsPerStep
                    TempoStepMode.MANUAL -> Unit
                }
            },
        )
        if (stepMode == TempoStepMode.BARS) {
            OptionChipsRow(
                label = stringResource(Res.string.trainer_every),
                options = BARS_OPTIONS,
                selected = barsPerStep,
                display = { pluralStringResource(Res.plurals.trainer_bars_count, it, it) },
                onSelect = { barsPerStep = it },
            )
        }

        val config = GradualTempoConfig(startBpm, endBpm, increment, barsPerStep, stepMode)
        if (startBpm == endBpm) {
            Text(stringResource(Res.string.trainer_different_tempos), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        } else {
            SectionCaption(trainerSummaryFor(config, beatsPerBar).asString())
        }

        Button(
            onClick = { onStartTrainer(config) },
            enabled = startBpm != endBpm,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight),
        ) {
            Text(
                text = stringResource(if (isPlaying) Res.string.trainer_start_button else Res.string.trainer_start_and_play),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun TrainerTempoFields(
    startBpm: Int,
    endBpm: Int,
    onStartChange: (Int) -> Unit,
    onEndChange: (Int) -> Unit,
    onEnterTempo: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val start = stringResource(Res.string.trainer_start)
    val target = stringResource(Res.string.trainer_target)
    val style = MaterialTheme.typography.labelLarge.alignContentToStart()
    val measurer = rememberTextMeasurer()
    val labelWidth = maxOf(measurer.measure(start, style).size.width, measurer.measure(target, style).size.width)
    val required = with(LocalDensity.current) { labelWidth.toDp() } + spacingSmall + valueStepperWidth()
    BoxWithConstraints(modifier) {
        val stacked = LocalDensity.current.fontScale >= 1.3f || required > maxWidth
        Column(verticalArrangement = Arrangement.spacedBy(spacingSmall)) {
            listOf(true, false).forEach { isStart ->
                val label = if (isStart) start else target
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacingSmall, Alignment.CenterHorizontally),
                ) {
                    if (!stacked) {
                        Text(
                            text = label,
                            style = style,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    ValueStepper(
                        value = if (isStart) startBpm else endBpm,
                        onValueChange = if (isStart) onStartChange else onEndChange,
                        range = MIN_BPM..MAX_BPM,
                        label = label.takeIf { stacked },
                        controlName = label,
                        onEnterTempo = { onEnterTempo(isStart) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ActiveTrainerContent(
    config: GradualTempoConfig,
    currentBpm: Int,
    currentBar: Int,
    isPlaying: Boolean,
    gapRunning: Boolean,
    onStepForward: () -> Unit,
    onStepBack: () -> Unit,
    onStopKeep: () -> Unit,
    onStopReset: () -> Unit,
    onEdit: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(spacingMedium),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedNumberText(
                    value = currentBpm,
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                )
                Spacer(Modifier.width(spacingSmall))
                Text(
                    text = stringResource(Res.string.trainer_bpm),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ProgressTrack(config.progressFor(currentBpm), Modifier.padding(vertical = spacingSmall))
            val rule = trainerRuleCaption(config).asString()
            val measurer = rememberTextMeasurer()
            val captionStyle = MaterialTheme.typography.bodySmall.alignContentToStart()
            BoxWithConstraints(contentAlignment = Alignment.Center) {
                val fits = measurer.measure(rule, captionStyle).size.width <= constraints.maxWidth
                SectionCaption(if (fits) rule else rule.replace(" · ", "\n"), centered = true)
            }
            AnimatedSectionCaption(
                trainerProgressCaption(config, currentBpm, currentBar, isPlaying, gapRunning).asString(),
            )
        }

        if (config.stepMode == TempoStepMode.MANUAL) {
            ManualStepControls(
                config = config,
                currentBpm = currentBpm,
                onStepForward = onStepForward,
                onStepBack = onStepBack,
            )
        }

        val stopLabels = listOf(
            stringResource(Res.string.trainer_stop_keep, currentBpm),
            stringResource(Res.string.trainer_reset_to, config.startBpm),
        )
        TrainerActionGrid(stopLabels) { index, cell ->
            MySecondaryButton(onClick = if (index == 0) onStopKeep else onStopReset, shape = CircleShape, modifier = cell) {
                TrainerButtonLabel(stopLabels[index])
            }
        }

        TextButton(onClick = onEdit) {
            Text(stringResource(Res.string.trainer_edit_settings), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun GapTrainerContent(
    isPlaying: Boolean,
    activeConfig: GapTrainerConfig?,
    seedConfig: GapTrainerConfig?,
    onUpdate: (GapTrainerConfig) -> Unit,
    onStartAndDismiss: (GapTrainerConfig) -> Unit,
    onStop: () -> Unit,
) {
    val seed = activeConfig ?: seedConfig ?: GapTrainerConfig()
    var playBars by remember { mutableStateOf(seed.playBars) }
    var muteBars by remember { mutableStateOf(seed.muteBars) }
    val active = activeConfig != null

    Column(verticalArrangement = Arrangement.spacedBy(spacingMedium)) {
        SectionCaption(stringResource(Res.string.trainer_gap_hint))
        OptionChipsRow(
            label = stringResource(Res.string.trainer_gap_play),
            options = GAP_PLAY_OPTIONS,
            selected = playBars,
            display = { pluralStringResource(Res.plurals.trainer_bars_count, it, it) },
            onSelect = {
                playBars = it
                if (active) onUpdate(GapTrainerConfig(it, muteBars))
            },
        )
        OptionChipsRow(
            label = stringResource(Res.string.trainer_gap_mute),
            options = GAP_MUTE_OPTIONS,
            selected = muteBars,
            display = { pluralStringResource(Res.plurals.trainer_bars_count, it, it) },
            onSelect = {
                muteBars = it
                if (active) onUpdate(GapTrainerConfig(playBars, it))
            },
        )
        AnimatedContent(
            targetState = active,
            transitionSpec = { AppAnimations.fadeScaleTransform },
            label = "gapTrainerButton"
        ) { running ->
            if (running) {
                MySecondaryButton(
                    onClick = onStop,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TrainerButtonLabel(stringResource(Res.string.trainer_gap_stop))
                }
            } else {
                Button(
                    onClick = { onStartAndDismiss(GapTrainerConfig(playBars, muteBars)) },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight),
                ) {
                    Text(
                        text = stringResource(if (isPlaying) Res.string.trainer_gap_start else Res.string.trainer_gap_start_and_play),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun TrainerActionGrid(
    labels: List<String>,
    modifier: Modifier = Modifier,
    reverseWhenStacked: Boolean = false,
    content: @Composable (Int, Modifier) -> Unit,
) {
    ControlGrid(
        labels = labels,
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
        modifier = modifier,
        maxColumns = if (LocalDensity.current.fontScale >= 1.3f) 1 else 2,
        reverseWhenStacked = reverseWhenStacked,
        content = content,
    )
}

@Composable
internal fun TrainerButtonLabel(text: String) {
    Row(
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth().heightIn(min = sheetButtonHeight).padding(spacingSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
    }
}

@Preview
@Composable
private fun TempoTrainerSheetPreview() {
    MaterialTheme {
        TempoTrainerSheet(
            currentBpm = 80,
            beatsPerBar = 4,
            isPlaying = false,
            activeConfig = null,
            currentBar = 0,
            lastConfig = null,
            activeGapConfig = null,
            onStartTrainer = {},
            onStopTrainer = {},
            onStepTrainerForward = {},
            onStepTrainerBack = {},
            onDismiss = {},
            onBack = {},
        )
    }
}

@Preview
@Composable
private fun GapTrainerSheetPreview() {
    MaterialTheme { GapTrainerSheet(false, null, null, {}, {}, {}, {}, {}) }
}
