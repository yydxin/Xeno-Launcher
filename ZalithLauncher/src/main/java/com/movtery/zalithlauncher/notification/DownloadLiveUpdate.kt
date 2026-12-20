/*
 * Zalith Launcher 2 / XenoLauncher
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.notification

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.coroutine.Task
import com.movtery.zalithlauncher.coroutine.TaskSystem
import com.movtery.zalithlauncher.ui.AndroidStringText
import com.movtery.zalithlauncher.ui.activities.MainActivity
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

/**
 * 下载/安装进度实况通知（系统能力，非自绘悬浮窗）：
 *
 * - Android 16+：ProgressStyle + promoted ongoing（Live Updates），
 *   满足官方要求（POST_PROMOTED_NOTIFICATIONS 权限、ongoing、contentTitle、
 *   无 RemoteViews、非 group summary、非 colorized、渠道非 IMPORTANCE_MIN），
 *   并用 canPostPromotedNotifications() 检查用户是否允许提升；
 *   状态栏胶囊文字用 setShortCriticalText 显示百分比。
 * - 小米 HyperOS：同一通知 extras 写入 miui.focus.param（param_v2 结构，
 *   含 baseInfo/progressInfo/ticker/aodTitle），走焦点通知/超级岛；
 *   sequence 自增以便同 ID 更新。是否展示由系统焦点通知权限决定。
 * - 其他系统/低版本：普通 ongoing 进度通知降级。
 *
 * 进度来源：TaskSystem 全部任务（游戏下载/安装、模组/资源下载等都走这里），
 * 由 TaskKeepAlive 前台服务承载通知，本对象负责聚合进度并更新同一通知 ID。
 * 完成/失败发一条可点击回应用的通知。
 */
object DownloadLiveUpdate {
    private const val TAG = "DownloadLiveUpdate"
    private const val DONE_NOTIFICATION_ID = 1005

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var appContext: Context? = null
    private var started = false
    private val taskJobs = mutableMapOf<String, Job>()
    private val sequence = AtomicLong(System.currentTimeMillis())
    @Volatile private var lastPostMs = 0L
    @Volatile private var lastPercent = -2

    fun initialize(context: Context) {
        appContext = context.applicationContext
        if (started) return
        started = true
        scope.launch {
            TaskSystem.tasksFlow.collect { tasks ->
                syncTaskWatchers(tasks)
                postProgress(tasks, force = true)
            }
        }
    }

    private fun syncTaskWatchers(tasks: List<Task>) {
        val ids = tasks.map { it.id }.toSet()
        taskJobs.keys.filter { it !in ids }.forEach { taskJobs.remove(it)?.cancel() }
        tasks.forEach { task ->
            if (task.id !in taskJobs) {
                taskJobs[task.id] = scope.launch {
                    combine(task.progress, task.message, task.rateBytesPerSec) { _, _, _ -> Unit }
                        .collect { postProgress(TaskSystem.tasksFlow.value, force = false) }
                }
            }
        }
    }

    /** TaskSystem 在任务成功/失败时调用，发完成/失败通知。 */
    fun onTaskFinished(task: Task, success: Boolean, error: Throwable?) {
        val context = appContext ?: return
        runCatching {
            val title = if (success) "下载/安装完成" else "下载/安装失败"
            val text = resolveText(context, task.message.value)
                ?: if (success) "任务已完成，点击返回启动器" else "任务失败，点击返回启动器查看"
            val notification = NotificationCompat.Builder(
                context, NotificationChannelData.TASK_SERVICE_CHANNEL.channelId
            )
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(contentIntent(context))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            NotificationManagerCompat.from(context).notify(DONE_NOTIFICATION_ID, notification)
        }.onFailure { Logger.warning(TAG, "post done notification failed: ${it.javaClass.simpleName}") }
    }

    private fun contentIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun resolveText(context: Context, text: AndroidStringText?): String? =
        when (text) {
            null -> null
            is AndroidStringText.Text -> text.value
            is AndroidStringText.Annotated -> text.value.text
            is AndroidStringText.StringRes -> runCatching {
                val args = text.args?.map { arg ->
                    if (arg is AndroidStringText) resolveText(context, arg) ?: "" else arg
                }?.toTypedArray() ?: emptyArray()
                context.getString(text.key, *args)
            }.getOrNull()
            is AndroidStringText.Appended ->
                text.texts.mapNotNull { resolveText(context, it) }.joinToString("")
        }?.takeIf { it.isNotBlank() }

    internal fun isXiaomiDevice(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty()
        if (manufacturer.equals("Xiaomi", true) ||
            manufacturer.equals("Redmi", true) ||
            manufacturer.equals("POCO", true)
        ) return true
        return runCatching {
            val clazz = Class.forName("android.os.SystemProperties")
            val get = clazz.getMethod("get", String::class.java)
            !(get.invoke(null, "ro.miui.ui.version.name") as? String).isNullOrBlank()
        }.getOrDefault(false)
    }

