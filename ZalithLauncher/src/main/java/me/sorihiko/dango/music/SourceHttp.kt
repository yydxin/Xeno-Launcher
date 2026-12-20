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

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** 限流读取：最多读 [maxBytes]，防异常/超大响应撑爆游戏进程内存。 */
internal fun java.io.InputStream.readLimited(maxBytes: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    var total = 0
    while (total < maxBytes) {
        val read = read(buffer, 0, minOf(buffer.size, maxBytes - total))
        if (read < 0) break
        out.write(buffer, 0, read)
        total += read
    }
    return out.toByteArray()
}

/** Guest-only HTTP transport. No browser cookies, login tokens, or third-party API services. */
internal object SourceHttp {
    fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    fun json(url: String, referer: String): JsonObject {
        val bytes = bytes(url, referer, 4 * 1024 * 1024) ?: throw IllegalStateException("Source request failed")
        val text = String(bytes, Charsets.UTF_8).trim()
        // Some web endpoints return JSONP even when format=json was requested.
        val json = if (text.startsWith("{")) text else text.substringAfter('(', "").substringBeforeLast(')', "")
        return JsonParser().parse(json).asJsonObject
    }

    fun bytes(url: String, referer: String, maxBytes: Int = 8 * 1024 * 1024): ByteArray? {
        var current = URL(url)
        repeat(6) {
            require(current.protocol == "https" || current.protocol == "http")
            val conn = current.openConnection() as HttpURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 8000
                conn.readTimeout = 15000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0")
                conn.setRequestProperty("Referer", referer)
                conn.setRequestProperty("Accept-Encoding", "identity")
                val code = conn.responseCode
                if (code in 300..399) {
                    current = URL(current, conn.getHeaderField("Location") ?: return null)
                } else {
                    if (code !in 200..299) return null
                    return conn.inputStream.use { input ->
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(16384)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (output.size() + count > maxBytes) return null
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    }
                }
            } finally { conn.disconnect() }
        }
        return null
    }
}

internal fun JsonObject.text(key: String): String = get(key)?.takeIf { it.isJsonPrimitive }?.asString ?: ""
internal fun JsonObject.number(key: String): Long = text(key).toLongOrNull() ?: 0L
internal fun cleanSourceText(value: String): String = value.replace(Regex("<[^>]*>"), "")
    .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
