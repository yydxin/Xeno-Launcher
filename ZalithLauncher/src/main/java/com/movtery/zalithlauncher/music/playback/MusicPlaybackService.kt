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

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.movtery.zalithlauncher.utils.CrashLog
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.random.Random

/**
 * 音乐播放服务，运行在独立的 :music 进程（见 AndroidManifest）。
 *
 * 职责边界：
 * - 只持有 ExoPlayer 和当前曲目的播放状态，内存预算独立于游戏进程，
 *   播放器原生崩溃/被系统杀也只影响本进程，不带崩游戏。
 * - 队列、歌词、音源账号与取址逻辑留在游戏进程的 MusicPlayerController；
 *   客户端解析好播放地址后通过 [PlaybackContract] 发过来。
 * - 当前曲目结束时发 MSG_TRACK_ENDED，由客户端决定下一首（重新取址），
 *   服务不自动切歌，避免两边队列状态不一致。
 * - 播放状态单写落盘到 filesDir/music_playback/state.json（原子替换），
 *   客户端重新绑定时按保存状态恢复；服务不返回 START_STICKY（1.0.14 起），
 *   被系统杀后不再由系统空拉起一个没有客户端、空转 60 秒再自杀的进程。
 *
 * 注意：本进程的 Application 只做最小初始化（见 ZLApplication），
 * 这里不要用 Logger/MMKV/设置等依赖完整初始化的组件，只用 android.util.Log。
 */
class MusicPlaybackService : Service() {

    private lateinit var player: ExoPlayer
    private val handler = Handler(Looper.getMainLooper()) { msg ->
        runCatching { handleMessage(msg) }
            .onFailure { Log.w(TAG, "handleMessage failed: ${it.javaClass.simpleName}") }
        true
    }
    private val messenger = Messenger(handler)
    private val clients = mutableSetOf<Messenger>()

    /** 客户端（游戏进程）死亡监听：游戏崩溃/被杀后自动暂停，不让音乐无控制地继续播 */
    private val clientDeathRecipients = mutableMapOf<Messenger, IBinder.DeathRecipient>()

    private var queue: List<PlaybackTrack> = emptyList()
    private var currentIndex: Int = -1
    private var repeatMode: Int = PlaybackContract.REPEAT_OFF
    private var shuffle: Boolean = false
    private var restored: Boolean = false
    private var wasPlaying: Boolean = false

    /** 恢复后尚未 prepare：先不拉流，等 resume 再装载，避免只绑定看状态也耗流量 */
    private var pendingPrepare: Boolean = false
    private var restoredPositionMs: Long = 0L
    private var tickCount: Int = 0

    /** 自释放只允许执行一次（1 分钟内可能同时收到 trim/low memory 等多个触发） */
    private var releasing = false

    /**
     * 暂停满 1 分钟自释放：保存状态、通知客户端解绑后杀掉本进程，
     * 不让 :music 在不播放时一直占内存（约 35MB PSS）。
     * 下次用户点播放时客户端重新 start+bind，进程重建并按保存状态恢复。
     */
    private val idleShutdown = Runnable {
        if (::player.isInitialized && (player.isPlaying ||
                (player.playWhenReady && isBuffering()))
        ) {
            scheduleIdleShutdown()
        } else {
            shutdownIdle()
        }
    }

    private fun scheduleIdleShutdown() {
        handler.removeCallbacks(idleShutdown)
        handler.postDelayed(idleShutdown, IDLE_SHUTDOWN_MS)
    }

    private fun cancelIdleShutdown() {
        handler.removeCallbacks(idleShutdown)
    }

