package com.example.c001apk.util

import android.content.Context
import java.io.File

/**
 * 实况照片（动态照片 / Motion Photo）工具。
 *
 * 酷安上的「实况照片」本质是安卓 Motion Photo：一张 JPEG，在图像数据结尾之后
 * 内嵌了一段 MP4 视频，并用 XMP 元数据（Micro Video / GContainer）或三星
 * 「MotionPhoto_Data」分隔标记记录视频位置。普通查看器只显示静态封面。
 *
 * 这里负责从下载好的原图文件里探测并拆出内嵌视频，供播放器播放。
 */
object LivePhotoUtils {

    private val SAMSUNG_MARKER = "MotionPhoto_Data".toByteArray(Charsets.US_ASCII)
    private val FTYP = "ftyp".toByteArray(Charsets.US_ASCII)
    private val JPEG_EOI = byteArrayOf(0xFF.toByte(), 0xD9.toByte())

    /** 拆出的视频缓存目录名 */
    private const val CACHE_DIR = "livephoto"

    /**
     * 探测并提取内嵌视频。
     * @return 提取出的 MP4 缓存文件；不是实况照片则返回 null。
     */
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

    /** 快速判断文件是否可能是实况照片（不写盘），用于决定是否展示「实况」按钮 */
    fun isLivePhoto(source: File): Boolean {
        return try {
            val bytes = source.readBytes()
            findVideoOffset(bytes) != null
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 返回内嵌视频在文件中的起始字节偏移；非实况照片返回 null。
     * 依次尝试：三星分隔标记 → XMP MicroVideoOffset / GContainer Item:Length → 通用 ftyp 扫描。
     */
    fun findVideoOffset(bytes: ByteArray): Int? {
        if (bytes.size < 64) return null

        // 1) 三星 MotionPhoto_Data 分隔标记，视频紧随其后
        indexOf(bytes, SAMSUNG_MARKER, 0)?.let { return it + SAMSUNG_MARKER.size }

        // 2) XMP 元数据：视频相对文件末尾的偏移 / 长度（只在文件头部找 XMP 包）
        val headLen = minOf(bytes.size, 256 * 1024)
        val head = String(bytes, 0, headLen, Charsets.ISO_8859_1)
        parseOffsetFromEnd(head, Regex("""MicroVideoOffset[="':\s]+(\d+)"""), bytes.size)?.let {
            return it
        }
        parseOffsetFromEnd(head, Regex("""Item:Length[="':\s]+(\d+)"""), bytes.size)?.let {
            return it
        }

        // 3) 通用兜底：JPEG 里不会出现 MP4 的 ftyp box，扫到第一个合法 ftyp 即视频起点
        findFtypBox(bytes)?.let { return it }

        return null
    }

    private fun parseOffsetFromEnd(head: String, regex: Regex, fileSize: Int): Int? {
        val m = regex.find(head) ?: return null
        val n = m.groupValues[1].toLongOrNull() ?: return null
        val start = fileSize - n
        return if (start in 0 until fileSize) start.toInt() else null
    }

    /** 找到第一个「大小合理」的 MP4 ftyp box，返回 box 起始偏移 */
    private fun findFtypBox(bytes: ByteArray): Int? {
        var i = 2 // 跳过 JPEG SOI
        while (i + 8 <= bytes.size) {
            if (bytes[i + 4] == FTYP[0] && bytes[i + 5] == FTYP[1] &&
                bytes[i + 6] == FTYP[2] && bytes[i + 7] == FTYP[3]
            ) {
                val size = ((bytes[i].toInt() and 0xFF) shl 24) or
                    ((bytes[i + 1].toInt() and 0xFF) shl 16) or
                    ((bytes[i + 2].toInt() and 0xFF) shl 8) or
                    (bytes[i + 3].toInt() and 0xFF)
                // ftyp box 一般 16~64 字节，且必须落在文件内
                if (size in 8..4096 && i + size <= bytes.size) return i
            }
            i++
        }
        return null
    }

    /** 在 bytes[from..] 中查找 pattern 首次出现位置 */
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
