package com.vuxur.khayyam.ui.pages.poemList.view.poem_list

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SearchOpenDecisionTest {
    @Test fun `restored focus and repeated callbacks do not open, activation opens once`() {
        val decision = SearchOpenDecision()
        decision.focusChanged(false)
        decision.focusChanged(true) // automatic restoration
        decision.focusChanged(true) // repeated callback or recomposition
        assertTrue(decision.activate())
        decision.focusChanged(true)
        assertFalse(decision.activate())
    }

    @Test fun `focus loss permits a later activation and repeated loss does not duplicate`() {
        val decision = SearchOpenDecision()
        decision.focusChanged(true)
        assertTrue(decision.activate())
        decision.focusChanged(false)
        decision.focusChanged(false)
        decision.focusChanged(true)
        assertTrue(decision.activate())
        assertFalse(decision.activate())
    }

    @Test fun `activation can precede focus callback`() {
        val decision = SearchOpenDecision()
        assertTrue(decision.activate())
        decision.focusChanged(true)
        assertFalse(decision.activate())
    }
}
