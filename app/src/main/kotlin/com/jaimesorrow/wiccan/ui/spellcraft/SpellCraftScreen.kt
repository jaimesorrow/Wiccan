package com.jaimesorrow.wiccan.ui.spellcraft

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaimesorrow.wiccan.domain.model.PersonalSpell
import com.jaimesorrow.wiccan.ui.brand.WiccanEmblem
import com.jaimesorrow.wiccan.ui.theme.GrimoireFloralBackdrop
import com.jaimesorrow.wiccan.ui.theme.GrimoireOrnamentalDivider
import com.jaimesorrow.wiccan.ui.theme.MidnightGrimoireTheme
import com.jaimesorrow.wiccan.ui.theme.WiccanPaletteColors
import com.wiccan.app.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Spell Crafting & Ritual Flow Mode experience screen.
 * Persists personal spells per signed-in account in Room, offers dynamic traditional
 * folklore correspondences, and gates step-by-step Ritual Flow Mode on verified entitlement.
 */
@Composable
fun SpellCraftScreen(
    onBack: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SpellCraftViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SpellCraftScreenContent(
        state = state,
        effects = viewModel.effects,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onOpenPaywall = onOpenPaywall,
        modifier = modifier,
    )
}

@Composable
internal fun SpellCraftScreenContent(
    state: SpellCraftUiState,
    effects: Flow<SpellCraftUiEffect> = emptyFlow(),
    onEvent: (SpellCraftUiEvent) -> Unit,
    onBack: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                SpellCraftUiEffect.OpenPaywall -> onOpenPaywall()
            }
        }
    }

    LaunchedEffect(state.inFlowMode, state.isFlowTimerRunning) {
        if (state.inFlowMode && state.isFlowTimerRunning) {
            while (true) {
                delay(1000L)
                onEvent(SpellCraftUiEvent.TickFlowTimer)
            }
        }
    }

    MidnightGrimoireTheme {
        val scrollState = rememberScrollState()

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(WiccanPaletteColors.Grimoire.Background)
                .testTag("spellcraft-screen"),
        ) {
            GrimoireFloralBackdrop(Modifier.fillMaxSize())

            if (state.inFlowMode) {
                RitualFlowModeView(
                    stepIndex = state.flowStepIndex,
                    elapsedSeconds = state.flowElapsedSeconds,
                    isTimerRunning = state.isFlowTimerRunning,
                    spellTitle = state.title,
                    spellIntention = state.intention,
                    spellIncantation = state.incantation,
                    onPrevious = { onEvent(SpellCraftUiEvent.PreviousFlowStep) },
                    onAdvance = { onEvent(SpellCraftUiEvent.AdvanceFlowStep) },
                    onToggleTimer = { onEvent(SpellCraftUiEvent.ToggleFlowTimer) },
                    onResetTimer = { onEvent(SpellCraftUiEvent.ResetFlowTimer) },
                    onExit = { onEvent(SpellCraftUiEvent.ExitFlowMode) },
                )
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = 540.dp)
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_back),
                            color = WiccanPaletteColors.Grimoire.Gold,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .clickable(onClick = onBack)
                                .padding(8.dp)
                                .testTag("spellcraft-back-button"),
                        )
                        Spacer(Modifier.weight(1f))
                        WiccanEmblem(size = 32.dp)
                    }

                    Text(
                        text = stringResource(R.string.spellcraft_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = WiccanPaletteColors.Grimoire.Gold,
                    )

                    Text(
                        text = stringResource(R.string.spellcraft_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WiccanPaletteColors.Grimoire.Muted,
                    )

                    GrimoireOrnamentalDivider(modifier = Modifier.padding(horizontal = 8.dp))

                    SpellMapDiagramCard()

                    // Editable Spell Card (account-scoped local Room storage)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(WiccanPaletteColors.Grimoire.CardFill, RoundedCornerShape(8.dp))
                            .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(8.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.spellcraft_card_header),
                                style = MaterialTheme.typography.titleMedium,
                                color = WiccanPaletteColors.Grimoire.Gold,
                            )
                            if (state.editingSpellId != null) {
                                Text(
                                    text = stringResource(R.string.spellcraft_new_spell_button),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WiccanPaletteColors.Grimoire.Gold,
                                    modifier = Modifier
                                        .clickable { onEvent(SpellCraftUiEvent.StartNewSpell) }
                                        .padding(4.dp)
                                        .testTag("spellcraft-new-button"),
                                )
                            }
                        }

                        OutlinedTextField(
                            value = state.title,
                            onValueChange = { onEvent(SpellCraftUiEvent.TitleChanged(it)) },
                            label = { Text(stringResource(R.string.spellcraft_field_title)) },
                            modifier = Modifier.fillMaxWidth().testTag("spellcraft-input-title"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = WiccanPaletteColors.Grimoire.Gold,
                                unfocusedBorderColor = WiccanPaletteColors.Grimoire.Border,
                                focusedTextColor = WiccanPaletteColors.Grimoire.Gold,
                                unfocusedTextColor = WiccanPaletteColors.Grimoire.Gold,
                            ),
                            singleLine = true,
                        )

                        OutlinedTextField(
                            value = state.intention,
                            onValueChange = { onEvent(SpellCraftUiEvent.IntentionChanged(it)) },
                            label = { Text(stringResource(R.string.spellcraft_field_intention)) },
                            modifier = Modifier.fillMaxWidth().testTag("spellcraft-input-intention"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = WiccanPaletteColors.Grimoire.Gold,
                                unfocusedBorderColor = WiccanPaletteColors.Grimoire.Border,
                                focusedTextColor = WiccanPaletteColors.Grimoire.Gold,
                                unfocusedTextColor = WiccanPaletteColors.Grimoire.Gold,
                            ),
                        )

                        OutlinedTextField(
                            value = state.incantation,
                            onValueChange = { onEvent(SpellCraftUiEvent.IncantationChanged(it)) },
                            label = { Text(stringResource(R.string.spellcraft_field_incantation)) },
                            modifier = Modifier.fillMaxWidth().height(120.dp).testTag("spellcraft-input-incantation"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = WiccanPaletteColors.Grimoire.Gold,
                                unfocusedBorderColor = WiccanPaletteColors.Grimoire.Border,
                                focusedTextColor = WiccanPaletteColors.Grimoire.Gold,
                                unfocusedTextColor = WiccanPaletteColors.Grimoire.Gold,
                            ),
                        )

                        // Intent-based traditional correspondence suggestions (gated for premium)
                        if (state.isPremium) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        color = WiccanPaletteColors.Grimoire.Background.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(6.dp),
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(6.dp),
                                    )
                                    .padding(10.dp)
                                    .testTag("spellcraft-correspondences"),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.spellcraft_suggestions_header),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WiccanPaletteColors.Grimoire.Gold,
                                )
                                Text(
                                    text = stringResource(state.correspondences.botanicalRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WiccanPaletteColors.Grimoire.Muted,
                                )
                                Text(
                                    text = stringResource(state.correspondences.crystalRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WiccanPaletteColors.Grimoire.Muted,
                                )
                                Text(
                                    text = stringResource(state.correspondences.moonRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WiccanPaletteColors.Grimoire.Muted,
                                )
                                Text(
                                    text = stringResource(R.string.spellcraft_correspondence_disclaimer),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WiccanPaletteColors.Grimoire.Muted.copy(alpha = 0.8f),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                                .border(1.dp, WiccanPaletteColors.Grimoire.Gold, RoundedCornerShape(6.dp))
                                .clickable(enabled = state.title.isNotBlank()) {
                                    onEvent(SpellCraftUiEvent.SaveSpell)
                                }
                                .padding(14.dp)
                                .testTag("spellcraft-save-button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.spellcraft_save_button),
                                color = WiccanPaletteColors.Grimoire.Gold,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        if (state.showSavedBanner) {
                            Text(
                                text = stringResource(R.string.spellcraft_saved_confirmation),
                                color = WiccanPaletteColors.Grimoire.Gold,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.testTag("spellcraft-saved-message"),
                            )
                        }
                    }

                    // Saved Personal Spells List
                    SavedPersonalSpellsCard(
                        spells = state.savedSpells,
                        onSelectSpell = { onEvent(SpellCraftUiEvent.SelectSavedSpell(it)) },
                        onDeleteSpell = { onEvent(SpellCraftUiEvent.DeleteSavedSpell(it)) },
                    )

                    // Flow Mode entry section (entitlement-gated)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(WiccanPaletteColors.Grimoire.CardFill, RoundedCornerShape(8.dp))
                            .border(1.dp, WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.spellcraft_flow_mode_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = WiccanPaletteColors.Grimoire.Gold,
                        )
                        Text(
                            text = stringResource(R.string.spellcraft_flow_mode_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = WiccanPaletteColors.Grimoire.Muted,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (state.isPremium) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                        .border(1.dp, WiccanPaletteColors.Grimoire.Gold, RoundedCornerShape(6.dp))
                                        .clickable { onEvent(SpellCraftUiEvent.RequestFlowMode) }
                                        .padding(12.dp)
                                        .testTag("spellcraft-enter-flow-mode"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.spellcraft_enter_flow_mode),
                                        color = WiccanPaletteColors.Grimoire.Gold,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                        .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(6.dp))
                                        .clickable(onClick = onOpenPaywall)
                                        .padding(12.dp)
                                        .testTag("spellcraft-flow-mode-gate"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.spellcraft_flow_mode_button),
                                        color = WiccanPaletteColors.Grimoire.Gold,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedPersonalSpellsCard(
    spells: List<PersonalSpell>,
    onSelectSpell: (PersonalSpell) -> Unit,
    onDeleteSpell: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(WiccanPaletteColors.Grimoire.CardFill, RoundedCornerShape(8.dp))
            .border(1.dp, WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(16.dp)
            .testTag("spellcraft-saved-list"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.spellcraft_saved_spells_header),
            style = MaterialTheme.typography.titleMedium,
            color = WiccanPaletteColors.Grimoire.Gold,
        )
        if (spells.isEmpty()) {
            Text(
                text = stringResource(R.string.spellcraft_saved_spells_empty),
                style = MaterialTheme.typography.bodySmall,
                color = WiccanPaletteColors.Grimoire.Muted,
            )
        } else {
            spells.forEach { spell ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(WiccanPaletteColors.Grimoire.Background.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .border(1.dp, WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                        .clickable { onSelectSpell(spell) }
                        .padding(10.dp)
                        .testTag("spellcraft-saved-item-${spell.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = spell.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = WiccanPaletteColors.Grimoire.Gold,
                        )
                        if (spell.intention.isNotBlank()) {
                            Text(
                                text = spell.intention,
                                style = MaterialTheme.typography.bodySmall,
                                color = WiccanPaletteColors.Grimoire.Muted,
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.spellcraft_delete_spell_button),
                        style = MaterialTheme.typography.labelSmall,
                        color = WiccanPaletteColors.Grimoire.Muted,
                        modifier = Modifier
                            .clickable { onDeleteSpell(spell.id) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("spellcraft-delete-${spell.id}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpellMapDiagramCard(modifier: Modifier = Modifier) {
    val nodeFill = WiccanPaletteColors.Grimoire.CardFill
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(WiccanPaletteColors.Grimoire.CardFill, RoundedCornerShape(8.dp))
            .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(8.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.spellcraft_map_title),
            style = MaterialTheme.typography.titleMedium,
            color = WiccanPaletteColors.Grimoire.Gold,
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .background(WiccanPaletteColors.Grimoire.Raised, RoundedCornerShape(6.dp))
                .border(1.dp, WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.4f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeColor = WiccanPaletteColors.Grimoire.Gold
                val mutedLineColor = WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.5f)

                val pIncantation = Offset(size.width * 0.18f, size.height * 0.5f)
                val pTiming = Offset(size.width * 0.40f, size.height * 0.28f)
                val pBotanical = Offset(size.width * 0.62f, size.height * 0.72f)
                val pCrystals = Offset(size.width * 0.84f, size.height * 0.5f)

                val pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                drawLine(mutedLineColor, pIncantation, pTiming, strokeWidth = 2f, pathEffect = pathEffect)
                drawLine(mutedLineColor, pTiming, pBotanical, strokeWidth = 2f, pathEffect = pathEffect)
                drawLine(mutedLineColor, pBotanical, pCrystals, strokeWidth = 2f, pathEffect = pathEffect)

                listOf(pIncantation, pTiming, pBotanical, pCrystals).forEach { pos ->
                    drawCircle(nodeFill, radius = 22.dp.toPx(), center = pos)
                    drawCircle(strokeColor, radius = 22.dp.toPx(), center = pos, style = Stroke(width = 1.5.dp.toPx()))
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.spellcraft_map_incantation),
                    color = WiccanPaletteColors.Grimoire.Gold,
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    text = "☽ " + stringResource(R.string.spellcraft_map_timing),
                    color = WiccanPaletteColors.Grimoire.Gold,
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    text = "🪻 " + stringResource(R.string.spellcraft_map_botanicals),
                    color = WiccanPaletteColors.Grimoire.Gold,
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    text = "✦ " + stringResource(R.string.spellcraft_map_crystals),
                    color = WiccanPaletteColors.Grimoire.Gold,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun RitualFlowModeView(
    stepIndex: Int,
    elapsedSeconds: Int,
    isTimerRunning: Boolean,
    spellTitle: String,
    spellIntention: String,
    spellIncantation: String,
    onPrevious: () -> Unit,
    onAdvance: () -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveform-anim")
    val waveScale by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wave-scale",
    )

    val stepTitleRes = when (stepIndex) {
        0 -> R.string.spellcraft_flow_step_1_title
        1 -> R.string.spellcraft_flow_step_2_title
        2 -> R.string.spellcraft_flow_step_3_title
        else -> R.string.spellcraft_flow_step_4_title
    }
    val stepPromptRes = when (stepIndex) {
        0 -> R.string.spellcraft_flow_step_1_prompt
        1 -> R.string.spellcraft_flow_step_2_prompt
        2 -> R.string.spellcraft_flow_step_3_prompt
        else -> R.string.spellcraft_flow_step_4_prompt
    }

    val minutes = elapsedSeconds / 60
    val seconds = elapsedSeconds % 60
    val timerStr = "%02d:%02d".format(minutes, seconds)
    val isLastStep = stepIndex >= SpellCraftViewModel.TOTAL_FLOW_STEPS - 1

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WiccanPaletteColors.Grimoire.Background)
            .padding(20.dp)
            .testTag("spellcraft-flow-view"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.spellcraft_exit_flow_mode),
                color = WiccanPaletteColors.Grimoire.Gold,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .clickable(onClick = onExit)
                    .padding(8.dp)
                    .testTag("flow-mode-exit-button"),
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.spellcraft_flow_mode_timer, timerStr),
                color = WiccanPaletteColors.Grimoire.Gold,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.testTag("flow-mode-timer"),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (spellTitle.isNotBlank()) {
                Text(
                    text = spellTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = WiccanPaletteColors.Grimoire.Muted,
                    fontFamily = FontFamily.Serif,
                )
            }
            Text(
                text = stringResource(stepTitleRes),
                style = MaterialTheme.typography.headlineSmall,
                color = WiccanPaletteColors.Grimoire.Gold,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.testTag("flow-mode-step-title"),
            )
        }

        Box(
            modifier = Modifier
                .size(160.dp)
                .background(WiccanPaletteColors.Grimoire.CardFill, CircleShape)
                .border(2.dp, WiccanPaletteColors.Grimoire.Border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val haloColor = WiccanPaletteColors.Grimoire.Muted
            val ringColor = WiccanPaletteColors.Grimoire.Gold
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2, size.height / 2)
                drawCircle(
                    color = haloColor.copy(alpha = 0.2f),
                    radius = 65.dp.toPx(),
                    center = center,
                )
                drawCircle(
                    color = ringColor,
                    radius = 42.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
            Text(
                text = "☽",
                color = WiccanPaletteColors.Grimoire.Gold,
                style = MaterialTheme.typography.headlineLarge,
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(stepPromptRes),
                style = MaterialTheme.typography.bodyMedium,
                color = WiccanPaletteColors.Grimoire.Muted,
                fontFamily = FontFamily.Serif,
            )
            if (stepIndex == 1 && spellIntention.isNotBlank()) {
                Text(
                    text = spellIntention,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WiccanPaletteColors.Grimoire.Text,
                )
            }
            if (stepIndex == 2 && spellIncantation.isNotBlank()) {
                Text(
                    text = spellIncantation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WiccanPaletteColors.Grimoire.Text,
                    fontFamily = FontFamily.Serif,
                )
            }
        }

        // Cadence visual + Timer controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(WiccanPaletteColors.Grimoire.Raised, RoundedCornerShape(8.dp))
                .border(1.dp, WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val activeScale = if (isTimerRunning) waveScale else 0.35f
            Row(
                modifier = Modifier.fillMaxWidth().height(32.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(0.4f, 0.7f, 1.0f, 0.85f, 0.5f, 0.9f, 0.6f, 0.75f, 0.4f).forEach { multiplier ->
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .height((28.dp * (multiplier * activeScale)).coerceAtLeast(6.dp))
                            .background(WiccanPaletteColors.Grimoire.Gold, RoundedCornerShape(3.dp)),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = if (isTimerRunning) {
                        stringResource(R.string.spellcraft_flow_pause_timer)
                    } else {
                        stringResource(R.string.spellcraft_flow_resume_timer)
                    },
                    color = WiccanPaletteColors.Grimoire.Gold,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .clickable(onClick = onToggleTimer)
                        .padding(6.dp)
                        .testTag("flow-mode-toggle-timer"),
                )
                Text(
                    text = stringResource(R.string.spellcraft_flow_reset_timer),
                    color = WiccanPaletteColors.Grimoire.Muted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .clickable(onClick = onResetTimer)
                        .padding(6.dp)
                        .testTag("flow-mode-reset-timer"),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .border(
                        width = 1.dp,
                        color = if (stepIndex > 0) {
                            WiccanPaletteColors.Grimoire.Border
                        } else {
                            WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.3f)
                        },
                        shape = RoundedCornerShape(8.dp),
                    )
                    .clickable(enabled = stepIndex > 0, onClick = onPrevious)
                    .padding(14.dp)
                    .testTag("flow-mode-previous"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.spellcraft_flow_mode_previous),
                    color = if (stepIndex > 0) {
                        WiccanPaletteColors.Grimoire.Gold
                    } else {
                        WiccanPaletteColors.Grimoire.Muted.copy(alpha = 0.5f)
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                    .border(1.dp, WiccanPaletteColors.Grimoire.Gold, RoundedCornerShape(8.dp))
                    .clickable(onClick = onAdvance)
                    .padding(14.dp)
                    .testTag("flow-mode-advance"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isLastStep) {
                        stringResource(R.string.spellcraft_flow_complete_button)
                    } else {
                        stringResource(R.string.spellcraft_flow_mode_advance)
                    },
                    color = WiccanPaletteColors.Grimoire.Gold,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
