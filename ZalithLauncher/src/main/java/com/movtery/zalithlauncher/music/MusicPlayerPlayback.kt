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
 * author Sorihiko).
 */

package com.movtery.zalithlauncher.music

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.music.playback.PlaybackTrack
import com.movtery.zalithlauncher.utils.CrashLog
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.sorihiko.dango.DangoMusic
import me.sorihiko.dango.music.AudioQuality
import me.sorihiko.dango.music.MusicSource
import me.sorihiko.dango.music.MusicSources
import me.sorihiko.dango.music.NeteaseTrack
import me.sorihiko.dango.music.PlaybackQuality
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/** 用一列歌曲替换队列并从 [index] 开始播放 */
fun MusicPlayerController.playQueue(tracks: List<NeteaseTrack>, index: Int) {
    CrashLog.breadcrumb("play queue size=${tracks.size} index=$index source=${tracks.getOrNull(index)?.source?.key}")
    if (tracks.isEmpty()) return
    awaitingFirstSnapshot = false
    snapshotFallbackJob?.cancel()
    queue = tracks
    consecutiveFailures = 0
    playAt(index.coerceIn(0, tracks.lastIndex))
}

fun MusicPlayerController.playAt(index: Int) {
    val track = queue.getOrNull(index) ?: return
    if (index == queueIndex && currentTrack != null) {
        // 点正在播/正在加载的同一首：不重复加载
        if (isPlaying || loadJob?.isActive == true) return
        if (mediaReady && !isAtTrackEnd()) {
            wantPlay = true
            ensureServiceBound()
            inactiveRetryNotBeforeMs = SystemClock.elapsedRealtime() + 2000L
            client?.resume()
            return
        }
    }
    queueIndex = index
    loadTrack(track)
}

/** 加入队列末尾（队列为空时直接播放） */
fun MusicPlayerController.addToQueue(track: NeteaseTrack) {
    if (queue.isEmpty()) {
        playQueue(listOf(track), 0)
    } else {
        queue = queue + track
    }
}

/** 下一首播放 */
fun MusicPlayerController.playNext(track: NeteaseTrack) {
    if (queue.isEmpty()) {
        playQueue(listOf(track), 0)
    } else {
        val insertAt = (queueIndex + 1).coerceIn(0, queue.size)
        queue = queue.toMutableList().apply { add(insertAt, track) }
    }
}

fun MusicPlayerController.removeFromQueue(index: Int) {
    if (index !in queue.indices) return
    val wasCurrent = index == queueIndex
    queue = queue.toMutableList().apply { removeAt(index) }
    when {
        queue.isEmpty() -> stop()
        wasCurrent -> {
            // 当前歌被移出：强制加载顶替上来的歌（playAt 会把同下标误判为同一首）
            queueIndex = -1
            playAt(index.coerceAtMost(queue.lastIndex))
        }
        index < queueIndex -> queueIndex -= 1
    }
}

fun MusicPlayerController.clearQueue() {
    stop()
    queue = emptyList()
    queueIndex = -1
}

/**
 * 取址在本进程（音源账号逻辑不跨进程），拿到直链+请求头后发给 :music 服务播放。
 */
internal fun MusicPlayerController.loadTrack(track: NeteaseTrack, resumePositionMs: Long = 0L, autoPlay: Boolean = true) {
    CrashLog.breadcrumb("load track source=${track.source.key}")
    runCatching { savePlaybackState() }
    val playbackClient = client ?: return
    ensureServiceBound()
    val gen = ++generation
    loadJob?.cancel()
    lyricsJob?.cancel()
    errorMessage = null
    trialOnly = false
    lyrics = null
    setAnchor(resumePositionMs)
    durationMs = track.durationMs
    isBuffering = true
    mediaReady = false
    adoptedServiceTrack = false
    expectedTrackKey = track.key
    pendingSeekMs = resumePositionMs.takeIf { it > 3000 }
    wantPlay = autoPlay
    // 先暂停服务里的上一首，等新地址拿到后一次性替换
    runCatching { playbackClient.pause() }
    loadJob = scope.launch {
        val songUrl = withContext(Dispatchers.IO) {
            runCatching { MusicSources.api(track.source).songUrl(track) }
                .onFailure { Logger.warning("DangoMusic", "songUrl failed: ${it.javaClass.simpleName}") }
                .getOrNull()
        }
        // 加载期间用户已经切歌/清空队列：旧结果丢弃
        if (gen != generation) return@launch
        if (songUrl == null || songUrl.url.isBlank()) {
            isBuffering = false
            onTrackFailed("无法获取播放地址（可能需要登录或会员）")
            return@launch
        }
        trialOnly = songUrl.trialOnly
        val startPosition = pendingSeekMs ?: resumePositionMs
        pendingSeekMs = null
        playbackClient.play(
            queue = listOf(
                PlaybackTrack(
                    id = track.key,
                    uri = songUrl.url,
                    title = track.name,
                    artist = track.artists.joinToString(" / "),
                    durationMs = track.durationMs,
                    headersJson = if (songUrl.headers.isEmpty()) {
                        ""
                    } else {
                        JSONObject(songUrl.headers).toString()
                    }
                )
            ),
            index = 0,
            positionMs = startPosition,
            autoplay = wantPlay
        )
        mediaReady = true
        setAnchor(startPosition)
        loadLyrics(track, gen)
    }
}

