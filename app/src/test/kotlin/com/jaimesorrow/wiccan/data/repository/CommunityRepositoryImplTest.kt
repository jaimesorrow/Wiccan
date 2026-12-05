package com.jaimesorrow.wiccan.data.repository

import com.jaimesorrow.wiccan.core.error.AppError
import com.jaimesorrow.wiccan.core.result.AppResult
import com.jaimesorrow.wiccan.data.remote.CommunityFunctionsDataSource
import com.jaimesorrow.wiccan.domain.model.CommunityReportReason
import io.mockk.coEvery
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommunityRepositoryImplTest {
    private val dataSource = mockk<CommunityFunctionsDataSource>()
    private val repository = CommunityRepositoryImpl(dataSource)

    @Test
    fun `parses active focus and recent activity safely`() = runTest {
        coEvery { dataSource.getActiveCommunityFocus("default_global_focus") } returns mapOf(
            "focusId" to "default_global_focus",
            "active" to true,
            "title" to "Equinox Circle",
            "summary" to "Quiet reflection.",
            "participantCount" to 14,
            "hasJoined" to true,
            "recentActivity" to listOf(
                mapOf("id" to "a1", "username" to "moonweaver", "actionType" to "spark_ignited", "createdAtMillis" to 5000L),
            ),
        )

        val result = repository.getActiveFocus()
        assertTrue(result is AppResult.Success)
        val info = (result as AppResult.Success).data
        assertTrue(info.active)
        assertEquals("Equinox Circle", info.title)
        assertEquals(14, info.participantCount)
        assertEquals(1, info.recentActivity.size)
        assertEquals("moonweaver", info.recentActivity.first().username)
    }

    @Test
    fun `parses presence snapshot and ignores malformed dots`() = runTest {
        coEvery { dataSource.heartbeatCommunityPresence("default_global_focus", 0.2, -0.3) } returns mapOf(
            "registered" to true,
            "activePresenceCount" to 3,
            "sampleCapped" to false,
            "dots" to listOf(
                mapOf("x" to 0.2, "y" to -0.3),
                mapOf("x" to "invalid"),
            ),
        )

        val result = repository.heartbeatPresence("default_global_focus", 0.2, -0.3)
        assertTrue(result is AppResult.Success)
        val snap = (result as AppResult.Success).data
        assertEquals(3, snap.activePresenceCount)
        assertFalse(snap.sampleCapped)
        assertEquals(1, snap.dots.size)
    }

    @Test
    fun `parses forum posts page and report result`() = runTest {
        coEvery { dataSource.listActiveForumPosts(20, null) } returns mapOf(
            "posts" to listOf(
                mapOf(
                    "id" to "p1",
                    "authorUsername" to "sage",
                    "message" to "Hello circle",
                    "createdAtMillis" to 1234L,
                    "isOwnPost" to false,
                ),
            ),
            "hasMore" to true,
        )
        coEvery { dataSource.reportCommunityContent("p1", "spam", null) } returns mapOf(
            "reported" to true,
            "quarantined" to false,
        )

        val page = (repository.listForumPosts() as AppResult.Success).data
        assertTrue(page.hasMore)
        assertEquals(1, page.posts.size)
        assertEquals("sage", page.posts.first().authorUsername)

        val report = (repository.reportForumPost("p1", CommunityReportReason.SPAM) as AppResult.Success).data
        assertTrue(report.reported)
        assertFalse(report.quarantined)
    }

    @Test
    fun `maps IOException to AppError Network`() = runTest {
        coEvery { dataSource.listActiveForumPosts(20, null) } throws IOException("offline")

        val result = repository.listForumPosts()
        assertEquals(AppResult.Failure(AppError.Network), result)
    }
}
