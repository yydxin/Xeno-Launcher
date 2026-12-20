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

package com.movtery.zalithlauncher.game.launch

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.movtery.zalithlauncher.notification.NOTIFICATION_ID_GAME_SERVICE
import com.movtery.zalithlauncher.notification.DownloadLiveUpdate
import com.movtery.zalithlauncher.ui.activities.VMActivity
import com.movtery.zalithlauncher.utils.logging.Logger

private const val TAG = "GameService"

class GameService : Service() {
    companion object {
        const val EXTRA_GAME_VERSION = "extra_game_version"
        private const val PREFS = "game_live_update"
        private const val KEY_VERSION = "game_version_label"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        com.movtery.zalithlauncher.ui.glass.notifyGlassGameState(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // 记录游戏版本号，胶囊显示用；服务重建时也能恢复
        intent?.getStringExtra(EXTRA_GAME_VERSION)?.takeIf { it.isNotBlank() }?.let { label ->
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_VERSION, label).apply()
        }
        //确保服务处于前台
        startForegroundNotification()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        // 游戏结束/被杀：通知随前台服务停止消失，并主动取消确保不残留
        runCatching {
            val nm = getSystemService(android.app.NotificationManager::class.java)
            nm?.cancel(NOTIFICATION_ID_GAME_SERVICE)
        }
        super.onDestroy()
        com.movtery.zalithlauncher.ui.glass.notifyGlassGameState(this)
    }

    private fun startForegroundNotification() {

        //通知点击返回游戏界面（若游戏已退出则安全结束，不会崩溃）
        val contentIntent = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID_GAME_SERVICE,
            Intent(this, VMActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 实况胶囊：版本号 + “游戏在后台运行中”（Live Updates/小米焦点通知，降级普通通知）
        val versionLabel = getSharedPreferences(PREFS, MODE_PRIVATE)
            .getString(KEY_VERSION, null)
        val notification: Notification = DownloadLiveUpdate.gameRunningNotification(
            this, versionLabel, contentIntent
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID_GAME_SERVICE,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID_GAME_SERVICE, notification)
            }
        } catch (e: Exception) {
            //提升期间应用退至后台时系统会拒绝前台身份，此时保活已无意义
            Logger.error(TAG, "Failed to start foreground notification", e)
        }
    }
}
