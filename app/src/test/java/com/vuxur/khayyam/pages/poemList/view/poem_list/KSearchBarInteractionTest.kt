package com.vuxur.khayyam.ui.pages.poemList.view.poem_list

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.vuxur.khayyam.model.TranslationItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class KSearchBarInteractionTest {
    @get:Rule val compose = createComposeRule()

    private val field get() = compose.onNode(hasSetTextAction())
    private var opens = 0
    private lateinit var focusManager: FocusManager
    private val revision = mutableStateOf(0)

    private fun showField() {
        compose.setContent {
            focusManager = LocalFocusManager.current
            val currentRevision = revision.value
            KSearchBar(
                onOpen = { opens += 1 + currentRevision * 0 },
                onNextResult = {}, onPreviousResult = {},
                isThereAnyResult = true, isThereNextResult = false,
                isTherePreviousResult = false,
                translationItem = TranslationItem(17, "en", "translator")
            )
        }
    }

    @Test fun focusAndRecompositionDoNotOpenButSemanticActivationDoesOncePerSession() {
        showField()
        field.performSemanticsAction(SemanticsActions.RequestFocus)
        compose.runOnIdle { assertEquals(0, opens); revision.value++ }
        field.performClick()
        field.performClick()
        compose.runOnIdle { assertEquals(1, opens); focusManager.clearFocus(force = true) }
        field.performClick()
        compose.runOnIdle { assertEquals(2, opens) }
    }

    @Test fun cancelledPointerDoesNotOpenAndCompletedTapDoes() {
        showField()
        field.performTouchInput { down(center); cancel() }
        compose.runOnIdle { assertEquals(0, opens) }
        field.performTouchInput { down(center); up() }
        compose.runOnIdle { assertEquals(1, opens) }
    }
}
