/*
 * Zalith Launcher 2 / XenoLauncher
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Music sources (NetEase / QQ Music / Kugou) are provided by the ported
 * DangoMusic core (https://github.com/Sorihiko/DangoMusic, GPL-3.0,
 * author Sorihiko). Playback here uses AndroidX Media3 ExoPlayer instead
 * of DangoMusic's desktop audio output.
 */

package com.movtery.zalithlauncher.music

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.sorihiko.dango.DangoMusic
import me.sorihiko.dango.lyrics.Lyrics
import me.sorihiko.dango.music.AudioQuality
import me.sorihiko.dango.music.MusicSource
import me.sorihiko.dango.music.MusicSources
import me.sorihiko.dango.music.NeteaseTrack
import me.sorihiko.dango.music.PlaybackQuality
import java.io.File
import kotlin.random.Random

enum class MusicPlayMode { SEQUENCE, SHUFFLE, REPEAT_ONE }

/**
 * 音乐播放器控制器（单例）：ExoPlayer 播放 + 播放队列 + 歌词。
 *
 * 与游戏音频共存：不抢占音频焦点（setHandleAudioFocus(false)），
 * 关闭悬浮窗后继续播放，可通过 Song card 控制；退出游戏进程即停止。
 */
object MusicPlayerController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: ExoPlayer? = null
    private var ticker: Job? = null
    private var loadJob: Job? = null

    var initialized by mutableStateOf(false)
        private set

    /** 当前音源（界面选择） */
    var source by mutableStateOf(MusicSource.NETEASE)

    var queue by mutableStateOf<List<NeteaseTrack>>(emptyList())
        private set
    var queueIndex by mutableIntStateOf(-1)
        private set
    val currentTrack: NeteaseTrack? get() = queue.getOrNull(queueIndex)

    var isPlaying by mutableStateOf(false)
        private set
    var isBuffering by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var playMode by mutableStateOf(MusicPlayMode.SEQUENCE)
        private set
    var lyrics by mutableStateOf<Lyrics?>(null)
        private set
    var errorMessage by mutableStateOf<String?>(null)
    var trialOnly by mutableStateOf(false)
        private set

    /** 连续失败跳过计数，防止整张歌单都播不了时无限跳 */
    private var consecutiveFailures = 0

    fun init(context: Context) {
        if (initialized) return
        val appContext = context.applicationContext
        // 登录凭证只存应用私有目录
        DangoMusic.init(File(appContext.filesDir, "dango_music"))
        val prefs = appContext.getSharedPreferences("dango_music", Context.MODE_PRIVATE)
        source = MusicSource.entries.firstOrNull { it.key == prefs.getString("source", null) }
            ?: MusicSource.NETEASE
        MusicSources.selected = source
        PlaybackQuality.default = AudioQuality.entries.firstOrNull {
            it.name == prefs.getString("quality", null)
        } ?: AudioQuality.HIGH
        playMode = MusicPlayMode.entries.firstOrNull {
            it.name == prefs.getString("play_mode", null)
        } ?: MusicPlayMode.SEQUENCE

        player = ExoPlayer.Builder(appContext)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                // 不抢音频焦点，与游戏声音共存
                false
            )
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(playing: Boolean) {
                        this@MusicPlayerController.isPlaying = playing
                    }

                    override fun onPlaybackStateChanged(state: Int) {
                        this@MusicPlayerController.isBuffering = state == Player.STATE_BUFFERING
                        if (state == Player.STATE_READY) {
                            this@MusicPlayerController.durationMs = duration.coerceAtLeast(0L)
                            consecutiveFailures = 0
                        }
                        if (state == Player.STATE_ENDED) {
                            onTrackEnded()
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        Logger.warning("DangoMusic", "Playback error: ${error.errorCodeName}")
                        onTrackFailed("播放失败，已跳过")
                    }
                })
            }
        initialized = true
        startTicker()
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (true) {
                player?.let {
                    if (it.isPlaying || isBuffering) {
                        positionMs = it.currentPosition.coerceAtLeast(0L)
                        if (it.duration > 0) durationMs = it.duration
                    }
                }
                delay(250)
            }
        }
    }

    fun selectSource(context: Context, newSource: MusicSource) {
        source = newSource
        MusicSources.selected = newSource
        context.applicationContext
            .getSharedPreferences("dango_music", Context.MODE_PRIVATE)
            .edit().putString("source", newSource.key).apply()
    }

    fun selectQuality(context: Context, quality: AudioQuality) {
        PlaybackQuality.default = quality
        PlaybackQuality.override = null
        context.applicationContext
            .getSharedPreferences("dango_music", Context.MODE_PRIVATE)
            .edit().putString("quality", quality.name).apply()
    }

    fun cyclePlayMode(context: Context) {
        playMode = when (playMode) {
            MusicPlayMode.SEQUENCE -> MusicPlayMode.SHUFFLE
            MusicPlayMode.SHUFFLE -> MusicPlayMode.REPEAT_ONE
            MusicPlayMode.REPEAT_ONE -> MusicPlayMode.SEQUENCE
        }
        context.applicationContext
            .getSharedPreferences("dango_music", Context.MODE_PRIVATE)
            .edit().putString("play_mode", playMode.name).apply()
    }

    /** 用一列歌曲替换队列并从 [index] 开始播放 */
    fun playQueue(tracks: List<NeteaseTrack>, index: Int) {
        if (tracks.isEmpty()) return
        queue = tracks
        consecutiveFailures = 0
        playAt(index.coerceIn(0, tracks.lastIndex))
    }

    fun playAt(index: Int) {
        val track = queue.getOrNull(index) ?: return
        queueIndex = index
        loadTrack(track)
    }

    /** 加入队列末尾（队列为空时直接播放） */
    fun addToQueue(track: NeteaseTrack) {
        if (queue.isEmpty()) {
            playQueue(listOf(track), 0)
        } else {
            queue = queue + track
        }
    }

    /** 下一首播放 */
    fun playNext(track: NeteaseTrack) {
        if (queue.isEmpty()) {
            playQueue(listOf(track), 0)
        } else {
            val insertAt = (queueIndex + 1).coerceIn(0, queue.size)
            queue = queue.toMutableList().apply { add(insertAt, track) }
        }
    }

    fun removeFromQueue(index: Int) {
        if (index !in queue.indices) return
        val wasCurrent = index == queueIndex
        queue = queue.toMutableList().apply { removeAt(index) }
        when {
            queue.isEmpty() -> stop()
            wasCurrent -> playAt(index.coerceAtMost(queue.lastIndex))
            index < queueIndex -> queueIndex -= 1
        }
    }

    fun clearQueue() {
        stop()
        queue = emptyList()
        queueIndex = -1
    }

    private fun loadTrack(track: NeteaseTrack) {
        val exoPlayer = player ?: return
        loadJob?.cancel()
        errorMessage = null
        trialOnly = false
        lyrics = null
        positionMs = 0L
        durationMs = track.durationMs
        isBuffering = true
        exoPlayer.stop()
        loadJob = scope.launch {
            val songUrl = withContext(Dispatchers.IO) {
                runCatching { MusicSources.api(track.source).songUrl(track) }
                    .onFailure { Logger.warning("DangoMusic", "songUrl failed: ${it.javaClass.simpleName}") }
                    .getOrNull()
            }
            // 加载期间用户可能已经切歌
            if (currentTrack?.key != track.key) return@launch
            if (songUrl == null || songUrl.url.isBlank()) {
                isBuffering = false
                onTrackFailed("无法获取播放地址（可能需要登录或会员）")
                return@launch
            }
            trialOnly = songUrl.trialOnly
            exoPlayer.setMediaItem(MediaItem.fromUri(songUrl.url))
            exoPlayer.prepare()
            exoPlayer.play()
            // 歌词异步加载，不阻塞播放
            launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching { MusicSources.api(track.source).lyrics(track) }.getOrNull()
                }
                if (currentTrack?.key == track.key) lyrics = loaded
            }
        }
    }

    private fun onTrackFailed(message: String) {
        consecutiveFailures++
        if (consecutiveFailures >= 5 || queue.size <= 1) {
            errorMessage = message
            isPlaying = false
            isBuffering = false
            consecutiveFailures = 0
            return
        }
        errorMessage = message
        next(manual = false)
    }

    private fun onTrackEnded() {
        when (playMode) {
            MusicPlayMode.REPEAT_ONE -> currentTrack?.let { loadTrack(it) }
            else -> next(manual = false)
        }
    }

    fun togglePlayPause() {
        val exoPlayer = player ?: return
        if (currentTrack == null) {
            if (queue.isNotEmpty()) playAt(0)
            return
        }
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_IDLE ||
                exoPlayer.playbackState == Player.STATE_ENDED
            ) {
                currentTrack?.let { loadTrack(it) }
            } else {
                exoPlayer.play()
            }
        }
    }

    fun next(manual: Boolean = true) {
        if (queue.isEmpty()) return
        if (manual) consecutiveFailures = 0
        val nextIndex = when (playMode) {
            MusicPlayMode.SHUFFLE -> {
                if (queue.size == 1) 0
                else {
                    var candidate = Random.nextInt(queue.size)
                    if (candidate == queueIndex) candidate = (candidate + 1) % queue.size
                    candidate
                }
            }
            else -> {
                if (queueIndex >= queue.lastIndex) {
                    if (manual) 0 else {
                        // 顺序播放到队尾自动停止
                        isPlaying = false
                        return
                    }
                } else queueIndex + 1
            }
        }
        playAt(nextIndex)
    }

    fun previous() {
        if (queue.isEmpty()) return
        consecutiveFailures = 0
        // 播放超过 3 秒时先回到本首开头
        if (positionMs > 3000) {
            seekTo(0)
            return
        }
        val prevIndex = if (queueIndex <= 0) queue.lastIndex else queueIndex - 1
        playAt(prevIndex)
    }

    fun seekTo(ms: Long) {
        player?.seekTo(ms.coerceAtLeast(0L))
        positionMs = ms.coerceAtLeast(0L)
    }

    fun stop() {
        loadJob?.cancel()
        player?.stop()
        isPlaying = false
        isBuffering = false
        positionMs = 0L
    }
}
