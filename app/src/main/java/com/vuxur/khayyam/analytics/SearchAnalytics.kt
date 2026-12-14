package com.vuxur.khayyam.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.vuxur.khayyam.model.TranslationItem
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

interface SearchAnalytics {
    fun opened()
    fun completed(language: String, edition: Int, count: Int)
}

class FirebaseSearchAnalytics @Inject constructor(@ApplicationContext private val context: Context) : SearchAnalytics {
    override fun opened() { FirebaseAnalytics.getInstance(context).logEvent("search_open", Bundle()) }
    override fun completed(language: String, edition: Int, count: Int) {
        FirebaseAnalytics.getInstance(context).logEvent("search_complete", Bundle().apply {
            putString("language", language)
            putLong("edition_id", edition.toLong())
            putLong("result_count", count.toLong())
        })
    }
}

/** Observes searches without controlling the search itself. All calls are made on the UI thread. */
class SearchAnalyticsTracker(private val analytics: SearchAnalytics, private val scope: CoroutineScope) {
    private var generation = 0L
    private var pending: Job? = null
    fun opened() { safely { analytics.opened() } }
    fun started(): Long {
        pending?.cancel()
        return ++generation
    }
    fun completed(id: Long, phrase: String, translation: TranslationItem, count: Int) {
        if (id != generation || phrase.isBlank()) return
        val language = translation.locale.language.lowercase().takeIf { it.matches(Regex("[a-z]{2,3}")) } ?: "unknown"
        pending = scope.launch {
            delay(500)
            if (id == generation) safely { analytics.completed(language, translation.id, count) }
        }
    }
    private inline fun safely(action: () -> Unit) { try { action() } catch (_: Exception) { } }
}
