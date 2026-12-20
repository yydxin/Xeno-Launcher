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
import android.content.SharedPreferences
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
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.movtery.zalithlauncher.utils.CrashLog
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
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
import me.sorihiko.dango.music.ExtraSourcePrefs
import me.sorihiko.dango.music.FoliaSources
import me.sorihiko.dango.music.MusicSource
import me.sorihiko.dango.music.MusicSources
import me.sorihiko.dango.music.NeteaseTrack
import me.sorihiko.dango.music.PlaybackQuality
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

enum class MusicPlayMode { SEQUENCE, SHUFFLE, REPEAT_ONE }

/**
 * 音乐播放器控制器（单例）：ExoPlayer 播放 + 播放队列 + 歌词。
 *
 * 与游戏音频共存：不抢占音频焦点（setHandleAudioFocus(false)），
 * 关闭悬浮窗后继续播放，可通过 Song card 控制；退出游戏进程即停止。
 */
object MusicPlayerController {
    // 播放器协程异常兜底：任何未捕获异常只记日志+提示，不崩进程
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, error ->
            if (error !is CancellationException) {
                CrashLog.breadcrumb("player coroutine error: ${error.javaClass.simpleName}")
                CrashLog.recordCrash(Thread.currentThread(), error, fatal = false)
                Logger.warning("DangoMusic", "Player coroutine error: ${error.javaClass.simpleName}")
                runCatching { errorMessage = "播放器出错，已自动恢复" }
            }
        }
    )
    private var player: ExoPlayer? = null
    private var ticker: Job? = null
    private var loadJob: Job? = null
    private var lyricsJob: Job? = null

    /**
     * 切歌代次：每次 loadTrack 自增。异步取播放地址/歌词回来时只认最新代次，
     * 快速连点、切歌、拖动进度时旧请求的结果直接丢弃，避免旧协程操作播放器。
     */
    private var generation = 0

    /** 当前代次的媒体是否已经 setMediaItem+prepare（seek 只能在这之后直接执行） */
    private var mediaReady = false

    /** 加载期间用户拖动进度条的目标位置，媒体就绪后应用 */
    private var pendingSeekMs: Long? = null

    /** 加载期间用户是否想暂停（加载完成后按这个意图决定 playWhenReady） */
    private var wantPlay = true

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

    /** 灵动岛悬浮窗是否显示（播放器设置里可关，持久化；关闭后后台继续播放） */
    var islandEnabled by mutableStateOf(true)
        private set

    /** 灵动岛是否显示歌词行（播放器设置里可关，持久化） */
    var islandLyricsEnabled by mutableStateOf(true)
        private set

    /** 连续失败跳过计数，防止整张歌单都播不了时无限跳 */
    private var consecutiveFailures = 0

    private val initLock = Any()
    @Volatile private var appContextRef: Context? = null
    @Volatile private var lastSaveMs = 0L
    @Volatile private var crashGuardInstalled = false

    /**
     * 全局兜底：音乐模块后台线程（登录/续期/取址等）的未捕获异常
     * 只记录并提示，不杀整个游戏进程；其他线程照常走系统默认处理。
     * 主线程异常无法靠此恢复，靠各入口的 runCatching 防御。
     */
    private fun installCrashGuard() {
        if (crashGuardInstalled) return
        crashGuardInstalled = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            val isMusicThread = thread.name.startsWith("Dango") ||
                error.stackTrace.any {
                    it.className.startsWith("me.sorihiko.dango") ||
                        it.className.startsWith("com.movtery.zalithlauncher.music")
                }
            if (isMusicThread && thread != android.os.Looper.getMainLooper().thread) {
                CrashLog.breadcrumb("background music error swallowed: ${error.javaClass.simpleName}")
                CrashLog.recordCrash(thread, error, fatal = false)
                Logger.warning(
                    "DangoMusic",
                    "Background music thread error swallowed: ${error.javaClass.simpleName}"
                )
                runCatching { errorMessage = "音乐播放器出错，已自动恢复" }
            } else {
                previous?.uncaughtException(thread, error)
            }
        }
    }

    // 坏数据自愈：prefs 里存的类型与读取类型不一致时删掉坏 key 用默认值，
    // 避免每次重启首次打开必崩且永远自愈不了
    private fun SharedPreferences.safeString(key: String): String? =
        try {
            getString(key, null)
        } catch (e: ClassCastException) {
            runCatching { edit().remove(key).apply() }
            null
        }

    private fun SharedPreferences.safeBoolean(key: String, default: Boolean): Boolean =
        try {
            getBoolean(key, default)
        } catch (e: ClassCastException) {
            runCatching { edit().remove(key).apply() }
            default
        }

    /**
     * 初始化播放器。任何异常（坏持久化数据、ExoPlayer 构建失败、类加载失败等）
     * 只记日志+提示并回滚，绝不穿透崩掉整个游戏进程；返回是否初始化成功。
     * 这条路径只在进程重启后首次打开时执行，是“重启后点开闪退”的高危点。
     */
    fun init(context: Context): Boolean = synchronized(initLock) {
        CrashLog.breadcrumb("open player (init, already=$initialized)")
        if (initialized && player != null) return true
        try {
            installCrashGuard()
            val appContext = context.applicationContext
            appContextRef = appContext
            // 登录凭证只存应用私有目录
            DangoMusic.init(File(appContext.filesDir, "dango_music"))
            val prefs = appContext.getSharedPreferences("dango_music", Context.MODE_PRIVATE)
            source = MusicSource.entries.firstOrNull { it.key == prefs.safeString("source") }
                ?: MusicSource.NETEASE
            MusicSources.selected = source
            PlaybackQuality.default = AudioQuality.entries.firstOrNull {
                it.name == prefs.safeString("quality")
            } ?: AudioQuality.HIGH
            playMode = MusicPlayMode.entries.firstOrNull {
                it.name == prefs.safeString("play_mode")
            } ?: MusicPlayMode.SEQUENCE
            islandEnabled = prefs.safeBoolean("island_enabled", true)
            islandLyricsEnabled = prefs.safeBoolean("island_lyrics", true)
            FoliaSources.init(appContext)
            ExtraSourcePrefs.init(appContext)

            val built = ExoPlayer.Builder(appContext)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    // 不抢音频焦点，与游戏声音共存
                    false
                )
                .build()
            built.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    runCatching { this@MusicPlayerController.isPlaying = playing }
                }

                override fun onPlaybackStateChanged(state: Int) {
                    // 监听器回调在主线程，异常会直接崩进程，整体兜底
                    runCatching {
                        this@MusicPlayerController.isBuffering = state == Player.STATE_BUFFERING
                        if (state == Player.STATE_READY) {
                            this@MusicPlayerController.durationMs =
                                built.duration.coerceAtLeast(0L)
                            consecutiveFailures = 0
                            pendingSeekMs?.let { target ->
                                pendingSeekMs = null
                                seekTo(
                                    target.coerceAtMost(
                                        (built.duration - 300).coerceAtLeast(0L)
                                    )
                                )
                                positionMs = target
                            }
                        }
                        if (state == Player.STATE_ENDED) {
                            // 不在播放器回调里直接切歌（回调重入 stop/setMediaItem 易崩），
                            // 投递到主线程队列，并用代次确认仍是当前歌曲
                            val gen = generation
                            scope.launch { if (gen == generation) onTrackEnded() }
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    runCatching {
                        Logger.warning("DangoMusic", "Playback error: ${error.errorCodeName}")
                        val gen = generation
                        scope.launch { if (gen == generation) onTrackFailed("播放失败，已跳过") }
                    }
                }
            })
            player = built
            initialized = true
            startTicker()
            // 播放记忆恢复：跨存档/跨版本全局保存，闪退/退出/被杀后回来接着上一首
            runCatching { restorePlaybackState() }
                .onFailure { Logger.warning("DangoMusic", "restore state failed: ${it.javaClass.simpleName}") }
            true
        } catch (t: Throwable) {
            Logger.warning("DangoMusic", "init failed: ${t.javaClass.simpleName}: ${t.message}")
            runCatching { player?.release() }
            player = null
            initialized = false
            errorMessage = "音乐播放器初始化失败，请重试"
            false
        }
    }

    /**
     * 退出游戏时释放播放器与协程、清状态，避免静态单例跨 Activity 残留
     * 旧 ExoPlayer/队列/ticker，下次进游戏重新干净初始化。
     */
    fun shutdown() {
        CrashLog.breadcrumb("player shutdown")
        // 退出游戏前保存队列/当前歌/进度，下次进游戏（任意存档/版本）恢复
        runCatching { savePlaybackState() }
        synchronized(initLock) {
            generation++
            runCatching { ticker?.cancel() }
            runCatching { loadJob?.cancel() }
            runCatching { lyricsJob?.cancel() }
            ticker = null
            loadJob = null
            lyricsJob = null
            runCatching { player?.stop() }
            runCatching { player?.release() }
            player = null
            initialized = false
            queue = emptyList()
            queueIndex = -1
            lyrics = null
            isPlaying = false
            isBuffering = false
            positionMs = 0L
            durationMs = 0L
            pendingSeekMs = null
            mediaReady = false
            errorMessage = null
        }
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (true) {
                runCatching {
                    player?.let {
                        if (it.isPlaying || isBuffering) {
                            positionMs = it.currentPosition.coerceAtLeast(0L)
                            if (it.duration > 0) durationMs = it.duration
                        }
                    }
                }
                // 播放中每约 5 秒保存一次进度，闪退/被杀也能断点续播
                val nowMs = System.currentTimeMillis()
                if (isPlaying && nowMs - lastSaveMs > 5000) {
                    lastSaveMs = nowMs
                    runCatching { savePlaybackState() }
                }
                // 约 30fps：支撑歌词逐字渐进扫字平滑
                delay(33)
            }
        }
    }

    fun selectSource(context: Context, newSource: MusicSource) {
        if (newSource == source) return
        // 切音源只换界面音源，不动正在播放的队列/歌词；清掉旧音源的错误提示，
        // 避免旧状态残留到新音源页面。未配置/未登录音源由页面提示，不在此抛异常。
        CrashLog.breadcrumb("switch source: ${source.key} -> ${newSource.key}")
        errorMessage = null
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

    fun setIslandEnabled(context: Context, enabled: Boolean) {
        islandEnabled = enabled
        context.applicationContext
            .getSharedPreferences("dango_music", Context.MODE_PRIVATE)
            .edit().putBoolean("island_enabled", enabled).apply()
    }

    fun setIslandLyricsEnabled(context: Context, enabled: Boolean) {
        islandLyricsEnabled = enabled
        context.applicationContext
            .getSharedPreferences("dango_music", Context.MODE_PRIVATE)
            .edit().putBoolean("island_lyrics", enabled).apply()
    }

    /** 用一列歌曲替换队列并从 [index] 开始播放 */
    fun playQueue(tracks: List<NeteaseTrack>, index: Int) {
        CrashLog.breadcrumb("play queue size=${tracks.size} index=$index source=${tracks.getOrNull(index)?.source?.key}")
        if (tracks.isEmpty()) return
        queue = tracks
        consecutiveFailures = 0
        playAt(index.coerceIn(0, tracks.lastIndex))
    }

    fun playAt(index: Int) {
        val track = queue.getOrNull(index) ?: return
        if (index == queueIndex && currentTrack != null) {
            // 点正在播/正在加载的同一首：不重复加载（重复 stop+prepare 是闪退来源之一）
            if (isPlaying || loadJob?.isActive == true) return
            if (mediaReady) {
                wantPlay = true
                runCatching { player?.play() }
                return
            }
        }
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
            wasCurrent -> {
                // 当前歌被移出：强制加载顶替上来的歌（playAt 会把同下标误判为同一首）
                queueIndex = -1
                playAt(index.coerceAtMost(queue.lastIndex))
            }
            index < queueIndex -> queueIndex -= 1
        }
    }

    fun clearQueue() {
        stop()
        queue = emptyList()
        queueIndex = -1
    }

    private fun loadTrack(track: NeteaseTrack, resumePositionMs: Long = 0L, autoPlay: Boolean = true) {
        CrashLog.breadcrumb("load track source=${track.source.key}")
        runCatching { savePlaybackState() }
        val exoPlayer = player ?: return
        val gen = ++generation
        loadJob?.cancel()
        lyricsJob?.cancel()
        errorMessage = null
        trialOnly = false
        lyrics = null
        positionMs = 0L
        durationMs = track.durationMs
        isBuffering = true
        mediaReady = false
        pendingSeekMs = resumePositionMs.takeIf { it > 3000 }
        wantPlay = autoPlay
        // 只暂停、不 stop：stop() 会释放解码器，紧接着 setMediaItem+prepare
        // 反复重建解码器在部分机型上切歌/拖动时原生闪退。等新地址拿到后
        // 一次性 setMediaItem 替换，播放器内部平滑切换。
        runCatching { exoPlayer.pause() }
        loadJob = scope.launch {
            val songUrl = withContext(Dispatchers.IO) {
                runCatching { MusicSources.api(track.source).songUrl(track) }
                    .onFailure { Logger.warning("DangoMusic", "songUrl failed: ${it.javaClass.simpleName}") }
                    .getOrNull()
            }
            // 加载期间用户已经切歌/清空队列：旧结果丢弃，绝不操作播放器
            if (gen != generation) return@launch
            if (songUrl == null || songUrl.url.isBlank()) {
                isBuffering = false
                onTrackFailed("无法获取播放地址（可能需要登录或会员）")
                return@launch
            }
            trialOnly = songUrl.trialOnly
            val mediaItem = runCatching { MediaItem.fromUri(songUrl.url) }.getOrElse {
                isBuffering = false
                onTrackFailed("播放地址无效，已跳过")
                return@launch
            }
            val setResult = runCatching {
                if (songUrl.headers.isEmpty()) {
                    exoPlayer.setMediaItem(mediaItem)
                } else {
                    // 飞牛等需要 Cookie 头的流
                    val factory = DefaultHttpDataSource.Factory()
                        .setDefaultRequestProperties(songUrl.headers)
                    exoPlayer.setMediaSource(
                        ProgressiveMediaSource.Factory(factory).createMediaSource(mediaItem)
                    )
                }
            }
            if (setResult.isFailure) {
                mediaReady = false
                isBuffering = false
                onTrackFailed("播放器装载失败，已跳过")
                return@launch
            }
            val prepared = runCatching {
                exoPlayer.prepare()
                exoPlayer.playWhenReady = wantPlay
            }
            if (prepared.isFailure) {
                mediaReady = false
                isBuffering = false
                onTrackFailed("播放器准备失败，已跳过")
                return@launch
            }
            mediaReady = true
            // 歌词异步加载，不阻塞播放；同样只认最新代次
            lyricsJob = scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching { MusicSources.api(track.source).lyrics(track) }.getOrNull()
                }
                if (gen == generation) lyrics = loaded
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
        CrashLog.breadcrumb("toggle play/pause playing=$isPlaying")
        val exoPlayer = player ?: return
        if (currentTrack == null) {
            if (queue.isNotEmpty()) playAt(0)
            return
        }
        if (loadJob?.isActive == true) {
            // 还在取播放地址：只记意图，加载完成后生效
            wantPlay = !wantPlay
            runCatching { exoPlayer.playWhenReady = wantPlay }
            return
        }
        runCatching {
            if (exoPlayer.isPlaying) {
                wantPlay = false
                exoPlayer.pause()
                runCatching { savePlaybackState() }
            } else {
                wantPlay = true
                if (exoPlayer.playbackState == Player.STATE_IDLE ||
                    exoPlayer.playbackState == Player.STATE_ENDED
                ) {
                    currentTrack?.let { loadTrack(it) }
                } else {
                    exoPlayer.play()
                }
            }
        }
    }

    fun next(manual: Boolean = true) {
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
                        return
                    }
                } else queueIndex + 1
            }
        }
        playAt(nextIndex)
    }

    fun previous() {
        CrashLog.breadcrumb("previous")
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
        CrashLog.breadcrumb("seek to ${ms}ms")
        if (currentTrack == null) return
        var target = ms.coerceAtLeast(0L)
        if (durationMs > 1000) target = target.coerceAtMost(durationMs - 300)
        positionMs = target
        if (!mediaReady || loadJob?.isActive == true) {
            // 媒体还没装载（切歌加载中拖动）：先记下，就绪后应用，
            // 不对 IDLE/已 stop 的播放器直接 seek
            pendingSeekMs = target
            return
        }
        runCatching { player?.seekTo(target) }
        runCatching { savePlaybackState() }
    }

    // ---- 播放记忆（全局保存，不按存档/版本隔离） ----

    private fun stateFile(): File? = appContextRef?.let {
        File(File(it.filesDir, "dango_music"), "playback_state.json")
    }

    /** 保存音源/队列/当前歌/进度/播放状态/模式。坏数据防护在恢复侧。 */
    fun savePlaybackState() {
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

    /** 恢复上次队列与当前歌；链接过期由 loadTrack 重新取址。坏数据直接放弃不崩。 */
    private fun restorePlaybackState() {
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
        CrashLog.breadcrumb(
            "restore playback queue=${tracks.size} index=$index wasPlaying=$wasPlaying"
        )
        // 重新获取播放地址（旧链接可能过期）；播放状态自动续播，暂停状态恢复待播
        loadTrack(tracks[index], resumePositionMs = position, autoPlay = wasPlaying)
    }

    fun stop() {
        generation++
        loadJob?.cancel()
        lyricsJob?.cancel()
        mediaReady = false
        pendingSeekMs = null
        runCatching { player?.pause() }
        runCatching { player?.clearMediaItems() }
        isPlaying = false
        isBuffering = false
        positionMs = 0L
    }
}
