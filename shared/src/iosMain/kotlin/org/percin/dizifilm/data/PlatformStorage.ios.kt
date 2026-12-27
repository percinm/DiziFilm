package org.percin.dizifilm.data

import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSUserDefaults
import platform.Foundation.timeIntervalSince1970

private val defaults = NSUserDefaults.standardUserDefaults

actual fun getPlatformLocalStorageItem(key: String): String? {
    return defaults.stringForKey(key)
}

actual fun setPlatformLocalStorageItem(key: String, value: String) {
    defaults.setObject(value, key)
}

actual fun currentTimeMillis(): Long = (NSDate().timeIntervalSince1970 * 1000).toLong()

actual fun todayIsoDate(): String {
    val formatter = NSDateFormatter()
    formatter.dateFormat = "yyyy-MM-dd"
    return formatter.stringFromDate(NSDate())
}

actual fun currentMinuteOfDay(): Int {
    val now = NSCalendar.currentCalendar.components(NSCalendarUnitHour or NSCalendarUnitMinute, fromDate = NSDate())
    return (now.hour * 60 + now.minute).toInt()
}
