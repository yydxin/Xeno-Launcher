/*
 * DangoMusic - Copyright (C) Sorihiko and contributors
 * https://github.com/Sorihiko/DangoMusic
 *
 * Ported to XenoLauncher (Android) from DangoMusic v1.8.0.
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package me.sorihiko.dango.music

import android.media.MediaDataSource
import android.media.MediaExtractor


/**
 * 探测音频是否可解码，不能仅凭 URL 后缀或服务器成功状态判断格式。
 * Android 适配：原版用桌面解码器，这里用 MediaExtractor 检查音轨。
 */
internal object Mp3Probe {
    fun decodable(bytes: ByteArray): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(object : MediaDataSource() {
                override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                    if (position >= bytes.size) return -1
                    val count = minOf(size, bytes.size - position.toInt())
                    System.arraycopy(bytes, position.toInt(), buffer, offset, count)
                    return count
                }

                override fun getSize(): Long = bytes.size.toLong()
                override fun close() {}
            })
            (0 until extractor.trackCount).any { index ->
                extractor.getTrackFormat(index).getString(android.media.MediaFormat.KEY_MIME)
                    ?.startsWith("audio/") == true
            }
        } catch (_: Exception) {
            false
        } finally {
            extractor.release()
        }
    }

    fun kind(bytes: ByteArray): String {
        fun tag(offset: Int, text: String) = bytes.size >= offset + text.length && text.indices.all { bytes[offset + it].toInt() and 255 == text[it].toInt() }
        return when {
            tag(0, "fLaC") -> "flac"
            tag(0, "OggS") -> {
                // 第一个 Ogg 页的段表之后才是识别包，不能只凭 OggS 推断编码。
                val packet = if (bytes.size > 26) 27 + (bytes[26].toInt() and 255) else bytes.size
                when {
                    tag(packet, "\u0001vorbis") -> "ogg-vorbis"
                    tag(packet, "OpusHead") -> "ogg-opus"
                    else -> "ogg"
                }
            }
            tag(4, "ftyp") -> "mp4"
            tag(0, "RIFF") -> "riff"
            tag(0, "ID3") -> "id3"
            bytes.firstOrNull()?.toInt()?.and(255) == 255 -> "mpeg-like"
            else -> "unknown"
        }
    }
}
