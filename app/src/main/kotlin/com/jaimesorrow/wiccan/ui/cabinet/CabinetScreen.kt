package com.jaimesorrow.wiccan.ui.cabinet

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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

enum class CabinetSection {
    HERBS,
    CRYSTALS,
    VESSELS,
}

data class CabinetEntry(
    val id: String,
    val nameRes: Int,
    val loreRes: Int,
    val section: CabinetSection,
)

val DEFAULT_CABINET_CATALOG = listOf(
    // Herbs & Botanicals
    CabinetEntry(
        id = "rosemary",
        nameRes = R.string.cabinet_item_rosemary,
        loreRes = R.string.cabinet_item_rosemary_lore,
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "lavender",
        nameRes = R.string.cabinet_item_lavender,
        loreRes = R.string.cabinet_item_lavender_lore,
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "mugwort",
        nameRes = R.string.cabinet_item_mugwort,
        loreRes = R.string.cabinet_item_mugwort_lore,
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "white_sage",
        nameRes = R.string.cabinet_item_sage,
        loreRes = R.string.cabinet_item_sage_lore,
        section = CabinetSection.HERBS,
    ),
    // Crystals & Stones
    CabinetEntry(
        id = "clear_quartz",
        nameRes = R.string.cabinet_item_clear_quartz,
        loreRes = R.string.cabinet_item_clear_quartz_lore,
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "amethyst",
        nameRes = R.string.cabinet_item_amethyst,
        loreRes = R.string.cabinet_item_amethyst_lore,
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "black_tourmaline",
        nameRes = R.string.cabinet_item_tourmaline,
        loreRes = R.string.cabinet_item_tourmaline_lore,
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "selenite",
        nameRes = R.string.cabinet_item_selenite,
        loreRes = R.string.cabinet_item_selenite_lore,
        section = CabinetSection.CRYSTALS,
    ),
    // Tools & Vessels
    CabinetEntry(
        id = "athame",
        nameRes = R.string.cabinet_item_athame,
        loreRes = R.string.cabinet_item_athame_lore,
        section = CabinetSection.VESSELS,
    ),
    CabinetEntry(
        id = "cauldron",
        nameRes = R.string.cabinet_item_cauldron,
        loreRes = R.string.cabinet_item_cauldron_lore,
        section = CabinetSection.VESSELS,
    ),
    CabinetEntry(
        id = "chalice",
        nameRes = R.string.cabinet_item_chalice,
        loreRes = R.string.cabinet_item_chalice_lore,
        section = CabinetSection.VESSELS,
    ),
    CabinetEntry(
        id = "censer",
        nameRes = R.string.cabinet_item_censer,
        loreRes = R.string.cabinet_item_censer_lore,
        section = CabinetSection.VESSELS,
    ),
)

/**
 * My Cabinet screen: An apothecary and altar storage catalog.
 * Curates educational lore on herbs, stones, and vessels with persistent user inventory checklists.
 * Claims strictly emphasize folklore, traditional symbolism, and educational context without guaranteed outcomes.
 */
@Composable
fun CabinetScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MidnightGrimoireTheme {
        var selectedTabIndex by remember { mutableIntStateOf(0) }
        val inventoryChecked = remember { mutableStateMapOf<String, Boolean>() }

        val activeSection = when (selectedTabIndex) {
            0 -> CabinetSection.HERBS
            1 -> CabinetSection.CRYSTALS
            else -> CabinetSection.VESSELS
        }
        val currentEntries = remember(activeSection) {
            DEFAULT_CABINET_CATALOG.filter { it.section == activeSection }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(WiccanPaletteColors.Grimoire.Background)
                .testTag("cabinet-screen"),
        ) {
            GrimoireFloralBackdrop(Modifier.fillMaxSize())

            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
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
                            .testTag("cabinet-back-button"),
                    )
                    Spacer(Modifier.weight(1f))
                    WiccanEmblem(size = 32.dp)
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.cabinet_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = WiccanPaletteColors.Grimoire.Gold,
                )

                Text(
                    text = stringResource(R.string.cabinet_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WiccanPaletteColors.Grimoire.Muted,
                    modifier = Modifier.padding(top = 4.dp),
                )

                GrimoireOrnamentalDivider(modifier = Modifier.padding(vertical = 12.dp))

                TabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = WiccanPaletteColors.Grimoire.Surface,
                    contentColor = WiccanPaletteColors.Grimoire.Gold,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                            color = WiccanPaletteColors.Grimoire.Gold,
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(8.dp)),
                ) {
                    Tab(
                        selected = selectedTabIndex == 0,
                        onClick = { selectedTabIndex = 0 },
                        text = { Text(stringResource(R.string.cabinet_tab_herbs)) },
                    )
                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = { selectedTabIndex = 1 },
                        text = { Text(stringResource(R.string.cabinet_tab_crystals)) },
                    )
                    Tab(
                        selected = selectedTabIndex == 2,
                        onClick = { selectedTabIndex = 2 },
                        text = { Text(stringResource(R.string.cabinet_tab_vessels)) },
                    )
                }

                Spacer(Modifier.height(16.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(currentEntries, key = { it.id }) { item ->
                        val isChecked = inventoryChecked[item.id] ?: false
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = WiccanPaletteColors.Grimoire.Surface,
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .border(
                                    width = 1.dp,
                                    color = WiccanPaletteColors.Grimoire.Border,
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .clickable {
                                    inventoryChecked[item.id] = !isChecked
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    inventoryChecked[item.id] = checked
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = WiccanPaletteColors.Grimoire.Gold,
                                    checkmarkColor = WiccanPaletteColors.Grimoire.Background,
                                    uncheckedColor = WiccanPaletteColors.Grimoire.Border,
                                ),
                                modifier = Modifier.testTag("cabinet-item-check-${item.id}"),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(item.nameRes),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WiccanPaletteColors.Grimoire.Gold,
                                )
                                Text(
                                    text = stringResource(item.loreRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WiccanPaletteColors.Grimoire.Muted,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
