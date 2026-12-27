package org.percin.dizifilm.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.prefs.Preferences

private val prefs: Preferences = Preferences.userRoot().node("org/percin/dizifilm")

actual fun getPlatformLocalStorageItem(key: String): String? {
    return prefs.get(key, null)
}

actual fun setPlatformLocalStorageItem(key: String, value: String) {
    prefs.put(key, value)
    prefs.flush()
}

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun todayIsoDate(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

actual fun currentMinuteOfDay(): Int =
    Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }
