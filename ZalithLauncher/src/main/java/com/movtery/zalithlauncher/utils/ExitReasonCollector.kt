/*
 * Zalith Launcher 2 / XenoLauncher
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

package com.movtery.zalithlauncher.utils

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 系统退出原因收集（API 30+）：进程被低内存杀、native 崩溃、ANR 等
 * Java 异常处理器抓不到的死法，下次启动时从系统历史里补回来。
 * 只在主进程调用；结果追加到 filesDir/crash_logs/exit_reasons.log，
 * 与 [CrashLog] 同目录，导出时一并合并。
 */
object ExitReasonCollector {

    private const val MAX_ENTRIES = 20
    private const val LOG_FILE = "exit_reasons.log"
    private const val SEEN_FILE = "exit_reasons_seen.txt"
    private const val MAX_SEEN_KEYS = 200

    fun collectAsync(context: Context) {
        val appContext = context.applicationContext
        Thread({ collect(appContext) }, "exit-reason-collector").apply {
            isDaemon = true
            start()
        }
    }

    @Synchronized
    fun collect(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return
            val infos = am.getHistoricalProcessExitReasons(context.packageName, 0, MAX_ENTRIES)
            if (infos.isNullOrEmpty()) return

            val dir = File(context.filesDir, "crash_logs").apply { mkdirs() }
            val seenFile = File(dir, SEEN_FILE)
            val seen = if (seenFile.isFile) {
                seenFile.readLines().filter { it.isNotBlank() }.toMutableSet()
            } else {
                mutableSetOf()
            }

            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
            val stampFmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
            val newLines = StringBuilder()
            var changed = false

            // 系统返回按时间倒序，落盘时按时间正序追加
            for (info in infos.asReversed()) {
                val key = "${info.timestamp}|${info.pid}|${info.processName}|${info.reason}"
                if (!seen.add(key)) continue
                changed = true
                newLines.appendLine(
                    "time=${fmt.format(Date(info.timestamp))} " +
                        "process=${info.processName} pid=${info.pid} " +
                        "reason=${reasonName(info.reason)}(${info.reason}) " +
                        "status=${info.status} importance=${info.importance} " +
                        "pss=${info.pss}KB rss=${info.rss}KB " +
                        "description=${info.description ?: ""}"
                )
                // native 崩溃/ANR 时系统可能附带 trace，单独存文件
                runCatching {
                    info.traceInputStream?.use { input ->
                        val traceFile = File(
                            dir,
                            "exit_trace_${stampFmt.format(Date(info.timestamp))}_" +
                                "${reasonName(info.reason)}_${info.pid}.txt"
                        )
                        traceFile.outputStream().use { out -> input.copyTo(out) }
                        newLines.appendLine("  trace=${traceFile.name}")
                    }
                }
            }

            if (changed) {
                File(dir, LOG_FILE).appendText(newLines.toString(), Charsets.UTF_8)
                val trimmed = seen.toList().takeLast(MAX_SEEN_KEYS)
                seenFile.writeText(trimmed.joinToString("\n"), Charsets.UTF_8)
            }
        }
    }

    fun logFile(context: Context): File =
        File(File(context.filesDir, "crash_logs"), LOG_FILE)

    fun traceFiles(context: Context): List<File> =
        File(context.filesDir, "crash_logs")
            .listFiles { f -> f.name.startsWith("exit_trace_") && f.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    private fun reasonName(reason: Int): String = when (reason) {
        0 -> "UNKNOWN"
        1 -> "EXIT_SELF"
        2 -> "SIGNALED"
        3 -> "LOW_MEMORY"
        4 -> "CRASH"
        5 -> "CRASH_NATIVE"
        6 -> "ANR"
        7 -> "INITIALIZATION_FAILURE"
        8 -> "PERMISSION_CHANGE"
        9 -> "EXCESSIVE_RESOURCE_USAGE"
        10 -> "USER_REQUESTED"
        11 -> "USER_STOPPED"
        12 -> "DEPENDENCY_DIED"
        13 -> "OTHER"
        14 -> "FREEZER"
        else -> "REASON_$reason"
    }
}
