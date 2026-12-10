package com.markduenas.insights.data

import com.markduenas.insights.billing.ProductIds
import com.markduenas.insights.billing.ProductType
import com.markduenas.insights.billing.PurchaseResult
import com.markduenas.insights.fakes.FakeStoreKit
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
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BillingRepositoryTest {

    private val storeKit = FakeStoreKit()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        storeKit.install()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun repository(premium: PremiumRepository = premiumRepository()) =
        BillingRepository(BillingService(), premium)

    @Test
    fun initializeLoadsProductsAndGrantsVerifiedEntitlement() = runTest {
        storeKit.products = listOf(
            FakeStoreKit.product(ProductIds.PREMIUM_MONTHLY),
            FakeStoreKit.product(ProductIds.PREMIUM_YEARLY, price = 39.99),
        )
        storeKit.restoreResult = true
        val repo = repository()

        repo.initialize()

        assertEquals(listOf(ProductIds.ALL), storeKit.requestedProductIds)
        assertEquals(ProductIds.ALL, repo.products.value.map { it.id })
        assertEquals(ProductType.SUBSCRIPTION, repo.products.value.first().productType)
        assertTrue(repo.premiumActive.value)
        assertTrue(repo.isPremium())
    }

    @Test
    fun initializeRevokesPremiumWhenEntitlementIsGone() = runTest {
        storeKit.restoreResult = false
        val repo = repository(premiumRepository(premium = true))

        repo.initialize()

        assertFalse(repo.isPremium())
    }

    @Test
    fun missingProductsLeaveAnEmptyList() = runTest {
        storeKit.products = null
        val repo = repository()

        repo.initialize()

        assertTrue(repo.products.value.isEmpty())
    }

    @Test
    fun successfulPurchaseActivatesPremiumWithProductId() = runTest {
        storeKit.purchaseStatus = 0
        val premium = premiumRepository()
        val repo = repository(premium)

        val result = repo.purchase(ProductIds.PREMIUM_YEARLY)

        assertEquals(PurchaseResult.Success, result)
        assertTrue(repo.isPremium())
        assertEquals(ProductIds.PREMIUM_YEARLY, premium.premiumProductId())
    }

    @Test
    fun alreadyOwnedAlsoActivatesPremium() = runTest {
        storeKit.purchaseStatus = 2
        val repo = repository()

        assertEquals(PurchaseResult.AlreadyOwned, repo.purchase(ProductIds.PREMIUM_MONTHLY))
        assertTrue(repo.isPremium())
    }

    @Test
    fun cancelledPurchaseLeavesUserFree() = runTest {
        storeKit.purchaseStatus = 1
        val repo = repository()

        assertEquals(PurchaseResult.Cancelled, repo.purchase(ProductIds.PREMIUM_MONTHLY))
        assertFalse(repo.isPremium())
    }

    @Test
    fun failedPurchaseReturnsErrorAndLeavesUserFree() = runTest {
        storeKit.purchaseStatus = 7
        val repo = repository()

        val result = repo.purchase(ProductIds.PREMIUM_MONTHLY)

        assertIs<PurchaseResult.Error>(result)
        assertFalse(repo.isPremium())
    }

    @Test
    fun restoreSetsPremiumToTheRestoredState() = runTest {
        val repo = repository()

        storeKit.restoreResult = true
        assertTrue(repo.restorePurchases())
        assertTrue(repo.isPremium())

        storeKit.restoreResult = false
        assertFalse(repo.restorePurchases())
        assertFalse(repo.isPremium())
    }
}
