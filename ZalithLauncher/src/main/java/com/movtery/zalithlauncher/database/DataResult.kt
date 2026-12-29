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

package com.movtery.zalithlauncher.database

import com.movtery.zalithlauncher.utils.error.AppError
import com.movtery.zalithlauncher.utils.error.ErrorCategory
import kotlinx.coroutines.CancellationException

/**
 * 数据访问结果：调用方必须显式处理失败，避免数据库异常穿透到界面。
 */
sealed interface DataResult<out T> {
    data class Success<T>(val value: T) : DataResult<T>
    data class Failure(val error: AppError) : DataResult<Nothing>
}

/**
 * 执行一次数据操作并包装结果。
 * 取消异常保持原样抛出，其余异常统一归类为 [ErrorCategory.DATABASE]，便于记录日志并允许重试。
 */
suspend fun <T> runDataOperation(
    operation: String,
    block: suspend () -> T
): DataResult<T> = try {
    DataResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    val detail = e.message?.trim()?.takeIf { it.isNotEmpty() } ?: e.javaClass.simpleName
    DataResult.Failure(
        AppError(
            category = ErrorCategory.DATABASE,
            message = "$operation: $detail",
            cause = e,
            retryable = true
        )
    )
}
