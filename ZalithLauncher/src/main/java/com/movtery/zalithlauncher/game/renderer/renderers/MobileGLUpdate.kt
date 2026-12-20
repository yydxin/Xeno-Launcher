/*
 * Xeno-Launcher
 * MobileGL in-app library update: downloads the official
 * tfgh6/MobileGL-Android-Plugin release APK, extracts libMobileGL.so for
 * this ABI into private storage after ELF architecture verification, and
 * pins its SHA-256 for the renderer proxy. Any failure keeps (or falls
 * back to) the bundled library; updating never requires reinstalling
 * the launcher.
 */

package com.movtery.zalithlauncher.game.renderer.renderers

import android.os.Build
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.utils.logging.Logger
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

private const val TAG = "MobileGLUpdate"

object MobileGLUpdate {
    /** Version of the MobileGL libraries bundled with this launcher build. */
    const val BUNDLED_VERSION = "26.0.28"

    private const val RELEASE_API =
        "https://api.github.com/repos/tfgh6/MobileGL-Android-Plugin/releases/latest"

    data class UpdatedLibrary(val file: File, val sha256: String, val version: String)

    sealed interface Result {
        data class Updated(val version: String) : Result
        data class AlreadyLatest(val version: String) : Result
        data class Failed(val message: String) : Result
    }

    private fun updateDir(): File =
        File(PathManager.DIR_FILES_PRIVATE, "mobilegl/update").apply { mkdirs() }

    private fun metaFile(): File = File(updateDir(), "meta.json")

    /** ABI of the packaged renderer libraries, or null when unsupported. */
    fun packagedAbi(): String? = when {
        File(PathManager.DIR_NATIVE_LIB, "libMobileGL.so").isFile ->
            Build.SUPPORTED_ABIS.firstOrNull { it == "arm64-v8a" || it == "x86_64" }
        else -> null
    }

    fun currentVersion(): String = updatedLibrary()?.version ?: BUNDLED_VERSION

    fun isUpdated(): Boolean = updatedLibrary() != null

    /**
     * The verified updated library, or null to use the bundled one.
     * Re-verifies existence and SHA-256 on every call so a corrupted or
     * tampered file is never handed to the renderer proxy.
     */
    fun updatedLibrary(): UpdatedLibrary? {
        val abi = packagedAbi() ?: return null
        val meta = runCatching { JSONObject(metaFile().readText()) }.getOrNull() ?: return null
        if (meta.optString("abi") != abi) return null
        val file = File(updateDir(), "libMobileGL.so")
        if (!file.isFile || file.length() < 1_000_000) return null
        val sha = sha256(file) ?: return null
        if (sha != meta.optString("sha256")) {
            Logger.warning(TAG, "Updated MobileGL library failed SHA-256 verification, using bundled")
            return null
        }
        return UpdatedLibrary(file, sha, meta.optString("version", BUNDLED_VERSION))
    }

    /** Blocking; call from a background thread. */
    fun checkAndUpdate(): Result {
        val abi = packagedAbi()
            ?: return Result.Failed("MobileGL is not available for this package/device ABI")
        return runCatching {
            val release = JSONObject(httpGetText(RELEASE_API))
            val tag = release.optString("tag_name").removePrefix("v")
            if (tag.isBlank()) return Result.Failed("No release tag in official repository response")
            if (compareVersions(tag, currentVersion()) <= 0) {
                return Result.AlreadyLatest(currentVersion())
            }
            val assets = release.optJSONArray("assets")
                ?: return Result.Failed("Official release has no assets")
            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (name.equals("MobileGL_UI.apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
            val url = apkUrl?.takeIf { it.startsWith("https://github.com/tfgh6/MobileGL-Android-Plugin/") }
                ?: return Result.Failed("MobileGL_UI.apk not found in official release")

            val tmp = File(updateDir(), "libMobileGL.so.tmp")
            extractLibrary(url, "lib/$abi/libMobileGL.so", tmp)
            verifyElf(tmp, abi)
            val sha = sha256(tmp) ?: error("SHA-256 computation failed")
            val dest = File(updateDir(), "libMobileGL.so")
            if (dest.exists()) dest.delete()
            check(tmp.renameTo(dest)) { "Failed to install updated library" }
            metaFile().writeText(
                JSONObject()
                    .put("version", tag)
                    .put("abi", abi)
                    .put("sha256", sha)
                    .toString()
            )
            Logger.info(TAG, "MobileGL updated to $tag ($abi)")
            Result.Updated(tag)
        }.getOrElse {
            Logger.warning(TAG, "MobileGL update failed", it)
            Result.Failed(it.message ?: it.javaClass.simpleName)
        }
    }

    /** Remove the updated library, reverting to the bundled one. */
    fun revertToBundled() {
        File(updateDir(), "libMobileGL.so").delete()
        metaFile().delete()
    }

    private fun httpGetText(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Xeno-Launcher")
        }
        try {
            check(conn.responseCode == 200) { "HTTP ${conn.responseCode} from GitHub API" }
            return conn.inputStream.bufferedReader().readText()
        } finally {
            conn.disconnect()
        }
    }

    private fun extractLibrary(apkUrl: String, entryName: String, dest: File) {
        val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 120_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Xeno-Launcher")
        }
        try {
            check(conn.responseCode in 200..299) { "HTTP ${conn.responseCode} downloading release" }
            ZipInputStream(conn.inputStream.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == entryName) {
                        dest.outputStream().use { out -> zip.copyTo(out, 64 * 1024) }
                        return
                    }
                    entry = zip.nextEntry
                }
            }
            error("$entryName not found in official release APK")
        } finally {
            conn.disconnect()
        }
    }

    private fun verifyElf(file: File, abi: String) {
        val header = ByteArray(20)
        file.inputStream().use { check(it.read(header) == header.size) { "Library too small" } }
        check(
            header[0] == 0x7F.toByte() && header[1] == 'E'.code.toByte() &&
                header[2] == 'L'.code.toByte() && header[3] == 'F'.code.toByte()
        ) { "Downloaded library is not an ELF file" }
        check(header[4].toInt() == 2) { "Downloaded library is not 64-bit" }
        val machine = (header[18].toInt() and 0xFF) or ((header[19].toInt() and 0xFF) shl 8)
        val expected = if (abi == "arm64-v8a") 183 else 62 // AArch64 / x86-64
        check(machine == expected) { "Downloaded library architecture mismatch (e_machine=$machine)" }
        check(file.length() > 1_000_000) { "Downloaded library suspiciously small" }
    }

    private fun sha256(file: File): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    private fun compareVersions(a: String, b: String): Int {
        val pa = a.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val pb = b.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val diff = (pa.getOrElse(i) { 0 }) - (pb.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }
}
