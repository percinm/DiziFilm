package org.percin.dizifilm.data

import android.content.Context
import org.percin.dizifilm.AppContextHolder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val PREFS_NAME = "dizifilm_prefs"

private fun prefs() =
    AppContextHolder.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

actual fun getPlatformLocalStorageItem(key: String): String? {
    return prefs().getString(key, null)
}

actual fun setPlatformLocalStorageItem(key: String, value: String) {
    prefs().edit().putString(key, value).apply()
}

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun todayIsoDate(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

actual fun currentMinuteOfDay(): Int =
    Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }
