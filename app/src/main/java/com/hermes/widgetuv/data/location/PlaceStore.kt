package com.hermes.widgetuv.data.location

import android.content.Context
import com.google.gson.Gson
import com.hermes.widgetuv.data.model.Place

/** The town chosen by hand, if any, and the last ones used. */
class PlaceStore(context: Context) {
    private val prefs = context.getSharedPreferences("widget_uv_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    /** Null means "my location". */
    val chosen: Place?
        get() = read(KEY_CHOSEN, Place::class.java)

    val recent: List<Place>
        get() = read(KEY_RECENT, Array<Place>::class.java)?.toList().orEmpty()

    fun choose(place: Place?) {
        val editor = prefs.edit()
        if (place == null) {
            editor.remove(KEY_CHOSEN)
        } else {
            editor.putString(KEY_CHOSEN, gson.toJson(place))
            editor.putString(KEY_RECENT, gson.toJson((listOf(place) + recent).distinct().take(MAX_RECENT)))
        }
        editor.apply()
    }

    private fun <T> read(key: String, type: Class<T>): T? =
        prefs.getString(key, null)?.let { runCatching { gson.fromJson(it, type) }.getOrNull() }

    private companion object {
        const val KEY_CHOSEN = "chosen_place"
        const val KEY_RECENT = "recent_places"
        const val MAX_RECENT = 4
    }
}
