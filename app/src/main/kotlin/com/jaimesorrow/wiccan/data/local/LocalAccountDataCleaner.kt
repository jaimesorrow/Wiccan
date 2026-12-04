package com.jaimesorrow.wiccan.data.local

import javax.inject.Inject
import javax.inject.Singleton

/** Clears account-scoped Room records when a user deletes their account. */
interface LocalAccountDataCleaner {
    suspend fun clearForUser(uid: String)

    object NoOp : LocalAccountDataCleaner {
        override suspend fun clearForUser(uid: String) = Unit
    }
}

@Singleton
class RoomLocalAccountDataCleaner @Inject constructor(
    private val personalSpellDao: PersonalSpellDao,
    private val cabinetInventoryDao: CabinetInventoryDao,
    private val cachedDailyContentDao: CachedDailyContentDao,
) : LocalAccountDataCleaner {
    override suspend fun clearForUser(uid: String) {
        personalSpellDao.deleteAllForUser(uid)
        cabinetInventoryDao.deleteAllForUser(uid)
        cachedDailyContentDao.clearForUser(uid)
    }
}