internal fun MusicPlayerController.loadLyrics(track: NeteaseTrack, gen: Int) {
    if (!lyricsVisible) return
    lyricsJob?.cancel()
    lyricsJob = scope.launch {
        val loaded = withContext(Dispatchers.IO) {
            runCatching { MusicSources.api(track.source).lyrics(track) }.getOrNull()
        }
        if (gen == generation) lyrics = loaded
    }
}

internal fun MusicPlayerController.onTrackFailed(message: String) {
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

internal fun MusicPlayerController.onTrackEnded() {
    when (playMode) {
        MusicPlayMode.REPEAT_ONE -> {
            if (mediaReady) {
                setAnchor(0L)
                client?.seekTo(0L)
                client?.resume()
            } else {
                currentTrack?.let { loadTrack(it) }
            }
        }
        else -> next(manual = false)
    }
}

fun MusicPlayerController.togglePlayPause() {
    CrashLog.breadcrumb("toggle play/pause playing=$isPlaying")
    val playbackClient = client ?: return
    if (currentTrack == null) {
        if (queue.isNotEmpty()) playAt(0)
        return
    }
    if (loadJob?.isActive == true) {
        // 还在取播放地址：只记意图，加载完成后生效
        wantPlay = !wantPlay
        return
    }
    runCatching {
        if (isPlaying) {
            wantPlay = false
            if (serviceBound) playbackClient.pause()
            isPlaying = false
            setAnchor(positionMs)
            runCatching { savePlaybackState() }
        } else {
            wantPlay = true
            if (mediaReady && !isAtTrackEnd()) {
                ensureServiceBound()
                inactiveRetryNotBeforeMs = SystemClock.elapsedRealtime() + 2000L
                playbackClient.resume()
            } else {
                // 未装载或已播完：重新取址加载（播完时从头开始）
                val resumeAt = if (isAtTrackEnd()) 0L else positionMs
                currentTrack?.let { loadTrack(it, resumePositionMs = resumeAt) }
            }
        }
    }
}

fun MusicPlayerController.next(manual: Boolean = true) {
    CrashLog.breadcrumb("next manual=$manual")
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
                    isBuffering = false
                    if (serviceBound) client?.pause()
                    return
                }
            } else queueIndex + 1
        }
    }
    // 自动切歌时 playAt 的同下标保护不能挡住队尾回绕等情况
    if (nextIndex == queueIndex) {
        queueIndex = -1
    }
    playAt(nextIndex)
}

fun MusicPlayerController.previous() {
    CrashLog.breadcrumb("previous")
    if (queue.isEmpty()) return
    consecutiveFailures = 0
    // 播放超过 3 秒时先回到本首开头
    if (positionMs > 3000) {
        seekTo(0)
        return
    }
    val prevIndex = if (queueIndex <= 0) queue.lastIndex else queueIndex - 1
    if (prevIndex == queueIndex) queueIndex = -1
    playAt(prevIndex)
}

fun MusicPlayerController.seekTo(ms: Long) {
    CrashLog.breadcrumb("seek to ${ms}ms")
    if (currentTrack == null) return
    var target = ms.coerceAtLeast(0L)
    if (durationMs > 1000) target = target.coerceAtMost(durationMs - 300)
    setAnchor(target)
    if (!mediaReady || loadJob?.isActive == true) {
        // 还没发给服务（切歌取址中拖动）：先记下，发送时作为起始位置
        pendingSeekMs = target
        return
    }
    if (serviceBound) runCatching { client?.seekTo(target) }
    runCatching { savePlaybackState() }
}

// ---- 播放记忆（全局保存，不按存档/版本隔离） ----

internal fun MusicPlayerController.stateFile(): File? = appContextRef?.let {
    File(File(it.filesDir, "dango_music"), "playback_state.json")
}

/** 保存音源/队列/当前歌/进度/播放状态/模式。坏数据防护在恢复侧。 */
fun MusicPlayerController.savePlaybackState() {
    val file = stateFile() ?: return
    if (queue.isEmpty() || queueIndex !in queue.indices) return
    val json = JSONObject().apply {
        put("version", 1)
        put("source", source.key)
        put("index", queueIndex)
        put("positionMs", positionMs.coerceAtLeast(0L))
        put("wasPlaying", isPlaying || wantPlay)
        put("playMode", playMode.name)
        put("quality", PlaybackQuality.default.name)
        put("savedAt", System.currentTimeMillis())
        put("queue", JSONArray().apply {
            queue.take(500).forEach { track ->
                put(JSONObject().apply {
                    put("id", track.id)
                    put("name", track.name.take(300))
                    put("artists", JSONArray(track.artists.take(20)))
                    put("artistIds", JSONArray(track.artistIds.take(20)))
                    put("durationMs", track.durationMs)
                    put("coverUrl", track.coverUrl.take(1000))
                    put("source", track.source.key)
                    put("nativeId", track.nativeId.take(300))
                    put("mediaId", track.mediaId.take(300))
                    put("albumId", track.albumId.take(300))
                    put("albumName", track.albumName.take(300))
                    put("albumAudioId", track.albumAudioId.take(300))
                    put("cloud", track.cloud)
                    put("cloudId", track.cloudId)
                    put("sourceSongId", track.sourceSongId)
                })
            }
        })
    }
    runCatching {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "playback_state.json.tmp")
        tmp.writeText(json.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(json.toString())
            tmp.delete()
        }
    }
}

/**
 * 恢复上次队列与当前歌。先只恢复队列状态，等服务首个快照对账：
 * 服务里正是这首就直接接回，否则重新取址（旧链接可能过期）。
 * 快照迟迟不来（服务异常）时超时兜底重新取址。坏数据直接放弃不崩。
 */
internal fun MusicPlayerController.restorePlaybackState() {
    if (queue.isNotEmpty()) return
    val file = stateFile() ?: return
    if (!file.isFile || file.length() > 2_000_000) return
    val json = JSONObject(file.readText())
    val array = json.optJSONArray("queue") ?: return
    val tracks = mutableListOf<NeteaseTrack>()
    for (i in 0 until minOf(array.length(), 500)) {
        val o = array.optJSONObject(i) ?: continue
        val trackSource = MusicSource.entries.firstOrNull {
            it.key == o.optString("source")
        } ?: continue
        val name = o.optString("name").take(300)
        val nativeId = o.optString("nativeId").take(300)
        if (name.isBlank() || nativeId.isBlank()) continue
        fun stringList(key: String): List<String> {
            val arr = o.optJSONArray(key) ?: return emptyList()
            return (0 until minOf(arr.length(), 20)).mapNotNull {
                arr.optString(it).takeIf { v -> v.isNotBlank() }?.take(300)
            }
        }
        tracks += NeteaseTrack(
            id = o.optLong("id"),
            name = name,
            artists = stringList("artists"),
            durationMs = o.optLong("durationMs").coerceIn(0L, 7_200_000L),
            coverUrl = o.optString("coverUrl").take(1000),
            source = trackSource,
            nativeId = nativeId,
            mediaId = o.optString("mediaId").ifBlank { nativeId }.take(300),
            albumId = o.optString("albumId").take(300)
        ).apply {
            artistIds = stringList("artistIds")
            albumName = o.optString("albumName").take(300)
            albumAudioId = o.optString("albumAudioId").take(300)
            cloud = o.optBoolean("cloud")
            cloudId = o.optLong("cloudId")
            sourceSongId = o.optLong("sourceSongId")
        }
    }
    if (tracks.isEmpty()) return
    val index = json.optInt("index", 0).coerceIn(0, tracks.lastIndex)
    val position = json.optLong("positionMs").coerceIn(0L, 7_200_000L)
    val wasPlaying = json.optBoolean("wasPlaying", false)
    MusicPlayMode.entries.firstOrNull { it.name == json.optString("playMode") }
        ?.let { playMode = it }
    AudioQuality.entries.firstOrNull { it.name == json.optString("quality") }
        ?.let { PlaybackQuality.default = it }
    queue = tracks
    queueIndex = index
    durationMs = tracks[index].durationMs
    setAnchor(position)
    // 默认关：只恢复队列和进度，不自动播放、不启动音乐进程；
    // 用户点播放后从保存进度续播
    wantPlay = false
    isPlaying = false
    isBuffering = false
    mediaReady = false
    pendingRestorePositionMs = position
    pendingRestoreWasPlaying = false
    awaitingFirstSnapshot = false
    CrashLog.breadcrumb(
        "restore playback queue=${tracks.size} index=$index wasPlaying=$wasPlaying (default paused)"
    )
}

fun MusicPlayerController.stop() {
    generation++
    loadJob?.cancel()
    lyricsJob?.cancel()
    snapshotFallbackJob?.cancel()
    awaitingFirstSnapshot = false
    mediaReady = false
    expectedTrackKey = null
    pendingSeekMs = null
    if (serviceBound) runCatching { client?.stop() }
    isPlaying = false
    isBuffering = false
    setAnchor(0L)
}
