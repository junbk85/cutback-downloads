package com.nuvio.tv.core.tmdb

import android.content.Context
import com.nuvio.tv.BuildConfig

/**
 * Prism: the TMDB key typed on the TV (Settings, TMDB). Kept in this app's private storage on the device,
 * never in the source and never in the APK. A key given at build time is only the fallback.
 */
object TmdbKey {
    private const val FILE = "prism_tmdb"
    private const val NAME = "key"

    @Volatile
    private var typed: String = ""

    val value: String
        get() = typed.ifBlank { BuildConfig.TMDB_API_KEY }

    fun load(context: Context) {
        typed = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(NAME, "").orEmpty()
    }

    fun save(context: Context, key: String) {
        typed = key.trim()
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(NAME, typed).apply()
    }

    /** What the settings row shows: never the whole key. */
    fun masked(): String = when {
        value.isBlank() -> ""
        value.length <= 4 -> "\u2022\u2022\u2022\u2022"
        else -> "\u2022\u2022\u2022\u2022" + value.takeLast(4)
    }
}
