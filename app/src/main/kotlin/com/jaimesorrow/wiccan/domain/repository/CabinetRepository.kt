package com.jaimesorrow.wiccan.domain.repository

import kotlinx.coroutines.flow.Flow

interface CabinetRepository {
    fun observeCheckedItemIds(): Flow<Set<String>>

    suspend fun setItemChecked(itemId: String, checked: Boolean)
}
