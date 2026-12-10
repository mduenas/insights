package com.markduenas.insights.fakes

import com.markduenas.insights.domain.model.Insight
import com.markduenas.insights.domain.repository.PersonalInsightRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [PersonalInsightRepository]. State and the call log are kept in
 * [MutableStateFlow]s and changed with `update`, so they are safe to touch from the
 * background thread [com.markduenas.insights.domain.CloudSyncCoordinator] runs on.
 */
class FakePersonalInsightRepository(
    initial: List<Insight> = emptyList(),
    /**
     * Ordered call log, e.g. "save:id", "pull:uid", "syncPending", "deleteAllUserData:uid".
     * Pass the same flow to another fake to check ordering across fakes.
     */
    val events: MutableStateFlow<List<String>> = MutableStateFlow(emptyList()),
) : PersonalInsightRepository {
    val insights = MutableStateFlow(initial)

    var listError: Throwable? = null
    var saveError: Throwable? = null
    var deleteError: Throwable? = null
    var pullError: Throwable? = null
    var deleteAllError: Throwable? = null

    /** Completed the first time [syncPendingInsights] runs. */
    val syncPendingCalled = CompletableDeferred<Unit>()

    /** Completed the first time [pullRemotePersonalInsights] runs (even if it then throws). */
    val pullCalled = CompletableDeferred<Unit>()

    private fun log(event: String) = events.update { it + event }

    override fun getPersonalInsights(): Flow<List<Insight>> =
        listError?.let { error -> flow { throw error } } ?: insights

    override fun getPersonalInsightById(id: String): Flow<Insight?> =
        insights.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun countPersonalInsights(): Int = insights.value.size

    override suspend fun savePersonalInsight(insight: Insight) {
        log("save:${insight.id}")
        saveError?.let { throw it }
        insights.update { it + insight }
    }

    override suspend fun updatePersonalInsight(insight: Insight) {
        log("update:${insight.id}")
        insights.update { list -> list.map { if (it.id == insight.id) insight else it } }
    }

    override suspend fun deletePersonalInsight(id: String) {
        log("delete:$id")
        deleteError?.let { throw it }
        insights.update { list -> list.filterNot { it.id == id } }
    }

    override suspend fun syncPendingInsights() {
        log("syncPending")
        syncPendingCalled.complete(Unit)
    }

    override suspend fun pullRemotePersonalInsights(userId: String) {
        log("pull:$userId")
        val error = pullError // read before signalling, so a test may change it after awaiting
        pullCalled.complete(Unit)
        error?.let { throw it }
    }

    override suspend fun deleteAllUserData(userId: String) {
        log("deleteAllUserData:$userId")
        deleteAllError?.let { throw it }
        insights.value = emptyList()
    }
}
