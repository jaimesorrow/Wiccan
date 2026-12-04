package com.jaimesorrow.wiccan.domain.repository

import com.jaimesorrow.wiccan.domain.model.PersonalSpell
import kotlinx.coroutines.flow.Flow

interface PersonalSpellRepository {
    fun observeSpells(): Flow<List<PersonalSpell>>

    suspend fun saveSpell(
        id: String?,
        title: String,
        intention: String,
        incantation: String,
    ): PersonalSpell?

    suspend fun deleteSpell(id: String)
}
