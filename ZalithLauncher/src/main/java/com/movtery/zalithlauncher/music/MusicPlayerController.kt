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
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.music.playback.MusicPlaybackClient
import com.movtery.zalithlauncher.music.playback.PlaybackContract
import com.movtery.zalithlauncher.music.playback.PlaybackSnapshot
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
import me.sorihiko.dango.DangoMusic
import me.sorihiko.dango.lyrics.Lyrics
import me.sorihiko.dango.music.AudioQuality
import me.sorihiko.dango.music.MusicSource
import me.sorihiko.dango.music.MusicSources
import me.sorihiko.dango.music.NeteaseTrack
import me.sorihiko.dango.music.PlaybackQuality
import java.io.File
import com.movtery.zalithlauncher.setting.catalog.MusicSettingSpecs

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
    internal val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, error ->
            if (error !is CancellationException) {
                CrashLog.breadcrumb("player coroutine error: ${error.javaClass.simpleName}")
                CrashLog.recordCrash(Thread.currentThread(), error, fatal = false)
                Logger.warning("DangoMusic", "Player coroutine error: ${error.javaClass.simpleName}")
                runCatching { errorMessage = "播放器出错，已自动恢复" }
            }
        }
    )
    internal var client: MusicPlaybackClient? = null
    private var ticker: Job? = null
    internal var loadJob: Job? = null
    internal var lyricsJob: Job? = null
    internal var snapshotFallbackJob: Job? = null

    /**
     * 切歌代次：每次 loadTrack 自增。异步取播放地址/歌词回来时只认最新代次，
     * 快速连点、切歌、拖动进度时旧请求的结果直接丢弃。
     */
    internal var generation = 0

    /** 当前曲目是否已发给播放服务（seek/pause/resume 可直接下发） */
    internal var mediaReady = false

    /**
     * 是否已启动/绑定 :music 服务。默认 false：打开播放器只恢复队列 UI，
     * 不拉起音乐进程占内存；用户真正点播放时才绑定。
     * 服务暂停满 1 分钟自释放后回到 false。
     */
    internal var serviceBound = false

    /** 服务当前应播放的曲目 key，旧曲目的快照/结束/错误事件直接忽略 */
    internal var expectedTrackKey: String? = null

    /** 加载期间用户拖动进度条的目标位置，地址就绪后应用 */
    internal var pendingSeekMs: Long? = null

    /** 加载期间用户是否想播放（加载完成后按这个意图决定 autoplay） */
    internal var wantPlay = true

    /** init 后等待服务首个快照做状态对账（接回正在播的曲目或重新取址恢复） */
    internal var awaitingFirstSnapshot = false
    internal var pendingRestorePositionMs = 0L
    internal var pendingRestoreWasPlaying = false

    /** 是否接回了服务里已有的曲目（其直链可能过期，报错时先重新取址重试一次） */
    internal var adoptedServiceTrack = false
    internal var retriedResolveAfterAdopt = false

    /** 接回/恢复后给服务留的启动宽限期，期内不把“未播放”误判为直链失效 */
    internal var inactiveRetryNotBeforeMs = 0L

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
        internal set
    var queueIndex by mutableIntStateOf(-1)
        internal set
    val currentTrack: NeteaseTrack? get() = queue.getOrNull(queueIndex)

    var isPlaying by mutableStateOf(false)
        internal set
    var isBuffering by mutableStateOf(false)
        internal set
    var positionMs by mutableLongStateOf(0L)
        internal set
    var durationMs by mutableLongStateOf(0L)
        internal set
    var playMode by mutableStateOf(MusicPlayMode.SEQUENCE)
        internal set
    var lyrics by mutableStateOf<Lyrics?>(null)
        internal set
    var errorMessage by mutableStateOf<String?>(null)
    var trialOnly by mutableStateOf(false)
        internal set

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
    internal var consecutiveFailures = 0

    private val initLock = Any()
    @Volatile internal var appContextRef: Context? = null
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

    /**
     * 只读悬浮窗相关的界面设置（灵动岛开关/大小、播放器窗口大小）。
     * 悬浮窗可能在播放器完整 init 之前就先组合出来，所以单独提供轻量加载，
     * 不启动音源/播放服务；init() 里也会同步同一份值。
     * 读写统一走 MusicSettingSpecs（key/默认值与 1.0.34 一致，坏数据自愈在规格层）。
     */
    fun loadUiPrefs(context: Context) {
        if (uiPrefsLoaded) return
        uiPrefsLoaded = true
        runCatching {
            val appContext = context.applicationContext
            islandEnabled = MusicSettingSpecs.islandEnabled.read(appContext)
            islandLyricsEnabled = MusicSettingSpecs.islandLyricsEnabled.read(appContext)
            islandScale = MusicSettingSpecs.islandScale.read(appContext).coerceIn(0.2f, 1f)
            overlayScale = MusicSettingSpecs.overlayScale.read(appContext).coerceIn(0.6f, 1f)
            islandDragEnabled = MusicSettingSpecs.islandDragEnabled.read(appContext)
            islandOffsetX = MusicSettingSpecs.islandOffsetX.read(appContext).coerceIn(-400f, 400f)
            islandOffsetY = MusicSettingSpecs.islandOffsetY.read(appContext).coerceIn(-10f, 340f)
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
            source = MusicSource.entries.firstOrNull { it.key == MusicSettingSpecs.source.read(appContext) }
                ?: MusicSource.NETEASE
            MusicSources.selected = source
            PlaybackQuality.default = AudioQuality.entries.firstOrNull {
                it.name == MusicSettingSpecs.quality.read(appContext)
            } ?: AudioQuality.HIGH
            playMode = MusicPlayMode.entries.firstOrNull {
                it.name == MusicSettingSpecs.playMode.read(appContext)
            } ?: MusicPlayMode.SEQUENCE
            islandEnabled = MusicSettingSpecs.islandEnabled.read(appContext)
            islandLyricsEnabled = MusicSettingSpecs.islandLyricsEnabled.read(appContext)
            islandScale = MusicSettingSpecs.islandScale.read(appContext).coerceIn(0.2f, 1f)
            overlayScale = MusicSettingSpecs.overlayScale.read(appContext).coerceIn(0.6f, 1f)
            islandDragEnabled = MusicSettingSpecs.islandDragEnabled.read(appContext)
            islandOffsetX = MusicSettingSpecs.islandOffsetX.read(appContext).coerceIn(-400f, 400f)
            islandOffsetY = MusicSettingSpecs.islandOffsetY.read(appContext).coerceIn(-10f, 340f)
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
    internal fun ensureServiceBound() {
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

    internal fun isAtTrackEnd(): Boolean =
        durationMs > 1000L && positionMs >= durationMs - 500L

    internal fun setAnchor(position: Long) {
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
        MusicSettingSpecs.source.write(context, newSource.key)
    }

    fun selectQuality(context: Context, quality: AudioQuality) {
        PlaybackQuality.default = quality
        PlaybackQuality.override = null
        MusicSettingSpecs.quality.write(context, quality.name)
    }

    fun cyclePlayMode(context: Context) {
        playMode = when (playMode) {
            MusicPlayMode.SEQUENCE -> MusicPlayMode.SHUFFLE
            MusicPlayMode.SHUFFLE -> MusicPlayMode.REPEAT_ONE
            MusicPlayMode.REPEAT_ONE -> MusicPlayMode.SEQUENCE
        }
        MusicSettingSpecs.playMode.write(context, playMode.name)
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
        MusicSettingSpecs.islandEnabled.write(context, enabled)
    }

    fun setIslandLyricsEnabled(context: Context, enabled: Boolean) {
        islandLyricsEnabled = enabled
        MusicSettingSpecs.islandLyricsEnabled.write(context, enabled)
    }

    /** 调整游戏内音乐悬浮窗（灵动岛胶囊）大小，立即生效并持久化 */
    fun setIslandScale(context: Context, scale: Float) {
        val clamped = scale.coerceIn(0.2f, 1f)
        islandScale = clamped
        MusicSettingSpecs.islandScale.write(context, clamped)
    }

    fun setIslandDragEnabled(context: Context, enabled: Boolean) {
        islandDragEnabled = enabled
        MusicSettingSpecs.islandDragEnabled.write(context, enabled)
    }

    /** 拖动中实时移动悬浮窗（dp），钳制在屏幕大致范围内不让它拖丢 */
    fun moveIslandBy(dxDp: Float, dyDp: Float) {
        islandOffsetX = (islandOffsetX + dxDp).coerceIn(-400f, 400f)
        islandOffsetY = (islandOffsetY + dyDp).coerceIn(-10f, 340f)
    }

    /** 松手后保存悬浮窗位置 */
    fun saveIslandOffset(context: Context) {
        MusicSettingSpecs.islandOffsetX.write(context, islandOffsetX)
        MusicSettingSpecs.islandOffsetY.write(context, islandOffsetY)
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
        MusicSettingSpecs.overlayScale.write(context, clamped)
    }
}
