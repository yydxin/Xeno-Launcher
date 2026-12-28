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

import android.content.Context
import android.app.ActivityManager
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.music.playback.MusicPlaybackClient
import com.movtery.zalithlauncher.music.playback.PlaybackContract
import com.movtery.zalithlauncher.music.playback.PlaybackSnapshot
import com.movtery.zalithlauncher.music.playback.PlaybackTrack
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
 * 音乐播放器控制器（单例，游戏进程 :game 内的客户端门面）。
 *
 * 播放引擎已移到独立的 :music 进程（MusicPlaybackService 独占 ExoPlayer），
 * 本类只负责：队列与播放模式、音源账号/取址、歌词、播放记忆，
 * 通过 [MusicPlaybackClient] 发命令、收状态快照回填 Compose 状态。
 * 这样播放器原生崩溃或被系统杀只影响 :music 进程，不带崩游戏；
 * 游戏进程重启后重绑服务即可接回正在播放的曲目。
 *
 * 与游戏音频共存：服务不抢占音频焦点；关闭悬浮窗后继续播放；
 * 退出游戏时暂停服务并保存队列，下次进游戏（任意存档/版本）恢复。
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
    private var client: MusicPlaybackClient? = null
    private var ticker: Job? = null
    private var loadJob: Job? = null
    private var lyricsJob: Job? = null
    private var snapshotFallbackJob: Job? = null

    /**
     * 切歌代次：每次 loadTrack 自增。异步取播放地址/歌词回来时只认最新代次，
     * 快速连点、切歌、拖动进度时旧请求的结果直接丢弃。
     */
    private var generation = 0

    /** 当前曲目是否已发给播放服务（seek/pause/resume 可直接下发） */
    private var mediaReady = false

    /**
     * 是否已启动/绑定 :music 服务。默认 false：打开播放器只恢复队列 UI，
     * 不拉起音乐进程占内存；用户真正点播放时才绑定。
     * 服务暂停满 1 分钟自释放后回到 false。
     */
    private var serviceBound = false

    /** 服务当前应播放的曲目 key，旧曲目的快照/结束/错误事件直接忽略 */
    private var expectedTrackKey: String? = null

    /** 加载期间用户拖动进度条的目标位置，地址就绪后应用 */
    private var pendingSeekMs: Long? = null

    /** 加载期间用户是否想播放（加载完成后按这个意图决定 autoplay） */
    private var wantPlay = true

    /** init 后等待服务首个快照做状态对账（接回正在播的曲目或重新取址恢复） */
    private var awaitingFirstSnapshot = false
    private var pendingRestorePositionMs = 0L
    private var pendingRestoreWasPlaying = false

    /** 是否接回了服务里已有的曲目（其直链可能过期，报错时先重新取址重试一次） */
    private var adoptedServiceTrack = false
    private var retriedResolveAfterAdopt = false

    /** 接回/恢复后给服务留的启动宽限期，期内不把“未播放”误判为直链失效 */
    private var inactiveRetryNotBeforeMs = 0L

    /** 歌词是否可见（歌词页/灵动岛歌词）：可见才 30fps 逐字刷新，关掉降到 2fps */
    @Volatile var lyricsVisible: Boolean = false
        private set

    fun setLyricsVisible(visible: Boolean) {
        lyricsVisible = visible
        // 歌词按需加载：没人看时不拉取/不解析，切到歌词页或灵动岛显示时才加载
        if (visible && lyrics == null && loadJob?.isActive != true) {
            currentTrack?.let { loadLyrics(it, generation) }
        }
    }

    /** 位置插值锚点：快照每秒到一次，歌词逐字靠本地插值平滑推进 */
    private var anchorPositionMs = 0L
    private var anchorElapsedMs = 0L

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

    /** 游戏内音乐悬浮窗（灵动岛胶囊）大小倍率，1.0=原大小（播放器设置里可调，持久化） */
    var islandScale by mutableStateOf(1f)
        private set

    /** 播放器窗口大小倍率，1.0=原大小 95%×92%（播放器设置里可调，持久化） */
    var overlayScale by mutableStateOf(1f)
        private set

    /** 长按拖动音乐悬浮窗开关（播放器设置里可关，持久化） */
    var islandDragEnabled by mutableStateOf(true)
        private set

    /** 悬浮窗相对顶部居中的偏移（dp），拖动后持久化，下次进游戏还在原位 */
    var islandOffsetX by mutableStateOf(0f)
        private set
    var islandOffsetY by mutableStateOf(0f)
        private set

    private var uiPrefsLoaded = false

    /** 连续失败跳过计数，防止整张歌单都播不了时无限跳 */
    private var consecutiveFailures = 0

    private val initLock = Any()
    @Volatile private var appContextRef: Context? = null
    @Volatile private var lastSaveMs = 0L
    @Volatile private var crashGuardInstalled = false
    @Volatile private var trimCallbackRegistered = false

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

    private fun SharedPreferences.safeFloat(key: String, default: Float): Float =
        try {
            getFloat(key, default)
        } catch (e: ClassCastException) {
            runCatching { edit().remove(key).apply() }
            default
        }

    /**
     * 只读悬浮窗相关的界面设置（灵动岛开关/大小、播放器窗口大小）。
     * 悬浮窗可能在播放器完整 init 之前就先组合出来，所以单独提供轻量加载，
     * 不启动音源/播放服务；init() 里也会同步同一份值。
     */
    fun loadUiPrefs(context: Context) {
        if (uiPrefsLoaded) return
        uiPrefsLoaded = true
        runCatching {
            val prefs = context.applicationContext
                .getSharedPreferences("dango_music", Context.MODE_PRIVATE)
            islandEnabled = prefs.safeBoolean("island_enabled", true)
            islandLyricsEnabled = prefs.safeBoolean("island_lyrics", true)
            islandScale = prefs.safeFloat("island_scale", 1f).coerceIn(0.2f, 1f)
            overlayScale = prefs.safeFloat("overlay_scale", 1f).coerceIn(0.6f, 1f)
            islandDragEnabled = prefs.safeBoolean("island_drag", true)
            islandOffsetX = prefs.safeFloat("island_offset_x", 0f).coerceIn(-400f, 400f)
            islandOffsetY = prefs.safeFloat("island_offset_y", 0f).coerceIn(-10f, 340f)
            uiPrefsLoaded = true
            islandScale = prefs.safeFloat("island_scale", 1f).coerceIn(0.2f, 1f)
            overlayScale = prefs.safeFloat("overlay_scale", 1f).coerceIn(0.6f, 1f)
            islandDragEnabled = prefs.safeBoolean("island_drag", true)
            islandOffsetX = prefs.safeFloat("island_offset_x", 0f).coerceIn(-400f, 400f)
            islandOffsetY = prefs.safeFloat("island_offset_y", 0f).coerceIn(-10f, 340f)
        }
    }

    /**
     * 初始化客户端：音源/设置在本进程，播放命令发往 :music 服务。
     * 任何异常只记日志+提示并回滚，绝不穿透崩掉整个游戏进程。
     */
    fun init(context: Context): Boolean = synchronized(initLock) {
        CrashLog.breadcrumb("open player (init, already=$initialized)")
        if (initialized && client != null) return true
        try {
            installCrashGuard()
            val appContext = context.applicationContext
            appContextRef = appContext
            // 系统内存吃紧时先清封面图片缓存保游戏进程，播放与歌词不受影响
            if (!trimCallbackRegistered) {
                trimCallbackRegistered = true
                appContext.registerComponentCallbacks(
                    object : android.content.ComponentCallbacks2 {
                        override fun onTrimMemory(level: Int) {
                            if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
                                CrashLog.breadcrumb("trim memory level=$level, clear image cache")
                                runCatching {
                                    coil3.SingletonImageLoader.get(appContext)
                                        .memoryCache?.clear()
                                }
                            }
                        }
                        override fun onConfigurationChanged(
                            newConfig: android.content.res.Configuration
                        ) {}
                        @Deprecated("Deprecated in Java")
                        override fun onLowMemory() {
                            runCatching {
                                coil3.SingletonImageLoader.get(appContext)
                                    .memoryCache?.clear()
                            }
                        }
                    }
                )
            }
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
            islandScale = prefs.safeFloat("island_scale", 1f).coerceIn(0.2f, 1f)
            overlayScale = prefs.safeFloat("overlay_scale", 1f).coerceIn(0.6f, 1f)
            islandDragEnabled = prefs.safeBoolean("island_drag", true)
            islandOffsetX = prefs.safeFloat("island_offset_x", 0f).coerceIn(-400f, 400f)
            islandOffsetY = prefs.safeFloat("island_offset_y", 0f).coerceIn(-10f, 340f)
            uiPrefsLoaded = true

            val playbackClient = MusicPlaybackClient(
                context = appContext,
                onSnapshot = { snapshot -> runCatching { onSnapshot(snapshot) } },
                onTrackEnded = { trackId ->
                    if (trackId == expectedTrackKey) {
                        val gen = generation
                        scope.launch { if (gen == generation) onTrackEnded() }
                    }
                },
                onError = { _, trackId ->
                    if (trackId == expectedTrackKey) {
                        val gen = generation
                        scope.launch { if (gen == generation) onServiceError() }
                    }
                },
                onDisconnected = {
                    CrashLog.breadcrumb("music service disconnected")
                    isPlaying = false
                    isBuffering = false
                },
                onIdleShutdown = {
                    // 服务暂停满 1 分钟自释放进程：解绑，避免绑定把进程拉回来驻留
                    CrashLog.breadcrumb("music service idle shutdown, unbind")
                    wantPlay = false
                    isPlaying = false
                    isBuffering = false
                    mediaReady = false
                    adoptedServiceTrack = false
                    serviceBound = false
                    runCatching { savePlaybackState() }
                    runCatching { client?.unbind() }
                }
            )
            client = playbackClient
            // 默认不启动 :music：没打开播放/没点播放就不占内存。
            // 只有音乐进程已经在跑（上次播放中游戏被杀等）才绑定对账，
            // 且对账后强制暂停，默认关状态，不自动播放。
            initialized = true
            startTicker()
            runCatching { restorePlaybackState() }
                .onFailure { Logger.warning("DangoMusic", "restore state failed: ${it.javaClass.simpleName}") }
            if (isMusicProcessRunning(appContext)) {
                CrashLog.breadcrumb("music process already running, bind to reconcile (paused)")
                awaitingFirstSnapshot = true
                ensureServiceBound()
                val gen = generation
                snapshotFallbackJob?.cancel()
                snapshotFallbackJob = scope.launch {
                    delay(1500)
                    if (awaitingFirstSnapshot && gen == generation) {
                        awaitingFirstSnapshot = false
                    }
                }
            }
            true
        } catch (t: Throwable) {
            Logger.warning("DangoMusic", "init failed: ${t.javaClass.simpleName}: ${t.message}")
            runCatching { client?.unbind() }
            client = null
            initialized = false
            errorMessage = "音乐播放器初始化失败，请重试"
            false
        }
    }

    /** 用户真正要播放时才启动并绑定 :music 服务（懒启动，不播放不占内存）。 */
    private fun ensureServiceBound() {
        val playbackClient = client ?: return
        if (serviceBound) return
        serviceBound = true
        playbackClient.bind()
        syncPlayModeToService()
    }

    private fun isMusicProcessRunning(context: Context): Boolean = runCatching {
        val manager = context.getSystemService(ActivityManager::class.java)
        manager?.runningAppProcesses?.any { it.processName.endsWith(":music") } == true
    }.getOrDefault(false)

    /**
     * 退出游戏时调用：保存队列、暂停服务、解绑并清 UI 状态。
     * 服务进程本身不杀，状态留在 :music，下次进游戏重绑接回。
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
            runCatching { snapshotFallbackJob?.cancel() }
            ticker = null
            loadJob = null
            lyricsJob = null
            snapshotFallbackJob = null
            if (serviceBound) {
                runCatching { client?.pause() }
                runCatching { client?.unbind() }
            }
            serviceBound = false
            client = null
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
            expectedTrackKey = null
            awaitingFirstSnapshot = false
            adoptedServiceTrack = false
            errorMessage = null
        }
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (true) {
                runCatching {
                    if (isPlaying) {
                        // 快照锚点 + 本地插值，约 30fps 支撑歌词逐字渐进扫字
                        val interpolated = anchorPositionMs +
                            (SystemClock.elapsedRealtime() - anchorElapsedMs)
                        positionMs = if (durationMs > 0) {
                            interpolated.coerceIn(0L, durationMs)
                        } else {
                            interpolated.coerceAtLeast(0L)
                        }
                    }
                }
                // 播放中每约 5 秒保存一次进度，闪退/被杀也能断点续播
                val nowMs = System.currentTimeMillis()
                if (isPlaying && nowMs - lastSaveMs > 5000) {
                    lastSaveMs = nowMs
                    runCatching { savePlaybackState() }
                }
                delay(if (isPlaying && lyricsVisible) 33L else 500L)
            }
        }
    }

    private fun isAtTrackEnd(): Boolean =
        durationMs > 1000L && positionMs >= durationMs - 500L

    private fun setAnchor(position: Long) {
        anchorPositionMs = position.coerceAtLeast(0L)
        anchorElapsedMs = SystemClock.elapsedRealtime()
        positionMs = anchorPositionMs
    }

    /** 服务状态快照回填；首个快照先做恢复对账。 */
    private fun onSnapshot(snapshot: PlaybackSnapshot) {
        if (awaitingFirstSnapshot) {
            awaitingFirstSnapshot = false
            snapshotFallbackJob?.cancel()
            val track = currentTrack
            if (track != null && snapshot.trackId == track.key) {
                // 服务里正是要恢复的曲目：直接接回，不重新取址、不打断播放
                CrashLog.breadcrumb(
                    "adopt service track playing=${snapshot.isPlaying} pos=${snapshot.positionMs}"
                )
                expectedTrackKey = track.key
                mediaReady = true
                adoptedServiceTrack = true
                retriedResolveAfterAdopt = false
                // 默认关：重进游戏不自动播放，接回后强制暂停在当前位置
                wantPlay = false
                applySnapshot(snapshot)
                isPlaying = false
                isBuffering = false
                if (snapshot.isPlaying) client?.pause()
                loadLyrics(track, generation)
            }
            // 服务里是别的曲目：不打断也不自动播，队列 UI 保持恢复状态，
            // 用户点播放时重新取址加载当前曲目
            return
        }
        // 只认当前曲目的快照，旧曲目/无关状态直接忽略
        if (snapshot.trackId == null || snapshot.trackId != expectedTrackKey) return
        applySnapshot(snapshot)
        // 服务进程被杀重启后恢复的直链可能已过期且错误事件没送达：
        // 想播却长时间既不播放也不缓冲、且没到曲末时，重新取址重试一次
        if (snapshot.restored && adoptedServiceTrack && !retriedResolveAfterAdopt &&
            wantPlay && !snapshot.isPlaying && !snapshot.isBuffering &&
            loadJob?.isActive != true &&
            SystemClock.elapsedRealtime() > inactiveRetryNotBeforeMs &&
            (durationMs <= 0L || snapshot.positionMs < durationMs - 1000L)
        ) {
            onServiceError()
        }
    }

    private fun applySnapshot(snapshot: PlaybackSnapshot) {
        isPlaying = snapshot.isPlaying
        isBuffering = snapshot.isBuffering
        if (snapshot.durationMs > 0) durationMs = snapshot.durationMs
        setAnchor(snapshot.positionMs)
        if (snapshot.isPlaying || (snapshot.durationMs > 0 && !snapshot.isBuffering)) {
            consecutiveFailures = 0
        }
    }

    private fun onServiceError() {
        val track = currentTrack
        if (adoptedServiceTrack && !retriedResolveAfterAdopt && track != null) {
            // 接回的直链可能已过期：重新取址重试一次，再失败才跳歌
            retriedResolveAfterAdopt = true
            adoptedServiceTrack = false
            loadTrack(track, resumePositionMs = positionMs, autoPlay = wantPlay)
            return
        }
        onTrackFailed("播放失败，已跳过")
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
        syncPlayModeToService()
    }

    private fun syncPlayModeToService() {
        if (!serviceBound) return
        val playbackClient = client ?: return
        playbackClient.setShuffle(playMode == MusicPlayMode.SHUFFLE)
        playbackClient.setRepeatMode(
            if (playMode == MusicPlayMode.REPEAT_ONE) {
                PlaybackContract.REPEAT_ONE
            } else {
                PlaybackContract.REPEAT_OFF
            }
        )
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

    /** 调整游戏内音乐悬浮窗（灵动岛胶囊）大小，立即生效并持久化 */
    fun setIslandScale(context: Context, scale: Float) {
        val clamped = scale.coerceIn(0.2f, 1f)
        islandScale = clamped
        context.applicationContext
            .getSharedPreferences("dango_music", Context.MODE_PRIVATE)
            .edit().putFloat("island_scale", clamped).apply()
    }

    fun setIslandDragEnabled(context: Context, enabled: Boolean) {
        islandDragEnabled = enabled
        context.applicationContext
            .getSharedPreferences("dango_music", Context.MODE_PRIVATE)
            .edit().putBoolean("island_drag", enabled).apply()
    }

    /** 拖动中实时移动悬浮窗（dp），钳制在屏幕大致范围内不让它拖丢 */
    fun moveIslandBy(dxDp: Float, dyDp: Float) {
        islandOffsetX = (islandOffsetX + dxDp).coerceIn(-400f, 400f)
        islandOffsetY = (islandOffsetY + dyDp).coerceIn(-10f, 340f)
    }

    /** 松手后保存悬浮窗位置 */
    fun saveIslandOffset(context: Context) {
        context.applicationContext
            .getSharedPreferences("dango_music", Context.MODE_PRIVATE)
            .edit()
            .putFloat("island_offset_x", islandOffsetX)
            .putFloat("island_offset_y", islandOffsetY)
            .apply()
    }

    /** 把悬浮窗放回顶部居中 */
    fun resetIslandOffset(context: Context) {
        islandOffsetX = 0f
        islandOffsetY = 0f
        saveIslandOffset(context)
    }

    /** 调整播放器窗口大小，立即生效并持久化 */
    fun setOverlayScale(context: Context, scale: Float) {
        val clamped = scale.coerceIn(0.6f, 1f)
        overlayScale = clamped
        context.applicationContext
            .getSharedPreferences("dango_music", Context.MODE_PRIVATE)
            .edit().putFloat("overlay_scale", clamped).apply()
    }

    /** 用一列歌曲替换队列并从 [index] 开始播放 */
    fun playQueue(tracks: List<NeteaseTrack>, index: Int) {
        CrashLog.breadcrumb("play queue size=${tracks.size} index=$index source=${tracks.getOrNull(index)?.source?.key}")
        if (tracks.isEmpty()) return
        awaitingFirstSnapshot = false
        snapshotFallbackJob?.cancel()
        queue = tracks
        consecutiveFailures = 0
        playAt(index.coerceIn(0, tracks.lastIndex))
    }

    fun playAt(index: Int) {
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

    /**
     * 取址在本进程（音源账号逻辑不跨进程），拿到直链+请求头后发给 :music 服务播放。
     */
    private fun loadTrack(track: NeteaseTrack, resumePositionMs: Long = 0L, autoPlay: Boolean = true) {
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

    private fun loadLyrics(track: NeteaseTrack, gen: Int) {
        if (!lyricsVisible) return
        lyricsJob?.cancel()
        lyricsJob = scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching { MusicSources.api(track.source).lyrics(track) }.getOrNull()
            }
            if (gen == generation) lyrics = loaded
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

    fun togglePlayPause() {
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
        if (prevIndex == queueIndex) queueIndex = -1
        playAt(prevIndex)
    }

    fun seekTo(ms: Long) {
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

    /**
     * 恢复上次队列与当前歌。先只恢复队列状态，等服务首个快照对账：
     * 服务里正是这首就直接接回，否则重新取址（旧链接可能过期）。
     * 快照迟迟不来（服务异常）时超时兜底重新取址。坏数据直接放弃不崩。
     */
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

    fun stop() {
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
}
