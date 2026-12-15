package com.vuxur.khayyam.analytics

import com.vuxur.khayyam.model.TranslationItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchAnalyticsTrackerTest {
    private class Sink : SearchAnalytics {
        val events = mutableListOf<String>()
        override fun opened() { events += "open" }
        override fun completed(language: String, edition: Int, count: Int) { events += "$language:$edition:$count" }
    }
    private val translation = TranslationItem(17, "ru-RU", "translator")

    @Test fun `records successful counts and selected context after debounce`() = runTest {
        val sink = Sink()
        val tracker = SearchAnalyticsTracker(sink, this)
        tracker.opened()
        tracker.completed(tracker.started(), "query", translation, 3)
        advanceUntilIdle()
        tracker.completed(tracker.started(), "other", translation, 0)
        advanceUntilIdle()
        assertEquals(listOf("open", "ru:17:3", "ru:17:0"), sink.events)
    }

    @Test fun `clearing and obsolete completions cannot emit`() = runTest {
        val sink = Sink()
        val tracker = SearchAnalyticsTracker(sink, this)
        val old = tracker.started()
        tracker.completed(old, "query", translation, 2)
        advanceTimeBy(200)
        val cleared = tracker.started()
        tracker.completed(old, "query", translation, 0)
        tracker.completed(cleared, " ", translation, 0)
        advanceUntilIdle()
        assertEquals(emptyList<String>(), sink.events)
    }

    @Test fun `analytics exceptions do not escape`() = runTest {
        val tracker = SearchAnalyticsTracker(object : SearchAnalytics {
            override fun opened() { error("unavailable") }
            override fun completed(language: String, edition: Int, count: Int) { error("unavailable") }
        }, this)
        tracker.opened()
        tracker.completed(tracker.started(), "query", translation, 1)
        advanceUntilIdle()
    }
}
