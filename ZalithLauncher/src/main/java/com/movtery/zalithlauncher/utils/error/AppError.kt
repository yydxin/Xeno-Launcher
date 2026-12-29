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

package com.movtery.zalithlauncher.utils.error

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * 统一错误分类，供数据层与界面层决定错误提示与是否可重试。
 */
enum class ErrorCategory(val retryable: Boolean) {
    NETWORK(true),
    TIMEOUT(true),
    RATE_LIMIT(true),
    NOT_FOUND(false),
    DATABASE(true),
    STORAGE(true),
    PARSE(false),
    VALIDATION(false),
    UNKNOWN(false)
}

/**
 * 应用内统一的错误载体，保留原始异常以便记录日志与排查。
 */
data class AppError(
    val category: ErrorCategory,
    val message: String,
    val cause: Throwable? = null,
    val retryable: Boolean = category.retryable
)

/**
 * 将任意异常映射为可展示、可分类的 [AppError]。
 * 调用方应先处理协程取消（CancellationException 不应进入这里）。
 */
fun Throwable.toAppError(context: String? = null): AppError {
    val category = when (this) {
        is SocketTimeoutException -> ErrorCategory.TIMEOUT
        is UnknownHostException -> ErrorCategory.NETWORK
        is IOException -> ErrorCategory.NETWORK
        is IllegalArgumentException -> ErrorCategory.VALIDATION
        else -> ErrorCategory.UNKNOWN
    }
    val detail = message?.trim()?.takeIf { it.isNotEmpty() } ?: javaClass.simpleName
    val prefix = context?.trim().orEmpty()
    val text = if (prefix.isEmpty()) detail else "$prefix: $detail"
    return AppError(category = category, message = text, cause = this)
}
