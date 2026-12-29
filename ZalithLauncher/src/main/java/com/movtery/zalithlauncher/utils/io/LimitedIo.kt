/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.utils.io

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * 网络响应/输入流超过允许的最大字节数。
 *
 * 调用方应把它当作确定性失败，不要通过重试来绕过。
 */
class ContentLimitExceededException(
    val maxBytes: Long,
    val what: String,
    val observedBytes: Long? = null
) : IOException(
    buildString {
        append(what)
        append(" exceeds size limit: max=").append(maxBytes).append(" bytes")
        observedBytes?.let { append(", observed=").append(it).append(" bytes") }
    }
)

private const val DEFAULT_BUFFER_SIZE = 32 * 1024

/**
 * 读取输入流全部字节，但绝不超过 [maxBytes]。
 *
 * 超过上限时立即抛出 [ContentLimitExceededException]，已读取内容不会无界增长。
 */
fun InputStream.readBytesLimited(
    maxBytes: Long,
    what: String,
    bufferSize: Int = DEFAULT_BUFFER_SIZE
): ByteArray {
    require(maxBytes >= 0) { "maxBytes must not be negative: $maxBytes" }
    require(bufferSize > 0) { "bufferSize must be positive: $bufferSize" }
    val initialCapacity = minOf(maxBytes, 64L * 1024).toInt()
    val output = ByteArrayOutputStream(initialCapacity)
    copyToLimited(
        output = output,
        maxBytes = maxBytes,
        what = what,
        bufferSize = bufferSize
    )
    return output.toByteArray()
}

/**
 * 将输入流复制到输出流，累计复制字节数不得超过 [maxBytes]。
 *
 * @return 实际复制字节数
 * @throws ContentLimitExceededException 累计字节数将超过上限时抛出，超限前不会写入超额数据块
 */
fun InputStream.copyToLimited(
    output: OutputStream,
    maxBytes: Long,
    what: String,
    bufferSize: Int = DEFAULT_BUFFER_SIZE,
    onChunk: (Int) -> Unit = {}
): Long {
    require(maxBytes >= 0) { "maxBytes must not be negative: $maxBytes" }
    require(bufferSize > 0) { "bufferSize must be positive: $bufferSize" }
    val buffer = ByteArray(bufferSize)
    var total = 0L
    while (true) {
        val read = read(buffer)
        if (read == -1) break
        if (read == 0) continue
        if (read > maxBytes - total) {
            throw ContentLimitExceededException(maxBytes, what, total + read)
        }
        output.write(buffer, 0, read)
        total += read
        onChunk(read)
    }
    return total
}
