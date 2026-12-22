/*
 * Zalith Launcher 2 / XenoLauncher
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.utils

import android.app.ActivityManager
import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Process
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * 崩溃日志捕获与导出（1.0.9 测试版新增，用于定位音乐播放器闪退）。
 *
 * - 全局未捕获异常：写入应用私有目录 files/crash_logs/，保留最近 [MAX_CRASH_FILES] 份，
 *   写完继续走原有崩溃流程（委托之前的 handler），不吞异常、不假死。
 * - 面包屑：音乐模块最近约 100 条操作（只记动作名/音源/页面，不记账号、
 *   cookie、token、搜索关键词等隐私），同步落盘，崩溃时一并写入日志，
 *   正常退出也保留最近一份。
 * - 系统退出原因：见 [ExitReasonCollector]，补进程被杀/native 崩溃等
 *   Java 层抓不到的死因，与本日志同目录、导出时一并合并。
 * - 导出：把全部崩溃日志+退出原因+面包屑+原生日志尾部合并成一个 txt，
 *   保存到 Download/XenoLauncher/，用户可直接把该文件发回定位问题。
 */
object CrashLog {
    private const val MAX_CRASH_FILES = 10
    private const val MAX_BREADCRUMBS = 100
    private const val DIR_NAME = "crash_logs"
    private const val BREADCRUMB_FILE = "breadcrumbs.txt"

    @Volatile
    private var appContext: Context? = null

    private val lock = Any()
    private val breadcrumbs = ArrayDeque<String>()

    private fun dir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { runCatching { mkdirs() } }

