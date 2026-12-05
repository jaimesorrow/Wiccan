package com.jaimesorrow.wiccan.ui.cabinet

import androidx.compose.runtime.Immutable

@Immutable
data class CabinetUiState(
    val selectedTabIndex: Int = 0,
    val selectedHerbId: String = "rosemary",
    val selectedCrystalId: String = "clear_quartz",
    val checkedItemIds: Set<String> = emptySet(),
)

sealed interface CabinetUiEvent {
    data class SelectTab(val index: Int) : CabinetUiEvent
    data class SelectHerb(val id: String) : CabinetUiEvent
    data class SelectCrystal(val id: String) : CabinetUiEvent
    data class ToggleItemChecked(val itemId: String, val checked: Boolean) : CabinetUiEvent
}
