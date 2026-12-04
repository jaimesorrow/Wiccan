package com.jaimesorrow.wiccan.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        CachedDailyContentEntity::class,
        PersonalSpellEntity::class,
        CabinetInventoryEntity::class,
    ],
    version = 8,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class WiccanDatabase : RoomDatabase() {
    abstract fun cachedDailyContentDao(): CachedDailyContentDao
    abstract fun personalSpellDao(): PersonalSpellDao
    abstract fun cabinetInventoryDao(): CabinetInventoryDao

    companion object {
        const val DATABASE_NAME = "wiccan.db"
    }
}
