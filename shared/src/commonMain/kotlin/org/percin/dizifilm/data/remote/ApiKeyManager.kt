package org.percin.dizifilm.data.remote

import org.percin.dizifilm.data.getPlatformLocalStorageItem
import org.percin.dizifilm.data.setPlatformLocalStorageItem

/**
 * TMDB API key'ini (Read Access Token) kalıcı olarak saklar ve okur.
 * Artık kod içine gömülü bir token yok; kullanıcı Ayarlar ekranından kendi
 * TMDB "Read Access Token" değerini girer ve bu, platform local storage'a yazılır.
 */
object ApiKeyManager {
    private const val STORAGE_KEY = "tmdb_api_key"

    /** Kayıtlı API key'i döner, yoksa null. */
    fun getApiKey(): String? {
        val value = getPlatformLocalStorageItem(STORAGE_KEY)
        return if (value.isNullOrBlank()) null else sanitizeApiKey(value)
    }

    /** API key kayıtlı mı? */
    fun hasApiKey(): Boolean = !getApiKey().isNullOrBlank()

    /** Girdiyi temizler (baştaki/sondaki tırnak, boşluk ve kontrol karakterlerini kaldırır). */
    fun sanitizeApiKey(key: String): String {
        return key.trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .filter { !it.isISOControl() }
    }

    /** Key formatının temel uygunluğunu kontrol eder. */
    fun isValidFormat(key: String): Boolean {
        val sanitized = sanitizeApiKey(key)
        return sanitized.isNotBlank() && sanitized.length >= 10
    }

    /** Yeni API key'i kaydeder. Temizleme ve doğrulama uygular. */
    fun setApiKey(key: String) {
        val cleaned = sanitizeApiKey(key)
        setPlatformLocalStorageItem(STORAGE_KEY, cleaned)
    }

    /** Kayıtlı key'i siler. */
    fun clearApiKey() {
        setPlatformLocalStorageItem(STORAGE_KEY, "")
    }

    /** Key kayıtlı değilse anlamlı bir hata fırlatır. */
    fun requireApiKey(): String {
        val key = getApiKey()
        if (key.isNullOrBlank()) {
            throw MissingApiKeyException()
        }
        return key
    }
}

/** TMDB API key ayarlanmadan bir istek yapılmaya çalışıldığında fırlatılır. */
class MissingApiKeyException :
    Exception("TMDB API key ayarlanmamış. Lütfen ayarlar menüsünden API key girin.")

/** TMDB API key geçersiz veya yetkisiz olduğunda (HTTP 401) fırlatılır. */
class InvalidApiKeyException :
    Exception("TMDB API Key geçersiz veya yetkisiz (HTTP 401). Lütfen geçerli bir Read Access Token girin.")

/** TMDB API istek limiti aşıldığında (HTTP 429) fırlatılır. */
class TmdbRateLimitException :
    Exception("TMDB API istek limiti aşıldı (HTTP 429). Lütfen kısa bir süre sonra tekrar deneyin.")

/** Genel TMDB API hataları için fırlatılır. */
class TmdbApiException(val statusCode: Int, message: String) :
    Exception("TMDB API Hatası ($statusCode): $message")

