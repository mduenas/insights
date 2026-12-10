package com.markduenas.insights.presentation.detail

import com.markduenas.insights.fakes.FakeInsightRepository
import com.markduenas.insights.fakes.testInsight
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
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class InsightDetailScreenModelTest {

    private val insights = FakeInsightRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createModel(id: String) = InsightDetailScreenModel(insights, id)

    @Test
    fun loadsTheRequestedInsight() = runTest {
        insights.byId.value = mapOf("a" to testInsight("a"), "b" to testInsight("b"))

        val model = createModel("b")

        assertEquals("b", model.insight.value?.id)
        assertEquals(listOf("b"), insights.requestedIds)
    }

    @Test
    fun missingInsightIsNull() = runTest {
        assertNull(createModel("nope").insight.value)
    }

    @Test
    fun followsLaterUpdates() = runTest {
        val model = createModel("a")

        insights.byId.value = mapOf("a" to testInsight("a", title = "Updated"))

        assertEquals("Updated", model.insight.value?.title)
    }

    @Test
    fun repositoryErrorBecomesNull() = runTest {
        insights.byIdError = IllegalStateException("permission denied")

        assertNull(createModel("a").insight.value)
    }
}
