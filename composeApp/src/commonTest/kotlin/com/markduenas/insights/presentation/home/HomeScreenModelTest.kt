package com.markduenas.insights.presentation.home

import com.markduenas.insights.fakes.FakeAuthRepository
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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeScreenModelTest {

    private val insights = FakeInsightRepository()
    private val auth = FakeAuthRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        insights.common.value = listOf(testInsight("c1"), testInsight("c2"))
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createModel() = HomeScreenModel(insights, auth)

    @Test
    fun loadsCommonInsightsOnStart() = runTest {
        val state = createModel().state.value

        assertEquals(listOf("c1", "c2"), state.insights.map { it.id })
        assertFalse(state.isLoading)
        assertNull(state.error)
    }

    @Test
    fun staysLoadingUntilTheSourceEmits() = runTest {
        insights.searchEmitsNothing = true
        val model = createModel()

        model.onSearchQueryChange("stoic")

        assertTrue(model.state.value.isLoading)
    }

    @Test
    fun reflectsAdminFlagChanges() = runTest {
        val model = createModel()
        assertFalse(model.state.value.isAdmin)

        auth.isAdmin.value = true

        assertTrue(model.state.value.isAdmin)
    }

    @Test
    fun searchShowsSearchResultsAndClearsTag() = runTest {
        insights.searchResultsFor("stoic").value = listOf(testInsight("s1"))
        val model = createModel()
        model.onTagSelected("mind")

        model.onSearchQueryChange("stoic")

        val state = model.state.value
        assertEquals("stoic", state.searchQuery)
        assertNull(state.activeTag)
        assertEquals(listOf("s1"), state.insights.map { it.id })
        assertEquals(listOf("stoic"), insights.searchQueries)
    }

    @Test
    fun blankSearchGoesBackToCommonInsights() = runTest {
        val model = createModel()
        model.onSearchQueryChange("stoic")

        model.onSearchQueryChange("   ")

        assertEquals(listOf("c1", "c2"), model.state.value.insights.map { it.id })
        assertEquals(listOf("stoic"), insights.searchQueries)
        assertEquals(2, insights.commonRequests)
    }

    @Test
    fun selectingTagFiltersAndClearsSearch() = runTest {
        insights.tagResultsFor("focus").value = listOf(testInsight("t1"))
        val model = createModel()
        model.onSearchQueryChange("stoic")

        model.onTagSelected("focus")

        val state = model.state.value
        assertEquals("focus", state.activeTag)
        assertEquals("", state.searchQuery)
        assertEquals(listOf("t1"), state.insights.map { it.id })
    }

    @Test
    fun selectingTheActiveTagAgainClearsTheFilter() = runTest {
        insights.tagResultsFor("focus").value = listOf(testInsight("t1"))
        val model = createModel()
        model.onTagSelected("focus")

        model.onTagSelected("focus")

        val state = model.state.value
        assertNull(state.activeTag)
        assertEquals(listOf("c1", "c2"), state.insights.map { it.id })
        assertEquals(listOf("focus"), insights.tagQueries)
    }

    @Test
    fun selectingAnotherTagSwitchesFilter() = runTest {
        insights.tagResultsFor("focus").value = listOf(testInsight("t1"))
        insights.tagResultsFor("sleep").value = listOf(testInsight("t2"))
        val model = createModel()
        model.onTagSelected("focus")

        model.onTagSelected("sleep")

        assertEquals("sleep", model.state.value.activeTag)
        assertEquals(listOf("t2"), model.state.value.insights.map { it.id })
    }

    @Test
    fun updatesFromThePreviousSourceAreIgnoredAfterSwitching() = runTest {
        insights.searchResultsFor("stoic").value = listOf(testInsight("s1"))
        val model = createModel()
        model.onSearchQueryChange("stoic")

        insights.common.value = listOf(testInsight("late"))

        assertEquals(listOf("s1"), model.state.value.insights.map { it.id })
    }

    @Test
    fun sourceErrorIsShownAndStopsLoading() = runTest {
        insights.commonError = IllegalStateException("offline")

        val state = createModel().state.value

        assertEquals("offline", state.error)
        assertFalse(state.isLoading)
    }

    @Test
    fun newQueryClearsAPreviousError() = runTest {
        insights.commonError = IllegalStateException("offline")
        val model = createModel()

        model.onSearchQueryChange("stoic")

        assertNull(model.state.value.error)
    }
}
