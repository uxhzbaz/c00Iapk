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
}
