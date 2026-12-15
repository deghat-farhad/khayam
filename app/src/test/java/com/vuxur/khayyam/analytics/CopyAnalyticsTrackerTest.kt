package com.vuxur.khayyam.analytics

import com.vuxur.khayyam.model.TranslationItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CopyAnalyticsTrackerTest {
    @Test fun invalidLanguageIsBoundedAndRequestsAreIndependent() {
        val events = mutableListOf<Pair<String, Int>>()
        val tracker = CopyAnalyticsTracker(object : CopyAnalytics {
            override fun requested(language: String, editionId: Int) { events.add(language to editionId) }
        })
        tracker.requested(TranslationItem(5, "", ""))
        tracker.requested(TranslationItem(6, "en-US", ""))
        assertEquals(listOf("unknown" to 5, "en" to 6), events)
    }
}
