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

package com.movtery.zalithlauncher.ui.activities

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Display
import android.view.InputDevice
import android.view.KeyEvent
import android.view.Surface
import android.view.TextureView
import android.view.TextureView.SurfaceTextureListener
import android.view.ViewGroup
import android.view.WindowManager
import com.movtery.zalithlauncher.ui.glass.GlassToast as Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.annotation.Keep
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toDrawable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jakewharton.processphoenix.ProcessPhoenix
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.bridge.CURSOR_DISABLED
import com.movtery.zalithlauncher.bridge.FliteTts
import com.movtery.zalithlauncher.bridge.LoggerBridge
import com.movtery.zalithlauncher.bridge.ZLBridge
import com.movtery.zalithlauncher.bridge.ZLBridgeStates
import com.movtery.zalithlauncher.game.launch.GameService
import com.movtery.zalithlauncher.game.launch.handler.AbstractHandler
import com.movtery.zalithlauncher.game.launch.handler.HandlerType
import com.movtery.zalithlauncher.game.plugin.PluginLoader
import com.movtery.zalithlauncher.game.renderer.Renderers
import com.movtery.zalithlauncher.game.sdl.SdlBridge
import com.movtery.zalithlauncher.music.DangoMusicOverlay
import com.movtery.zalithlauncher.music.DangoMusicUiState
import com.movtery.zalithlauncher.music.MusicPlayerController
import com.movtery.zalithlauncher.music.MusicSongCard
import com.movtery.zalithlauncher.note_weaver.ui.NoteWeaverPanel
import com.movtery.zalithlauncher.setting.ControlSettings
import com.movtery.zalithlauncher.setting.GameUiSettings
import com.movtery.zalithlauncher.setting.RendererSettings
import com.movtery.zalithlauncher.ui.base.BaseAppCompatActivity
import com.movtery.zalithlauncher.ui.base.ObserveFullScreenSetting
import com.movtery.zalithlauncher.ui.control.input.HidableInputLayout
import com.movtery.zalithlauncher.ui.control.input.TextInputMode
import com.movtery.zalithlauncher.ui.screens.game.elements.OpenFolderLayer
import com.movtery.zalithlauncher.ui.theme.ZalithLauncherTheme
import com.movtery.zalithlauncher.ui.toAndroidString
import com.movtery.zalithlauncher.utils.CrashLog
import com.movtery.zalithlauncher.utils.computeGameRenderSize
import com.movtery.zalithlauncher.utils.device.PhysicalMouseChecker
import com.movtery.zalithlauncher.utils.getDisplayFriendlyRes
import com.movtery.zalithlauncher.viewmodel.ErrorViewModel
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import com.movtery.zalithlauncher.viewmodel.GamepadViewModel
import com.movtery.zalithlauncher.viewmodel.NoteWeaverOperation
import com.movtery.zalithlauncher.viewmodel.NoteWeaverViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.libsdl.app.SDLActivity
import org.libsdl.app.SDLSurface
import org.lwjgl.glfw.CallbackBridge
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import android.graphics.Color as NativeColor


class VMActivity : BaseAppCompatActivity(), SurfaceTextureListener {
    override fun isIgnoreNotch(): Boolean = RendererSettings.gameFullScreen.getValue()

    private val errorViewModel: ErrorViewModel by viewModels()

    private val eventViewModel: EventViewModel by viewModels()
    /**
     * 手柄状态存储 ViewModel
     */
    private val gamepadViewModel: GamepadViewModel by viewModels()

    internal val vmViewModel: VMViewModel by viewModels()

    private val noteWeaverViewModel: NoteWeaverViewModel by viewModels()

    /** View used to locate the layout hosting SDL's text input bridge. */
    internal var gameTextureView: TextureView? = null

    // 当前可用的 SurfaceTexture 及其代次，用于取消尚未执行的旧启动尝试
    internal var availableSurfaceTexture: SurfaceTexture? = null
    internal var surfaceGeneration = 0L
    internal var surfaceLaunchJob: Job? = null


    // Loading 期间仅记录窗口状态，CallbackBridge 就绪后再统一同步
    private var nativeWindowFocused = 0
    private var nativeWindowHovered = 0


