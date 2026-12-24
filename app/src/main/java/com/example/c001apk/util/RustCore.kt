package com.example.c001apk.util

object RustCore {

    val available: Boolean = runCatching {
        System.loadLibrary("c001apk_core")
        true
    }.getOrDefault(false)

    private external fun nativeMd5(input: String): String?

    fun md5(input: String): String? {
        if (!available) return null
        return runCatching { nativeMd5(input) }.getOrNull()
    }

    private external fun nativeStripHtml(input: String): String?

    fun stripHtml(input: String): String? {
        if (!available) return null
        return runCatching { nativeStripHtml(input) }.getOrNull()
    }

    private external fun nativeUrlEncode(input: String): String?

    fun urlEncode(input: String): String? {
        if (!available) return null
        return runCatching { nativeUrlEncode(input) }.getOrNull()
    }
}
