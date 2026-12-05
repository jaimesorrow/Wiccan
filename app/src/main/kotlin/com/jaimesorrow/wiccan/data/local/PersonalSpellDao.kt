package com.jaimesorrow.wiccan.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonalSpellDao {
    @Query("SELECT * FROM personal_spells WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeByUser(userId: String): Flow<List<PersonalSpellEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(spell: PersonalSpellEntity)

    @Query("DELETE FROM personal_spells WHERE id = :id AND userId = :userId")
    suspend fun deleteById(id: String, userId: String)

    @Query("DELETE FROM personal_spells WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}
