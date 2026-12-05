package com.jaimesorrow.wiccan.ui.coven

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaimesorrow.wiccan.core.error.AppError
import com.jaimesorrow.wiccan.core.result.AppResult
import com.jaimesorrow.wiccan.domain.model.CommunityReportReason
import com.jaimesorrow.wiccan.domain.repository.CommunityRepository
import com.wiccan.app.R
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class CovenViewModel @Inject constructor(
    private val communityRepository: CommunityRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CovenUiState())
    val state: StateFlow<CovenUiState> = _state.asStateFlow()

    private val _effects = Channel<CovenUiEffect>(Channel.BUFFERED)
    val effects: Flow<CovenUiEffect> = _effects.receiveAsFlow()

    // Session-scoped randomized coarse display coordinates (never real device GPS).
    private val sessionLatFraction = Random.nextDouble(-0.75, 0.75)
    private val sessionLngFraction = Random.nextDouble(-0.9, 0.9)

    init {
        refreshAll()
    }

    fun onEvent(event: CovenUiEvent) {
        when (event) {
            CovenUiEvent.Refresh -> refreshAll()
            CovenUiEvent.HeartbeatPresence -> sendPresenceHeartbeat()
            CovenUiEvent.LeavePresence -> leavePresence()
            CovenUiEvent.IgniteSpark -> igniteSpark()
            CovenUiEvent.ToggleAudio -> _state.update { it.copy(isAudioPlaying = !it.isAudioPlaying) }
            is CovenUiEvent.VolumeChanged -> _state.update {
                it.copy(audioVolume = event.volume.coerceIn(0f, 1f))
            }
            is CovenUiEvent.PostTextChanged -> _state.update {
                it.copy(newPostText = event.value.take(500))
            }
            CovenUiEvent.SubmitPost -> submitForumPost()
            CovenUiEvent.LoadMorePosts -> loadMoreForumPosts()
            is CovenUiEvent.DeleteOwnPost -> deleteOwnPost(event.postId)
            is CovenUiEvent.OpenReportDialog -> _state.update { it.copy(reportingPostId = event.postId) }
            CovenUiEvent.DismissReportDialog -> _state.update { it.copy(reportingPostId = null) }
            is CovenUiEvent.SubmitReport -> submitReport(event.postId, event.reason)
            is CovenUiEvent.OpenBlockDialog -> _state.update { it.copy(blockingPost = event.post) }
            CovenUiEvent.DismissBlockDialog -> _state.update { it.copy(blockingPost = null) }
            is CovenUiEvent.ConfirmBlockAuthor -> blockAuthor(event.postId)
        }
    }

    private fun refreshAll() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, isForumLoading = true, error = null) }

            when (val focusRes = communityRepository.getActiveFocus()) {
                is AppResult.Success -> {
                    val info = focusRes.data
                    _state.update {
                        it.copy(
                            isLoading = false,
                            subscriptionRequired = false,
                            focusActive = info.active,
                            focusTitle = info.title,
                            focusSummary = info.summary,
                            sparksCount = info.participantCount,
                            hasIgnited = info.hasJoined,
                            recentActivity = info.recentActivity,
                            error = null,
                        )
                    }
                    if (info.active) {
                        sendPresenceHeartbeat()
                    }
                }
                is AppResult.Failure -> {
                    handleFailure(focusRes.error)
                    _state.update { it.copy(isLoading = false, isForumLoading = false) }
                    return@launch
                }
            }

            when (val forumRes = communityRepository.listForumPosts()) {
                is AppResult.Success -> {
                    _state.update {
                        it.copy(
                            forumPosts = forumRes.data.posts,
                            forumHasMore = forumRes.data.hasMore,
                            isForumLoading = false,
                        )
                    }
                }
                is AppResult.Failure -> {
                    _state.update { it.copy(isForumLoading = false) }
                    handleFailure(forumRes.error)
                }
            }
        }
    }

    private fun sendPresenceHeartbeat() {
        if (!_state.value.focusActive || _state.value.subscriptionRequired) return
        viewModelScope.launch {
            when (
                val res = communityRepository.heartbeatPresence(
                    latFraction = sessionLatFraction,
                    lngFraction = sessionLngFraction,
                )
            ) {
                is AppResult.Success -> {
                    _state.update {
                        it.copy(
                            activePresenceCount = res.data.activePresenceCount,
                            presenceSampleCapped = res.data.sampleCapped,
                            presenceDots = res.data.dots,
                        )
                    }
                }
                is AppResult.Failure -> {
                    if (res.error is AppError.SubscriptionRequired) {
                        _state.update { it.copy(subscriptionRequired = true) }
                    }
                }
            }
        }
    }

    private fun leavePresence() {
        viewModelScope.launch {
            communityRepository.leavePresence()
        }
    }

    private fun igniteSpark() {
        val current = _state.value
        if (!current.focusActive || current.hasIgnited || current.isIgniting) return
        viewModelScope.launch {
            _state.update { it.copy(isIgniting = true) }
            when (val res = communityRepository.joinFocus()) {
                is AppResult.Success -> {
                    _state.update {
                        it.copy(
                            isIgniting = false,
                            hasIgnited = true,
                            sparksCount = res.data.participantCount,
                        )
                    }
                    refreshFocusActivity()
                }
                is AppResult.Failure -> {
                    _state.update { it.copy(isIgniting = false) }
                    handleFailure(res.error)
                }
            }
        }
    }

    private suspend fun refreshFocusActivity() {
        when (val focusRes = communityRepository.getActiveFocus()) {
            is AppResult.Success -> {
                val info = focusRes.data
                _state.update {
                    it.copy(
                        sparksCount = info.participantCount,
                        hasIgnited = info.hasJoined,
                        recentActivity = info.recentActivity,
                    )
                }
            }
            is AppResult.Failure -> Unit
        }
    }

    private fun submitForumPost() {
        val trimmed = _state.value.newPostText.trim()
        if (trimmed.isEmpty() || _state.value.isPosting) return
        viewModelScope.launch {
            _state.update { it.copy(isPosting = true) }
            when (val res = communityRepository.createForumPost(trimmed)) {
                is AppResult.Success -> {
                    _state.update { current ->
                        current.copy(
                            isPosting = false,
                            newPostText = "",
                            forumPosts = listOf(res.data) + current.forumPosts.filterNot { it.id == res.data.id },
                        )
                    }
                }
                is AppResult.Failure -> {
                    _state.update { it.copy(isPosting = false) }
                    handleFailure(res.error)
                }
            }
        }
    }

    private fun loadMoreForumPosts() {
        val current = _state.value
        if (current.isForumLoading || !current.forumHasMore) return
        val cursor = current.forumPosts.lastOrNull()?.createdAtMillis ?: return
        viewModelScope.launch {
            _state.update { it.copy(isForumLoading = true) }
            when (val res = communityRepository.listForumPosts(beforeMillis = cursor)) {
                is AppResult.Success -> {
                    _state.update { state ->
                        val existingIds = state.forumPosts.mapTo(HashSet()) { it.id }
                        val merged = state.forumPosts + res.data.posts.filterNot { it.id in existingIds }
                        state.copy(
                            forumPosts = merged,
                            forumHasMore = res.data.hasMore,
                            isForumLoading = false,
                        )
                    }
                }
                is AppResult.Failure -> {
                    _state.update { it.copy(isForumLoading = false) }
                    handleFailure(res.error)
                }
            }
        }
    }

    private fun deleteOwnPost(postId: String) {
        viewModelScope.launch {
            when (val res = communityRepository.deleteOwnForumPost(postId)) {
                is AppResult.Success -> {
                    _state.update { current ->
                        current.copy(forumPosts = current.forumPosts.filterNot { it.id == postId })
                    }
                    _effects.send(CovenUiEffect.ShowMessage(R.string.coven_forum_post_deleted))
                }
                is AppResult.Failure -> handleFailure(res.error)
            }
        }
    }

    private fun submitReport(postId: String, reason: CommunityReportReason) {
        _state.update { it.copy(reportingPostId = null) }
        viewModelScope.launch {
            when (val res = communityRepository.reportForumPost(postId, reason)) {
                is AppResult.Success -> {
                    if (res.data.quarantined) {
                        _state.update { current ->
                            current.copy(forumPosts = current.forumPosts.filterNot { it.id == postId })
                        }
                        _effects.send(CovenUiEffect.ShowMessage(R.string.coven_forum_report_quarantined))
                    } else {
                        _effects.send(CovenUiEffect.ShowMessage(R.string.coven_forum_report_submitted))
                    }
                }
                is AppResult.Failure -> handleFailure(res.error)
            }
        }
    }

    private fun blockAuthor(postId: String) {
        _state.update { it.copy(blockingPost = null) }
        viewModelScope.launch {
            when (val res = communityRepository.blockPostAuthor(postId)) {
                is AppResult.Success -> {
                    val blockedUsername = res.data
                    _state.update { current ->
                        current.copy(
                            forumPosts = current.forumPosts.filterNot { it.authorUsername == blockedUsername },
                        )
                    }
                    _effects.send(CovenUiEffect.ShowMessage(R.string.coven_forum_user_blocked, blockedUsername))
                }
                is AppResult.Failure -> handleFailure(res.error)
            }
        }
    }

    private suspend fun handleFailure(error: AppError) {
        if (error is AppError.SubscriptionRequired) {
            _state.update { it.copy(subscriptionRequired = true, error = null) }
        } else {
            _state.update { it.copy(error = error) }
            _effects.send(CovenUiEffect.ShowError(error))
        }
    }
}
