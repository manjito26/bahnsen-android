package com.bahnseninstitute.android.data.offline

import android.content.Context
import android.content.SharedPreferences

interface OfflinePreferences {
    var autoCacheEnabled: Boolean
    var keepIndefinitely: Boolean
    var autoCacheLimit: AutoCacheLimit
    val autoCacheLimitBytes: Long? get() = autoCacheLimit.bytes
}

class MemoryOfflinePreferences(
    override var autoCacheEnabled: Boolean = true,
    override var keepIndefinitely: Boolean = false,
    override var autoCacheLimit: AutoCacheLimit = AutoCacheLimit.GB_1,
    override var autoCacheLimitBytes: Long? = autoCacheLimit.bytes,
) : OfflinePreferences

class OfflineSettings(context: Context) : OfflinePreferences {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override var autoCacheEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO, true)
        set(value) { prefs.edit().putBoolean(KEY_AUTO, value).apply() }

    override var keepIndefinitely: Boolean
        get() = prefs.getBoolean(KEY_KEEP, false)
        set(value) { prefs.edit().putBoolean(KEY_KEEP, value).apply() }

    override var autoCacheLimit: AutoCacheLimit
        get() = AutoCacheLimit.fromName(prefs.getString(KEY_LIMIT, AutoCacheLimit.GB_1.name))
        set(value) { prefs.edit().putString(KEY_LIMIT, value.name).apply() }

    var preferRendered: Boolean
        get() = prefs.getBoolean(KEY_RENDERED, true)
        set(value) { prefs.edit().putBoolean(KEY_RENDERED, value).apply() }

    companion object {
        private const val PREFS = "offline"
        private const val KEY_AUTO = "auto_cache"
        private const val KEY_KEEP = "keep_indefinitely"
        private const val KEY_LIMIT = "auto_cache_limit"
        private const val KEY_RENDERED = "prefer_rendered"
    }
}
