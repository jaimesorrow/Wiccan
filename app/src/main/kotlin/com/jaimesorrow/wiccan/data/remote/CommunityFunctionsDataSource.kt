package com.jaimesorrow.wiccan.data.remote

import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.functions.FirebaseFunctions
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Thin callable wrapper for Coven community focus, ephemeral presence, and
 * moderated UGC forum Cloud Functions. Server remains authoritative for all
 * entitlement, policy, rate-limit, moderation, and username checks.
 */
class CommunityFunctionsDataSource @Inject constructor(
    private val functions: FirebaseFunctions,
    private val crashlytics: FirebaseCrashlytics,
) {
    suspend fun getActiveCommunityFocus(focusId: String): Map<String, Any?> =
        callMap(FN_GET_ACTIVE_FOCUS, mapOf("focusId" to focusId))

    suspend fun joinCommunityFocus(focusId: String): Map<String, Any?> =
        callMap(FN_JOIN_FOCUS, mapOf("focusId" to focusId))

    suspend fun heartbeatCommunityPresence(
        focusId: String,
        latFraction: Double?,
        lngFraction: Double?,
    ): Map<String, Any?> {
        val payload = buildMap<String, Any> {
            put("focusId", focusId)
            if (latFraction != null) put("latFraction", latFraction)
            if (lngFraction != null) put("lngFraction", lngFraction)
        }
        return callMap(FN_HEARTBEAT_PRESENCE, payload)
    }

    suspend fun leaveCommunityPresence(): Map<String, Any?> =
        callMap(FN_LEAVE_PRESENCE, emptyMap())

    suspend fun listActiveForumPosts(limit: Int, beforeMillis: Long?): Map<String, Any?> {
        val payload = buildMap<String, Any> {
            put("limit", limit)
            if (beforeMillis != null) put("beforeMillis", beforeMillis)
        }
        return callMap(FN_LIST_FORUM_POSTS, payload)
    }

    suspend fun createForumPost(message: String): Map<String, Any?> =
        callMap(FN_CREATE_FORUM_POST, mapOf("message" to message))

    suspend fun deleteOwnForumPost(postId: String): Map<String, Any?> =
        callMap(FN_DELETE_FORUM_POST, mapOf("postId" to postId))

    suspend fun reportCommunityContent(
        targetId: String,
        reason: String,
        note: String?,
    ): Map<String, Any?> {
        val payload = buildMap<String, Any> {
            put("targetId", targetId)
            put("reason", reason)
            if (!note.isNullOrBlank()) put("note", note)
        }
        return callMap(FN_REPORT_CONTENT, payload)
    }

    suspend fun blockCommunityUser(postId: String): Map<String, Any?> =
        callMap(FN_BLOCK_USER, mapOf("postId" to postId))

    private suspend fun callMap(functionName: String, payload: Map<String, Any>): Map<String, Any?> {
        try {
            val result = functions
                .getHttpsCallable(functionName)
                .call(payload)
                .await()

            @Suppress("UNCHECKED_CAST")
            return result.getData() as? Map<String, Any?>
                ?: error("Unexpected response shape from Cloud Function '$functionName'")
        } catch (t: CancellationException) {
            throw t
        } catch (t: Throwable) {
            crashlytics.recordException(t)
            throw t
        }
    }

    private companion object {
        const val FN_GET_ACTIVE_FOCUS = "getActiveCommunityFocusCallable"
        const val FN_JOIN_FOCUS = "joinCommunityFocusCallable"
        const val FN_HEARTBEAT_PRESENCE = "heartbeatCommunityPresenceCallable"
        const val FN_LEAVE_PRESENCE = "leaveCommunityPresenceCallable"
        const val FN_LIST_FORUM_POSTS = "listActiveForumPostsCallable"
        const val FN_CREATE_FORUM_POST = "createForumPostCallable"
        const val FN_DELETE_FORUM_POST = "deleteOwnForumPostCallable"
        const val FN_REPORT_CONTENT = "reportCommunityContentCallable"
        const val FN_BLOCK_USER = "blockCommunityUserCallable"
    }
}
