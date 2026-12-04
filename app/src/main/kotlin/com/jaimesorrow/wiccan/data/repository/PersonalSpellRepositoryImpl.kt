package com.jaimesorrow.wiccan.data.repository

import com.jaimesorrow.wiccan.data.local.PersonalSpellDao
import com.jaimesorrow.wiccan.data.local.PersonalSpellEntity
import com.jaimesorrow.wiccan.domain.model.AuthState
import com.jaimesorrow.wiccan.domain.model.PersonalSpell
import com.jaimesorrow.wiccan.domain.repository.AuthRepository
import com.jaimesorrow.wiccan.domain.repository.PersonalSpellRepository
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
class PersonalSpellRepositoryImpl @Inject constructor(
    private val dao: PersonalSpellDao,
    private val authRepository: AuthRepository,
) : PersonalSpellRepository {

    override fun observeSpells(): Flow<List<PersonalSpell>> =
        authRepository.observeAuthState().flatMapLatest { state ->
            when (state) {
                is AuthState.SignedIn -> dao.observeByUser(state.uid).map { rows ->
                    rows.map { row ->
                        PersonalSpell(
                            id = row.id,
                            title = row.title,
                            intention = row.intention,
                            incantation = row.incantation,
                            updatedAtMillis = row.updatedAtMillis,
                        )
                    }
                }
                else -> flowOf(emptyList())
            }
        }

    override suspend fun saveSpell(
        id: String?,
        title: String,
        intention: String,
        incantation: String,
    ): PersonalSpell? {
        val uid = currentUid() ?: return null
        val trimmedTitle = title.trim()
        if (trimmedTitle.isBlank()) return null
        val now = System.currentTimeMillis()
        val spellId = id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val entity = PersonalSpellEntity(
            id = spellId,
            userId = uid,
            title = trimmedTitle,
            intention = intention.trim(),
            incantation = incantation.trim(),
            updatedAtMillis = now,
        )
        dao.upsert(entity)
        return PersonalSpell(
            id = entity.id,
            title = entity.title,
            intention = entity.intention,
            incantation = entity.incantation,
            updatedAtMillis = entity.updatedAtMillis,
        )
    }

    override suspend fun deleteSpell(id: String) {
        val uid = currentUid() ?: return
        dao.deleteById(id = id, userId = uid)
    }

    private suspend fun currentUid(): String? =
        (authRepository.observeAuthState().first() as? AuthState.SignedIn)?.uid
}
