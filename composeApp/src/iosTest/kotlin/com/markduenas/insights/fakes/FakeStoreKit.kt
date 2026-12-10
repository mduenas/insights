package com.markduenas.insights.fakes

import com.markduenas.insights.platform.StoreKitBridge
import com.markduenas.insights.platform.StoreKitProduct

/**
 * Plugs fake StoreKit behaviour into [StoreKitBridge], which the iOS BillingService calls.
 * Purchase status codes follow BillingService.ios: 0 success, 1 cancelled, 2 already owned,
 * anything else an error.
 */
class FakeStoreKit {
    var products: List<StoreKitProduct>? = emptyList()
    var purchaseStatus: Long = 0
    var restoreResult: Boolean = false

    val requestedProductIds = mutableListOf<List<String>>()
    val purchasedProductIds = mutableListOf<String>()
    var restoreCalls = 0
        private set

    fun install(): FakeStoreKit = apply {
        StoreKitBridge.configure(
            fetchProducts = { ids, completion ->
                requestedProductIds += ids
                completion(products)
            },
            purchase = { productId, completion ->
                purchasedProductIds += productId
                completion(purchaseStatus)
            },
            restore = { completion ->
                restoreCalls++
                completion(restoreResult)
            },
        )
    }

    companion object {
        fun product(id: String, price: Double = 4.99) = StoreKitProduct(
            productId = id,
            title = "Title $id",
            productDescription = "Description $id",
            formattedPrice = "$$price",
            priceAmount = price,
            currencyCode = "USD",
            isSubscription = true,
        )
    }
}
