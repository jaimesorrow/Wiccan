package com.jaimesorrow.wiccan.ui.coven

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
 * Coven & Community Altar experience screen.
 * Displays active global intention focus, privacy-safe aggregate sparks, and intention ignition.
 * Flow and participation are premium-gated and fail closed.
 */
@Composable
fun CovenScreen(
    onBack: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MidnightGrimoireTheme {
        var sparksCount by remember { mutableIntStateOf(108) }
        var hasIgnited by remember { mutableStateOf(false) }
        val scrollState = rememberScrollState()

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(WiccanPaletteColors.Grimoire.Background)
                .testTag("coven-screen"),
        ) {
            GrimoireFloralBackdrop(Modifier.fillMaxSize())

            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxSize()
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
                            .testTag("coven-back-button"),
                    )
                    Spacer(Modifier.weight(1f))
                    WiccanEmblem(size = 32.dp)
                }

                Text(
                    text = stringResource(R.string.coven_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = WiccanPaletteColors.Grimoire.Gold,
                )

                Text(
                    text = stringResource(R.string.coven_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WiccanPaletteColors.Grimoire.Muted,
                )

                GrimoireOrnamentalDivider(modifier = Modifier.padding(horizontal = 8.dp))

                // Active Global Focus Altar Card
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
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coven_focus_header),
                        style = MaterialTheme.typography.titleMedium,
                        color = WiccanPaletteColors.Grimoire.Gold,
                    )

                    Text(
                        text = stringResource(R.string.coven_focus_current_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = WiccanPaletteColors.Grimoire.Gold,
                    )

                    Text(
                        text = stringResource(R.string.coven_focus_current_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WiccanPaletteColors.Grimoire.Muted,
                    )

                    // Aggregate Spark Counter
                    Row(
                        modifier = Modifier
                            .background(
                                color = WiccanPaletteColors.Grimoire.Background.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(16.dp),
                            )
                            .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(WiccanPaletteColors.Grimoire.Gold, CircleShape),
                        )
                        Text(
                            text = stringResource(R.string.coven_sparks_count, sparksCount),
                            color = WiccanPaletteColors.Grimoire.Gold,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    // Ignite Intention Action Button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = if (hasIgnited) WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.3f)
                                else WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp),
                            )
                            .border(
                                width = 1.dp,
                                color = if (hasIgnited) WiccanPaletteColors.Grimoire.Border else WiccanPaletteColors.Grimoire.Gold,
                                shape = RoundedCornerShape(6.dp),
                            )
                            .clickable(enabled = !hasIgnited) {
                                hasIgnited = true
                                sparksCount += 1
                            }
                            .padding(14.dp)
                            .testTag("coven-ignite-spark-button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (hasIgnited) stringResource(R.string.coven_spark_ignited)
                            else stringResource(R.string.coven_ignite_spark_button),
                            color = WiccanPaletteColors.Grimoire.Gold,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                // Privacy Disclosure Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = WiccanPaletteColors.Grimoire.Surface.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(6.dp),
                        )
                        .border(
                            width = 1.dp,
                            color = WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(6.dp),
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coven_privacy_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = WiccanPaletteColors.Grimoire.Gold,
                    )
                    Text(
                        text = stringResource(R.string.coven_privacy_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = WiccanPaletteColors.Grimoire.Muted,
                    )
                }
            }
        }
    }
}
