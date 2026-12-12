package com.markduenas.insights.data

import com.markduenas.insights.fakes.resetPremiumSettings
import com.markduenas.insights.platform.PlatformSettings
import com.markduenas.insights.platform.isDebugBuild
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PremiumRepositoryTest {

    @BeforeTest
    fun setUp() = resetPremiumSettings()

    private fun newRepository() = PremiumRepository(PlatformSettings())

    @Test
    fun freeByDefault() {
        val repo = newRepository()

        assertFalse(repo.isPremium)
        assertFalse(repo.premiumActive.value)
        assertEquals("", repo.premiumProductId())
    }

    @Test
    fun activatingPremiumPublishesAndPersists() {
        val repo = newRepository()

        repo.setPremiumActive(true, "premium_yearly")

        assertTrue(repo.isPremium)
        assertTrue(repo.premiumActive.value)
        val reopened = newRepository()
        assertTrue(reopened.isPremium)
        assertEquals("premium_yearly", reopened.premiumProductId())
    }

    @Test
    fun deactivatingKeepsTheLastProductId() {
        val repo = newRepository()
        repo.setPremiumActive(true, "premium_monthly")

        repo.setPremiumActive(false)

        assertFalse(repo.isPremium)
        assertFalse(newRepository().isPremium)
        assertEquals("premium_monthly", repo.premiumProductId())
    }

    @Test
    fun debugOverrideOnlyAppliesToDebugBuilds() {
        val repo = newRepository()

        repo.setDebugPremiumOverride(true)

        assertEquals(isDebugBuild(), repo.isDebugPremiumOverride)
        assertEquals(isDebugBuild(), repo.isPremium)
        assertEquals(isDebugBuild(), newRepository().isPremium)
        assertEquals(isDebugBuild(), repo.showDebugPremiumToggle)
    }

    @Test
    fun storeDeactivationDoesNotClearTheDebugOverride() {
        val repo = newRepository()
        repo.setDebugPremiumOverride(true)

        repo.setPremiumActive(false)

        assertEquals(isDebugBuild(), repo.isPremium)
    }

    @Test
    fun turningDebugOverrideOffFallsBackToStoreState() {
        val repo = newRepository()
        repo.setPremiumActive(true)
        repo.setDebugPremiumOverride(true)

        repo.setDebugPremiumOverride(false)

        assertTrue(repo.isPremium)
        assertFalse(repo.isDebugPremiumOverride)
    }
}
