package com.markduenas.insights.fakes

import com.markduenas.insights.domain.model.Insight
import com.markduenas.insights.domain.repository.InsightRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * In-memory [InsightRepository]. Each query type is backed by a hot flow the test can
 * push new values into; set an `...Error` to make that query's flow throw instead.
 */
class FakeInsightRepository : InsightRepository {
    val common = MutableStateFlow<List<Insight>>(emptyList())
    val byId = MutableStateFlow<Map<String, Insight>>(emptyMap())
    val pending = MutableStateFlow<List<Insight>>(emptyList())
    private val searchResults = mutableMapOf<String, MutableStateFlow<List<Insight>>>()
    private val tagResults = mutableMapOf<String, MutableStateFlow<List<Insight>>>()

    var commonError: Throwable? = null
    var searchError: Throwable? = null
    var byIdError: Throwable? = null

    /** When set, [searchInsights] returns a flow that completes without emitting. */
    var searchEmitsNothing = false

    val searchQueries = mutableListOf<String>()
    val tagQueries = mutableListOf<String>()
    val requestedIds = mutableListOf<String>()
    var commonRequests = 0
        private set
    val approvedIds = mutableListOf<String>()
    val rejectedIds = mutableListOf<String>()

    fun searchResultsFor(query: String): MutableStateFlow<List<Insight>> =
        searchResults.getOrPut(query) { MutableStateFlow(emptyList()) }

    fun tagResultsFor(tag: String): MutableStateFlow<List<Insight>> =
        tagResults.getOrPut(tag) { MutableStateFlow(emptyList()) }

    override fun getCommonInsights(limit: Int, afterId: String?): Flow<List<Insight>> {
        commonRequests++
        return commonError?.let { failing(it) } ?: common
    }

    override fun getInsightById(id: String): Flow<Insight?> {
        requestedIds += id
        return byIdError?.let { failing(it) } ?: byId.map { it[id] }
    }

    override fun searchInsights(query: String): Flow<List<Insight>> {
        searchQueries += query
        searchError?.let { return failing(it) }
        if (searchEmitsNothing) return flow { }
        return searchResultsFor(query)
    }

    override fun filterByTag(tag: String): Flow<List<Insight>> {
        tagQueries += tag
        return tagResultsFor(tag)
    }

    override fun getPendingInsights(): Flow<List<Insight>> = pending

    override suspend fun approveInsight(id: String) {
        approvedIds += id
    }

    override suspend fun rejectInsight(id: String) {
        rejectedIds += id
    }

    private fun <T> failing(error: Throwable): Flow<T> = flow { throw error }
}
