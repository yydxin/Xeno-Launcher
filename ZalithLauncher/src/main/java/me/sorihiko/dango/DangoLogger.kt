/*
 * DangoMusic - Copyright (C) Sorihiko and contributors
 * https://github.com/Sorihiko/DangoMusic
 *
 * Android adaptation for XenoLauncher: log4j is replaced with android.util.Log.
 * Licensed under GPL-3.0 (see the DangoMusic project).
 */

package me.sorihiko.dango

import android.util.Log

/** DangoMusic 日志的 Android 适配层（原版使用 log4j 的 {} 占位符格式）。 */
class DangoLogger {
    companion object {
        private const val TAG = "DangoMusic"

        private fun format(msg: String, params: Array<out Any>): String {
            var result = msg
            for (param in params) {
                result = result.replaceFirst("{}", param.toString())
            }
            return result
        }

        @JvmStatic
        fun info(msg: String, vararg params: Any) {
            Log.i(TAG, format(msg, params))
        }

        @JvmStatic
        fun warn(msg: String, vararg params: Any) {
            Log.w(TAG, format(msg, params))
        }

        @JvmStatic
        fun error(msg: String, vararg params: Any) {
            Log.e(TAG, format(msg, params))
        }
    }
}
