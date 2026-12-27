package org.percin.dizifilm.data

import kotlinx.browser.window

actual fun getPlatformLocalStorageItem(key: String): String? {
    return window.localStorage.getItem(key)
}

actual fun setPlatformLocalStorageItem(key: String, value: String) {
    window.localStorage.setItem(key, value)
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun("() => Date.now()")
external fun jsDateNowMillis(): Double

actual fun currentTimeMillis(): Long = jsDateNowMillis().toLong()

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun("() => new Date().toISOString().slice(0, 10)")
external fun jsTodayIsoDate(): String

actual fun todayIsoDate(): String = jsTodayIsoDate()

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun("() => { const d = new Date(); return d.getHours() * 60 + d.getMinutes(); }")
external fun jsMinuteOfDay(): Int

actual fun currentMinuteOfDay(): Int = jsMinuteOfDay()
