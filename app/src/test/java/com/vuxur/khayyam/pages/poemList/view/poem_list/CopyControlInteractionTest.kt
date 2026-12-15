package com.vuxur.khayyam.ui.pages.poemList.view.poem_list

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vuxur.khayyam.analytics.CopyAnalytics
import com.vuxur.khayyam.analytics.CopyAnalyticsTracker
import com.vuxur.khayyam.model.TranslationItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class CopyControlInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun copyMenuActivationsInvokeWiredCallbackOnceEach() {
        val requests = mutableListOf<Pair<String, Int>>()
        val tracker = CopyAnalyticsTracker(object : CopyAnalytics {
            override fun requested(language: String, editionId: Int) { requests.add(language to editionId) }
        })
        val revision = mutableStateOf(0)
        compose.setContent {
            val translation = if (revision.value == 0) TranslationItem(17, "en-US", "") else TranslationItem(18, "ru-RU", "")
            ShareButton(onCopyText = { tracker.requested(translation) }, onShareText = {}, onShareImage = {})
        }
        compose.runOnIdle { revision.value = 1 }
        compose.runOnIdle { assertEquals(emptyList<Pair<String, Int>>(), requests) }
        repeat(2) {
            compose.onNodeWithContentDescription("Share").performClick()
            compose.onNodeWithText("Copy text").performClick()
        }
        compose.runOnIdle { assertEquals(listOf("ru" to 18, "ru" to 18), requests) }
    }
}
