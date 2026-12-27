package org.percin.dizifilm.data

expect fun getPlatformLocalStorageItem(key: String): String?
expect fun setPlatformLocalStorageItem(key: String, value: String)

/** Epoch milisaniye cinsinden şu anki zaman. Periyodik kontrolleri günde bire indirmek için kullanılır. */
expect fun currentTimeMillis(): Long

/** Bugünün tarihi "YYYY-MM-DD" (ISO) formatında. Bölüm yayın tarihleriyle string karşılaştırma için kullanılır. */
expect fun todayIsoDate(): String

/** Yerel saatle gün başından bu yana geçen dakika (20:30 -> 1230). */
expect fun currentMinuteOfDay(): Int
