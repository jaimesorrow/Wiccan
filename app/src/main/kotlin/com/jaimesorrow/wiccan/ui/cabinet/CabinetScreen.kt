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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaimesorrow.wiccan.ui.brand.WiccanEmblem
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
    val sketchGlyph: String,
    val section: CabinetSection,
)

val DEFAULT_CABINET_CATALOG = listOf(
    // Herbs & Botanicals
    CabinetEntry(
        id = "rosemary",
        nameRes = R.string.cabinet_item_rosemary,
        loreRes = R.string.cabinet_item_rosemary_lore,
        sketchGlyph = "🌿",
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "lavender",
        nameRes = R.string.cabinet_item_lavender,
        loreRes = R.string.cabinet_item_lavender_lore,
        sketchGlyph = "🪻",
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "mugwort",
        nameRes = R.string.cabinet_item_mugwort,
        loreRes = R.string.cabinet_item_mugwort_lore,
        sketchGlyph = "🌱",
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "white_sage",
        nameRes = R.string.cabinet_item_sage,
        loreRes = R.string.cabinet_item_sage_lore,
        sketchGlyph = "🌾",
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "yarrow",
        nameRes = R.string.cabinet_item_yarrow,
        loreRes = R.string.cabinet_item_yarrow_lore,
        sketchGlyph = "🌾",
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "vervain",
        nameRes = R.string.cabinet_item_vervain,
        loreRes = R.string.cabinet_item_vervain_lore,
        sketchGlyph = "🪻",
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "chamomile",
        nameRes = R.string.cabinet_item_chamomile,
        loreRes = R.string.cabinet_item_chamomile_lore,
        sketchGlyph = "🌼",
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "st_johns_wort",
        nameRes = R.string.cabinet_item_st_johns_wort,
        loreRes = R.string.cabinet_item_st_johns_wort_lore,
        sketchGlyph = "☀️",
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "bay_laurel",
        nameRes = R.string.cabinet_item_bay_laurel,
        loreRes = R.string.cabinet_item_bay_laurel_lore,
        sketchGlyph = "🍃",
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "thyme",
        nameRes = R.string.cabinet_item_thyme,
        loreRes = R.string.cabinet_item_thyme_lore,
        sketchGlyph = "🌱",
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "frankincense",
        nameRes = R.string.cabinet_item_frankincense,
        loreRes = R.string.cabinet_item_frankincense_lore,
        sketchGlyph = "🪵",
        section = CabinetSection.HERBS,
    ),
    CabinetEntry(
        id = "myrrh",
        nameRes = R.string.cabinet_item_myrrh,
        loreRes = R.string.cabinet_item_myrrh_lore,
        sketchGlyph = "🪐",
        section = CabinetSection.HERBS,
    ),
    // Crystals & Stones
    CabinetEntry(
        id = "clear_quartz",
        nameRes = R.string.cabinet_item_clear_quartz,
        loreRes = R.string.cabinet_item_clear_quartz_lore,
        sketchGlyph = "💎",
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "amethyst",
        nameRes = R.string.cabinet_item_amethyst,
        loreRes = R.string.cabinet_item_amethyst_lore,
        sketchGlyph = "🔮",
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "black_tourmaline",
        nameRes = R.string.cabinet_item_tourmaline,
        loreRes = R.string.cabinet_item_tourmaline_lore,
        sketchGlyph = "⬛",
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "selenite",
        nameRes = R.string.cabinet_item_selenite,
        loreRes = R.string.cabinet_item_selenite_lore,
        sketchGlyph = "🌙",
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "moonstone",
        nameRes = R.string.cabinet_item_moonstone,
        loreRes = R.string.cabinet_item_moonstone_lore,
        sketchGlyph = "🌙",
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "obsidian",
        nameRes = R.string.cabinet_item_obsidian,
        loreRes = R.string.cabinet_item_obsidian_lore,
        sketchGlyph = "⬛",
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "rose_quartz",
        nameRes = R.string.cabinet_item_rose_quartz,
        loreRes = R.string.cabinet_item_rose_quartz_lore,
        sketchGlyph = "🌸",
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "citrine",
        nameRes = R.string.cabinet_item_citrine,
        loreRes = R.string.cabinet_item_citrine_lore,
        sketchGlyph = "☀️",
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "labradorite",
        nameRes = R.string.cabinet_item_labradorite,
        loreRes = R.string.cabinet_item_labradorite_lore,
        sketchGlyph = "🌌",
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "carnelian",
        nameRes = R.string.cabinet_item_carnelian,
        loreRes = R.string.cabinet_item_carnelian_lore,
        sketchGlyph = "🧡",
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "lapis_lazuli",
        nameRes = R.string.cabinet_item_lapis_lazuli,
        loreRes = R.string.cabinet_item_lapis_lazuli_lore,
        sketchGlyph = "🔷",
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "smoky_quartz",
        nameRes = R.string.cabinet_item_smoky_quartz,
        loreRes = R.string.cabinet_item_smoky_quartz_lore,
        sketchGlyph = "🪨",
        section = CabinetSection.CRYSTALS,
    ),
    CabinetEntry(
        id = "tigers_eye",
        nameRes = R.string.cabinet_item_tigers_eye,
        loreRes = R.string.cabinet_item_tigers_eye_lore,
        sketchGlyph = "🐅",
        section = CabinetSection.CRYSTALS,
    ),
    // Tools & Vessels
    CabinetEntry(
        id = "athame",
        nameRes = R.string.cabinet_item_athame,
        loreRes = R.string.cabinet_item_athame_lore,
        sketchGlyph = "🗡",
        section = CabinetSection.VESSELS,
    ),
    CabinetEntry(
        id = "cauldron",
        nameRes = R.string.cabinet_item_cauldron,
        loreRes = R.string.cabinet_item_cauldron_lore,
        sketchGlyph = "🏺",
        section = CabinetSection.VESSELS,
    ),
    CabinetEntry(
        id = "chalice",
        nameRes = R.string.cabinet_item_chalice,
        loreRes = R.string.cabinet_item_chalice_lore,
        sketchGlyph = "🍷",
        section = CabinetSection.VESSELS,
    ),
    CabinetEntry(
        id = "censer",
        nameRes = R.string.cabinet_item_censer,
        loreRes = R.string.cabinet_item_censer_lore,
        sketchGlyph = "💨",
        section = CabinetSection.VESSELS,
    ),
    CabinetEntry(
        id = "besom",
        nameRes = R.string.cabinet_item_besom,
        loreRes = R.string.cabinet_item_besom_lore,
        sketchGlyph = "🧹",
        section = CabinetSection.VESSELS,
    ),
    CabinetEntry(
        id = "wand",
        nameRes = R.string.cabinet_item_wand,
        loreRes = R.string.cabinet_item_wand_lore,
        sketchGlyph = "🪄",
        section = CabinetSection.VESSELS,
    ),
    CabinetEntry(
        id = "pentacle",
        nameRes = R.string.cabinet_item_pentacle,
        loreRes = R.string.cabinet_item_pentacle_lore,
        sketchGlyph = "⭐",
        section = CabinetSection.VESSELS,
    ),
    CabinetEntry(
        id = "bell",
        nameRes = R.string.cabinet_item_bell,
        loreRes = R.string.cabinet_item_bell_lore,
        sketchGlyph = "🔔",
        section = CabinetSection.VESSELS,
    ),
    CabinetEntry(
        id = "mortar_pestle",
        nameRes = R.string.cabinet_item_mortar_pestle,
        loreRes = R.string.cabinet_item_mortar_pestle_lore,
        sketchGlyph = "🥣",
        section = CabinetSection.VESSELS,
    ),
)

