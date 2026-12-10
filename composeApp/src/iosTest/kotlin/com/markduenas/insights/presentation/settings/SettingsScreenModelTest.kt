package com.markduenas.insights.presentation.settings

import com.markduenas.insights.data.BillingRepository
import com.markduenas.insights.data.PremiumRepository
import com.markduenas.insights.domain.CloudSyncCoordinator
import com.markduenas.insights.domain.model.Insight
import com.markduenas.insights.domain.model.InsightCategory
import com.markduenas.insights.fakes.FakeAuthRepository
import com.markduenas.insights.fakes.FakePersonalInsightRepository
import com.markduenas.insights.fakes.FakeStoreKit
import com.markduenas.insights.fakes.awaitRealTime
import com.markduenas.insights.fakes.premiumRepository
import com.markduenas.insights.fakes.testInsight
import com.markduenas.insights.platform.BillingService
import com.markduenas.insights.platform.isDebugBuild
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsScreenModelTest {

    private val storeKit = FakeStoreKit()
    private val events = MutableStateFlow<List<String>>(emptyList())
    private lateinit var auth: FakeAuthRepository
    private lateinit var personal: FakePersonalInsightRepository
    private lateinit var premium: PremiumRepository

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        storeKit.install()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createModel(
        userId: String? = "u1",
        isPremium: Boolean = false,
        insights: List<Insight> = listOf(
            testInsight("p1", category = InsightCategory.PERSONAL),
            testInsight("p2", category = InsightCategory.PERSONAL),
        ),
    ): SettingsScreenModel {
        auth = FakeAuthRepository(userId = userId, email = userId?.let { "$it@example.com" }, events = events)
        personal = FakePersonalInsightRepository(insights, events = events)
        premium = premiumRepository(isPremium)
        return SettingsScreenModel(
            authRepository = auth,
            personalInsightRepository = personal,
            premiumRepository = premium,
            billingRepository = BillingRepository(BillingService(), premium),
            cloudSyncCoordinator = CloudSyncCoordinator(personal, auth, premium),
        )
    }

    @Test
    fun startsFromAccountAndPremiumState() = runTest {
        val state = createModel(userId = "u1", isPremium = false).state.value

        assertTrue(state.isSignedIn)
        assertEquals("u1@example.com", state.email)
        assertFalse(state.isPremium)
        assertEquals(2, state.personalCount)
        assertEquals(isDebugBuild(), state.showDebugPremiumToggle)
    }

    @Test
    fun signedInPremiumUserIsSyncedOnOpen() = runTest {
        createModel(userId = "u1", isPremium = true)

        assertNotNull(personal.syncPendingCalled.awaitRealTime())
    }

    @Test
    fun followsSignOutFromAuth() = runTest {
        val model = createModel()

        auth.isSignedIn.value = false

        assertFalse(model.state.value.isSignedIn)
    }

    @Test
    fun exportAsFreeUserOpensPaywall() = runTest {
        val model = createModel(isPremium = false)

        model.exportPersonalInsights()

        assertTrue(model.state.value.showPaywall)
        assertNull(model.state.value.exportMessage)
    }

    @Test
    fun exportReportsCountAndJsonSize() = runTest {
        // One insight id "a", title "T", body "B", source "S" builds:
        //   "[\n" (2) + `  {"id":"a","title":"T","body":"B","source":"S"}` (48) + "\n]" (2) = 52 chars
        val insight = testInsight("a", title = "T", body = "B").let { it.copy(source = it.source.copy(title = "S")) }
        val model = createModel(userId = null, isPremium = true, insights = listOf(insight))

        model.exportPersonalInsights()

        assertEquals("Export ready: 1 insights (52 chars JSON).", model.state.value.exportMessage)
    }

    @Test
    fun exportEscapesQuotesBackslashesAndNewlines() = runTest {
        // Title `a"b\c` + newline is 6 raw chars; escaped as a\"b\\c\n it is 9, so 3 more than raw.
        // The rest matches the 52-char case above with a 1-char title: 52 - 1 + (9) = 60.
        val insight = testInsight("a", title = "a\"b\\c\n", body = "B").let { it.copy(source = it.source.copy(title = "S")) }
        val model = createModel(userId = null, isPremium = true, insights = listOf(insight))

        model.exportPersonalInsights()

        assertEquals("Export ready: 1 insights (60 chars JSON).", model.state.value.exportMessage)
    }

    @Test
    fun signOutLeavesTheAccount() = runTest {
        val model = createModel()

        model.signOut()

        assertTrue(model.state.value.didLeaveAccount)
        assertFalse(model.state.value.isBusy)
        assertEquals(1, auth.signOutCalls)
    }

    @Test
    fun signOutFailureIsShown() = runTest {
        val model = createModel()
        auth.signOutError = IllegalStateException("network")

        model.signOut()

        assertEquals("network", model.state.value.error)
        assertFalse(model.state.value.didLeaveAccount)
        assertFalse(model.state.value.isBusy)
    }

    @Test
    fun deleteAccountNeedsPassword() = runTest {
        val model = createModel()

        model.deleteAccount("  ")

        assertEquals("Enter your password to confirm deletion.", model.state.value.error)
        assertTrue(events.value.isEmpty())
    }

    @Test
    fun deleteAccountWhenSignedOutFails() = runTest {
        val model = createModel(userId = null)

        model.deleteAccount("secret1")

        assertEquals("Not signed in.", model.state.value.error)
        assertTrue(events.value.isEmpty())
    }

    @Test
    fun deleteAccountRemovesDataBeforeTheAccount() = runTest {
        val model = createModel(userId = "u1")

        model.deleteAccount("secret1")

        assertEquals(listOf("deleteAllUserData:u1", "deleteAccount"), events.value)
        assertTrue(model.state.value.didLeaveAccount)
        assertTrue(personal.insights.value.isEmpty())
    }

    @Test
    fun deleteAccountFailureKeepsUserOnScreen() = runTest {
        val model = createModel(userId = "u1")
        auth.deleteAccountError = IllegalStateException("Wrong password")

        model.deleteAccount("secret1")

        val state = model.state.value
        assertEquals("Wrong password", state.error)
        assertFalse(state.isBusy)
        assertFalse(state.didLeaveAccount)
    }

    @Test
    fun restoreWithoutPurchasesShowsMessage() = runTest {
        storeKit.restoreResult = false
        val model = createModel()

        model.restorePurchases()

        assertEquals("No previous purchases found.", model.state.value.error)
        assertFalse(model.state.value.restoreInProgress)
    }

    @Test
    fun restoreWithPurchasesMakesUserPremium() = runTest {
        storeKit.restoreResult = true
        val model = createModel()

        model.restorePurchases()

        assertTrue(model.state.value.isPremium)
        assertNull(model.state.value.error)
    }

    @Test
    fun debugPremiumToggleOnlyWorksInDebugBuilds() = runTest {
        val model = createModel(userId = null)

        model.setDebugPremiumOverride(true)

        assertEquals(isDebugBuild(), model.state.value.debugPremiumOverride)
        assertEquals(isDebugBuild(), model.state.value.isPremium)
    }

    @Test
    fun paywallAndMessagesCanBeDismissed() = runTest {
        val model = createModel(isPremium = false)
        model.exportPersonalInsights()
        model.restorePurchases()

        model.dismissPaywall()
        model.clearError()

        assertFalse(model.state.value.showPaywall)
        assertNull(model.state.value.error)
    }
}
