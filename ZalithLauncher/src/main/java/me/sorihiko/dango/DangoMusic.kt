/*
 * DangoMusic - Copyright (C) Sorihiko and contributors
 * https://github.com/Sorihiko/DangoMusic
 *
 * Android adaptation for XenoLauncher: only the directory holder the music
 * core needs is kept; the Minecraft module/event system is not ported.
 * Licensed under GPL-3.0 (see the DangoMusic project).
 */

package me.sorihiko.dango

import java.io.File
import java.nio.file.Path

/**
 * DangoMusic 核心在 Android 上的最小适配：只提供配置/凭证目录。
 * 凭证目录必须位于应用私有目录，登录 Cookie 只存放在这里。
 */
class DangoMusic private constructor(dir: File) {
    /** 配置、缓存目录 */
    val clientDir: Path = dir.toPath()

    /** 登录凭证目录（应用私有目录内） */
    val credentialDir: Path = dir.toPath()

    companion object {
        const val MOD_ID = "dangomusic"

        lateinit var instance: DangoMusic
            private set

        /** XenoLauncher 在首次打开音乐播放器时调用，传入应用私有目录下的子目录。 */
        @JvmStatic
        @Synchronized
        fun init(dir: File) {
            if (::instance.isInitialized) return
            // 目录建不出来也继续：后续凭证读写各自兜底，不在此崩
            runCatching { if (!dir.isDirectory) dir.mkdirs() }
            instance = DangoMusic(dir)
        }

        val initialized: Boolean get() = ::instance.isInitialized
    }
}
