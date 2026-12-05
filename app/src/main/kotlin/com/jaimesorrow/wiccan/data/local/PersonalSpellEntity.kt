package com.jaimesorrow.wiccan.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Account-scoped personal spell crafted by the user in Spell Crafting.
 * Stored strictly on-device in Room; filtered by [userId] for multi-account isolation.
 */
@Entity(tableName = "personal_spells")
data class PersonalSpellEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val intention: String,
    val incantation: String,
    val updatedAtMillis: Long,
)
