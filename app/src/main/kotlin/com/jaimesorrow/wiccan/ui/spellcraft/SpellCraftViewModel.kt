package com.jaimesorrow.wiccan.ui.spellcraft

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaimesorrow.wiccan.domain.model.ContentTier
import com.jaimesorrow.wiccan.domain.repository.PersonalSpellRepository
import com.jaimesorrow.wiccan.domain.repository.SubscriptionRepository
import com.wiccan.app.R
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SpellCraftViewModel @Inject constructor(
    private val personalSpellRepository: PersonalSpellRepository,
    private val subscriptionRepository: SubscriptionRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SpellCraftUiState())
    val state: StateFlow<SpellCraftUiState> = _state.asStateFlow()

    private val _effects = Channel<SpellCraftUiEffect>(Channel.BUFFERED)
    val effects: Flow<SpellCraftUiEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            personalSpellRepository.observeSpells().collect { spells ->
                _state.update { it.copy(savedSpells = spells) }
            }
        }
        viewModelScope.launch {
            subscriptionRepository.observeTier().collect { tier ->
                val active = tier == ContentTier.PREMIUM
                _state.update { current ->
                    current.copy(
                        isPremium = active,
                        // Fail closed if entitlement expires mid-session during Flow Mode.
                        inFlowMode = if (active) current.inFlowMode else false,
                        isFlowTimerRunning = if (active) current.isFlowTimerRunning else false,
                    )
                }
            }
        }
    }

    fun onEvent(event: SpellCraftUiEvent) {
        when (event) {
            is SpellCraftUiEvent.TitleChanged -> _state.update {
                it.copy(title = event.value, showSavedBanner = false)
            }
            is SpellCraftUiEvent.IntentionChanged -> _state.update {
                it.copy(
                    intention = event.value,
                    showSavedBanner = false,
                    correspondences = resolveCorrespondences(event.value),
                )
            }
            is SpellCraftUiEvent.IncantationChanged -> _state.update {
                it.copy(incantation = event.value, showSavedBanner = false)
            }
            SpellCraftUiEvent.SaveSpell -> saveCurrentSpell()
            SpellCraftUiEvent.StartNewSpell -> _state.update {
                it.copy(
                    editingSpellId = null,
                    title = "",
                    intention = "",
                    incantation = "",
                    showSavedBanner = false,
                    correspondences = resolveCorrespondences(""),
                )
            }
            is SpellCraftUiEvent.SelectSavedSpell -> _state.update {
                it.copy(
                    editingSpellId = event.spell.id,
                    title = event.spell.title,
                    intention = event.spell.intention,
                    incantation = event.spell.incantation,
                    showSavedBanner = false,
                    correspondences = resolveCorrespondences(event.spell.intention),
                )
            }
            is SpellCraftUiEvent.DeleteSavedSpell -> deleteSpell(event.id)
            SpellCraftUiEvent.RequestFlowMode -> requestFlowMode()
            SpellCraftUiEvent.ExitFlowMode -> _state.update {
                it.copy(inFlowMode = false, isFlowTimerRunning = false)
            }
            SpellCraftUiEvent.PreviousFlowStep -> _state.update {
                it.copy(flowStepIndex = (it.flowStepIndex - 1).coerceAtLeast(0))
            }
            SpellCraftUiEvent.AdvanceFlowStep -> _state.update { current ->
                if (current.flowStepIndex >= TOTAL_FLOW_STEPS - 1) {
                    current.copy(inFlowMode = false, isFlowTimerRunning = false, flowStepIndex = 0)
                } else {
                    current.copy(flowStepIndex = current.flowStepIndex + 1)
                }
            }
            SpellCraftUiEvent.ToggleFlowTimer -> _state.update {
                it.copy(isFlowTimerRunning = !it.isFlowTimerRunning)
            }
            SpellCraftUiEvent.ResetFlowTimer -> _state.update {
                it.copy(flowElapsedSeconds = 0, isFlowTimerRunning = false)
            }
            SpellCraftUiEvent.TickFlowTimer -> _state.update { current ->
                if (current.inFlowMode && current.isFlowTimerRunning) {
                    current.copy(flowElapsedSeconds = current.flowElapsedSeconds + 1)
                } else {
                    current
                }
            }
        }
    }

    private fun saveCurrentSpell() {
        val current = _state.value
        if (current.title.isBlank()) return
        viewModelScope.launch {
            val saved = personalSpellRepository.saveSpell(
                id = current.editingSpellId,
                title = current.title,
                intention = current.intention,
                incantation = current.incantation,
            )
            if (saved != null) {
                _state.update {
                    it.copy(
                        editingSpellId = saved.id,
                        showSavedBanner = true,
                    )
                }
            }
        }
    }

    private fun deleteSpell(id: String) {
        viewModelScope.launch {
            personalSpellRepository.deleteSpell(id)
            _state.update { current ->
                if (current.editingSpellId == id) {
                    current.copy(
                        editingSpellId = null,
                        title = "",
                        intention = "",
                        incantation = "",
                        showSavedBanner = false,
                        correspondences = resolveCorrespondences(""),
                    )
                } else {
                    current
                }
            }
        }
    }

    private fun requestFlowMode() {
        if (!_state.value.isPremium) {
            viewModelScope.launch { _effects.send(SpellCraftUiEffect.OpenPaywall) }
            return
        }
        _state.update {
            it.copy(
                inFlowMode = true,
                flowStepIndex = 0,
                flowElapsedSeconds = 0,
                isFlowTimerRunning = true,
            )
        }
    }

    internal companion object {
        const val TOTAL_FLOW_STEPS = 4

        /**
         * Resolves traditional folklore correspondences based on the practitioner's
         * written intention. Framed strictly as historical/reflective symbolism.
         */
        fun resolveCorrespondences(intention: String): CorrespondenceSuggestion {
            val normalized = intention.lowercase()
            return when {
                normalized.containsAny("protect", "ward", "shield", "boundar", "safe", "guard") ->
                    CorrespondenceSuggestion(
                        botanicalRes = R.string.spellcraft_suggestion_protection_botanical,
                        crystalRes = R.string.spellcraft_suggestion_protection_crystal,
                        moonRes = R.string.spellcraft_suggestion_protection_moon,
                    )
                normalized.containsAny("peace", "calm", "sleep", "rest", "tranquil", "soothe", "love", "compassion") ->
                    CorrespondenceSuggestion(
                        botanicalRes = R.string.spellcraft_suggestion_peace_botanical,
                        crystalRes = R.string.spellcraft_suggestion_peace_crystal,
                        moonRes = R.string.spellcraft_suggestion_peace_moon,
                    )
                normalized.containsAny("clarity", "focus", "wisdom", "dream", "insight", "truth", "study", "divin") ->
                    CorrespondenceSuggestion(
                        botanicalRes = R.string.spellcraft_suggestion_clarity_botanical,
                        crystalRes = R.string.spellcraft_suggestion_clarity_crystal,
                        moonRes = R.string.spellcraft_suggestion_clarity_moon,
                    )
                normalized.containsAny("abund", "prosper", "grow", "courage", "creativ", "renew", "begin") ->
                    CorrespondenceSuggestion(
                        botanicalRes = R.string.spellcraft_suggestion_abundance_botanical,
                        crystalRes = R.string.spellcraft_suggestion_abundance_crystal,
                        moonRes = R.string.spellcraft_suggestion_abundance_moon,
                    )
                else ->
                    CorrespondenceSuggestion(
                        botanicalRes = R.string.spellcraft_suggestion_botanical,
                        crystalRes = R.string.spellcraft_suggestion_crystal,
                        moonRes = R.string.spellcraft_suggestion_moon,
                    )
            }
        }

        private fun String.containsAny(vararg keywords: String): Boolean =
            keywords.any { keyword -> this.contains(keyword) }
    }
}
