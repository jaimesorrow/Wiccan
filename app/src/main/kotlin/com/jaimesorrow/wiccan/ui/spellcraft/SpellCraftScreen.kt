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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.jaimesorrow.wiccan.ui.brand.WiccanEmblem
import com.jaimesorrow.wiccan.ui.theme.GrimoireFloralBackdrop
import com.jaimesorrow.wiccan.ui.theme.GrimoireOrnamentalDivider
import com.jaimesorrow.wiccan.ui.theme.MidnightGrimoireTheme
import com.jaimesorrow.wiccan.ui.theme.WiccanPaletteColors
import com.wiccan.app.R
import kotlinx.coroutines.delay

/**
 * Spell Crafting & Ritual Flow Mode experience screen.
 * Displays an esoteric spell map diagram, customizable spell card, intention correspondence suggestions,
 * and a full Step-by-Step Flow Mode with waveform spoken chant tracking and ritual countdown timer.
 */
@Composable
fun SpellCraftScreen(
    onBack: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MidnightGrimoireTheme {
        var spellTitle by remember { mutableStateOf("") }
        var spellIntention by remember { mutableStateOf("") }
        var spellIncantation by remember { mutableStateOf("") }
        var savedMessage by remember { mutableStateOf<String?>(null) }
        var inFlowMode by remember { mutableStateOf(false) }
        val scrollState = rememberScrollState()

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(WiccanPaletteColors.Grimoire.Background)
                .testTag("spellcraft-screen"),
        ) {
            GrimoireFloralBackdrop(Modifier.fillMaxSize())

            if (inFlowMode) {
                // Interactive Ritual Flow Mode overlay
                RitualFlowModeView(
                    onExit = { inFlowMode = false },
                    onOpenPaywall = onOpenPaywall,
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
                            text = stringResource(R.string.back),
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

                    // 5.1 Esoteric Spell Map Diagram
                    SpellMapDiagramCard()

                    // 5.3 Editable Spell Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = WiccanPaletteColors.Grimoire.Surface,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .border(
                                width = 1.dp,
                                color = WiccanPaletteColors.Grimoire.Border,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.spellcraft_card_header),
                            style = MaterialTheme.typography.titleMedium,
                            color = WiccanPaletteColors.Grimoire.Gold,
                        )

                        OutlinedTextField(
                            value = spellTitle,
                            onValueChange = { spellTitle = it },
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
                            value = spellIntention,
                            onValueChange = { spellIntention = it },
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
                            value = spellIncantation,
                            onValueChange = { spellIncantation = it },
                            label = { Text(stringResource(R.string.spellcraft_field_incantation)) },
                            modifier = Modifier.fillMaxWidth().height(120.dp).testTag("spellcraft-input-incantation"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = WiccanPaletteColors.Grimoire.Gold,
                                unfocusedBorderColor = WiccanPaletteColors.Grimoire.Border,
                                focusedTextColor = WiccanPaletteColors.Grimoire.Gold,
                                unfocusedTextColor = WiccanPaletteColors.Grimoire.Gold,
                            ),
                        )

                        // 5.4 Intent Amplification Correspondence Notes
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = WiccanPaletteColors.Grimoire.Background.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .border(1.dp, WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.spellcraft_suggestions_header),
                                style = MaterialTheme.typography.labelMedium,
                                color = WiccanPaletteColors.Grimoire.Gold,
                            )
                            Text(
                                text = stringResource(R.string.spellcraft_suggestion_botanical),
                                style = MaterialTheme.typography.bodySmall,
                                color = WiccanPaletteColors.Grimoire.Muted,
                            )
                            Text(
                                text = stringResource(R.string.spellcraft_suggestion_crystal),
                                style = MaterialTheme.typography.bodySmall,
                                color = WiccanPaletteColors.Grimoire.Muted,
                            )
                            Text(
                                text = stringResource(R.string.spellcraft_suggestion_moon),
                                style = MaterialTheme.typography.bodySmall,
                                color = WiccanPaletteColors.Grimoire.Muted,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .border(1.dp, WiccanPaletteColors.Grimoire.Gold, RoundedCornerShape(6.dp))
                                .clickable {
                                    if (spellTitle.isNotBlank()) {
                                        savedMessage = "Spell etched into personal grimoire."
                                    }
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

                        savedMessage?.let { msg ->
                            Text(
                                text = msg,
                                color = WiccanPaletteColors.Grimoire.Gold,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    // 5.2 Flow Mode entry section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = WiccanPaletteColors.Grimoire.Surface,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .border(
                                width = 1.dp,
                                color = WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(8.dp),
                            )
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
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        color = WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(6.dp),
                                    )
                                    .border(1.dp, WiccanPaletteColors.Grimoire.Gold, RoundedCornerShape(6.dp))
                                    .clickable { inFlowMode = true }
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
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        color = WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(6.dp),
                                    )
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

/**
 * 5.1 Wide-angled esoteric Spell Map Diagram:
 * Incantation (circled) -> Timing (circled with moon glyph) -> Botanicals (circled with lavender drawing) -> Crystals.
 */
@Composable
private fun SpellMapDiagramCard(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = WiccanPaletteColors.Grimoire.Surface,
                shape = RoundedCornerShape(8.dp),
            )
            .border(
                width = 1.dp,
                color = WiccanPaletteColors.Grimoire.Border,
                shape = RoundedCornerShape(8.dp),
            )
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
                .background(Color(0xFF141210), RoundedCornerShape(6.dp))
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

                // Connector lines
                val pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                drawLine(mutedLineColor, pIncantation, pTiming, strokeWidth = 2f, pathEffect = pathEffect)
                drawLine(mutedLineColor, pTiming, pBotanical, strokeWidth = 2f, pathEffect = pathEffect)
                drawLine(mutedLineColor, pBotanical, pCrystals, strokeWidth = 2f, pathEffect = pathEffect)

                // Nodes
                listOf(pIncantation, pTiming, pBotanical, pCrystals).forEach { pos ->
                    drawCircle(Color(0xFF24201A), radius = 22.dp.toPx(), center = pos)
                    drawCircle(strokeColor, radius = 22.dp.toPx(), center = pos, style = Stroke(width = 1.5.dp.toPx()))
                }
            }

            // Labels overlay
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

/**
 * 5.2 Ritual Flow Mode Execution View:
 * Features Step II of IV: The Intention (Active), central celestial planet/moon overlay,
 * interactive Spoken Chant voice waveform tracking animation, Spell Timer (03:12 cadence),
 * and Previous / Advance controls.
 */
@Composable
private fun RitualFlowModeView(
    onExit: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var secondsElapsed by remember { mutableIntStateOf(192) } // 03:12 initially
    val infiniteTransition = rememberInfiniteTransition(label = "waveform-anim")
    val waveScale by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wave-scale",
    )

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            secondsElapsed += 1
        }
    }

    val minutes = secondsElapsed / 60
    val seconds = secondsElapsed % 60
    val timerStr = "%02d:%02d".format(minutes, seconds)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E0C))
            .padding(20.dp),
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
            )
        }

        Spacer(Modifier.height(12.dp))

        // Step Header
        Text(
            text = stringResource(R.string.spellcraft_flow_mode_step),
            style = MaterialTheme.typography.headlineSmall,
            color = WiccanPaletteColors.Grimoire.Gold,
            fontFamily = FontFamily.Serif,
        )

        // Moon illustration overlay
        Box(
            modifier = Modifier
                .size(160.dp)
                .background(Color(0xFF181512), CircleShape)
                .border(2.dp, WiccanPaletteColors.Grimoire.Border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2, size.height / 2)
                drawCircle(
                    color = Color(0xFFC4B28C).copy(alpha = 0.25f),
                    radius = 65.dp.toPx(),
                    center = center,
                )
                drawCircle(
                    color = WiccanPaletteColors.Grimoire.Gold,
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

        // Descriptive meditation passage
        Text(
            text = stringResource(R.string.spellcraft_flow_mode_prompt),
            style = MaterialTheme.typography.bodyMedium,
            color = WiccanPaletteColors.Grimoire.Muted,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        // Spoken Chant & Waveform Visualization
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF161412), RoundedCornerShape(8.dp))
                .border(1.dp, WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.spellcraft_flow_mode_chant_detected),
                color = WiccanPaletteColors.Grimoire.Gold,
                style = MaterialTheme.typography.labelSmall,
            )
            // Live waveform bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(0.4f, 0.7f, 1.0f, 0.85f, 0.5f, 0.9f, 0.6f, 0.75f, 0.4f).forEach { multiplier ->
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .height((32.dp * (multiplier * waveScale)).coerceAtLeast(6.dp))
                            .background(WiccanPaletteColors.Grimoire.Gold, RoundedCornerShape(3.dp)),
                    )
                }
            }
        }

        // Navigation Action Buttons (Previous & Advance)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(8.dp))
                    .clickable { /* Previous Step */ }
                    .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.spellcraft_flow_mode_previous),
                    color = WiccanPaletteColors.Grimoire.Gold,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                    .border(1.dp, WiccanPaletteColors.Grimoire.Gold, RoundedCornerShape(8.dp))
                    .clickable { /* Advance Step */ }
                    .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.spellcraft_flow_mode_advance),
                    color = WiccanPaletteColors.Grimoire.Gold,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
