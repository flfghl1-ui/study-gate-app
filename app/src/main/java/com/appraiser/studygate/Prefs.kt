package com.appraiser.studygate

import android.content.Context

object Prefs {
    private const val NAME = "studygate_prefs"
    private const val KEY_URL = "study_url"
    private const val KEY_TARGET_COUNT = "ox_target_count"
    private const val KEY_BLOCKED_APPS = "blocked_apps"
    private const val KEY_SERVICE_ON = "service_on"

    const val DEFAULT_URL = "https://flfghl1-ui.github.io/study/"

    fun getUrl(ctx: Context): String =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).getString(KEY_URL, DEFAULT_URL) ?: DEFAULT_URL

    fun setUrl(ctx: Context, url: String) {
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().putString(KEY_URL, url.trim()).apply()
    }

    fun getTargetCount(ctx: Context): Int =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).getInt(KEY_TARGET_COUNT, 3)

    fun setTargetCount(ctx: Context, count: Int) {
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().putInt(KEY_TARGET_COUNT, count.coerceIn(1, 30)).apply()
    }

    fun getBlockedApps(ctx: Context): MutableSet<String> {
        val def = setOf(
            "com.google.android.youtube",
            "com.nhn.android.webtoon",
            "com.instagram.android"
        )
        val saved = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).getStringSet(KEY_BLOCKED_APPS, null)
        return (saved ?: def).toMutableSet()
    }

    fun setBlockedApps(ctx: Context, pkgs: Set<String>) {
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().putStringSet(KEY_BLOCKED_APPS, pkgs).apply()
    }

    fun isServiceOn(ctx: Context): Boolean =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).getBoolean(KEY_SERVICE_ON, false)

    fun setServiceOn(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_SERVICE_ON, on).apply()
    }
}
