package com.jaimesorrow.wiccan.domain.repository

import com.jaimesorrow.wiccan.core.result.AppResult
import com.jaimesorrow.wiccan.domain.model.CommunityFocusInfo
import com.jaimesorrow.wiccan.domain.model.CommunityPresenceSnapshot
import com.jaimesorrow.wiccan.domain.model.CommunityReportReason
import com.jaimesorrow.wiccan.domain.model.ForumPostRecord
import com.jaimesorrow.wiccan.domain.model.ForumPostsPage
import com.jaimesorrow.wiccan.domain.model.JoinFocusResult
import com.jaimesorrow.wiccan.domain.model.ReportContentResult

interface CommunityRepository {
    suspend fun getActiveFocus(focusId: String = DEFAULT_FOCUS_ID): AppResult<CommunityFocusInfo>

    suspend fun joinFocus(focusId: String = DEFAULT_FOCUS_ID): AppResult<JoinFocusResult>

    suspend fun heartbeatPresence(
        focusId: String = DEFAULT_FOCUS_ID,
        latFraction: Double? = null,
        lngFraction: Double? = null,
    ): AppResult<CommunityPresenceSnapshot>

    suspend fun leavePresence(): AppResult<Unit>

    suspend fun listForumPosts(
        limit: Int = 20,
        beforeMillis: Long? = null,
    ): AppResult<ForumPostsPage>

    suspend fun createForumPost(message: String): AppResult<ForumPostRecord>

    suspend fun deleteOwnForumPost(postId: String): AppResult<Unit>

    suspend fun reportForumPost(
        postId: String,
        reason: CommunityReportReason,
        note: String? = null,
    ): AppResult<ReportContentResult>

    suspend fun blockPostAuthor(postId: String): AppResult<String>

    companion object {
        const val DEFAULT_FOCUS_ID = "default_global_focus"
    }
}
