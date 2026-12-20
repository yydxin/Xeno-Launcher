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

package com.movtery.zalithlauncher

import android.app.Application
import android.content.res.Configuration
import android.os.Process
import android.util.Log
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.addLastModifiedToFileCacheKey
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import com.kyant.fishnet.Fishnet
import com.movtery.zalithlauncher.context.GlobalContext
import com.movtery.zalithlauncher.context.refreshContext
import com.movtery.zalithlauncher.coroutine.TaskSystem
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.path.GamePathManager
import com.movtery.zalithlauncher.keepalive.TaskKeepAlive
import com.movtery.zalithlauncher.notification.DownloadLiveUpdate
import com.movtery.zalithlauncher.path.IMAGE_LOADER_CLIENT
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.setting.loadAllSettings
import com.movtery.zalithlauncher.ui.activities.showFatalError
import com.movtery.zalithlauncher.ui.activities.showLauncherCrash
import com.movtery.zalithlauncher.utils.CrashLog
import com.movtery.zalithlauncher.utils.ExitReasonCollector
import com.movtery.zalithlauncher.utils.device.Architecture
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.network.TLSSecurity
import com.movtery.zalithlauncher.utils.writeCrashFile
import com.tencent.mmkv.MMKV
import dagger.hilt.android.HiltAndroidApp
import okio.Path.Companion.toOkioPath
import kotlin.properties.Delegates

@HiltAndroidApp
class ZLApplication : Application(), SingletonImageLoader.Factory {
    companion object {
        @JvmStatic
        var DEVICE_ARCHITECTURE by Delegates.notNull<Int>()
    }

    override fun onCreate() {
        // 崩溃日志捕获最先装（所有进程都执行），记录后走原有流程
        CrashLog.install(this)

        val processName = CrashLog.processName(this)
        if (processName.endsWith(":music")) {
            // 音乐进程只做最小初始化：路径 + 原生日志。
            // 不初始化 MMKV/设置/Logger/TaskKeepAlive/DownloadLiveUpdate，
            // 播放服务代码里也不要用它们（只用 android.util.Log），
            // 否则独立进程的内存隔离没有意义。
            runCatching {
                GlobalContext = this@ZLApplication
                refreshContext(this)
                Fishnet.init(this, PathManager.DIR_NATIVE_LOGS.absolutePath)
            }
            super.onCreate()
            return
        }
        if (processName == packageName) {
            // 系统退出原因只在主进程收集，避免多进程重复追加同一份历史
            ExitReasonCollector.collectAsync(this)
        }

        runCatching {
            GlobalContext = this@ZLApplication
            TLSSecurity.install()
            refreshContext(this)

            Fishnet.init(this, PathManager.DIR_NATIVE_LOGS.absolutePath)
            MMKV.initialize(this)
            loadAllSettings(this)
            Logger.initialize(this)
        }.onFailure {
            onLaunchFailed(it)
            return
        }

        //初始化任务保活控制器，需在任何任务开始前完成初始化
        TaskKeepAlive.initialize(this)
        // 下载/安装进度实况通知（Android 16 Live Updates / 小米焦点通知）
        DownloadLiveUpdate.initialize(this)

        Thread.setDefaultUncaughtExceptionHandler { thread, th ->
            // 先落盘崩溃日志（含音乐面包屑），再走原有崩溃流程
            CrashLog.recordCrash(thread, th, fatal = true)
            //停止所有任务
            TaskSystem.stopAll()

            val throwable = if (th is SplashException) th.cause!!
            else th

            Logger.error("Startup", "An exception occurred", throwable)

            writeCrashFile(
                file = PathManager.getLauncherCrashFile(this),
                throwable = throwable
            ) { t ->
                Logger.error("AppCrash", "An exception occurred while saving the crash report", t)
            }

            showLauncherCrash(this@ZLApplication, throwable, th !is SplashException)
            Process.killProcess(Process.myPid())
        }

        super.onCreate()
        runCatching {
            initializeData()
            PathManager.DIR_FILES_PRIVATE = getDir("files", MODE_PRIVATE)
            DEVICE_ARCHITECTURE = Architecture.getDeviceArchitecture()
            //Force x86 lib directory for Asus x86 based zenfones
            if (Architecture.isx86Device() && Architecture.is32BitsDevice) {
                val originalJNIDirectory = applicationInfo.nativeLibraryDir
                applicationInfo.nativeLibraryDir = originalJNIDirectory.take(originalJNIDirectory.lastIndexOf("/")) + "/x86"
            }
        }.onFailure(::onLaunchFailed)
    }

    private fun onLaunchFailed(launchTh: Throwable) {
        CrashLog.recordCrash(Thread.currentThread(), launchTh, fatal = true)
        val crashReport = PathManager.getLauncherCrashFile(this)
        writeCrashFile(
            file = crashReport,
            throwable = launchTh
        ) {
            Log.w("ZLApplication", "An exception occurred while saving the crash report", it)
        }
        showFatalError(this, launchTh)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshContext(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(12L * 1024 * 1024) // 12MB（封面已降采样，压低游戏进程图片缓存上限）
                    .weakReferencesEnabled(true) //弱引用
                    .build()
            }
            .diskCachePolicy(CachePolicy.ENABLED)
            .diskCache {
                DiskCache.Builder()
                    .maxSizeBytes(512L * 1024 * 1024) // 512MB
                    .directory(PathManager.DIR_IMAGE_CACHE.toOkioPath())
                    .build()
            }
            .components {
                add(KtorNetworkFetcherFactory(IMAGE_LOADER_CLIENT))
                add(GifDecoder.Factory())
                add(SvgDecoder.Factory())
            }
            .addLastModifiedToFileCacheKey(true)
            .crossfade(true)
            .build()
    }

    private fun initializeData() {
        AccountsManager.initialize(this)
        GamePathManager.initialize(this)
    }
}
