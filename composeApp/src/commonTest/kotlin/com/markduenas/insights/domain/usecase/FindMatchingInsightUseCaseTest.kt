package com.markduenas.insights.domain.usecase

import com.markduenas.insights.domain.model.InsightCategory
import com.markduenas.insights.fakes.FakeInsightRepository
import com.markduenas.insights.fakes.testInsight
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FindMatchingInsightUseCaseTest {

    private val repository = FakeInsightRepository()
    private val findMatches = FindMatchingInsightUseCase(repository)

    private fun personal(title: String, body: String = "", id: String = "p1") =
        testInsight(id = id, title = title, body = body, category = InsightCategory.PERSONAL)

    @Test
    fun searchesWithFirstKeywordSkippingStopwordsAndShortWords() = runTest {
        // "The" and "of" are stopwords, "go" is too short, so "power" is the first keyword.
        findMatches(personal(title = "The go Power of Habit"))

        assertEquals(listOf("power"), repository.searchQueries)
    }

    @Test
    fun keywordIsLowercased() = runTest {
        findMatches(personal(title = "DEEP Work"))

        assertEquals(listOf("deep"), repository.searchQueries)
    }

    @Test
    fun noKeywordsReturnsEmptyWithoutSearching() = runTest {
        val result = findMatches(personal(title = "It is a", body = "to be or"))

        assertTrue(result.isEmpty())
        assertTrue(repository.searchQueries.isEmpty())
    }

    @Test
    fun excludesCandidateWithSameIdAsTheInsight() = runTest {
        repository.searchResultsFor("habit").value = listOf(
            testInsight(id = "p1", title = "Habit loops", body = "habit"),
            testInsight(id = "c1", title = "Habit stacking", body = "habit"),
        )

        val result = findMatches(personal(title = "Habit loops"))

        assertEquals(listOf("c1"), result.map { it.id })
    }

    @Test
    fun dropsCandidatesWithNoKeywordOverlap() = runTest {
        // A prefix search can return a title that shares no whole word with the insight.
        repository.searchResultsFor("habit").value = listOf(
            testInsight(id = "c1", title = "Habitat loss", body = "Forests shrink"),
            testInsight(id = "c2", title = "Habit cues", body = "Cues trigger action"),
        )

        val result = findMatches(personal(title = "Habit formation"))

        assertEquals(listOf("c2"), result.map { it.id })
    }

    @Test
    fun ordersCandidatesByNumberOfSharedKeywords() = runTest {
        repository.searchResultsFor("sleep").value = listOf(
            testInsight(id = "one", title = "Sleep", body = "nothing else"),
            testInsight(id = "three", title = "Sleep memory focus", body = ""),
            testInsight(id = "two", title = "Sleep memory", body = ""),
        )

        val result = findMatches(personal(title = "Sleep improves memory and focus"))

        assertEquals(listOf("three", "two", "one"), result.map { it.id })
    }

    @Test
    fun keepsRepositoryOrderForEqualScores() = runTest {
        repository.searchResultsFor("sleep").value = listOf(
            testInsight(id = "first", title = "Sleep well", body = ""),
            testInsight(id = "second", title = "Sleep deeply", body = ""),
        )

        val result = findMatches(personal(title = "Sleep"))

        assertEquals(listOf("first", "second"), result.map { it.id })
    }

    @Test
    fun limitsResultsToMaxResults() = runTest {
        repository.searchResultsFor("focus").value =
            (1..8).map { testInsight(id = "c$it", title = "Focus $it", body = "") }

        assertEquals(5, findMatches(personal(title = "Focus")).size)
        assertEquals(2, findMatches(personal(title = "Focus"), maxResults = 2).size)
        assertTrue(findMatches(personal(title = "Focus"), maxResults = 0).isEmpty())
    }

    @Test
    fun matchingIgnoresCaseAndPunctuationAndUsesBody() = runTest {
        repository.searchResultsFor("compound").value = listOf(
            testInsight(id = "c1", title = "Compound interest", body = "Small HABITS, big results!"),
        )

        val result = findMatches(personal(title = "compound", body = "habits..."))

        assertEquals(listOf("c1"), result.map { it.id })
    }

    @Test
    fun emptySearchFlowReturnsEmpty() = runTest {
        repository.searchEmitsNothing = true

        assertTrue(findMatches(personal(title = "Stoicism")).isEmpty())
    }
}
