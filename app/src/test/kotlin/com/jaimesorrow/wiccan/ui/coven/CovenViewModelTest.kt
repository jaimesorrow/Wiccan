package com.jaimesorrow.wiccan.ui.coven

import com.jaimesorrow.wiccan.core.error.AppError
import com.jaimesorrow.wiccan.core.result.AppResult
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CovenViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loads active focus, live presence dots, and forum posts without sample data`() = runTest {
        val repo = FakeCommunityRepository()
        val vm = CovenViewModel(repo)
        advanceUntilIdle()

        val state = vm.state.value
        assertFalse(state.isLoading)
        assertTrue(state.focusActive)
        assertEquals("Equinox Vigil", state.focusTitle)
        assertEquals(7, state.sparksCount)
        assertEquals(2, state.activePresenceCount)
        assertEquals(1, state.presenceDots.size)
        assertEquals(1, state.forumPosts.size)
        assertEquals("sage_keeper", state.forumPosts.first().authorUsername)
    }

    @Test
    fun `igniting spark calls server joinFocus and updates count`() = runTest {
        val repo = FakeCommunityRepository()
        val vm = CovenViewModel(repo)
        advanceUntilIdle()

        vm.onEvent(CovenUiEvent.IgniteSpark)
        advanceUntilIdle()

        assertTrue(vm.state.value.hasIgnited)
        assertEquals(8, vm.state.value.sparksCount)
        assertEquals(1, repo.joinCalls)
    }

    @Test
    fun `submitting, reporting, blocking, and deleting forum posts update live state`() = runTest {
        val repo = FakeCommunityRepository()
        val vm = CovenViewModel(repo)
        advanceUntilIdle()

        vm.onEvent(CovenUiEvent.PostTextChanged("Quiet evening candle"))
        vm.onEvent(CovenUiEvent.SubmitPost)
        advanceUntilIdle()
        assertEquals("", vm.state.value.newPostText)
        assertEquals(2, vm.state.value.forumPosts.size)
        assertEquals("new-post-1", vm.state.value.forumPosts.first().id)

        vm.onEvent(CovenUiEvent.DeleteOwnPost("new-post-1"))
        advanceUntilIdle()
        assertEquals(1, vm.state.value.forumPosts.size)

        vm.onEvent(CovenUiEvent.SubmitReport("post-1", CommunityReportReason.SPAM))
        advanceUntilIdle()
        assertTrue(vm.state.value.forumPosts.isEmpty())
    }

    @Test
    fun `blocking a post author hides all posts from that concealed username`() = runTest {
        val repo = FakeCommunityRepository()
        val vm = CovenViewModel(repo)
        advanceUntilIdle()

        vm.onEvent(CovenUiEvent.ConfirmBlockAuthor("post-1"))
        advanceUntilIdle()
        assertTrue(vm.state.value.forumPosts.isEmpty())
    }

    @Test
    fun `subscription required error gates the Coven screen cleanly`() = runTest {
        val repo = FakeCommunityRepository(
            focusResult = AppResult.Failure(AppError.SubscriptionRequired),
        )
        val vm = CovenViewModel(repo)
        advanceUntilIdle()

        assertTrue(vm.state.value.subscriptionRequired)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun `leaving Coven screen releases presence lease`() = runTest {
        val repo = FakeCommunityRepository()
        val vm = CovenViewModel(repo)
        advanceUntilIdle()

        vm.onEvent(CovenUiEvent.LeavePresence)
        advanceUntilIdle()
        assertEquals(1, repo.leaveCalls)
    }

    private class FakeCommunityRepository(
        private var focusResult: AppResult<CommunityFocusInfo> = AppResult.Success(
            CommunityFocusInfo(
                focusId = "default_global_focus",
                active = true,
                title = "Equinox Vigil",
                summary = "Shared seasonal reflection.",
                participantCount = 7,
                hasJoined = false,
                recentActivity = listOf(
                    CommunityActivityRecord("a1", "sage_keeper", "spark_ignited", 1_000L),
                ),
            ),
        ),
    ) : CommunityRepository {
        var joinCalls = 0
        var leaveCalls = 0

        override suspend fun getActiveFocus(focusId: String): AppResult<CommunityFocusInfo> = focusResult

        override suspend fun joinFocus(focusId: String): AppResult<JoinFocusResult> {
            joinCalls++
            val current = (focusResult as? AppResult.Success)?.data
            if (current != null) {
                focusResult = AppResult.Success(current.copy(participantCount = current.participantCount + 1, hasJoined = true))
            }
            return AppResult.Success(JoinFocusResult(joined = true, focusId = focusId, participantCount = 8))
        }

        override suspend fun heartbeatPresence(
            focusId: String,
            latFraction: Double?,
            lngFraction: Double?,
        ): AppResult<CommunityPresenceSnapshot> = AppResult.Success(
            CommunityPresenceSnapshot(
                registered = true,
                activePresenceCount = 2,
                sampleCapped = false,
                dots = listOf(AltarPresenceDot(0.2f, -0.4f)),
            ),
        )

        override suspend fun leavePresence(): AppResult<Unit> {
            leaveCalls++
            return AppResult.Success(Unit)
        }

        override suspend fun listForumPosts(limit: Int, beforeMillis: Long?): AppResult<ForumPostsPage> =
            AppResult.Success(
                ForumPostsPage(
                    posts = listOf(
                        ForumPostRecord("post-1", "sage_keeper", "Lighting a quiet candle.", 2_000L, isOwnPost = false),
                    ),
                    hasMore = false,
                ),
            )

        override suspend fun createForumPost(message: String): AppResult<ForumPostRecord> =
            AppResult.Success(
                ForumPostRecord("new-post-1", "moonweaver", message, 3_000L, isOwnPost = true),
            )

        override suspend fun deleteOwnForumPost(postId: String): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun reportForumPost(
            postId: String,
            reason: CommunityReportReason,
            note: String?,
        ): AppResult<ReportContentResult> = AppResult.Success(ReportContentResult(reported = true, quarantined = true))

        override suspend fun blockPostAuthor(postId: String): AppResult<String> = AppResult.Success("sage_keeper")
    }
}
