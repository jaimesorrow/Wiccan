package com.jaimesorrow.wiccan.data.local

import androidx.room.Entity

/**
 * Account-scoped Cabinet inventory record tracking which herbs, crystals,
 * and ritual vessels a practitioner has marked as on hand.
 */
@Entity(
    tableName = "cabinet_inventory",
    primaryKeys = ["userId", "itemId"],
)
data class CabinetInventoryEntity(
    val userId: String,
    val itemId: String,
    val checked: Boolean,
    val updatedAtMillis: Long,
)
