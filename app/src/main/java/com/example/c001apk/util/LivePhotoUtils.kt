package com.example.c001apk.util

object LivePhotoUtils {

    private val resolvedCache = object : LinkedHashMap<String, String>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>) =
            size > 32
    }

    fun cachedVideoUrl(picUrl: String, liveId: String): String? =
        synchronized(resolvedCache) { resolvedCache["$picUrl|$liveId"] }

    fun cacheVideoUrl(picUrl: String, liveId: String, videoUrl: String) {
        synchronized(resolvedCache) { resolvedCache["$picUrl|$liveId"] = videoUrl }
    }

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
