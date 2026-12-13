package com.markduenas.insights.presentation.personal

import com.markduenas.insights.billing.FREE_PERSONAL_INSIGHT_LIMIT
import com.markduenas.insights.data.PremiumRepository
import com.markduenas.insights.domain.CloudSyncCoordinator
import com.markduenas.insights.domain.model.InsightCategory
import com.markduenas.insights.domain.model.InsightStatus
import com.markduenas.insights.domain.usecase.FindMatchingInsightUseCase
import com.markduenas.insights.fakes.FakeAuthRepository
import com.markduenas.insights.fakes.FakeInsightRepository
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AddInsightScreenModelTest {

    private val common = FakeInsightRepository()
    private val auth = FakeAuthRepository(userId = "u1")
    private lateinit var personal: FakePersonalInsightRepository
    private lateinit var premium: PremiumRepository

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createModel(existing: Int = 0, isPremium: Boolean = false): AddInsightScreenModel {
        personal = FakePersonalInsightRepository(
            (1..existing).map { testInsight("old$it", category = InsightCategory.PERSONAL) }
        )
        premium = premiumRepository(isPremium)
        return AddInsightScreenModel(
            personalRepo = personal,
            authRepository = auth,
            findMatches = FindMatchingInsightUseCase(common),
            premiumRepository = premium,
            cloudSyncCoordinator = CloudSyncCoordinator(personal, auth, premium),
        )
    }

    private fun AddInsightScreenModel.fillRequired(
        title: String = "Habit stacking",
        body: String = "Attach a new habit to an existing one.",
        sourceTitle: String = "Atomic Habits",
    ) {
        onTitleChange(title)
        onBodyChange(body)
        onSourceTitleChange(sourceTitle)
    }

    private fun savedEvents() = personal.events.value.filter { it.startsWith("save:") }

    @Test
    fun startsWithCurrentCountAndPremiumState() = runTest {
        val state = createModel(existing = 3, isPremium = true).state.value

        assertEquals(3, state.personalCount)
        assertTrue(state.isPremium)
    }

    @Test
    fun followsPremiumChanges() = runTest {
        val model = createModel()

        premium.setPremiumActive(true)

        assertTrue(model.state.value.isPremium)
    }

    @Test
    fun requiresTitleBodyAndSourceTitle() = runTest {
        val model = createModel()
        val cases = listOf(
            Triple("", "body", "source"),
            Triple("title", "   ", "source"),
            Triple("title", "body", ""),
        )

        for ((title, body, source) in cases) {
            model.fillRequired(title, body, source)
            model.save()
            assertEquals("Title, body, and source title are required.", model.state.value.error)
        }
        assertTrue(savedEvents().isEmpty())
    }

    @Test
    fun savesTrimmedFieldsAndParsedTags() = runTest {
        val model = createModel()
        model.fillRequired(title = "  Habit stacking ", body = " Body ", sourceTitle = " Atomic Habits ")
        model.onSourceAuthorChange(" James Clear ")
        model.onSourceUrlChange("   ")
        model.onSourceYearChange(" 2018 ")
        model.onTagsChange(" habits, focus,, ,routine ")

        model.save()

        val saved = assertNotNull(personal.insights.value.singleOrNull())
        assertEquals("Habit stacking", saved.title)
        assertEquals("Body", saved.body)
        assertEquals("Atomic Habits", saved.source.title)
        assertEquals("James Clear", saved.source.author)
        assertNull(saved.source.url)
        assertEquals(2018, saved.source.year)
        assertEquals(listOf("habits", "focus", "routine"), saved.tags)
        assertEquals(InsightCategory.PERSONAL, saved.category)
        assertEquals(InsightStatus.APPROVED, saved.status)
        assertEquals("u1", saved.userId)
        assertTrue(saved.id.isNotBlank())
    }

    @Test
    fun nonNumericYearIsDropped() = runTest {
        val model = createModel()
        model.fillRequired()
        model.onSourceYearChange("c. 1990")

        model.save()

        assertNull(personal.insights.value.single().source.year)
    }

    @Test
    fun freeUserAtTheLimitSeesPaywallAndNothingIsSaved() = runTest {
        val model = createModel(existing = FREE_PERSONAL_INSIGHT_LIMIT)
        model.fillRequired()

        model.save()

        val state = model.state.value
        assertTrue(state.showPaywall)
        assertEquals(
            "Free plan includes $FREE_PERSONAL_INSIGHT_LIMIT personal insights. Upgrade for unlimited.",
            state.error,
        )
        assertTrue(savedEvents().isEmpty())
        assertNull(state.savedInsight)
    }

    @Test
    fun freeUserOneBelowTheLimitCanSave() = runTest {
        val model = createModel(existing = FREE_PERSONAL_INSIGHT_LIMIT - 1)
        model.fillRequired()

        model.save()

        assertFalse(model.state.value.showPaywall)
        assertEquals(FREE_PERSONAL_INSIGHT_LIMIT, model.state.value.personalCount)
        assertNotNull(model.state.value.savedInsight)
    }

    @Test
    fun premiumUserIsNotLimited() = runTest {
        val model = createModel(existing = FREE_PERSONAL_INSIGHT_LIMIT + 5, isPremium = true)
        model.fillRequired()

        model.save()

        assertFalse(model.state.value.showPaywall)
        assertEquals(1, savedEvents().size)
    }

    @Test
    fun saveWithoutMatchesFinishesWithoutDialog() = runTest {
        val model = createModel()
        model.fillRequired()

        model.save()

        val state = model.state.value
        assertFalse(state.isSaving)
        assertFalse(state.showMatchDialog)
        assertTrue(state.matchSuggestions.isEmpty())
        assertEquals(personal.insights.value.single(), state.savedInsight)
        assertNull(state.error)
    }

    @Test
    fun saveWithMatchesShowsSuggestions() = runTest {
        common.searchResultsFor("habit").value = listOf(
            testInsight("c1", title = "Habit loops", body = "existing habit cue"),
        )
        val model = createModel()
        model.fillRequired()

        model.save()

        val state = model.state.value
        assertTrue(state.showMatchDialog)
        assertEquals(listOf("c1"), state.matchSuggestions.map { it.id })
        assertNotNull(state.savedInsight)
        assertEquals(1, state.personalCount)
    }

    @Test
    fun saveFailureShowsErrorAndClearsSaving() = runTest {
        val model = createModel()
        personal.saveError = IllegalStateException("disk full")
        model.fillRequired()

        model.save()

        val state = model.state.value
        assertEquals("disk full", state.error)
        assertFalse(state.isSaving)
        assertNull(state.savedInsight)
    }

    @Test
    fun linkingStoresTheCommonInsightIdAndClosesDialog() = runTest {
        common.searchResultsFor("habit").value = listOf(
            testInsight("c1", title = "Habit loops", body = "existing habit cue"),
        )
        val model = createModel()
        model.fillRequired()
        model.save()
        val saved = assertNotNull(model.state.value.savedInsight)

        model.linkToCommonInsight(saved.id, "c1")

        assertEquals("c1", personal.insights.value.single().linkedCommonInsightId)
        assertFalse(model.state.value.showMatchDialog)
        assertTrue(model.state.value.matchSuggestions.isEmpty())
    }

    @Test
    fun linkingBeforeSavingDoesNothing() = runTest {
        val model = createModel()

        model.linkToCommonInsight("p1", "c1")

        assertTrue(personal.events.value.none { it.startsWith("update:") })
    }

    @Test
    fun dismissingClearsPaywallAndDialogFlags() = runTest {
        val model = createModel(existing = FREE_PERSONAL_INSIGHT_LIMIT)
        model.fillRequired()
        model.save()

        model.dismissPaywall()
        model.dismissMatchDialog()

        assertFalse(model.state.value.showPaywall)
        assertFalse(model.state.value.showMatchDialog)
    }
}
