/*
 * Xeno-Launcher
 * MobileGL renderer integration (built-in).
 *
 * MobileGL and the renderer proxy are from tfgh6/MobileGL-Android-Plugin
 * (https://github.com/tfgh6/MobileGL-Android-Plugin), licensed under
 * LGPL-3.0; see res/raw/mobilegl_license.txt. The proxy library
 * (libRendererProxy.so) is compiled from that project's
 * android-plugin/app/src/main/cpp/renderer_proxy sources; libMobileGL.so,
 * libMobileGLServer.so and libSfpew_real.so are its prebuilt libraries.
 * Only arm64-v8a / x86_64 are supported; on 32-bit packages/devices this
 * renderer is not registered.
 */

package com.movtery.zalithlauncher.game.renderer.renderers

import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.renderer.ConfigurableRenderer
import com.movtery.zalithlauncher.game.renderer.config.ConfigScalar
import com.movtery.zalithlauncher.game.renderer.config.ConfigTarget
import com.movtery.zalithlauncher.game.renderer.config.ResolvedRendererConfig
import com.movtery.zalithlauncher.game.renderer.config.rendererConfigSpec
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.utils.logging.Logger
import java.io.File

private const val TAG = "MobileGLRenderer"

object MobileGLRenderer : ConfigurableRenderer {
    override val configSpec = rendererConfigSpec {
        fixedEnv(
            "LIBGL_ES" to "3",
            "POJAV_RENDERER" to "opengles3",
            "LIBGL_EGL" to "libRendererProxy.so"
        )
        choice(
            id = "mobileglBackend",
            title = R.string.renderer_config_mgl_backend_title,
            description = R.string.renderer_config_mgl_backend_desc,
            default = 0
        ) {
            option(0, "DirectVulkan (Magma)")
            option(1, "DirectGLES (Espryt)")
        }
        switch(
            id = "MOBILEGL_ESPRYT_USE_ANGLE",
            title = R.string.renderer_config_mgl_angle_title,
            description = R.string.renderer_config_mgl_angle_desc,
            default = false,
            target = ConfigTarget.Environment("MOBILEGL_ESPRYT_USE_ANGLE")
        )
        switch(
            id = "mobileglSfpew",
            title = R.string.renderer_config_mgl_sfpew_title,
            description = R.string.renderer_config_mgl_sfpew_desc,
            default = false,
            target = ConfigTarget.JsonField("mobileglSfpew")
        )
    }

    override val legacyConfigKeys: List<String> = listOf("builtin:mobilegl")

    override fun getRendererId(): String = "opengles3_mobilegl"

    override fun getUniqueIdentifier(): String = "7c9e2b41-5a6d-4f08-9b3e-2d1a8c6f04e5"

    override fun getRendererName(): String = "MobileGL"

    override fun getRendererSummary(): String = "OpenGL 4.6 (Vulkan/GLES)"

    override fun getMinMCVersion(config: ResolvedRendererConfig?): String? {
        val sfpew = (config?.jsonFields?.get("mobileglSfpew") as? ConfigScalar.IntValue)?.value == 1
        return if (sfpew) null else "1.17"
    }

    override fun getConfiguredEnv(config: ResolvedRendererConfig): Map<String, String> {
        val backend = when ((config.jsonFields["mobileglBackend"] as? ConfigScalar.IntValue)?.value) {
            1 -> "DirectGLES"
            else -> "DirectVulkan"
        }
        val sfpew = (config.jsonFields["mobileglSfpew"] as? ConfigScalar.IntValue)?.value == 1
        val dir = File(PathManager.DIR_FILES_PRIVATE, "mobilegl").apply { mkdirs() }
        val conf = File(dir, "runtime.conf")
        val updated = MobileGLUpdate.updatedLibraries()
        val lines = mutableListOf(
            "RENDERER_MODE=${if (sfpew) "sfpew" else "direct"}",
            "MOBILEGL_BACKEND_TYPE=$backend",
            "MOBILEGL_ESPRYT_USE_ANGLE=${if (config.environment["MOBILEGL_ESPRYT_USE_ANGLE"] == "1") "1" else "0"}"
        )
        if (sfpew) {
            // SFPEW backend is the (possibly updated) MobileGL core; the
            // updated libSfpew_real.so sits beside it in the update dir
            lines += "SFPEW_EGL=${updated?.core?.absolutePath ?: "libMobileGL.so"}"
        }
        if (updated != null) {
            // Updated library group (core + SFPEW + IPC server) downloaded
            // from the official plugin release; the proxy verifies the
            // pinned core SHA-256 and, with fallback allowed, falls back
            // to the bundled group on any failure. The server stub is
            // pointed to explicitly and also sits beside the core.
            lines += "RENDERER_SO=${updated.core.absolutePath}"
            lines += "RENDERER_SHA256=${updated.coreSha256}"
            lines += "RENDERER_ALLOW_FALLBACK=1"
            lines += "MOBILEGL_IPC_SERVER_PATH=${updated.server.absolutePath}"
        }
        runCatching { conf.writeText(lines.joinToString("\n") + "\n") }
            .onFailure { Logger.warning(TAG, "Failed to write MobileGL runtime.conf", it) }
        val extra = mutableMapOf<String, String>()
        if (sfpew) extra["SFPEW_EGL"] = updated?.core?.absolutePath ?: "libMobileGL.so"
        if (updated != null) {
            extra["MOBILEGL_IPC_SERVER_PATH"] = updated.server.absolutePath
        }
        return config.environment + mapOf(
            "MOBILEGL_BACKEND_TYPE" to backend,
            "MOBILEGL_CONFIG_FILE" to conf.absolutePath
        ) + extra
    }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { emptyList() }

    override fun getRendererLibrary(): String = "libRendererProxy.so"

    override fun getRendererEGL(): String = "libRendererProxy.so"

    /** True only when the packaged native libraries for this ABI exist. */
    fun isSupportedOnThisPackage(): Boolean = runCatching {
        File(PathManager.DIR_NATIVE_LIB, "libRendererProxy.so").isFile &&
            File(PathManager.DIR_NATIVE_LIB, "libMobileGL.so").isFile
    }.getOrDefault(false)
}
