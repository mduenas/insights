package com.markduenas.insights.fakes

import com.markduenas.insights.domain.model.Insight
import com.markduenas.insights.domain.model.InsightCategory
import com.markduenas.insights.domain.model.Source
import kotlinx.datetime.Instant

private val FIXED_TIME = Instant.fromEpochMilliseconds(1_700_000_000_000)

/** Builds an [Insight] with sensible defaults so tests only spell out what matters. */
fun testInsight(
    id: String,
    title: String = "Title $id",
    body: String = "Body $id",
    category: InsightCategory = InsightCategory.COMMON,
    tags: List<String> = emptyList(),
    userId: String? = null,
): Insight = Insight(
    id = id,
    title = title,
    body = body,
    source = Source(title = "Source $id"),
    category = category,
    tags = tags,
    createdAt = FIXED_TIME,
    updatedAt = FIXED_TIME,
    userId = userId,
)
