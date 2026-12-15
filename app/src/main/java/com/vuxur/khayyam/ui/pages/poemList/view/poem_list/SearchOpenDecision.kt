package com.vuxur.khayyam.ui.pages.poemList.view.poem_list

/** Focus alone is not an activation: restoration and traversal can also change it. */
internal class SearchOpenDecision {
    private var focused = false
    private var reported = false

    fun focusChanged(isFocused: Boolean) {
        if (focused && !isFocused) reported = false
        focused = isFocused
    }

    fun activate(): Boolean {
        if (reported) return false
        reported = true
        return true
    }
}
