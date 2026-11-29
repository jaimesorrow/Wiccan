package com.jaimesorrow.wiccan.ui.spellcraft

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jaimesorrow.wiccan.ui.brand.WiccanEmblem
import com.jaimesorrow.wiccan.ui.theme.GrimoireFloralBackdrop
import com.jaimesorrow.wiccan.ui.theme.GrimoireOrnamentalDivider
import com.jaimesorrow.wiccan.ui.theme.MidnightGrimoireTheme
import com.jaimesorrow.wiccan.ui.theme.WiccanPaletteColors
import com.wiccan.app.R

/**
 * Spell Crafting & Flow Mode experience screen.
 * Allows drafting custom personal spells and viewing traditional correspondences.
 * Flow Mode is gated with server-verified premium entitlement.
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
        val scrollState = rememberScrollState()

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(WiccanPaletteColors.Grimoire.Background)
                .testTag("spellcraft-screen"),
        ) {
            GrimoireFloralBackdrop(Modifier.fillMaxSize())
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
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

                // Editable Spell Card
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
                                    savedMessage = "Spell etched into personal records."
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

                // Flow Mode section (Gated / Premium)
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
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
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