/**
 * 6. My Cabinet Screen rendered entirely in the authentic Aged Parchment Light Theme:
 * - Background: Textured light-tan parchment (#EAE0CD)
 * - Container & Card Styles: Soft ink-drawn sketch borders (#423425)
 * - Text: Vintage dark-sepia ink (#2F2418)
 * Includes pulldown selector bars for choosing an ingredient or stone to view its sketch drawing,
 * historical lore, and uses/applications, alongside the personal inventory checklist.
 */
@Composable
fun CabinetScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CabinetViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CabinetScreenContent(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CabinetScreenContent(
    state: CabinetUiState,
    onEvent: (CabinetUiEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val parchmentBg = WiccanPaletteColors.Parchment.Background
    val parchmentInk = WiccanPaletteColors.Parchment.Ink
    val parchmentBorder = WiccanPaletteColors.Parchment.Border
    val cardSurface = WiccanPaletteColors.Parchment.Card
    val insetSurface = WiccanPaletteColors.Parchment.Inset

    val scrollState = rememberScrollState()
    val herbsList = remember { DEFAULT_CABINET_CATALOG.filter { it.section == CabinetSection.HERBS } }
    val crystalsList = remember { DEFAULT_CABINET_CATALOG.filter { it.section == CabinetSection.CRYSTALS } }

    val selectedHerb = remember(state.selectedHerbId) {
        herbsList.firstOrNull { it.id == state.selectedHerbId } ?: herbsList.first()
    }
    val selectedCrystal = remember(state.selectedCrystalId) {
        crystalsList.firstOrNull { it.id == state.selectedCrystalId } ?: crystalsList.first()
    }
    var herbDropdownExpanded by remember { mutableStateOf(false) }
    var crystalDropdownExpanded by remember { mutableStateOf(false) }

    val activeSection = when (state.selectedTabIndex) {
        0 -> CabinetSection.HERBS
        1 -> CabinetSection.CRYSTALS
        else -> CabinetSection.VESSELS
    }
    val currentInventoryEntries = remember(activeSection) {
        DEFAULT_CABINET_CATALOG.filter { it.section == activeSection }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(parchmentBg)
            .testTag("cabinet-screen"),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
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
                    text = stringResource(R.string.settings_back),
                    color = parchmentInk,
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = FontFamily.Serif,
                    modifier = Modifier
                        .clickable(onClick = onBack)
                        .padding(8.dp)
                        .testTag("cabinet-back-button"),
                )
                Spacer(Modifier.weight(1f))
                WiccanEmblem(size = 32.dp)
            }

            Text(
                text = stringResource(R.string.cabinet_title),
                style = MaterialTheme.typography.headlineMedium,
                color = parchmentInk,
                fontFamily = FontFamily.Serif,
            )

            Text(
                text = stringResource(R.string.cabinet_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = parchmentInk.copy(alpha = 0.8f),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(parchmentBorder.copy(alpha = 0.4f)),
            )

            // 6.2 Herbs & Botanicals Pulldown Selector Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardSurface, RoundedCornerShape(8.dp))
                    .border(1.dp, parchmentBorder, RoundedCornerShape(8.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.cabinet_herbs_index_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = parchmentInk,
                    fontFamily = FontFamily.Serif,
                )

                ExposedDropdownMenuBox(
                    expanded = herbDropdownExpanded,
                    onExpandedChange = { herbDropdownExpanded = !herbDropdownExpanded },
                ) {
                    OutlinedTextField(
                        value = stringResource(selectedHerb.nameRes),
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = herbDropdownExpanded) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = parchmentInk,
                            unfocusedTextColor = parchmentInk,
                            focusedBorderColor = parchmentBorder,
                            unfocusedBorderColor = parchmentBorder.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = herbDropdownExpanded,
                        onDismissRequest = { herbDropdownExpanded = false },
                        modifier = Modifier.background(cardSurface),
                    ) {
                        herbsList.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(stringResource(item.nameRes), color = parchmentInk) },
                                onClick = {
                                    onEvent(CabinetUiEvent.SelectHerb(item.id))
                                    herbDropdownExpanded = false
                                },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(insetSurface, RoundedCornerShape(6.dp))
                        .border(1.dp, parchmentBorder.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedHerb.sketchGlyph,
                        fontSize = 32.sp,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(selectedHerb.nameRes),
                            style = MaterialTheme.typography.titleSmall,
                            color = parchmentInk,
                            fontFamily = FontFamily.Serif,
                        )
                        Text(
                            text = stringResource(selectedHerb.loreRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = parchmentInk.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            // 6.4 Crystals & Stones Pulldown Selector Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardSurface, RoundedCornerShape(8.dp))
                    .border(1.dp, parchmentBorder, RoundedCornerShape(8.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.cabinet_crystals_index_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = parchmentInk,
                    fontFamily = FontFamily.Serif,
                )

                ExposedDropdownMenuBox(
                    expanded = crystalDropdownExpanded,
                    onExpandedChange = { crystalDropdownExpanded = !crystalDropdownExpanded },
                ) {
                    OutlinedTextField(
                        value = stringResource(selectedCrystal.nameRes),
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = crystalDropdownExpanded) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = parchmentInk,
                            unfocusedTextColor = parchmentInk,
                            focusedBorderColor = parchmentBorder,
                            unfocusedBorderColor = parchmentBorder.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = crystalDropdownExpanded,
                        onDismissRequest = { crystalDropdownExpanded = false },
                        modifier = Modifier.background(cardSurface),
                    ) {
                        crystalsList.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(stringResource(item.nameRes), color = parchmentInk) },
                                onClick = {
                                    onEvent(CabinetUiEvent.SelectCrystal(item.id))
                                    crystalDropdownExpanded = false
                                },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(insetSurface, RoundedCornerShape(6.dp))
                        .border(1.dp, parchmentBorder.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedCrystal.sketchGlyph,
                        fontSize = 32.sp,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(selectedCrystal.nameRes),
                            style = MaterialTheme.typography.titleSmall,
                            color = parchmentInk,
                            fontFamily = FontFamily.Serif,
                        )
                        Text(
                            text = stringResource(selectedCrystal.loreRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = parchmentInk.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            // Inventory Checklist Section (persisted offline per account in Room)
            Text(
                text = stringResource(R.string.cabinet_inventory_header),
                style = MaterialTheme.typography.titleMedium,
                color = parchmentInk,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.align(Alignment.Start),
            )

            TabRow(
                selectedTabIndex = state.selectedTabIndex,
                containerColor = insetSurface,
                contentColor = parchmentInk,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[state.selectedTabIndex]),
                        color = parchmentBorder,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, parchmentBorder, RoundedCornerShape(8.dp)),
            ) {
                Tab(
                    selected = state.selectedTabIndex == 0,
                    onClick = { onEvent(CabinetUiEvent.SelectTab(0)) },
                    text = { Text(stringResource(R.string.cabinet_tab_herbs), color = parchmentInk) },
                )
                Tab(
                    selected = state.selectedTabIndex == 1,
                    onClick = { onEvent(CabinetUiEvent.SelectTab(1)) },
                    text = { Text(stringResource(R.string.cabinet_tab_crystals), color = parchmentInk) },
                )
                Tab(
                    selected = state.selectedTabIndex == 2,
                    onClick = { onEvent(CabinetUiEvent.SelectTab(2)) },
                    text = { Text(stringResource(R.string.cabinet_tab_vessels), color = parchmentInk) },
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                currentInventoryEntries.forEach { item ->
                    val isChecked = item.id in state.checkedItemIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(cardSurface, RoundedCornerShape(6.dp))
                            .border(1.dp, parchmentBorder.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .clickable { onEvent(CabinetUiEvent.ToggleItemChecked(item.id, !isChecked)) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                onEvent(CabinetUiEvent.ToggleItemChecked(item.id, checked))
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = parchmentBorder,
                                checkmarkColor = parchmentBg,
                                uncheckedColor = parchmentBorder.copy(alpha = 0.6f),
                            ),
                            modifier = Modifier.testTag("cabinet-item-check-${item.id}"),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.sketchGlyph,
                            fontSize = 20.sp,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(item.nameRes),
                                style = MaterialTheme.typography.titleSmall,
                                color = parchmentInk,
                                fontFamily = FontFamily.Serif,
                            )
                        }
                    }
                }
            }
        }
    }
}
