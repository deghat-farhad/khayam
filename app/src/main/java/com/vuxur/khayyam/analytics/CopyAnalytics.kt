package com.vuxur.khayyam.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.vuxur.khayyam.model.TranslationItem
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface CopyAnalytics {
    fun requested(language: String, editionId: Int)
}

class FirebaseCopyAnalytics @Inject constructor(@ApplicationContext private val context: Context) : CopyAnalytics {
    override fun requested(language: String, editionId: Int) {
        FirebaseAnalytics.getInstance(context).logEvent("poem_copy_request", Bundle().apply {
            putString("language", language)
            putLong("edition_id", editionId.toLong())
        })
    }
}

/** Called only for an explicit copy request with an available poem. */
class CopyAnalyticsTracker(private val analytics: CopyAnalytics) {
    fun requested(translation: TranslationItem) {
        try {
            val language = translation.locale.language.lowercase(java.util.Locale.ROOT)
                .takeIf { it.matches(Regex("[a-z]{2,3}")) } ?: "unknown"
            analytics.requested(language, translation.id)
        } catch (_: Exception) {
            // Analytics must not interfere with copying.
        }
    }
}
