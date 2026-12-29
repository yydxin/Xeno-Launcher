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

package com.movtery.zalithlauncher.update

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * 将更新检查、下载、安装链路中的异常统一转换为可展示给用户的文案。
 * 已知业务异常保留其明确文案；底层网络异常使用稳定的友好提示，避免暴露原始堆栈信息。
 */
fun Throwable.toXenoUpdateErrorMessage(): String = when (this) {
    is XenoUpdateException -> message?.trim()?.takeIf { it.isNotEmpty() } ?: when (kind) {
        XenoUpdateException.Kind.NETWORK -> "网络连接失败，请检查网络后重试"
        XenoUpdateException.Kind.RATE_LIMIT -> "请求过于频繁，请稍后再试"
        XenoUpdateException.Kind.NOT_FOUND -> "未找到可用的更新"
        XenoUpdateException.Kind.SERVER -> "更新服务器暂时不可用，请稍后再试"
        XenoUpdateException.Kind.PARSE -> "更新数据格式异常，请稍后重试"
        XenoUpdateException.Kind.NO_ASSET -> "更新包中没有适配当前设备的安装包"
        XenoUpdateException.Kind.OTHER -> "操作失败，请稍后重试"
    }
    is SocketTimeoutException -> "请求超时，请稍后重试"
    is UnknownHostException, is IOException -> "网络连接失败，请检查网络后重试"
    else -> message?.trim()?.takeIf { it.isNotEmpty() } ?: "操作失败，请稍后重试"
}