    private fun shutdownIdle() {
        if (releasing) return
        releasing = true
        Log.i(TAG, "idle 60s, releasing music process")
        runCatching { CrashLog.breadcrumb("music idle: self-release :music process") }
        runCatching { player.pause() }
        wasPlaying = false
        saveState()
        broadcastEvent(PlaybackContract.MSG_IDLE_SHUTDOWN)
        stopForegroundInternal()
        handler.removeCallbacks(ticker)
        handler.removeCallbacks(idleShutdown)
        // 给广播和客户端解绑留一点时间，再停服务并杀进程清内存；
        // 先 stopSelf（且 onStartCommand 已改为 START_NOT_STICKY）避免系统把进程重新拉起
        handler.postDelayed({
            runCatching { if (::player.isInitialized) player.release() }
            stopSelf()
            Process.killProcess(Process.myPid())
        }, 500L)
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (::player.isInitialized && (player.isPlaying || isBuffering())) {
                broadcastState(includeQueue = false)
                if (++tickCount % 5 == 0) saveState()
            }
            handler.postDelayed(this, 2000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                // 不抢音频焦点，与游戏声音共存
                false
            )
            .setLoadControl(
                // 独立内存预算：限制缓冲时长，避免播放进程内存无限膨胀
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(10_000, 20_000, 2_000, 4_000)
                    .setTargetBufferBytes(6 * 1024 * 1024)
                    .build()
            )
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    cancelIdleShutdown()
                    startForegroundInternal()
                } else {
                    stopForegroundInternal()
                    scheduleIdleShutdown()
                }
                saveState()
                broadcastState(includeQueue = false)
            }

            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_BUFFERING -> {
                        if (player.playWhenReady) startForegroundInternal()
                    }
                    Player.STATE_ENDED -> {
                        stopForegroundInternal()
                        scheduleIdleShutdown()
                        saveState()
                        broadcastState(includeQueue = false)
                        broadcastEvent(PlaybackContract.MSG_TRACK_ENDED)
                    }
                }
                broadcastState(includeQueue = false)
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.w(TAG, "playback error: ${error.errorCodeName}")
                stopForegroundInternal()
                scheduleIdleShutdown()
                saveState()
                broadcastState(includeQueue = false)
                broadcastEvent(
                    PlaybackContract.MSG_ERROR,
                    Bundle().apply {
                        putString(PlaybackContract.KEY_ERROR_MESSAGE, "播放失败")
                    }
                )
            }
        })
        loadState()
        handler.post(ticker)
        // 启动后若一直不播放，1 分钟后自释放，不驻留占内存
        scheduleIdleShutdown()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                player.pause()
                saveState()
                broadcastState(includeQueue = false)
                scheduleIdleShutdown()
            }
            ACTION_RESUME -> resume()
            ACTION_STOP -> {
                player.stop()
                pendingPrepare = queue.isNotEmpty()
                restoredPositionMs = 0L
                wasPlaying = false
                stopForegroundInternal()
                saveState()
                broadcastState(includeQueue = false)
                scheduleIdleShutdown()
            }
            null -> {
                // 系统用 null intent 重建服务（历史遗留路径）：不自动续播（默认关），等用户点播放
                if (restored && wasPlaying) {
                    wasPlaying = false
                    saveState()
                    scheduleIdleShutdown()
                }
            }
        }
        // 不返回 START_STICKY：客户端用 startService + bindService 管理生命周期，
        // 被系统杀掉/自释放后不需要系统空拉起一个没有客户端的服务进程（会空转 60 秒再自杀）
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    /**
     * 系统内存吃紧时优先牺牲音乐进程保游戏：没在播放就立刻自释放清内存，
     * 不等 1 分钟；正在播放不动（保证能播），状态已落盘可恢复。
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW &&
            ::player.isInitialized && !player.isPlaying &&
            !(player.playWhenReady && isBuffering())
        ) {
            Log.i(TAG, "trim memory level=$level, releasing idle music process")
            shutdownIdle()
        }
    }

    override fun onDestroy() {
        saveState()
        handler.removeCallbacks(ticker)
        if (::player.isInitialized) player.release()
        super.onDestroy()
    }

    private fun isBuffering(): Boolean =
        ::player.isInitialized && player.playbackState == Player.STATE_BUFFERING

    private fun handleMessage(msg: Message) {
        val data = msg.data ?: Bundle()
        data.classLoader = PlaybackTrack::class.java.classLoader
        when (msg.what) {
            PlaybackContract.MSG_REGISTER -> {
                msg.replyTo?.let { client ->
                    clients.add(client)
                    if (!clientDeathRecipients.containsKey(client)) {
                        val recipient = IBinder.DeathRecipient {
                            handler.post { onClientDied(client) }
                        }
                        runCatching { client.binder.linkToDeath(recipient, 0) }
                            .onSuccess { clientDeathRecipients[client] = recipient }
                    }
                }
                sendState(msg.replyTo, includeQueue = true)
            }
            PlaybackContract.MSG_UNREGISTER -> msg.replyTo?.let { client ->
                clients.remove(client)
                clientDeathRecipients.remove(client)?.let { recipient ->
                    runCatching { client.binder.unlinkToDeath(recipient, 0) }
                }
            }
            PlaybackContract.MSG_PLAY -> {
                val newQueue = PlaybackContract.readQueue(data)?.toList().orEmpty()
                if (newQueue.isNotEmpty()) {
                    queue = newQueue
                    currentIndex = data.getInt(PlaybackContract.KEY_INDEX, 0)
                        .coerceIn(0, queue.lastIndex)
                    restored = false
                    prepareCurrent(
                        autoplay = data.getBoolean(PlaybackContract.KEY_AUTOPLAY, true),
                        positionMs = data.getLong(PlaybackContract.KEY_POSITION_MS, 0L)
                    )
                }
            }
            PlaybackContract.MSG_PAUSE -> {
                player.pause()
                scheduleIdleShutdown()
                saveState()
                broadcastState(includeQueue = false)
            }
            PlaybackContract.MSG_RESUME -> resume()
            PlaybackContract.MSG_SEEK -> {
                val target = data.getLong(PlaybackContract.KEY_POSITION_MS, 0L)
                    .coerceAtLeast(0L)
                if (pendingPrepare) {
                    restoredPositionMs = target
                } else {
                    player.seekTo(target)
                }
                saveState()
                broadcastState(includeQueue = false)
            }
            PlaybackContract.MSG_NEXT -> next(auto = false)
            PlaybackContract.MSG_PREVIOUS -> previous()
            PlaybackContract.MSG_STOP -> {
                player.stop()
                scheduleIdleShutdown()
                pendingPrepare = queue.isNotEmpty()
                restoredPositionMs = 0L
                wasPlaying = false
                stopForegroundInternal()
                saveState()
                broadcastState(includeQueue = false)
            }
            PlaybackContract.MSG_GET_STATE -> sendState(msg.replyTo, includeQueue = true)
            PlaybackContract.MSG_SET_REPEAT -> {
                repeatMode = data.getInt(
                    PlaybackContract.KEY_REPEAT_MODE, PlaybackContract.REPEAT_OFF
                )
                saveState()
                broadcastState(includeQueue = false)
            }
            PlaybackContract.MSG_SET_SHUFFLE -> {
                shuffle = data.getBoolean(PlaybackContract.KEY_SHUFFLE, false)
                saveState()
                broadcastState(includeQueue = false)
            }
        }
    }

    /**
     * 游戏进程死亡（崩溃/被系统杀）：立刻暂停并保存进度，1 分钟后释放进程。
     * 修「闪退后音乐还在播、必须重进播放器才能暂停」。
     */
    private fun onClientDied(client: Messenger) {
        clients.remove(client)
        clientDeathRecipients.remove(client)
        Log.i(TAG, "game process died, pausing music")
        if (::player.isInitialized && (player.isPlaying || player.playWhenReady)) {
            player.pause()
        }
        wasPlaying = false
        saveState()
        stopForegroundInternal()
        scheduleIdleShutdown()
    }

    private fun resume() {
        if (queue.isEmpty() || currentIndex !in queue.indices) return
        if (pendingPrepare) {
            prepareCurrent(autoplay = true, positionMs = restoredPositionMs)
        } else {
            player.play()
        }
    }

    private fun next(auto: Boolean) {
        if (queue.isEmpty()) return
        if (auto && repeatMode == PlaybackContract.REPEAT_ONE) {
            player.seekTo(0L)
            player.play()
            return
        }
        val target = when {
            shuffle && queue.size > 1 -> {
                var candidate = Random.nextInt(queue.size)
                while (candidate == currentIndex) candidate = Random.nextInt(queue.size)
                candidate
            }
            currentIndex < queue.lastIndex -> currentIndex + 1
            auto && repeatMode == PlaybackContract.REPEAT_OFF -> {
                player.pause()
                saveState()
                broadcastState(includeQueue = false)
                return
            }
            else -> 0
        }
        currentIndex = target
        prepareCurrent(autoplay = true, positionMs = 0L)
    }

    private fun previous() {
        if (queue.isEmpty()) return
        if (!pendingPrepare && player.currentPosition > 3000L) {
            player.seekTo(0L)
            broadcastState(includeQueue = false)
            return
        }
        currentIndex = if (currentIndex > 0) currentIndex - 1 else queue.lastIndex
        prepareCurrent(autoplay = true, positionMs = 0L)
    }

    private fun prepareCurrent(autoplay: Boolean, positionMs: Long) {
        val track = queue.getOrNull(currentIndex) ?: return
        if (track.uri.isBlank()) {
            broadcastEvent(
                PlaybackContract.MSG_ERROR,
                Bundle().apply {
                    putString(PlaybackContract.KEY_ERROR_MESSAGE, "播放地址为空")
                }
            )
            return
        }
        val httpFactory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(parseHeaders(track.headersJson))
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)
        val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(track.uri))
        // 一次性 setMediaSource 替换，不先 stop，避免反复重建解码器
        player.setMediaSource(mediaSource)
        player.prepare()
        if (positionMs > 0L) player.seekTo(positionMs)
        player.playWhenReady = autoplay
        if (autoplay) cancelIdleShutdown() else scheduleIdleShutdown()
        pendingPrepare = false
        restoredPositionMs = positionMs
        if (autoplay) startForegroundInternal()
        saveState()
        broadcastState(includeQueue = true)
    }

    private fun parseHeaders(json: String): Map<String, String> {
        if (json.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            buildMap {
                obj.keys().forEach { key -> put(key, obj.optString(key)) }
            }
        }.getOrDefault(emptyMap())
    }

    private fun snapshotBundle(includeQueue: Boolean): Bundle {
        val track = queue.getOrNull(currentIndex)
        return Bundle().apply {
            if (includeQueue) {
                putParcelableArrayList(PlaybackContract.KEY_QUEUE, ArrayList(queue))
            }
            putInt(PlaybackContract.KEY_INDEX, currentIndex)
            putString(PlaybackContract.KEY_TRACK_ID, track?.id)
            putString(PlaybackContract.KEY_TITLE, track?.title)
            putString(PlaybackContract.KEY_ARTIST, track?.artist)
            putLong(
                PlaybackContract.KEY_POSITION_MS,
                if (pendingPrepare) restoredPositionMs
                else player.currentPosition.coerceAtLeast(0L)
            )
            putLong(
                PlaybackContract.KEY_DURATION_MS,
                if (pendingPrepare) track?.durationMs ?: 0L
                else player.duration.coerceAtLeast(0L)
            )
            putBoolean(PlaybackContract.KEY_IS_PLAYING, player.isPlaying)
            putBoolean(PlaybackContract.KEY_IS_BUFFERING, isBuffering())
            putBoolean(PlaybackContract.KEY_WAS_PLAYING, wasPlaying)
            putBoolean(PlaybackContract.KEY_RESTORED, restored)
            putInt(PlaybackContract.KEY_REPEAT_MODE, repeatMode)
            putBoolean(PlaybackContract.KEY_SHUFFLE, shuffle)
        }
    }

    private fun sendState(target: Messenger?, includeQueue: Boolean) {
        target ?: return
        runCatching {
            target.send(
                Message.obtain(null, PlaybackContract.MSG_STATE_CHANGED).apply {
                    data = snapshotBundle(includeQueue)
                }
            )
        }.onFailure { clients.remove(target) }
    }

    private fun broadcastState(includeQueue: Boolean) {
        clients.toList().forEach { sendState(it, includeQueue) }
    }

    private fun broadcastEvent(what: Int, extra: Bundle? = null) {
        val track = queue.getOrNull(currentIndex)
        clients.toList().forEach { client ->
            runCatching {
                client.send(
                    Message.obtain(null, what).apply {
                        data = (extra ?: Bundle()).apply {
                            putString(PlaybackContract.KEY_TRACK_ID, track?.id)
                            putInt(PlaybackContract.KEY_INDEX, currentIndex)
                        }
                    }
                )
            }.onFailure { clients.remove(client) }
        }
    }

    // ---- 状态持久化（单写者：只有本服务写这个文件） ----

    private fun stateFile(): File =
        File(File(filesDir, "music_playback").apply { mkdirs() }, "state.json")

    private fun saveState() {
        runCatching {
            val playing = player.isPlaying || player.playWhenReady
            val json = JSONObject().apply {
                put("index", currentIndex)
                put(
                    "positionMs",
                    if (pendingPrepare) restoredPositionMs
                    else player.currentPosition.coerceAtLeast(0L)
                )
                put("wasPlaying", playing)
                put("repeatMode", repeatMode)
                put("shuffle", shuffle)
                put("queue", JSONArray().apply {
                    queue.forEach { item ->
                        put(JSONObject().apply {
                            put("id", item.id)
                            put("uri", item.uri)
                            put("title", item.title)
                            put("artist", item.artist)
                            put("durationMs", item.durationMs)
                            put("headersJson", item.headersJson)
                        })
                    }
                })
            }
            val file = stateFile()
            val tmp = File(file.parentFile, "state.json.tmp")
            tmp.writeText(json.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(json.toString(), Charsets.UTF_8)
                tmp.delete()
            }
            wasPlaying = playing
        }
    }

    private fun loadState() {
        runCatching {
            val file = stateFile()
            if (!file.isFile) return
            val json = JSONObject(file.readText(Charsets.UTF_8))
            val array = json.optJSONArray("queue") ?: return
            val loaded = buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    add(
                        PlaybackTrack(
                            id = item.optString("id"),
                            uri = item.optString("uri"),
                            title = item.optString("title"),
                            artist = item.optString("artist"),
                            durationMs = item.optLong("durationMs"),
                            headersJson = item.optString("headersJson")
                        )
                    )
                }
            }
            if (loaded.isEmpty()) return
            queue = loaded
            currentIndex = json.optInt("index", 0).coerceIn(0, queue.lastIndex)
            restoredPositionMs = json.optLong("positionMs", 0L).coerceAtLeast(0L)
            wasPlaying = json.optBoolean("wasPlaying", false)
            repeatMode = json.optInt("repeatMode", PlaybackContract.REPEAT_OFF)
            shuffle = json.optBoolean("shuffle", false)
            restored = true
            pendingPrepare = true
        }
    }

    // ---- 前台服务通知 ----

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "音乐播放", NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun startForegroundInternal() {
        val track = queue.getOrNull(currentIndex)
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this, 0, it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        fun actionIntent(action: String, requestCode: Int): PendingIntent =
            PendingIntent.getService(
                this, requestCode,
                Intent(this, MusicPlaybackService::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(track?.title ?: "XenoLauncher 音乐")
            .setContentText(track?.artist ?: "")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            // 通知栏直接暂停/停止，不用重进游戏播放器界面
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_pause, "暂停",
                    actionIntent(ACTION_PAUSE, 1)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_close_clear_cancel, "停止",
                    actionIntent(ACTION_STOP, 2)
                ).build()
            )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // 媒体播放通知需要立即显示，不要被系统延迟到 10 秒后
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        val notification = builder.build()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure {
            Log.w(TAG, "startForeground failed: ${it.javaClass.simpleName}: ${it.message}")
        }
    }

    private fun stopForegroundInternal() {
        // REMOVE：暂停/停止后不再残留一条无法操作的旧通知；之前用 DETACH 会留一条僵尸通知
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
    }

    companion object {
        private const val TAG = "MusicPlaybackService"
        private const val CHANNEL_ID = "music_playback"
        private const val NOTIFICATION_ID = 2001
        private const val IDLE_SHUTDOWN_MS = 60_000L
        private const val ACTION_PAUSE = "com.movtery.zalithlauncher.music.PAUSE"
        private const val ACTION_RESUME = "com.movtery.zalithlauncher.music.RESUME"
        private const val ACTION_STOP = "com.movtery.zalithlauncher.music.STOP"
    }
}
