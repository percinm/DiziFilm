package org.percin.dizifilm.data.remote

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.percin.dizifilm.data.getPlatformLocalStorageItem
import org.percin.dizifilm.data.setPlatformLocalStorageItem

/** Arama sekmesinde gösterilecek son aramaları cihazda kalıcı olarak saklar. */
object RecentSearches {
    private const val STORAGE_KEY = "recent_tmdb_searches"
    private const val MAX_ITEMS = 8
    private val json = Json { ignoreUnknownKeys = true }

    fun getAll(): List<String> {
        val raw = getPlatformLocalStorageItem(STORAGE_KEY) ?: return emptyList()
        return try {
            json.decodeFromString(raw)
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Yeni bir aramayı listenin başına ekler, aynı sorguyu tekrar etmez, en fazla [MAX_ITEMS] tutar. */
    fun add(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return

        val updated = (listOf(trimmed) + getAll().filter { !it.equals(trimmed, ignoreCase = true) })
            .take(MAX_ITEMS)
        setPlatformLocalStorageItem(STORAGE_KEY, json.encodeToString(updated))
    }

    fun clear() {
        setPlatformLocalStorageItem(STORAGE_KEY, json.encodeToString(emptyList<String>()))
    }
}
