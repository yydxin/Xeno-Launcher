package com.movtery.zalithlauncher.security

import com.movtery.zalithlauncher.game.download.modpack.meta.ModpackPaths
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 红线回归测试：受保护路径必须被代码层拒绝，防路径穿越。
 * 不依赖 Android 运行时（JVM 单测）。
 */
class ProtectedPathTest {

    @Test
    fun modpackProtectedPaths() {
        listOf(
            "saves/world/level.dat",
            "saves/New World/region/r.0.0.mca",
            "options.txt",
            "servers.dat",
            "screenshots/2026.png",
            "logs/latest.log",
            "crash-reports/crash-1.txt",
            "world/level.dat",
            "playerdata/abc.dat"
        ).forEach { path ->
            assertTrue("应受保护: $path", ModpackPaths.isProtectedPath(path))
        }

        listOf(
            "mods/sodium.jar",
            "config/sodium-options.json",
            "resourcepacks/pack.zip",
            "shaderpacks/bsl.zip"
        ).forEach { path ->
            assertFalse("不应受保护: $path", ModpackPaths.isProtectedPath(path))
        }
    }

}
