package com.markduenas.insights.fakes

import com.markduenas.insights.data.PremiumRepository
import com.markduenas.insights.platform.PlatformSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * [PlatformSettings] on iOS is backed by NSUserDefaults, which outlives a single test.
 * Reset the keys [PremiumRepository] reads so every test starts as a free user.
 */
fun resetPremiumSettings() {
    PlatformSettings().apply {
        putBoolean("premium_active", false)
        putBoolean("debug_premium_override", false)
        putString("premium_product_id", "")
    }
}

/** A fresh [PremiumRepository] on reset settings, optionally already premium. */
fun premiumRepository(premium: Boolean = false): PremiumRepository {
    resetPremiumSettings()
    return PremiumRepository(PlatformSettings()).also {
        if (premium) it.setPremiumActive(true)
    }
}

/**
 * Waits in real time (not runTest's virtual time) for work that
 * [com.markduenas.insights.domain.CloudSyncCoordinator] runs on Dispatchers.Default.
 * Returns null if [timeoutMillis] passes first.
 */
suspend fun <T> CompletableDeferred<T>.awaitRealTime(timeoutMillis: Long = 5_000): T? =
    withContext(Dispatchers.Default) { withTimeoutOrNull(timeoutMillis) { await() } }
