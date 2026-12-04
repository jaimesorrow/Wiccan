package com.jaimesorrow.wiccan.ui.spellcraft

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.jaimesorrow.wiccan.domain.model.PersonalSpell
import com.wiccan.app.R

@Immutable
data class CorrespondenceSuggestion(
    @param:StringRes val botanicalRes: Int,
    @param:StringRes val crystalRes: Int,
    @param:StringRes val moonRes: Int,
)

@Immutable
data class SpellCraftUiState(
    val editingSpellId: String? = null,
    val title: String = "",
    val intention: String = "",
    val incantation: String = "",
    val savedSpells: List<PersonalSpell> = emptyList(),
    val isPremium: Boolean = false,
    val showSavedBanner: Boolean = false,
    val inFlowMode: Boolean = false,
    val flowStepIndex: Int = 0,
    val flowElapsedSeconds: Int = 0,
    val isFlowTimerRunning: Boolean = false,
    val correspondences: CorrespondenceSuggestion = CorrespondenceSuggestion(
        botanicalRes = R.string.spellcraft_suggestion_botanical,
        crystalRes = R.string.spellcraft_suggestion_crystal,
        moonRes = R.string.spellcraft_suggestion_moon,
    ),
)

sealed interface SpellCraftUiEvent {
    data class TitleChanged(val value: String) : SpellCraftUiEvent
    data class IntentionChanged(val value: String) : SpellCraftUiEvent
    data class IncantationChanged(val value: String) : SpellCraftUiEvent
    data object SaveSpell : SpellCraftUiEvent
    data object StartNewSpell : SpellCraftUiEvent
    data class SelectSavedSpell(val spell: PersonalSpell) : SpellCraftUiEvent
    data class DeleteSavedSpell(val id: String) : SpellCraftUiEvent
    data object RequestFlowMode : SpellCraftUiEvent
    data object ExitFlowMode : SpellCraftUiEvent
    data object PreviousFlowStep : SpellCraftUiEvent
    data object AdvanceFlowStep : SpellCraftUiEvent
    data object ToggleFlowTimer : SpellCraftUiEvent
    data object ResetFlowTimer : SpellCraftUiEvent
    data object TickFlowTimer : SpellCraftUiEvent
}

sealed interface SpellCraftUiEffect {
    data object OpenPaywall : SpellCraftUiEffect
}
