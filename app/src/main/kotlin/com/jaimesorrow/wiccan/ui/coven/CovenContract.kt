package com.jaimesorrow.wiccan.ui.coven

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.jaimesorrow.wiccan.core.error.AppError
import com.jaimesorrow.wiccan.domain.model.AltarPresenceDot
import com.jaimesorrow.wiccan.domain.model.CommunityActivityRecord
import com.jaimesorrow.wiccan.domain.model.CommunityReportReason
import com.jaimesorrow.wiccan.domain.model.ForumPostRecord

@Immutable
data class CovenUiState(
    val isLoading: Boolean = true,
    val subscriptionRequired: Boolean = false,
    val focusActive: Boolean = false,
    val focusTitle: String = "",
    val focusSummary: String = "",
    val sparksCount: Int = 0,
    val hasIgnited: Boolean = false,
    val isIgniting: Boolean = false,
    val recentActivity: List<CommunityActivityRecord> = emptyList(),
    val activePresenceCount: Int = 0,
    val presenceSampleCapped: Boolean = false,
    val presenceDots: List<AltarPresenceDot> = emptyList(),
    val isAudioPlaying: Boolean = false,
    val audioVolume: Float = 0.6f,
    val forumPosts: List<ForumPostRecord> = emptyList(),
    val forumHasMore: Boolean = false,
    val isForumLoading: Boolean = false,
    val isPosting: Boolean = false,
    val newPostText: String = "",
    val reportingPostId: String? = null,
    val blockingPost: ForumPostRecord? = null,
    val error: AppError? = null,
)

sealed interface CovenUiEvent {
    data object Refresh : CovenUiEvent
    data object HeartbeatPresence : CovenUiEvent
    data object LeavePresence : CovenUiEvent
    data object IgniteSpark : CovenUiEvent
    data object ToggleAudio : CovenUiEvent
    data class VolumeChanged(val volume: Float) : CovenUiEvent
    data class PostTextChanged(val value: String) : CovenUiEvent
    data object SubmitPost : CovenUiEvent
    data object LoadMorePosts : CovenUiEvent
    data class DeleteOwnPost(val postId: String) : CovenUiEvent
    data class OpenReportDialog(val postId: String) : CovenUiEvent
    data object DismissReportDialog : CovenUiEvent
    data class SubmitReport(val postId: String, val reason: CommunityReportReason) : CovenUiEvent
    data class OpenBlockDialog(val post: ForumPostRecord) : CovenUiEvent
    data object DismissBlockDialog : CovenUiEvent
    data class ConfirmBlockAuthor(val postId: String) : CovenUiEvent
}

sealed interface CovenUiEffect {
    data class ShowError(val error: AppError) : CovenUiEffect
    data class ShowMessage(@param:StringRes val messageRes: Int, val arg: String? = null) : CovenUiEffect
}
