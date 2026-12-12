package com.markduenas.insights.domain

import com.markduenas.insights.fakes.FakeAuthRepository
import com.markduenas.insights.fakes.FakePersonalInsightRepository
import com.markduenas.insights.fakes.awaitRealTime
import com.markduenas.insights.fakes.premiumRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The coordinator launches on its own Dispatchers.Default scope, so these tests wait in
 * real time. "Nothing happens" cases wait a short, bounded time for a call that must not come.
 */
class CloudSyncCoordinatorTest {

    private val personal = FakePersonalInsightRepository()

    @Test
    fun premiumSignedInUserPullsThenPushes() = runTest {
        val coordinator = CloudSyncCoordinator(personal, FakeAuthRepository(userId = "u1"), premiumRepository(premium = true))

        coordinator.syncIfEligible()

        assertNotNull(personal.syncPendingCalled.awaitRealTime())
        assertEquals(listOf("pull:u1", "syncPending"), personal.events.value)
    }

    @Test
    fun freeUserIsNotSynced() = runTest {
        val coordinator = CloudSyncCoordinator(personal, FakeAuthRepository(userId = "u1"), premiumRepository(premium = false))

        coordinator.syncIfEligible()

        assertNull(personal.pullCalled.awaitRealTime(timeoutMillis = 300))
        assertEquals(emptyList(), personal.events.value)
    }

    @Test
    fun signedOutPremiumUserIsNotSynced() = runTest {
        val coordinator = CloudSyncCoordinator(personal, FakeAuthRepository(userId = null), premiumRepository(premium = true))

        coordinator.syncIfEligible()

        assertNull(personal.pullCalled.awaitRealTime(timeoutMillis = 300))
        assertEquals(emptyList(), personal.events.value)
    }

    @Test
    fun failedSyncIsSwallowedAndLaterSyncsStillRun() = runTest {
        personal.pullError = IllegalStateException("offline")
        val coordinator = CloudSyncCoordinator(personal, FakeAuthRepository(userId = "u1"), premiumRepository(premium = true))

        coordinator.syncIfEligible()
        assertNotNull(personal.pullCalled.awaitRealTime())

        personal.pullError = null
        coordinator.syncIfEligible()

        assertNotNull(personal.syncPendingCalled.awaitRealTime())
    }
}
