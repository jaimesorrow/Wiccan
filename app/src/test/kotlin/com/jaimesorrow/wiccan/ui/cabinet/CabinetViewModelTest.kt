package com.jaimesorrow.wiccan.ui.cabinet

import com.jaimesorrow.wiccan.domain.repository.CabinetRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CabinetViewModelTest {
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
    fun `persists checked cabinet items and section selections cleanly`() = runTest {
        val repo = FakeCabinetRepository(setOf("rosemary"))
        val vm = CabinetViewModel(repo)
        advanceUntilIdle()

        assertEquals(setOf("rosemary"), vm.state.value.checkedItemIds)

        vm.onEvent(CabinetUiEvent.ToggleItemChecked("amethyst", true))
        vm.onEvent(CabinetUiEvent.SelectTab(1))
        vm.onEvent(CabinetUiEvent.SelectCrystal("amethyst"))
        advanceUntilIdle()

        assertEquals(setOf("rosemary", "amethyst"), vm.state.value.checkedItemIds)
        assertEquals(setOf("rosemary", "amethyst"), repo.current)
        assertEquals(1, vm.state.value.selectedTabIndex)
        assertEquals("amethyst", vm.state.value.selectedCrystalId)

        vm.onEvent(CabinetUiEvent.ToggleItemChecked("rosemary", false))
        advanceUntilIdle()
        assertEquals(setOf("amethyst"), vm.state.value.checkedItemIds)
        assertTrue("rosemary" !in repo.current)
    }

    private class FakeCabinetRepository(initial: Set<String>) : CabinetRepository {
        private val flow = MutableStateFlow(initial)
        val current: Set<String> get() = flow.value

        override fun observeCheckedItemIds(): Flow<Set<String>> = flow

        override suspend fun setItemChecked(itemId: String, checked: Boolean) {
            flow.value = if (checked) flow.value + itemId else flow.value - itemId
        }
    }
}