    /** 当前进程名（主进程为包名，其余为 包名:后缀），供 Application 按进程分流初始化。 */
    fun processName(context: Context): String = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.runningAppProcesses?.firstOrNull { it.pid == Process.myPid() }?.processName
        }
    }.getOrNull() ?: context.packageName

    /**
     * 在 Application.onCreate 最早期调用（主进程与游戏进程都会执行）。
     * 记录后委托给原 handler；ZLApplication 后续安装的正式 handler
     * 会调用 [recordCrash] 后走它自己的崩溃流程，不会重复记录。
     */
    fun install(context: Context) {
        appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            recordCrash(thread, error, fatal = true)
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                Process.killProcess(Process.myPid())
            }
        }
    }

    /** 记录一条音乐模块操作面包屑（只传动作名/音源/页面，勿传隐私内容）。 */
    fun breadcrumb(action: String) {
        runCatching {
            val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
            synchronized(lock) {
                breadcrumbs.addLast("$time $action")
                while (breadcrumbs.size > MAX_BREADCRUMBS) breadcrumbs.removeFirst()
                // 同步落盘：进程被杀/原生崩溃后，另一进程导出时仍能拿到最近操作
                appContext?.let { ctx ->
                    runCatching {
                        File(dir(ctx), BREADCRUMB_FILE)
                            .writeText(breadcrumbs.joinToString("\n"))
                    }
                }
            }
        }
    }

    private fun breadcrumbSnapshot(context: Context): List<String> {
        synchronized(lock) {
            if (breadcrumbs.isNotEmpty()) return breadcrumbs.toList()
        }
        // 本进程没记过（例如崩溃发生在游戏进程、现在从主进程导出）：读落盘的那份
        return runCatching {
            File(dir(context), BREADCRUMB_FILE).readLines()
        }.getOrDefault(emptyList())
    }

    /** 写一份崩溃日志到私有目录并清理旧文件。任何失败都静默，绝不影响崩溃流程本身。 */
    fun recordCrash(thread: Thread, error: Throwable, fatal: Boolean) {
        runCatching {
            val context = appContext ?: return
            val now = Date()
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(now)
            val proc = processName(context).substringAfterLast(':').ifBlank { "main" }
            val file = File(dir(context), "crash_${stamp}_$proc.log")
            val version = runCatching {
                val info = context.packageManager.getPackageInfo(context.packageName, 0)
                @Suppress("DEPRECATION")
                "${info.versionName} (${info.versionCode})"
            }.getOrDefault("unknown")
            val crumbs = breadcrumbSnapshot(context)
            file.writeText(buildString {
                appendLine("================ XenoLauncher Crash Log ================")
                appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(now)}")
                appendLine("App version: $version")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.PRODUCT})")
                appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
                appendLine("Process: ${processName(context)} (pid ${Process.myPid()})")
                appendLine("Thread: ${thread.name} (id ${thread.id})")
                appendLine("Fatal: $fatal")
                appendLine()
                appendLine("---- Recent music actions (breadcrumbs, oldest first) ----")
                if (crumbs.isEmpty()) appendLine("(none)") else crumbs.forEach { appendLine(it) }
                appendLine()
                appendLine("---- Stack trace ----")
                appendLine(Log.getStackTraceString(error))
            })
            prune(context)
        }
    }

    private fun crashFiles(context: Context): List<File> =
        dir(context).listFiles { f -> f.name.startsWith("crash_") && f.name.endsWith(".log") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    private fun prune(context: Context) {
        runCatching {
            crashFiles(context).drop(MAX_CRASH_FILES).forEach { runCatching { it.delete() } }
        }
    }

    /** 最近一次崩溃/进程死亡记录时间（毫秒），无日志返回 null。 */
    fun latestCrashTime(context: Context): Long? {
        val crash = crashFiles(context).firstOrNull()?.lastModified()
        val exit = ExitReasonCollector.logFile(context)
            .takeIf { it.isFile }?.lastModified()
        return listOfNotNull(crash, exit).maxOrNull()
    }

    fun hasLogs(context: Context): Boolean =
        crashFiles(context).isNotEmpty() ||
            ExitReasonCollector.logFile(context).isFile

    /**
     * 合并导出到 Download/XenoLauncher/xeno_crash_log_<时间>.txt。
     * 成功返回可读路径说明；无日志或失败返回 null（调用方提示用户）。
     */
    fun export(context: Context): String? {
        // 导出前同步补收集一次，确保最近一次进程死亡（被杀/native 崩溃）已落盘；
        // 没有 Java 崩溃文件时也不能直接返回，否则退出原因与原生日志都被挡住
        ExitReasonCollector.collect(context)
        val files = crashFiles(context)
        val exitFile = ExitReasonCollector.logFile(context).takeIf { it.isFile }
        val traceFiles = ExitReasonCollector.traceFiles(context).take(3)
        if (files.isEmpty() && exitFile == null && traceFiles.isEmpty()) return null
        val now = Date()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now)
        val fileName = "xeno_crash_log_$stamp.txt"
        val content = buildString {
            appendLine("XenoLauncher crash log export")
            appendLine("Exported: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(now)}")
            appendLine("Crash files: ${files.size}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.PRODUCT})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine("App version: ${runCatching {
                val info = context.packageManager.getPackageInfo(context.packageName, 0)
                @Suppress("DEPRECATION")
                "${info.versionName} (${info.versionCode})"
            }.getOrDefault("unknown")}")
            appendLine("Total memory: ${runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
                "${mem.totalMem / 1024 / 1024}MB"
            }.getOrDefault("unknown")}")
            appendLine()
            files.forEach { f ->
                appendLine("==================== ${f.name} ====================")
                appendLine(runCatching { f.readText() }.getOrDefault("(read failed)"))
                appendLine()
            }
            // 系统退出原因：进程被杀/native 崩溃/ANR 的死因记录
            exitFile?.let { f ->
                appendLine("==================== exit_reasons.log ====================")
                appendLine(runCatching { f.readText() }.getOrDefault("(read failed)"))
                appendLine()
            }
            traceFiles.forEach { f ->
                appendLine("==================== ${f.name} ====================")
                appendLine(runCatching { f.readText() }.getOrDefault("(read failed)"))
                appendLine()
            }
            val crumbs = breadcrumbSnapshot(context)
            if (crumbs.isNotEmpty()) {
                appendLine("==================== latest breadcrumbs ====================")
                crumbs.forEach { appendLine(it) }
                appendLine()
            }
            // 原生层崩溃（ExoPlayer/渲染器等）Java 堆栈抓不到，附上 Fishnet 原生日志尾部
            runCatching {
                val nativeDir = File(
                    context.getExternalFilesDir(null), "logs/native"
                )
                nativeDir.listFiles()?.sortedByDescending { it.lastModified() }
                    ?.take(2)?.forEach { f ->
                        appendLine("==================== native log: ${f.name} (tail) ====================")
                        val lines = runCatching { f.readLines() }.getOrDefault(emptyList())
                        lines.takeLast(200).forEach { appendLine(it) }
                        appendLine()
                    }
                val launcherCrash = File(
                    context.getExternalFilesDir(null), "logs/launcher_crash.log"
                )
                if (launcherCrash.isFile) {
                    appendLine("==================== launcher_crash.log ====================")
                    appendLine(runCatching { launcherCrash.readText() }.getOrDefault("(read failed)"))
                }
            }
        }
        // Android 10+ 走 MediaStore 写公共 Download，无需存储权限
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val saved = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/XenoLauncher"
                    )
                }
                val uri = context.contentResolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
                ) ?: return@runCatching false
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                } ?: return@runCatching false
                true
            }.getOrDefault(false)
            if (saved) return "Download/XenoLauncher/$fileName"
        }
        // 旧系统/兜底：直接写公共 Download 目录
        val legacy = runCatching {
            val targetDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "XenoLauncher"
            )
            targetDir.mkdirs()
            File(targetDir, fileName).writeText(content)
            true
        }.getOrDefault(false)
        if (legacy) return "Download/XenoLauncher/$fileName"
        // 最后兜底：应用外部目录（文件管理器可达）
        return runCatching {
            val targetDir = File(context.getExternalFilesDir(null), "XenoLauncher")
            targetDir.mkdirs()
            val target = File(targetDir, fileName)
            target.writeText(content)
            target.absolutePath
        }.getOrNull()
    }
}
