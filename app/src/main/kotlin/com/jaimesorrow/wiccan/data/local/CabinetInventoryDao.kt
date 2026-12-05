package com.jaimesorrow.wiccan.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CabinetInventoryDao {
    @Query("SELECT itemId FROM cabinet_inventory WHERE userId = :userId AND checked = 1")
    fun observeCheckedItemIds(userId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: CabinetInventoryEntity)

    @Query("DELETE FROM cabinet_inventory WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}