    /** 小米焦点通知/超级岛参数（param_v2），字段按小米开发指南与公开示例。 */
    internal fun xiaomiFocusParam(title: String, content: String, percent: Int?): String {
        val pct = percent ?: 0
        val paramV2 = JSONObject().apply {
            put("protocol", 1)
            put("business", "download")
            put("updatable", true)
            put("timeout", 720)
            put("enableFloat", false)
            put("ticker", if (percent != null) "$title $pct%" else title)
            put("aodTitle", if (percent != null) "$title $pct%" else title)
            put("baseInfo", JSONObject().apply {
                put("type", 2)
                put("title", title)
                put("content", content)
                if (percent != null) put("subContent", "$pct%")
            })
            put("progressInfo", JSONObject().apply {
                put("progress", pct)
                put("colorProgress", "#FF6200")
                put("colorProgressEnd", "#FF6200")
            })
            put("param_island", JSONObject().apply {
                put("islandProperty", 1)
                put("bigIslandArea", JSONObject().apply {
                    put("imageTextInfoLeft", JSONObject().apply {
                        put("type", 1)
                        put("textInfo", JSONObject().apply {
                            put("title", if (percent != null) "$pct%" else title)
                            put("content", title)
                        })
                    })
                })
            })
        }
        return JSONObject().apply {
            put("sequence", sequence.incrementAndGet())
            put("scene", "download")
            put("protocol", 1)
            put("title", title)
            put("content", content)
            put("progress", pct)
            put("progressCount", 1)
            put("updatable", true)
            put("timeout", 720)
            put("enableFloat", false)
            put("param_v2", paramV2)
        }.toString()
    }

    private fun postProgress(tasks: List<Task>, force: Boolean) {
        val context = appContext ?: return
        if (tasks.isEmpty()) return
        val determinate = tasks.map { it.progress.value }.filter { it >= 0f }
        val percent = if (determinate.isEmpty()) null
        else (determinate.average() * 100).toInt().coerceIn(0, 100)
        val now = System.currentTimeMillis()
        if (!force) {
            // 节流：百分比没变且距上次不足 700ms 不重复发，避免通知刷屏被系统限流
            if (percent == lastPercent && now - lastPostMs < 700) return
            if (now - lastPostMs < 300) return
        }
        lastPostMs = now
        lastPercent = percent ?: -1

        val message = tasks.firstNotNullOfOrNull { resolveText(context, it.message.value) }
        val speed = tasks.mapNotNull { it.rateBytesPerSec.value }.sum()
        val title = if (tasks.size > 1) "正在下载/安装（${tasks.size} 个任务）" else "正在下载/安装"
        val content = buildString {
            append(message ?: "任务进行中，退出软件也会继续")
            if (percent != null) append(" · $percent%")
            if (speed > 0) append(" · ${formatSpeed(speed)}")
        }

        runCatching {
            com.movtery.zalithlauncher.notification.NotificationManager.createNotificationChannel(
                context, NotificationChannelData.TASK_SERVICE_CHANNEL
            )
            val builder = NotificationCompat.Builder(
                context, NotificationChannelData.TASK_SERVICE_CHANNEL.channelId
            )
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(content)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(contentIntent(context))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)

            if (Build.VERSION.SDK_INT >= 36) {
                // Android 16 Live Updates：ProgressStyle + 请求提升为实况通知
                val style = NotificationCompat.ProgressStyle()
                    .setProgress(percent ?: 0)
                    .setProgressIndeterminate(percent == null)
                builder.setStyle(style)
                val canPromote = runCatching {
                    val nm = context.getSystemService(NotificationManager::class.java)
                    nm?.canPostPromotedNotifications() == true
                }.getOrDefault(false)
                if (canPromote) {
                    builder.setRequestPromotedOngoing(true)
                    if (percent != null) builder.setShortCriticalText("$percent%")
                }
            } else {
                builder.setProgress(100, percent ?: 0, percent == null)
            }

            val notification = builder.build()
            if (isXiaomiDevice()) {
                // 小米焦点通知：extras 写入 miui.focus.param，系统决定是否上岛/胶囊
                notification.extras.putString(
                    "miui.focus.param",
                    xiaomiFocusParam(title, content, percent)
                )
                notification.extras.putBundle("miui.focus.pics", Bundle())
            }
            NotificationManagerCompat.from(context)
                .notify(NOTIFICATION_ID_TASK_SERVICE, notification)
        }.onFailure {
            Logger.warning(TAG, "post progress failed: ${it.javaClass.simpleName}")
        }
    }

    /**
     * 游戏后台运行实况通知：胶囊显示游戏版本号 + “游戏在后台运行中”，
     * 点击回游戏；由 GameService 前台服务承载，游戏结束服务停止后通知消失。
     */
    fun gameRunningNotification(
        context: Context,
        versionLabel: String?,
        contentIntent: PendingIntent
    ): Notification {
        val version = versionLabel?.takeIf { it.isNotBlank() }
        val title = if (version != null) "$version · 游戏在后台运行中" else "游戏在后台运行中"
        val content = "点击回到游戏"
        com.movtery.zalithlauncher.notification.NotificationManager.createNotificationChannel(
            context, NotificationChannelData.GAME_SERVICE_CHANNEL
        )
        val builder = NotificationCompat.Builder(
            context, NotificationChannelData.GAME_SERVICE_CHANNEL.channelId
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
        if (Build.VERSION.SDK_INT >= 36) {
            val canPromote = runCatching {
                context.getSystemService(NotificationManager::class.java)
                    ?.canPostPromotedNotifications() == true
            }.getOrDefault(false)
            if (canPromote) {
                builder.setRequestPromotedOngoing(true)
                // 胶囊短文本显示版本号（过长系统自动截断/只显示图标）
                builder.setShortCriticalText(version ?: "游戏中")
            }
        }
        val notification = builder.build()
        if (isXiaomiDevice()) {
            notification.extras.putString(
                "miui.focus.param",
                xiaomiFocusParam(title, content, null)
            )
            notification.extras.putBundle("miui.focus.pics", Bundle())
        }
        return notification
    }

    private fun formatSpeed(bytesPerSec: Long): String = when {
        bytesPerSec >= 1024 * 1024 -> "%.1f MB/s".format(bytesPerSec / 1048576.0)
        bytesPerSec >= 1024 -> "%.0f KB/s".format(bytesPerSec / 1024.0)
        else -> "$bytesPerSec B/s"
    }
}
