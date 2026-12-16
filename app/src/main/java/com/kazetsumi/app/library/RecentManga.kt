package com.kazetsumi.app.library

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.JsonParseException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A manga opened from Browse, for the Recently viewed row. */
data class RecentManga(
    val source: String = "",
    val id: String = "",
    val title: String = "",
    val coverUrl: String? = null,
)

private data class RecentFile(
    val items: List<RecentManga> = emptyList(),
)

/** The last [LIMIT] manga opened from Browse, newest first, kept in SharedPreferences. */
class RecentStore(
    context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<RecentManga>> = _items.asStateFlow()

    fun add(manga: RecentManga) {
        val next = (listOf(manga) + _items.value.filterNot { it.source == manga.source && it.id == manga.id }).take(LIMIT)
        _items.value = next
        prefs.edit { putString(KEY, gson.toJson(RecentFile(next))) }
    }

    fun clear() {
        _items.value = emptyList()
        prefs.edit { remove(KEY) }
    }

    private fun load(): List<RecentManga> {
        val json = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            gson.fromJson(json, RecentFile::class.java)?.items.orEmpty()
        } catch (e: JsonParseException) {
            Log.w(TAG, "Recently viewed list is damaged; starting empty", e)
            emptyList()
        }
    }

    private companion object {
        const val TAG = "RecentStore"
        const val PREFS = "recent"
        const val KEY = "manga"
        const val LIMIT = 12
    }
}
