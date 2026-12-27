package org.percin.dizifilm.util

import org.percin.dizifilm.data.todayIsoDate

/**
 * ISO "YYYY-MM-DD" formatındaki bir tarihi, bugüne göre göreceli bir metne çevirir
 * (ör. "3 gün sonra", "Bugün", "Yarın", "2 gün önce"). Tarih boşsa veya ayrıştırılamıyorsa
 * (ör. hâlâ TMDB'de belirlenmemiş bir bölüm) orijinal string döner.
 */
fun formatRelativeDate(isoDate: String): String {
    if (isoDate.isBlank()) return ""
    val today = toEpochDay(todayIsoDate()) ?: return isoDate
    val target = toEpochDay(isoDate) ?: return isoDate
    val diff = (target - today).toInt()
    return when {
        diff == 0 -> "Bugün"
        diff == 1 -> "Yarın"
        diff == -1 -> "Dün"
        diff > 1 -> "$diff gün sonra"
        else -> "${-diff} gün önce"
    }
}

/**
 * ISO "YYYY-MM-DD" formatındaki bir tarihi "GG-AA-YYYY" gösterim formatına çevirir
 * (ör. "2023-05-24" -> "24-05-2023"). Tarih boşsa veya ayrıştırılamıyorsa orijinal string döner.
 */
fun formatDisplayDate(isoDate: String): String {
    if (isoDate.isBlank()) return ""
    val parts = isoDate.split("-")
    if (parts.size != 3) return isoDate
    val y = parts[0]
    val m = parts[1].padStart(2, '0')
    val d = parts[2].padStart(2, '0')
    if (y.toIntOrNull() == null || m.toIntOrNull() == null || d.toIntOrNull() == null) return isoDate
    return "$d-$m-$y"
}

/**
 * ISO "YYYY-MM-DD" formatındaki bir tarihe bugünden itibaren kaç gün kaldığını döner
 * (geçmişte bir tarihse negatif). Tarih boş/ayrıştırılamıyorsa null döner.
 */
fun daysUntil(isoDate: String): Int? {
    if (isoDate.isBlank()) return null
    val today = toEpochDay(todayIsoDate()) ?: return null
    val target = toEpochDay(isoDate) ?: return null
    return (target - today).toInt()
}

/**
 * Verilen ISO "YYYY-MM-DD" tarihinin haftanın kaçıncı günü olduğunu döner
 * (0 = Pazartesi ... 6 = Pazar). Tarih boş/ayrıştırılamıyorsa null döner.
 */
fun dayOfWeekIndex(isoDate: String): Int? {
    val epochDay = toEpochDay(isoDate) ?: return null
    return floorMod(epochDay + 3, 7).toInt() // epoch günü 0 = Perşembe -> Pazartesi=0 ... Pazar=6
}

/** Bölüm yayınlandı mı? Tarihi bilinmeyen (boş) bölüm yayınlanmamış sayılır. */
fun hasAired(airDate: String, today: String = todayIsoDate()): Boolean =
    airDate.isNotBlank() && airDate <= today

/**
 * İçinde bulunulan haftanın (Pazartesi-Pazar) ISO tarih aralığı. Boş tarih bu aralığa girmez.
 * Çok sayıda tarih denetlenecekse aralık bir kez alınıp `tarih in hafta` ile kullanılmalı.
 */
fun currentWeek(): ClosedRange<String> {
    val dayOfWeek = dayOfWeekIndex(todayIsoDate()) ?: 0
    return isoDateDaysFromToday(-dayOfWeek)..isoDateDaysFromToday(6 - dayOfWeek)
}

/**
 * Verilen ISO "YYYY-MM-DD" tarihi bir Çarşamba günü mü diye kontrol eder.
 * Haftalık öneri yenilemesinin (favori filmlere göre "bu hafta çıkanlar") sadece
 * çarşamba günleri tetiklenmesi için kullanılır.
 */
fun isWednesday(isoDate: String): Boolean = dayOfWeekIndex(isoDate) == 2

private val monthNamesTr = listOf(
    "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
    "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
)

private val weekdayNamesTr = listOf(
    "Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar"
)

/**
 * ISO "YYYY-MM-DD" tarihini "15 Eylül Cuma · 2 gün sonra" formatında, tarih gruplu liste
 * başlıklarında kullanılmak üzere döner. Ayrıştırılamıyorsa orijinal string döner.
 */
fun formatDayHeader(isoDate: String): String {
    val parts = isoDate.split("-")
    if (parts.size != 3) return isoDate
    val day = parts[2].toIntOrNull() ?: return isoDate
    val monthIndex = (parts[1].toIntOrNull() ?: return isoDate) - 1
    if (monthIndex !in monthNamesTr.indices) return isoDate
    val dow = dayOfWeekIndex(isoDate) ?: return isoDate
    val relative = formatRelativeDate(isoDate)
    return "$day ${monthNamesTr[monthIndex]} ${weekdayNamesTr[dow]} · $relative"
}

private fun floorMod(a: Long, b: Long): Long {
    val r = a % b
    return if (r < 0) r + b else r
}

/**
 * Bugünden [offsetDays] gün sonrasının (negatifse öncesinin) tarihini "YYYY-MM-DD" olarak verir.
 */
fun isoDateDaysFromToday(offsetDays: Int): String = isoDatePlusDays(todayIsoDate(), offsetDays)

/**
 * "YYYY-MM-DD" tarihine [days] gün ekler (negatifse çıkarır); ayrıştırılamıyorsa olduğu gibi döner.
 * Howard Hinnant'ın "civil_from_days" algoritması — ekstra tarih kütüphanesi gerektirmez.
 */
fun isoDatePlusDays(isoDate: String, days: Int): String {
    val z = (toEpochDay(isoDate) ?: return isoDate) + days + 719468L
    val era = (if (z >= 0) z else z - 146096L) / 146097L
    val doe = z - era * 146097L
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val day = doy - (153 * mp + 2) / 5 + 1
    val month = if (mp < 10) mp + 3 else mp - 9
    val year = yoe + era * 400 + (if (month <= 2) 1 else 0)
    return "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"
}

/**
 * "YYYY-MM-DD" tarihini epoch gününe (1970-01-01'den bu yana geçen gün sayısı) çevirir.
 * Howard Hinnant'ın "days_from_civil" algoritması — proleptik Gregoryen takvim, ekstra
 * tarih kütüphanesi gerektirmez.
 */
private fun toEpochDay(iso: String): Long? {
    val parts = iso.split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    if (m !in 1..12 || d !in 1..31) return null

    val yy = if (m <= 2) y - 1 else y
    val era = (if (yy >= 0) yy else yy - 399) / 400
    val yoe = yy - era * 400
    val doy = (153 * (if (m > 2) m - 3 else m + 9) + 2) / 5 + d - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146097L + doe - 719468L
}
