package com.example.c001apk.util

object LivePhotoUtils {

    private val LIVE_COVER_REGEX = Regex(
        """https?://\S*livepic\S*@\d+x\d+\.(?:jpg|jpeg|png|gif|webp)(?:[?#].*)?$""",
        RegexOption.IGNORE_CASE
    )

    fun isLivePhotoUrl(url: String?): Boolean {
        if (url.isNullOrEmpty()) return false
        val clean = url.replace(".s.jpg", "").trim()
        return LIVE_COVER_REGEX.containsMatchIn(clean)
    }

    fun resolverPicUrl(url: String): String {
        val u = url.trim()
        return if (u.startsWith("https://image.coolapk.com", ignoreCase = true)) {
            "http://" + u.substring("https://".length)
        } else {
            u
        }
    }
}