    internal var magnifierBitmap: Bitmap? = null
    internal var magnifierFrame by mutableStateOf<ImageBitmap?>(null)
    internal var magnifierFrameVersion by mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        noteWeaverViewModel.attach(this)

        //初始化物理鼠标连接检查器
        PhysicalMouseChecker.initChecker(this)

        //启动前台服务，防止后台网络中断
        runCatching {
            //应用处于后台等受限状态时系统会拒绝启动，此时无需保活，忽略即可
            startService(Intent(this, GameService::class.java))
        }

        if (intent.extras == null && vmViewModel.currentLayout == null) {
            //从通知等入口恢复时可能没有会话参数，此时直接结束，避免创建无会话的游戏界面
            finish()
            return
        }

        window?.apply {
            setBackgroundDrawable(NativeColor.BLACK.toDrawable())
            if (RendererSettings.sustainedPerformance.getValue()) {
                setSustainedPerformanceMode(true)
            }
            addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) // 防止系统息屏
        }

        getSystemService(DisplayManager::class.java)?.registerDisplayListener(displayListener, null)
        applyMaxRefreshRatePolicy()

        //错误信息展示
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                errorViewModel.errorEvents.collect { tm ->
                    errorViewModel.showErrorDialog(
                        context = this@VMActivity,
                        tm = tm
                    )
                }
            }
        }

        lifecycleScope.launch {
            //开始接收事件
            eventViewModel.events.collect { event ->
                when (event) {
                    is EventViewModel.Event.Game.RefreshSize -> {
                        vmViewModel.onConfigurationChanged()
                    }
                    is EventViewModel.Event.Game.OpenNoteWeaver -> {
                        noteWeaverViewModel.openPlayer()
                    }
                    is EventViewModel.Event.Game.OpenDangoMusic -> {
                        runCatching { MusicPlayerController.init(this@VMActivity) }
                        DangoMusicUiState.open = true
                    }
                    is EventViewModel.Event.Game.SwitchIme -> {
                        vmViewModel.textInputMode = event.mode ?: vmViewModel.textInputMode.switch()
                    }
                    is EventViewModel.Event.Game.KeyHandle -> {
                        vmViewModel.keyHandle = event.handle
                    }
                    is EventViewModel.Event.ShowToast -> {
                        Toast.makeText(
                            this@VMActivity,
                            event.text.toAndroidString(this@VMActivity),
                            event.duration
                        ).show()
                    }
                    else -> { /* Ignore */ }
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (vmViewModel.textInputMode == TextInputMode.ENABLE) {
                    //那应该是想退出输入框了
                    vmViewModel.disableInputMode()
                    return
                }
                // 真实游戏布局尚未挂载，不能发送或缓存无人接收的返回事件
                if (vmViewModel.currentLayout == null) return
                if (!vmViewModel.keyHandle) return

                eventViewModel.sendEvent(EventViewModel.Event.Game.OnBack)
            }
        })

        //关闭菜单之后，每次启动游戏都提醒，防止部分人误触了不知道怎么解决 >:(
        if (!GameUiSettings.showMenuBall.getValue()) {
            Toast.makeText(
                this@VMActivity,
                getString(R.string.game_menu_option_show_menu_hided),
                Toast.LENGTH_LONG
            ).show()
        }

        setContent {
            ZalithLauncherTheme {
                ObserveFullScreenSetting(RendererSettings.gameFullScreen.state)
                //游戏内菜单切换“请求最高刷新率”后自动重应用策略
                LaunchedEffect(RendererSettings.requestMaxRefreshRate.state) {
                    applyMaxRefreshRatePolicy()
                }

                val operation by vmViewModel.operation.collectAsStateWithLifecycle()
                VMActivityScreen(
                    operation = operation,
                    vmViewModel = vmViewModel,
                    textureListener = this@VMActivity,
                    onTextureViewCreated = { gameTextureView = it },
                    onRequestRefreshWindowSize = { requestRefreshWindowSize(screenSize = it) },
                    onCaptureMagnifierFrame = { captureMagnifierFrame() },
                    frame = { magnifierFrame },
                    frameVersion = { magnifierFrameVersion }
                ) { layout ->
                    layout.session.handler.ComposableLayout(vmViewModel.textInputMode)

                    if (vmViewModel.textInputMode == TextInputMode.ENABLE) {
                        //输入栏控制区域
                        HidableInputLayout(
                            onSend = { text ->
                                vmViewModel.sendInputText(text)
                            },
                            onBackspace = {
                                vmViewModel.sendBackspace()
                            },
                            onEnter = {
                                vmViewModel.sendEnder()
                            },
                            onClose = {
                                vmViewModel.textInputMode = TextInputMode.DISABLE
                            }
                        )
                    }

                    //鼠标变更为抓获模式时，应该关闭输入框
                    val cursorMode by ZLBridgeStates.cursorMode.collectAsStateWithLifecycle()
                    LaunchedEffect(cursorMode) {
                        if (cursorMode == CURSOR_DISABLED) vmViewModel.disableInputMode()
                    }

                    val operation by vmViewModel.openFolderOperation.collectAsStateWithLifecycle()
                    OpenFolderLayer(
                        modifier = Modifier.fillMaxSize(),
                        operation = operation,
                        requestClose = {
                            vmViewModel.clearFolder()
                        },
                        lifecycleScope = lifecycleScope
                    )
                }

                NoteWeaverPanel(viewModel = noteWeaverViewModel)

                //Dango Music 音乐播放器悬浮窗（游戏菜单 NoteWeaver 下方入口）
                DangoMusicOverlay()

                //Song card / 灵动岛：悬浮窗关闭且正在播放时顶部居中显示
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    MusicSongCard(
                        panelOpen = DangoMusicUiState.open ||
                            noteWeaverViewModel.operation != NoteWeaverOperation.None,
                        onOpenPlayer = {
                            runCatching { MusicPlayerController.init(this@VMActivity) }
                            DangoMusicUiState.open = true
                        },
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        }

        startInitialization()
    }

    private fun startInitialization() {
        vmViewModel.currentLayout?.let { layout ->
            // 已有操作状态即表示初始化均已完成
            // Activity 重建时只恢复当前实例的回调与 UI
            configureSessionCallbacks(layout.session)
            onSessionReady(layout)
            return // 拒绝再次初始化
        }

        lifecycleScope.launch {
            val (session, logFile) = withContext(Dispatchers.IO) {
                val bundle = intent.extras ?: throw IllegalStateException("Unknown VM launch state!")
                vmInitializationMutex.withLock {
                    // 以下顺序存在依赖，不能并行或提前发布 Session
                    // 加载渲染器
                    Renderers.init()
                    // 加载插件
                    PluginLoader.loadAllPlugins(this@VMActivity, false)
                    refreshData()

                    val session = vmViewModel.createSession(
                        activity = this@VMActivity,
                        bundle = bundle,
                        errorViewModel = errorViewModel,
                        eventViewModel = eventViewModel,
                        gamepadViewModel = gamepadViewModel,
                        exitListener = ::onLauncherExit
                    )

                    val logFile = session.launcher.getLogFile()
                    logFile.parentFile?.mkdirs() // 换过一次日志文件路径，此处创建父目录是必要的
                    if (!logFile.exists() && !logFile.createNewFile()) {
                        throw IOException("Failed to create a new log file")
                    }

                    // 首次触碰 CallbackBridge 会加载 native 库并创建手柄缓冲区，须在后台完成
                    configureSessionCallbacks(session)
                    session to logFile
                }
            }

            ensureActive()

            // LoggerBridge 的初始化必须保持在主线程
            withContext(Dispatchers.Main) {
                LoggerBridge.start(logFile.absolutePath)
            }

            val layout = vmViewModel.publishSession(session)
            onSessionReady(layout)
        }
    }

    private fun configureSessionCallbacks(session: LaunchSession) {
        CallbackBridge.setGraphicOutputListener {
            session.handler.onGraphicOutput()
        }
        CallbackBridge.setDirectGamepadEnableHandler {
            lifecycleScope.launch(Dispatchers.Main) {
                LoggerBridge.append("${BuildKeys.LAUNCHER_IDENTIFIER}: Direct gamepad handler enabled")
            }
        }
    }

    private fun onSessionReady(layout: VMOperation.Layout) {
        refreshTaskDescription()
        applyNativeWindowState()
        //首次 onResume 可能发生在 Loading 期间，此时需要补齐 Handler 的恢复回调
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            layout.session.handler.onResume()
        }
        tryStartGame()
    }

    private fun applyNativeWindowState() {
        if (vmViewModel.currentLayout == null) return
        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_FOCUSED, nativeWindowFocused)
        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_HOVERED, nativeWindowHovered)
    }

    private fun onLauncherExit(exitCode: Int, isSignal: Boolean) {
        CrashLog.breadcrumb("launcher exit code=$exitCode isSignal=$isSignal")
        stopAllService()
        if (exitCode != 0) {
            val session = vmViewModel.currentLayout?.session
                ?: error("LaunchSession not initialized")
            showExitMessage(
                this@VMActivity,
                exitCode,
                isSignal,
                session.launcher.getLogFile().absolutePath
            )
        } else {
            //重启启动器
            ProcessPhoenix.triggerRebirth(this@VMActivity)
        }
    }

    override fun getTaskDescriptionTitle(): String? {
        return vmViewModel.currentLayout?.session?.activityTitle
    }

    override fun onResume() {
        super.onResume()
        nativeWindowFocused = 1
        nativeWindowHovered = 1
        vmViewModel.currentLayout?.session?.handler?.onResume()
        applyNativeWindowState()
        tryStartGame()
    }

    override fun onPause() {
        super.onPause()
        cancelPendingSurfaceLaunch()
        nativeWindowFocused = 0
        nativeWindowHovered = 0
        vmViewModel.currentLayout?.session?.handler?.onPause()
        if (vmViewModel.currentLayout != null) {
            CallbackBridge.resetInputState()
        }
        applyNativeWindowState()
    }

    override fun onStart() {
        super.onStart()
        nativeWindowHovered = 1
        applyNativeWindowState()
    }

    override fun onStop() {
        super.onStop()
        nativeWindowHovered = 0
        applyNativeWindowState()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        nativeWindowFocused = if (hasFocus) 1 else 0
        if (!hasFocus && vmViewModel.currentLayout != null) {
            CallbackBridge.resetInputState()
        }
        applyNativeWindowState()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        vmViewModel.onConfigurationChanged()
    }

    /**
     * SDL 会在窗口创建等时机按窗口宽高动态请求方向，导致有可能被设置为竖屏,
     * 在此处重写强制锁定为 sensorLandscape 即可
     */
    override fun setRequestedOrientation(requestedOrientation: Int) {
        super.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
    }

    override fun onPostResume() {
        super.onPostResume()
        if (vmViewModel.isRunning) {
            requestRefreshWindowSize(screenSize = vmViewModel.screenSize.value)
        }
    }

    private var lastWindowSize: IntSize? = null
    private var refreshSizeJob: Job? = null
    private var pendingRefreshSize: IntSize? = null
    /**
     * 事件驱动的窗口尺寸刷新入口
     */
    private fun requestRefreshWindowSize(screenSize: IntSize) {
        if (screenSize.width <= 0 || screenSize.height <= 0) return
        if (!vmViewModel.isRunning || vmViewModel.currentLayout == null) return

        pendingRefreshSize = screenSize
        refreshSizeJob?.cancel()
        refreshSizeJob = lifecycleScope.launch {
            delay(50L.milliseconds)
            val size = pendingRefreshSize ?: return@launch
            val layout = vmViewModel.currentLayout ?: return@launch
            pendingRefreshSize = null
            refreshWindowSize(
                screenSize = size,
                handler = layout.session.handler
            )
        }
    }

    internal suspend fun refreshWindowSize(
        screenSize: IntSize,
        handler: AbstractHandler,
    ): IntSize = withContext(Dispatchers.Main) {
        val newSize = when (handler.type) {
            HandlerType.GAME -> computeGameRenderSize(screenSize)
            HandlerType.JVM -> IntSize(
                getDisplayFriendlyRes(screenSize.width, 0.8f),
                getDisplayFriendlyRes(screenSize.height, 0.8f)
            )
        }
        lastWindowSize = newSize

        gameTextureView?.surfaceTexture?.setDefaultBufferSize(newSize.width, newSize.height)
        ZLBridgeStates.onWindowChange()
        CallbackBridge.sendUpdateWindowSize(newSize.width, newSize.height)
        if (SdlBridge.sdlEnabled) {
            SDLActivity.getSDLSurface()?.let { surface ->
                surface.surfaceChanged()
                surface.nativeResize(newSize.width, newSize.height)
            }
        }

        newSize
    }

    override fun onDestroy() {
        // 退出游戏释放音乐播放器，避免静态单例残留旧 ExoPlayer/队列/悬浮窗状态
        runCatching { MusicPlayerController.shutdown() }
        DangoMusicUiState.open = false
        cancelPendingSurfaceLaunch()
        availableSurfaceTexture = null
        surfaceGeneration++
        getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(displayListener)
        stopAllService()
        vmViewModel.currentLayout?.session?.handler?.onDestroy()
        SdlBridge.reset()
        FliteTts.shutdown()
        super.onDestroy()
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val layout = vmViewModel.currentLayout ?: return super.dispatchKeyEvent(event)
        if (noteWeaverViewModel.operation != NoteWeaverOperation.None || DangoMusicUiState.open || !vmViewModel.keyHandle) {
            return super.dispatchKeyEvent(event)
        }

        val isPressed = event.action == KeyEvent.ACTION_DOWN

        val code = ControlSettings.physicalKeyImeCode.flow.value
        if (isPressed && code != null && event.keyCode == code) {
            //用户按下了绑定呼出输入法的按键
            //开启或关闭输入法
            vmViewModel.textInputMode = vmViewModel.textInputMode.switch()
            return true
        }
        if (vmViewModel.textInputMode == TextInputMode.ENABLE) {
            if (vmViewModel.shouldConsumeSdlModifierKey(event)) {
                vmViewModel.handleSpecialKey(event)
                return true
            }
            if (isPressed && !vmViewModel.keyCanHandle(event)) {
                return super.dispatchKeyEvent(event)
            }

            if (isPressed) {
                vmViewModel.handleSpecialKey(event)
            }
            if (vmViewModel.shouldConsumeSdlTextInput(event)) {
                return true
            }

            if (event.keyCode == KeyEvent.KEYCODE_TAB) {
                //对于Tab键，为了避免选中其他的组件，这里应该直接拦截
                return true
            }
            //在输入文本的时候，应该避免继续处理按键事件
            //否则输入法的一些功能键会失效
            return super.dispatchKeyEvent(event)
        }
        event.device?.let {
            val source = event.source
            if (source and InputDevice.SOURCE_MOUSE_RELATIVE == InputDevice.SOURCE_MOUSE_RELATIVE ||
                source and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE) {

                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    //一些系统会将鼠标右键当成KEYCODE_BACK来处理，需要在这里进行拦截
                    //然后发送真实的鼠标右键
                    layout.session.handler.sendMouseRight(isPressed)
                    return false
                }
            }
        }
        if (layout.session.handler.shouldIgnoreKeyEvent(event)) {
            return super.dispatchKeyEvent(event)
        }
        return true
    }

    @Keep
    fun messageboxShowMessageBox(
        flags: Int,
        title: String?,
        message: String?,
        buttonFlags: IntArray,
        buttonIds: IntArray,
        buttonTexts: Array<String?>,
        colors: IntArray?
    ): Int = SDLActivity.messageboxShowMessageBox(
        this, flags, title, message, buttonFlags, buttonIds, buttonTexts, colors
    )

    /**
     * 已请求的目标刷新率，0 表示未请求
     * DisplayListener 据此判断当前刷新率是否低于请求档位
     */
    private var requestedRefreshRate = 0f

    /** 显示模式变化且当前刷新率低于请求档位时重新选档（如切换分辨率后，同分辨率的最高档位变了） */
    private val displayListener = object : DisplayManager.DisplayListener {
        private var lastRequestAt = 0L

        override fun onDisplayAdded(displayId: Int) {}

        override fun onDisplayRemoved(displayId: Int) {}

        override fun onDisplayChanged(displayId: Int) {
            if (SystemClock.uptimeMillis() - lastRequestAt < 1000L) return // 1 秒冷却防御部分 ROM 频繁回调
            val display = currentDisplay() ?: return
            if (
                display.displayId != displayId ||
                requestedRefreshRate <= 0f ||
                display.mode.refreshRate >= requestedRefreshRate - 0.1f
            ) return
            lastRequestAt = SystemClock.uptimeMillis()
            applyMaxRefreshRatePolicy()
        }
    }

    /** 应用“请求最高刷新率”策略 */
    fun applyMaxRefreshRatePolicy() {
        val display = currentDisplay() ?: return
        if (!RendererSettings.requestMaxRefreshRate.getValue()) {
            requestedRefreshRate = 0f
            setPreferredDisplayModeId(0)
            return
        }
        val best = maxRefreshRateMode(display)
        requestedRefreshRate = best.refreshRate
        setPreferredDisplayModeId(best.modeId)
    }

    /** 当前关联的 Display；API 30 前走已废弃的 getDefaultDisplay */
    private fun currentDisplay(): Display? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display
        else @Suppress("DEPRECATION") windowManager.defaultDisplay
    }

    /** 在与当前模式同分辨率的档位中取最高刷新率档（只比同分辨率，避免选到低分辨率高刷档） */
    private fun maxRefreshRateMode(display: Display): Display.Mode {
        val current = display.mode
        return display.supportedModes.fold(current) { best, mode ->
            if (mode.physicalWidth == current.physicalWidth &&
                mode.physicalHeight == current.physicalHeight &&
                mode.refreshRate > best.refreshRate
            ) mode else best
        }
    }

    /** modeId 传 0 表示清除窗口的显示模式偏好 */
    private fun setPreferredDisplayModeId(modeId: Int) {
        val attributes = window.attributes
        if (attributes.preferredDisplayModeId == modeId) return
        attributes.preferredDisplayModeId = modeId
        window.attributes = attributes
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        surfaceGeneration++
        availableSurfaceTexture = surface

        val nativeSurface = Surface(surface)
        applyMaxRefreshRatePolicy()
        SdlBridge.prepareSurface(this, nativeSurface, gameTextureView?.parent as? ViewGroup, surface)

        val layout = vmViewModel.currentLayout
        if (vmViewModel.isRunning) {
            val runningLayout = layout ?: error("Running game without a launch session")
            ZLBridge.setupBridgeWindow(nativeSurface)
            // surface 重建后新 SurfaceTexture 的渲染 buffer 回落视图尺寸，须重新恢复渲染状态；
            // 复用分支若不重置销毁标记，后续尺寸回调会被持续阻塞，错位状态将无法自愈
            runningLayout.session.handler.mIsSurfaceDestroyed = false
            requestRefreshWindowSize(screenSize = referenceScreenSize(fallback = IntSize(width, height)))
            return
        }

        layout?.session?.handler?.mIsSurfaceDestroyed = false
        tryStartGame()
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        val handler = vmViewModel.currentLayout?.session?.handler ?: return
        if (handler.mIsSurfaceDestroyed || !vmViewModel.isRunning) return
        requestRefreshWindowSize(screenSize = referenceScreenSize(fallback = IntSize(width, height)))
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        surfaceGeneration++
        if (availableSurfaceTexture === surface) availableSurfaceTexture = null
        cancelPendingSurfaceLaunch()

        val nativeSurface = SDLSurface.getNativeSurface()
        if (SdlBridge.beginSurfaceDestroy(surface, nativeSurface)) {
            if (SdlBridge.sdlEnabled) {
                SDLActivity.getSDLSurface()?.surfaceDestroyed()
            }
            SdlBridge.unregisterSurface(nativeSurface)
        }
        vmViewModel.currentLayout?.session?.handler?.mIsSurfaceDestroyed = true
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        captureMagnifierFrame()
    }
}
