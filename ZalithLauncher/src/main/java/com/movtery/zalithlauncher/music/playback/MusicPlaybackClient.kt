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

package com.movtery.zalithlauncher.music.playback

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.SystemClock
import android.util.Log

/**
 * 播放服务客户端，运行在游戏进程（:game）。
 *
 * - bind 前先 startService，让服务不因客户端临时解绑而销毁；
 *   服务自身返回 START_NOT_STICKY，被杀后不会由系统空拉起空进程。
 * - 服务进程被系统杀掉时绑定保留，系统重建服务后自动重连并重新注册；
 *   断开期间的命令暂存（10 秒内有效），重连后按序补发。
 * - 所有回调都在主线程。
 */
class MusicPlaybackClient(
    context: Context,
    private val onSnapshot: (PlaybackSnapshot) -> Unit,
    private val onTrackEnded: (trackId: String?) -> Unit = {},
    private val onError: (message: String, trackId: String?) -> Unit = { _, _ -> },
    private val onDisconnected: () -> Unit = {},
    private val onIdleShutdown: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private var serviceMessenger: Messenger? = null
    private var bound: Boolean = false

    private data class PendingCommand(val what: Int, val data: Bundle?, val sentAtMs: Long)

    private val pending = ArrayDeque<PendingCommand>()

    private val replyHandler = Handler(Looper.getMainLooper()) { msg ->
        // 1.0.14: 整个分发包在 runCatching 里。此前 PlaybackSnapshot.fromBundle 裸奔，
        // 服务进程刚死时 parcel 解码失败会变成 :game 主线程未捕获异常 -> 整个启动器闪退
        runCatching {
            when (msg.what) {
                PlaybackContract.MSG_STATE_CHANGED ->
                    onSnapshot(PlaybackSnapshot.fromBundle(msg.data ?: Bundle()))
                PlaybackContract.MSG_TRACK_ENDED ->
                    onTrackEnded(msg.data?.getString(PlaybackContract.KEY_TRACK_ID))
                PlaybackContract.MSG_IDLE_SHUTDOWN -> onIdleShutdown()
                PlaybackContract.MSG_ERROR ->
                    onError(
                        msg.data?.getString(PlaybackContract.KEY_ERROR_MESSAGE) ?: "播放失败",
                        msg.data?.getString(PlaybackContract.KEY_TRACK_ID)
                    )
            }
        }.onFailure {
            Log.w(TAG, "handle reply ${msg.what} failed: ${it.javaClass.simpleName}")
        }
        true
    }
    private val replyMessenger = Messenger(replyHandler)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            serviceMessenger = service?.let { Messenger(it) }
            sendNow(PlaybackContract.MSG_REGISTER, null)
            // 补发断开期间暂存的命令（过期的丢弃，避免旧意图突然生效）
            val now = SystemClock.elapsedRealtime()
            while (pending.isNotEmpty()) {
                val command = pending.removeFirst()
                if (now - command.sentAtMs <= PENDING_TTL_MS) {
                    sendNow(command.what, command.data)
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            // :music 进程被杀：绑定保留，系统重建服务后会再次回调 onServiceConnected
            serviceMessenger = null
            onDisconnected()
        }
    }

    fun bind() {
        if (bound) return
        val intent = Intent(appContext, MusicPlaybackService::class.java)
        runCatching { appContext.startService(intent) }
        bound = runCatching {
            appContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }.getOrDefault(false)
    }

    /** 解绑只断开连接，不停止服务；是否暂停由调用方决定。 */
    fun unbind() {
        if (!bound) return
        sendNow(PlaybackContract.MSG_UNREGISTER, null)
        runCatching { appContext.unbindService(connection) }
        bound = false
        serviceMessenger = null
        pending.clear()
    }

    val isConnected: Boolean get() = serviceMessenger != null

    fun play(
        queue: List<PlaybackTrack>,
        index: Int,
        positionMs: Long = 0L,
        autoplay: Boolean = true
    ) {
        send(PlaybackContract.MSG_PLAY, Bundle().apply {
            putParcelableArrayList(PlaybackContract.KEY_QUEUE, ArrayList(queue))
            putInt(PlaybackContract.KEY_INDEX, index)
            putLong(PlaybackContract.KEY_POSITION_MS, positionMs)
            putBoolean(PlaybackContract.KEY_AUTOPLAY, autoplay)
        })
    }

    fun pause() = send(PlaybackContract.MSG_PAUSE, null)
    fun resume() = send(PlaybackContract.MSG_RESUME, null)
    fun seekTo(positionMs: Long) = send(
        PlaybackContract.MSG_SEEK,
        Bundle().apply { putLong(PlaybackContract.KEY_POSITION_MS, positionMs) }
    )
    fun next() = send(PlaybackContract.MSG_NEXT, null)
    fun previous() = send(PlaybackContract.MSG_PREVIOUS, null)
    fun stop() = send(PlaybackContract.MSG_STOP, null)
    fun requestState() = send(PlaybackContract.MSG_GET_STATE, null)
    fun setRepeatMode(mode: Int) = send(
        PlaybackContract.MSG_SET_REPEAT,
        Bundle().apply { putInt(PlaybackContract.KEY_REPEAT_MODE, mode) }
    )
    fun setShuffle(enabled: Boolean) = send(
        PlaybackContract.MSG_SET_SHUFFLE,
        Bundle().apply { putBoolean(PlaybackContract.KEY_SHUFFLE, enabled) }
    )

    private fun send(what: Int, data: Bundle?) {
        if (serviceMessenger == null) {
            if (pending.size >= MAX_PENDING) pending.removeFirst()
            pending.addLast(PendingCommand(what, data, SystemClock.elapsedRealtime()))
            return
        }
        sendNow(what, data)
    }

    private fun sendNow(what: Int, data: Bundle?) {
        val target = serviceMessenger ?: return
        val delivered = runCatching {
            target.send(Message.obtain(null, what).apply {
                if (data != null) this.data = data
                replyTo = replyMessenger
            })
        }.isSuccess
        if (!delivered && what != PlaybackContract.MSG_REGISTER &&
            what != PlaybackContract.MSG_UNREGISTER
        ) {
            // 服务进程刚死、绑定还没断开通知：暂存等重连补发
            if (pending.size >= MAX_PENDING) pending.removeFirst()
            pending.addLast(PendingCommand(what, data, SystemClock.elapsedRealtime()))
        }
    }

    companion object {
        private const val TAG = "MusicPlaybackClient"
        private const val MAX_PENDING = 20
        private const val PENDING_TTL_MS = 10_000L
    }
}
