package com.markduenas.insights.presentation.paywall

import com.markduenas.insights.billing.ProductIds
import com.markduenas.insights.data.BillingRepository
import com.markduenas.insights.domain.CloudSyncCoordinator
import com.markduenas.insights.fakes.FakeAuthRepository
import com.markduenas.insights.fakes.FakePersonalInsightRepository
import com.markduenas.insights.fakes.FakeStoreKit
import com.markduenas.insights.fakes.awaitRealTime
import com.markduenas.insights.fakes.premiumRepository
import com.markduenas.insights.platform.BillingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class PaywallScreenModelTest {

    private val storeKit = FakeStoreKit()
    private val personal = FakePersonalInsightRepository()
    private lateinit var billing: BillingRepository

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        storeKit.install()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createModel(userId: String? = "u1"): PaywallScreenModel {
        val premium = premiumRepository()
        val auth = FakeAuthRepository(userId = userId)
        billing = BillingRepository(BillingService(), premium)
        return PaywallScreenModel(billing, CloudSyncCoordinator(personal, auth, premium))
    }

    @Test
    fun showsProductsOnceBillingLoadsThem() = runTest {
        storeKit.products = listOf(FakeStoreKit.product(ProductIds.PREMIUM_MONTHLY))
        val model = createModel()

        billing.initialize()

        assertEquals(listOf(ProductIds.PREMIUM_MONTHLY), model.state.value.products.map { it.id })
    }

    @Test
    fun successfulPurchaseCompletesAndStartsCloudSync() = runTest {
        storeKit.purchaseStatus = 0
        val model = createModel()

        model.purchase(ProductIds.PREMIUM_YEARLY)

        val state = model.state.value
        assertTrue(state.didPurchaseOrRestore)
        assertFalse(state.purchaseInProgress)
        assertNull(state.error)
        assertEquals(listOf(ProductIds.PREMIUM_YEARLY), storeKit.purchasedProductIds)
        assertNotNull(personal.syncPendingCalled.awaitRealTime())
    }

    @Test
    fun alreadyOwnedCountsAsSuccess() = runTest {
        storeKit.purchaseStatus = 2
        val model = createModel()

        model.purchase(ProductIds.PREMIUM_MONTHLY)

        assertTrue(model.state.value.didPurchaseOrRestore)
    }

    @Test
    fun cancelledPurchaseIsQuiet() = runTest {
        storeKit.purchaseStatus = 1
        val model = createModel()

        model.purchase(ProductIds.PREMIUM_MONTHLY)

        val state = model.state.value
        assertFalse(state.didPurchaseOrRestore)
        assertFalse(state.purchaseInProgress)
        assertNull(state.error)
    }

    @Test
    fun failedPurchaseShowsStoreError() = runTest {
        storeKit.purchaseStatus = 9
        val model = createModel()

        model.purchase(ProductIds.PREMIUM_MONTHLY)

        val state = model.state.value
        assertEquals("StoreKit purchase failed (code 9)", state.error)
        assertFalse(state.purchaseInProgress)
        assertFalse(state.didPurchaseOrRestore)
    }

    @Test
    fun newPurchaseClearsPreviousError() = runTest {
        val model = createModel()
        storeKit.purchaseStatus = 9
        model.purchase(ProductIds.PREMIUM_MONTHLY)

        storeKit.purchaseStatus = 1
        model.purchase(ProductIds.PREMIUM_MONTHLY)

        assertNull(model.state.value.error)
    }

    @Test
    fun restoreWithPurchasesCompletes() = runTest {
        storeKit.restoreResult = true
        val model = createModel()

        model.restore()

        assertTrue(model.state.value.didPurchaseOrRestore)
        assertFalse(model.state.value.restoreInProgress)
        assertTrue(billing.isPremium())
    }

    @Test
    fun restoreWithoutPurchasesShowsMessage() = runTest {
        storeKit.restoreResult = false
        val model = createModel()

        model.restore()

        assertEquals("No previous purchases found.", model.state.value.error)
        assertFalse(model.state.value.restoreInProgress)
        assertFalse(model.state.value.didPurchaseOrRestore)
    }

    @Test
    fun consumeSuccessResetsTheFlag() = runTest {
        storeKit.restoreResult = true
        val model = createModel()
        model.restore()

        model.consumeSuccess()

        assertFalse(model.state.value.didPurchaseOrRestore)
    }
}
