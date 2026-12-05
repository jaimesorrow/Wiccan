package com.jaimesorrow.wiccan.domain.model

import androidx.compose.runtime.Immutable

/** Coarse aggregate presence spark representation. Never stores exact coordinates. */
@Immutable
data class AltarPresenceDot(
    val baseLat: Float,
    val baseLng: Float,
)

@Immutable
data class CommunityActivityRecord(
    val id: String,
    val username: String,
    val actionType: String,
    val createdAtMillis: Long,
)

@Immutable
data class CommunityFocusInfo(
    val focusId: String,
    val active: Boolean,
    val title: String,
    val summary: String,
    val participantCount: Int,
    val hasJoined: Boolean,
    val recentActivity: List<CommunityActivityRecord>,
)

@Immutable
data class JoinFocusResult(
    val joined: Boolean,
    val focusId: String,
    val participantCount: Int,
)

@Immutable
data class CommunityPresenceSnapshot(
    val registered: Boolean,
    val activePresenceCount: Int,
    val sampleCapped: Boolean,
    val dots: List<AltarPresenceDot>,
)

@Immutable
data class ForumPostRecord(
    val id: String,
    val authorUsername: String,
    val message: String,
    val createdAtMillis: Long,
    val isOwnPost: Boolean,
)

@Immutable
data class ForumPostsPage(
    val posts: List<ForumPostRecord>,
    val hasMore: Boolean,
)

enum class CommunityReportReason(val wireValue: String) {
    HARASSMENT("harassment"),
    HATE_SPEECH("hate_speech"),
    SPAM("spam"),
    UNSAFE_ADVICE("unsafe_advice"),
    OTHER("other"),
}

@Immutable
data class ReportContentResult(
    val reported: Boolean,
    val quarantined: Boolean,
)
