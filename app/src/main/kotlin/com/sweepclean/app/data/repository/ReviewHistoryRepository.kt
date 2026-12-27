package com.sweepclean.app.data.repository

import android.content.Context
import com.sweepclean.app.data.model.SwipeMediaType

/**
 * Persists seen/sorted item IDs per media type so already-swiped Photos, Videos,
 * Audio tracks, and PDFs never reappear in the swipe queue across app restarts.
 */
class ReviewHistoryRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSeenIds(type: SwipeMediaType): Set<String> {
        return prefs.getStringSet(keyFor(type), emptySet())?.toSet() ?: emptySet()
    }

    fun loadAllSeenIds(): Map<SwipeMediaType, Set<String>> {
        return SwipeMediaType.entries.associateWith { loadSeenIds(it) }
    }

    fun saveSeenIds(type: SwipeMediaType, ids: Set<String>) {
        // Always pass a fresh copy to SharedPreferences.putStringSet
        prefs.edit().putStringSet(keyFor(type), HashSet(ids)).apply()
    }

    fun markSeen(type: SwipeMediaType, id: String) {
        val current = loadSeenIds(type).toMutableSet()
        current.add(id)
        saveSeenIds(type, current)
    }

    fun unmarkSeen(type: SwipeMediaType, id: String) {
        val current = loadSeenIds(type).toMutableSet()
        current.remove(id)
        saveSeenIds(type, current)
    }

    fun clearSeen(type: SwipeMediaType) {
        prefs.edit().remove(keyFor(type)).apply()
    }

    private fun keyFor(type: SwipeMediaType): String = "seen_${type.name.lowercase()}"

    companion object {
        private const val PREFS_NAME = "sweepclean_seen_history"
    }
}
