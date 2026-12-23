package com.example.c001apk.util

import android.content.Context
import java.io.File

object LivePhotoUtils {

    private val SAMSUNG_MARKER = "MotionPhoto_Data".toByteArray(Charsets.US_ASCII)
    private val FTYP = "ftyp".toByteArray(Charsets.US_ASCII)

    private const val CACHE_DIR = "livephoto"

    fun extractVideo(context: Context, source: File): File? {
        return try {
            val bytes = source.readBytes()
            val start = findVideoOffset(bytes) ?: return null
            if (start <= 0 || start >= bytes.size) return null
            val dir = File(context.cacheDir, CACHE_DIR).apply { mkdirs() }
            val out = File(dir, "lp_${Integer.toHexString(source.absolutePath.hashCode())}.mp4")
            out.outputStream().use { it.write(bytes, start, bytes.size - start) }
            if (out.length() > 0) out else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun isLivePhoto(source: File): Boolean {
        return try {
            val bytes = source.readBytes()
            findVideoOffset(bytes) != null
        } catch (e: Exception) {
            false
        }
    }

    fun findVideoOffset(bytes: ByteArray): Int? {
        if (bytes.size < 64) return null

        indexOf(bytes, SAMSUNG_MARKER, 0)?.let { return it + SAMSUNG_MARKER.size }

        val headLen = minOf(bytes.size, 256 * 1024)
        val head = String(bytes, 0, headLen, Charsets.ISO_8859_1)
        parseOffsetFromEnd(head, Regex("""MicroVideoOffset[="':\s]+(\d+)"""), bytes.size)?.let {
            return it
        }
        parseOffsetFromEnd(head, Regex("""Item:Length[="':\s]+(\d+)"""), bytes.size)?.let {
            return it
        }

        findFtypBox(bytes)?.let { return it }

        return null
    }

    private fun parseOffsetFromEnd(head: String, regex: Regex, fileSize: Int): Int? {
        val m = regex.find(head) ?: return null
        val n = m.groupValues[1].toLongOrNull() ?: return null
        val start = fileSize - n
        return if (start in 0 until fileSize) start.toInt() else null
    }

    private fun findFtypBox(bytes: ByteArray): Int? {
        var i = 2
        while (i + 8 <= bytes.size) {
            if (bytes[i + 4] == FTYP[0] && bytes[i + 5] == FTYP[1] &&
                bytes[i + 6] == FTYP[2] && bytes[i + 7] == FTYP[3]
            ) {
                val size = ((bytes[i].toInt() and 0xFF) shl 24) or
                    ((bytes[i + 1].toInt() and 0xFF) shl 16) or
                    ((bytes[i + 2].toInt() and 0xFF) shl 8) or
                    (bytes[i + 3].toInt() and 0xFF)
                if (size in 8..4096 && i + size <= bytes.size) return i
            }
            i++
        }
        return null
    }

    private fun indexOf(bytes: ByteArray, pattern: ByteArray, from: Int): Int? {
        if (pattern.isEmpty() || bytes.size < pattern.size) return null
        val limit = bytes.size - pattern.size
        var i = from
        outer@ while (i <= limit) {
            for (j in pattern.indices) {
                if (bytes[i + j] != pattern[j]) {
                    i++
                    continue@outer
                }
            }
            return i
        }
        return null
    }
}
