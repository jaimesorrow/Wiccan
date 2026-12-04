package com.jaimesorrow.wiccan.ui.spellcraft

import com.jaimesorrow.wiccan.domain.model.ContentTier
import com.jaimesorrow.wiccan.domain.model.PersonalSpell
import com.jaimesorrow.wiccan.domain.repository.PersonalSpellRepository
import com.jaimesorrow.wiccan.ui.paywall.FakeSubscriptionRepository
import com.wiccan.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SpellCraftViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `saves, edits, and deletes personal spells while updating folklore correspondences`() = runTest {
        val spellRepo = FakePersonalSpellRepository()
        val subRepo = FakeSubscriptionRepository().apply { emitTier(ContentTier.PREMIUM) }
        val vm = SpellCraftViewModel(spellRepo, subRepo)
        advanceUntilIdle()

        vm.onEvent(SpellCraftUiEvent.TitleChanged("Hearth Boundary"))
        vm.onEvent(SpellCraftUiEvent.IntentionChanged("Protection for my home"))
        vm.onEvent(SpellCraftUiEvent.IncantationChanged("May this threshold stay calm."))
        assertEquals(R.string.spellcraft_suggestion_protection_botanical, vm.state.value.correspondences.botanicalRes)

        vm.onEvent(SpellCraftUiEvent.SaveSpell)
        advanceUntilIdle()
        assertTrue(vm.state.value.showSavedBanner)
        assertEquals(1, vm.state.value.savedSpells.size)

        val savedId = vm.state.value.savedSpells.first().id
        vm.onEvent(SpellCraftUiEvent.DeleteSavedSpell(savedId))
        advanceUntilIdle()
        assertTrue(vm.state.value.savedSpells.isEmpty())
    }

    @Test
    fun `flow mode gates non-subscribers to paywall and steps I to IV for subscribers`() = runTest {
        val spellRepo = FakePersonalSpellRepository()
        val subRepo = FakeSubscriptionRepository().apply { emitTier(ContentTier.FREE) }
        val vm = SpellCraftViewModel(spellRepo, subRepo)
        advanceUntilIdle()

        vm.onEvent(SpellCraftUiEvent.RequestFlowMode)
        advanceUntilIdle()
        assertFalse(vm.state.value.inFlowMode)
        assertEquals(SpellCraftUiEffect.OpenPaywall, vm.effects.first())

        subRepo.emitTier(ContentTier.PREMIUM)
        advanceUntilIdle()
        vm.onEvent(SpellCraftUiEvent.RequestFlowMode)
        assertTrue(vm.state.value.inFlowMode)
        assertEquals(0, vm.state.value.flowStepIndex)

        vm.onEvent(SpellCraftUiEvent.TickFlowTimer)
        assertEquals(1, vm.state.value.flowElapsedSeconds)
        vm.onEvent(SpellCraftUiEvent.AdvanceFlowStep)
        assertEquals(1, vm.state.value.flowStepIndex)
        vm.onEvent(SpellCraftUiEvent.PreviousFlowStep)
        assertEquals(0, vm.state.value.flowStepIndex)

        repeat(4) { vm.onEvent(SpellCraftUiEvent.AdvanceFlowStep) }
        assertFalse(vm.state.value.inFlowMode)
    }

    @Test
    fun `flow mode exits immediately if entitlement lapses mid-session`() = runTest {
        val spellRepo = FakePersonalSpellRepository()
        val subRepo = FakeSubscriptionRepository().apply { emitTier(ContentTier.PREMIUM) }
        val vm = SpellCraftViewModel(spellRepo, subRepo)
        advanceUntilIdle()

        vm.onEvent(SpellCraftUiEvent.RequestFlowMode)
        assertTrue(vm.state.value.inFlowMode)

        subRepo.emitTier(ContentTier.FREE)
        advanceUntilIdle()
        assertFalse(vm.state.value.inFlowMode)
        assertFalse(vm.state.value.isFlowTimerRunning)
    }

    private class FakePersonalSpellRepository : PersonalSpellRepository {
        private val spells = MutableStateFlow<List<PersonalSpell>>(emptyList())
        private var nextId = 1

        override fun observeSpells(): Flow<List<PersonalSpell>> = spells

        override suspend fun saveSpell(
            id: String?,
            title: String,
            intention: String,
            incantation: String,
        ): PersonalSpell {
            val spell = PersonalSpell(
                id = id ?: "spell-${nextId++}",
                title = title.trim(),
                intention = intention.trim(),
                incantation = incantation.trim(),
                updatedAtMillis = 1_000L,
            )
            spells.value = listOf(spell) + spells.value.filterNot { it.id == spell.id }
            return spell
        }

        override suspend fun deleteSpell(id: String) {
            spells.value = spells.value.filterNot { it.id == id }
        }
    }
}
