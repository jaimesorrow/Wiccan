package com.jaimesorrow.wiccan.domain.usecase

import com.jaimesorrow.wiccan.analytics.AnalyticsLogger
import com.jaimesorrow.wiccan.core.result.AppResult
import com.jaimesorrow.wiccan.data.local.LocalAccountDataCleaner
import com.jaimesorrow.wiccan.domain.model.AuthState
import com.jaimesorrow.wiccan.domain.repository.AuthRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Deletes the signed-in user's server-side data and Firebase Auth account,
 * clears local account-scoped Room records, then signs out locally so the
 * root observer routes back to sign-in. Only cleans up and signs out on a
 * successful delete — a failed delete leaves the session intact so the user
 * can retry.
 */
class DeleteAccountUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val analyticsLogger: AnalyticsLogger,
    private val localDataCleaner: LocalAccountDataCleaner,
) {
    constructor(
        authRepository: AuthRepository,
        analyticsLogger: AnalyticsLogger,
    ) : this(authRepository, analyticsLogger, LocalAccountDataCleaner.NoOp)

    suspend operator fun invoke(): AppResult<Unit> {
        val currentUid = (authRepository.observeAuthState().first() as? AuthState.SignedIn)?.uid
        val result = authRepository.deleteAccount()
        if (result is AppResult.Success) {
            if (currentUid != null) {
                localDataCleaner.clearForUser(currentUid)
            }
            analyticsLogger.logAccountDeleted()
            authRepository.signOut()
        }
        return result
    }
}
