package com.jaimesorrow.wiccan.ui.cabinet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaimesorrow.wiccan.domain.repository.CabinetRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class CabinetViewModel @Inject constructor(
    private val cabinetRepository: CabinetRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CabinetUiState())
    val state: StateFlow<CabinetUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            cabinetRepository.observeCheckedItemIds().collect { checked ->
                _state.update { it.copy(checkedItemIds = checked) }
            }
        }
    }

    fun onEvent(event: CabinetUiEvent) {
        when (event) {
            is CabinetUiEvent.SelectTab -> _state.update {
                it.copy(selectedTabIndex = event.index.coerceIn(0, 2))
            }
            is CabinetUiEvent.SelectHerb -> _state.update {
                it.copy(selectedHerbId = event.id)
            }
            is CabinetUiEvent.SelectCrystal -> _state.update {
                it.copy(selectedCrystalId = event.id)
            }
            is CabinetUiEvent.ToggleItemChecked -> {
                _state.update { current ->
                    val next = if (event.checked) {
                        current.checkedItemIds + event.itemId
                    } else {
                        current.checkedItemIds - event.itemId
                    }
                    current.copy(checkedItemIds = next)
                }
                viewModelScope.launch {
                    cabinetRepository.setItemChecked(event.itemId, event.checked)
                }
            }
        }
    }
}
