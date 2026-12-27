package org.percin.dizifilm.util

/**
 * Harf sayılan karakter Latin alfabesine mi ait? (Temel Latin, Latin-1, Latin Genişletilmiş-A/B
 * ve Latin Genişletilmiş Ek blokları — Türkçe ı, İ, ş, ğ gibi harfler de bu aralıklarda.)
 */
private fun Char.isLatinLetter(): Boolean {
    if (!isLetter()) return false
    val c = code
    return c in 0x0041..0x005A || c in 0x0061..0x007A ||
        c in 0x00C0..0x024F || c in 0x1E00..0x1EFF
}

/**
 * Ad Latin harfleriyle mi yazılmış? Rakam/noktalama/boşluk sayılmaz; en az bir harf olmalı ve
 * hiçbir harf Latin dışı olmamalı (ör. "Money Heist" ve "La Casa de Papel" Latin, "紙の家" ve
 * "Бумажный дом" değil).
 */
fun isLatinScriptTitle(title: String): Boolean {
    val letters = title.filter { it.isLetter() }
    return letters.isNotEmpty() && letters.all { it.isLatinLetter() }
}

/**
 * Alternatif adları Latin harfli olanlar başa gelecek şekilde sıralar. Her iki grup da kendi
 * içinde TMDB'den geldiği sırayı korur (sortedBy kararlıdır).
 */
fun sortLatinFirst(titles: List<String>): List<String> =
    titles.sortedBy { if (isLatinScriptTitle(it)) 0 else 1 }

/**
 * Ad içinde Latin dışı (ör. Kanji, Kiril, Hangul, Arap) en az bir harf var mı? Hiç harf içermeyen
 * adlar (ör. "1917") Latin dışı sayılmaz — gösterilecek bir yazı sorunu yoktur.
 */
fun hasNonLatinLetters(title: String): Boolean =
    title.any { it.isLetter() && !it.isLatinLetter() }
