package com.jaimesorrow.wiccan.data.repository

import com.jaimesorrow.wiccan.data.local.CabinetInventoryDao
import com.jaimesorrow.wiccan.data.local.CabinetInventoryEntity
import com.jaimesorrow.wiccan.domain.model.AuthState
import com.jaimesorrow.wiccan.domain.repository.AuthRepository
import com.jaimesorrow.wiccan.domain.repository.CabinetRepository
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
class CabinetRepositoryImpl @Inject constructor(
    private val dao: CabinetInventoryDao,
    private val authRepository: AuthRepository,
) : CabinetRepository {

    override fun observeCheckedItemIds(): Flow<Set<String>> =
        authRepository.observeAuthState().flatMapLatest { state ->
            when (state) {
                is AuthState.SignedIn -> dao.observeCheckedItemIds(state.uid).map { it.toSet() }
                else -> flowOf(emptySet())
            }
        }

    override suspend fun setItemChecked(itemId: String, checked: Boolean) {
        val uid = (authRepository.observeAuthState().first() as? AuthState.SignedIn)?.uid ?: return
        dao.upsert(
            CabinetInventoryEntity(
                userId = uid,
                itemId = itemId,
                checked = checked,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }
}
