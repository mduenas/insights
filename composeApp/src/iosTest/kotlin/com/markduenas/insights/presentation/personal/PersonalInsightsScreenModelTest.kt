package com.markduenas.insights.presentation.personal

import com.markduenas.insights.billing.FREE_PERSONAL_INSIGHT_LIMIT
import com.markduenas.insights.data.PremiumRepository
import com.markduenas.insights.domain.model.InsightCategory
import com.markduenas.insights.fakes.FakePersonalInsightRepository
import com.markduenas.insights.fakes.premiumRepository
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PersonalInsightsScreenModelTest {

    private lateinit var personal: FakePersonalInsightRepository
    private lateinit var premium: PremiumRepository
    private var navigated = false

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createModel(count: Int = 2, isPremium: Boolean = false): PersonalInsightsScreenModel {
        personal = FakePersonalInsightRepository(
            (1..count).map { testInsight("p$it", category = InsightCategory.PERSONAL) }
        )
        premium = premiumRepository(isPremium)
        return PersonalInsightsScreenModel(personal, premium)
    }

    @Test
    fun listsPersonalInsights() = runTest {
        val state = createModel(count = 2).state.value

        assertEquals(listOf("p1", "p2"), state.insights.map { it.id })
        assertFalse(state.isLoading)
    }

    @Test
    fun listErrorIsShown() = runTest {
        personal = FakePersonalInsightRepository().apply { listError = IllegalStateException("db closed") }
        val model = PersonalInsightsScreenModel(personal, premiumRepository())

        assertEquals("db closed", model.state.value.error)
        assertFalse(model.state.value.isLoading)
    }

    @Test
    fun deleteRemovesTheInsight() = runTest {
        val model = createModel(count = 2)

        model.delete("p1")

        assertEquals(listOf("p2"), model.state.value.insights.map { it.id })
    }

    @Test
    fun deleteFailureIsShown() = runTest {
        val model = createModel()
        personal.deleteError = IllegalStateException("locked")

        model.delete("p1")

        assertEquals("locked", model.state.value.error)
    }

    @Test
    fun freeUserBelowLimitCanAdd() = runTest {
        val model = createModel(count = FREE_PERSONAL_INSIGHT_LIMIT - 1)

        model.onAddTapped { navigated = true }

        assertTrue(navigated)
        assertFalse(model.state.value.showPaywall)
    }

    @Test
    fun freeUserAtLimitSeesPaywallInsteadOfAdding() = runTest {
        val model = createModel(count = FREE_PERSONAL_INSIGHT_LIMIT)

        model.onAddTapped { navigated = true }

        assertFalse(navigated)
        assertTrue(model.state.value.showPaywall)

        model.dismissPaywall()
        assertFalse(model.state.value.showPaywall)
    }

    @Test
    fun premiumUserOverLimitCanAdd() = runTest {
        val model = createModel(count = FREE_PERSONAL_INSIGHT_LIMIT + 3, isPremium = true)

        model.onAddTapped { navigated = true }

        assertTrue(navigated)
    }

    @Test
    fun upgradingLiftsTheLimit() = runTest {
        val model = createModel(count = FREE_PERSONAL_INSIGHT_LIMIT)

        premium.setPremiumActive(true)
        model.onAddTapped { navigated = true }

        assertTrue(model.state.value.isPremium)
        assertTrue(navigated)
    }
}
