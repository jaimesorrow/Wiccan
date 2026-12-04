package com.jaimesorrow.wiccan.data.repository

import com.google.firebase.functions.FirebaseFunctionsException
import com.jaimesorrow.wiccan.core.error.AppError
import com.jaimesorrow.wiccan.core.error.toAppError
import com.jaimesorrow.wiccan.core.result.AppResult
import com.jaimesorrow.wiccan.data.remote.CommunityFunctionsDataSource
import com.jaimesorrow.wiccan.domain.model.AltarPresenceDot
import com.jaimesorrow.wiccan.domain.model.CommunityActivityRecord
import com.jaimesorrow.wiccan.domain.model.CommunityFocusInfo
import com.jaimesorrow.wiccan.domain.model.CommunityPresenceSnapshot
import com.jaimesorrow.wiccan.domain.model.CommunityReportReason
import com.jaimesorrow.wiccan.domain.model.ForumPostRecord
import com.jaimesorrow.wiccan.domain.model.ForumPostsPage
import com.jaimesorrow.wiccan.domain.model.JoinFocusResult
import com.jaimesorrow.wiccan.domain.model.ReportContentResult
import com.jaimesorrow.wiccan.domain.repository.CommunityRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class CommunityRepositoryImpl @Inject constructor(
    private val dataSource: CommunityFunctionsDataSource,
) : CommunityRepository {

    override suspend fun getActiveFocus(focusId: String): AppResult<CommunityFocusInfo> = guard {
        val raw = dataSource.getActiveCommunityFocus(focusId)
        val rawActivity = raw["recentActivity"] as? List<*> ?: emptyList<Any?>()
        val activity = rawActivity.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val id = map["id"] as? String ?: return@mapNotNull null
            val username = (map["username"] as? String)?.takeIf { it.isNotBlank() } ?: "coven_seeker"
            val actionType = (map["actionType"] as? String) ?: "spark_ignited"
            val createdAt = (map["createdAtMillis"] as? Number)?.toLong() ?: 0L
            CommunityActivityRecord(
                id = id,
                username = username,
                actionType = actionType,
                createdAtMillis = createdAt,
            )
        }
        CommunityFocusInfo(
            focusId = (raw["focusId"] as? String) ?: focusId,
            active = raw["active"] as? Boolean ?: false,
            title = (raw["title"] as? String).orEmpty(),
            summary = (raw["summary"] as? String).orEmpty(),
            participantCount = ((raw["participantCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            hasJoined = raw["hasJoined"] as? Boolean ?: false,
            recentActivity = activity,
        )
    }

    override suspend fun joinFocus(focusId: String): AppResult<JoinFocusResult> = guard {
        val raw = dataSource.joinCommunityFocus(focusId)
        JoinFocusResult(
            joined = raw["joined"] as? Boolean ?: false,
            focusId = (raw["focusId"] as? String) ?: focusId,
            participantCount = ((raw["participantCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
        )
    }

    override suspend fun heartbeatPresence(
        focusId: String,
        latFraction: Double?,
        lngFraction: Double?,
    ): AppResult<CommunityPresenceSnapshot> = guard {
        val raw = dataSource.heartbeatCommunityPresence(focusId, latFraction, lngFraction)
        val rawDots = raw["dots"] as? List<*> ?: emptyList<Any?>()
        val dots = rawDots.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val x = (map["x"] as? Number)?.toFloat() ?: return@mapNotNull null
            val y = (map["y"] as? Number)?.toFloat() ?: return@mapNotNull null
            AltarPresenceDot(baseLat = x, baseLng = y)
        }
        CommunityPresenceSnapshot(
            registered = raw["registered"] as? Boolean ?: false,
            activePresenceCount = ((raw["activePresenceCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            sampleCapped = raw["sampleCapped"] as? Boolean ?: false,
            dots = dots,
        )
    }

    override suspend fun leavePresence(): AppResult<Unit> = guard {
        dataSource.leaveCommunityPresence()
    }

    override suspend fun listForumPosts(
        limit: Int,
        beforeMillis: Long?,
    ): AppResult<ForumPostsPage> = guard {
        val raw = dataSource.listActiveForumPosts(limit, beforeMillis)
        val rawPosts = raw["posts"] as? List<*> ?: emptyList<Any?>()
        val posts = rawPosts.mapNotNull { entry -> parseForumPost(entry as? Map<*, *>) }
        ForumPostsPage(
            posts = posts,
            hasMore = raw["hasMore"] as? Boolean ?: false,
        )
    }

    override suspend fun createForumPost(message: String): AppResult<ForumPostRecord> = guard {
        val raw = dataSource.createForumPost(message)
        parseForumPost(raw) ?: error("Invalid forum post response from server")
    }

    override suspend fun deleteOwnForumPost(postId: String): AppResult<Unit> = guard {
        dataSource.deleteOwnForumPost(postId)
    }

    override suspend fun reportForumPost(
        postId: String,
        reason: CommunityReportReason,
        note: String?,
    ): AppResult<ReportContentResult> = guard {
        val raw = dataSource.reportCommunityContent(postId, reason.wireValue, note)
        ReportContentResult(
            reported = raw["reported"] as? Boolean ?: false,
            quarantined = raw["quarantined"] as? Boolean ?: false,
        )
    }

    override suspend fun blockPostAuthor(postId: String): AppResult<String> = guard {
        val raw = dataSource.blockCommunityUser(postId)
        (raw["blockedUsername"] as? String)?.takeIf { it.isNotBlank() } ?: "coven_seeker"
    }

    private fun parseForumPost(map: Map<*, *>?): ForumPostRecord? {
        if (map == null) return null
        val id = map["id"] as? String ?: return null
        val authorUsername = (map["authorUsername"] as? String)?.takeIf { it.isNotBlank() } ?: "coven_seeker"
        val message = map["message"] as? String ?: return null
        val createdAtMillis = (map["createdAtMillis"] as? Number)?.toLong() ?: 0L
        val isOwnPost = map["isOwnPost"] as? Boolean ?: false
        return ForumPostRecord(
            id = id,
            authorUsername = authorUsername,
            message = message,
            createdAtMillis = createdAtMillis,
            isOwnPost = isOwnPost,
        )
    }

    private suspend inline fun <T> guard(block: () -> T): AppResult<T> = try {
        AppResult.Success(block())
    } catch (c: CancellationException) {
        throw c
    } catch (e: FirebaseFunctionsException) {
        val reason = (e.details as? Map<*, *>)?.get("reason") as? String
        val mapped = when (reason) {
            "SUBSCRIPTION_REQUIRED" -> AppError.SubscriptionRequired
            else -> e.toAppError()
        }
        AppResult.Failure(mapped)
    } catch (t: Throwable) {
        AppResult.Failure(t.toAppError())
    }
}
