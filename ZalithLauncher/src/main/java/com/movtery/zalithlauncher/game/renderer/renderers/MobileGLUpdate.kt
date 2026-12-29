/*
 * Xeno-Launcher
 * MobileGL in-app library update: downloads the official
 * tfgh6/MobileGL-Android-Plugin release APK and extracts the three
 * component libraries for this ABI (libMobileGL.so core,
 * libSfpew_real.so, libMobileGLServer.so) into private storage as one
 * group. Every library is ELF-architecture verified and SHA-256 pinned;
 * the group is enabled only when all three verify, otherwise the whole
 * group falls back to the bundled libraries so components never mix
 * versions. A component that did not change between releases is fine:
 * it is simply re-installed identical. Updating never requires
 * reinstalling the launcher.
 */

package com.movtery.zalithlauncher.game.renderer.renderers

import android.os.Build
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.utils.io.ContentLimitExceededException
import com.movtery.zalithlauncher.utils.io.copyToLimited
import com.movtery.zalithlauncher.utils.io.readBytesLimited
import com.movtery.zalithlauncher.utils.logging.Logger
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

private const val TAG = "MobileGLUpdate"

object MobileGLUpdate {
    /** Plugin release version of the libraries bundled with this build. */
    const val BUNDLED_VERSION = "26.0.28"

    /** MobileGL core version inside the bundled plugin release. */
    const val BUNDLED_CORE_VERSION = "26.12-dev.7a04609"

    /** The three component libraries updated together as one group. */
    val LIBRARY_NAMES = listOf("libMobileGL.so", "libSfpew_real.so", "libMobileGLServer.so")

    private const val RELEASE_API =
        "https://api.github.com/repos/tfgh6/MobileGL-Android-Plugin/releases/latest"

    /** GitHub release 元数据响应上限 */
    private const val MAX_METADATA_BYTES = 4L * 1024 * 1024

    /** 官方 release APK 响应上限 */
    private const val MAX_APK_BYTES = 512L * 1024 * 1024

    /** 提取出的单个组件库大小上限 */
    private const val MAX_LIBRARY_BYTES = 64L * 1024 * 1024

    data class UpdatedLibraries(
        val core: File,
        val coreSha256: String,
        val sfpew: File,
        val server: File,
        val version: String
    )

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

    fun currentVersion(): String = updatedLibraries()?.version ?: BUNDLED_VERSION

    fun isUpdated(): Boolean = updatedLibraries() != null

    /**
     * The verified updated library group, or null to use the bundled one.
     * Re-verifies existence and SHA-256 of all three libraries on every
     * call; if any component is missing or corrupted the whole group
     * falls back to bundled so versions never mix.
     */
    fun updatedLibraries(): UpdatedLibraries? {
        val abi = packagedAbi() ?: return null
        val meta = runCatching { JSONObject(metaFile().readText()) }.getOrNull() ?: return null
        if (meta.optString("abi") != abi) return null
        val hashes = meta.optJSONObject("sha256") ?: return null
        val files = LIBRARY_NAMES.map { name ->
            val file = File(updateDir(), name)
            if (!file.isFile || file.length() < 1_000) return null
            val sha = sha256(file) ?: return null
            if (sha != hashes.optString(name)) {
                Logger.warning(
                    TAG,
                    "Updated $name failed SHA-256 verification, using bundled group"
                )
                return null
            }
            file to sha
        }
        return UpdatedLibraries(
            core = files[0].first,
            coreSha256 = files[0].second,
            sfpew = files[1].first,
            server = files[2].first,
            version = meta.optString("version", BUNDLED_VERSION)
        )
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
                    // 注意：GitHub 资产 digest 是整个 APK 的摘要，不能拿来和
                    // 解压出的单个 .so 比对；组件完整性靠下面的 ELF 校验 +
                    // 整组 SHA-256 落盘钉住（updatedLibraries 每次复验）。
                    break
                }
            }
            val url = apkUrl?.takeIf { it.startsWith("https://github.com/tfgh6/MobileGL-Android-Plugin/") }
                ?: return Result.Failed("MobileGL_UI.apk not found in official release")

            // Extract and verify all three components first; install only
            // when the whole group verifies, so a partial/corrupt update
            // never replaces the working group. Unchanged components
            // (identical files) install as-is without error.
            val tmps = LIBRARY_NAMES.map { File(updateDir(), "$it.tmp") }
            try {
                extractLibraries(url, abi, LIBRARY_NAMES, tmps)
                tmps.forEachIndexed { index, tmp ->
                    verifyElf(tmp, abi, LIBRARY_NAMES[index])
                }
                val hashes = JSONObject()
                tmps.forEachIndexed { index, tmp ->
                    hashes.put(
                        LIBRARY_NAMES[index],
                        sha256(tmp) ?: error("SHA-256 computation failed")
                    )
                }
                tmps.forEachIndexed { index, tmp ->
                    val dest = File(updateDir(), LIBRARY_NAMES[index])
                    if (dest.exists()) dest.delete()
                    check(tmp.renameTo(dest)) {
                        "Failed to install updated ${LIBRARY_NAMES[index]}"
                    }
                }
                metaFile().writeText(
                    JSONObject()
                        .put("version", tag)
                        .put("abi", abi)
                        .put("sha256", hashes)
                        .toString()
                )
            } finally {
                tmps.forEach { runCatching { it.delete() } }
            }
            Logger.info(TAG, "MobileGL updated to $tag ($abi)")
            Result.Updated(tag)
        }.getOrElse {
            Logger.warning(TAG, "MobileGL update failed", it)
            Result.Failed(it.message ?: it.javaClass.simpleName)
        }
    }

    /** Remove the updated library group, reverting to the bundled one. */
    fun revertToBundled() {
        LIBRARY_NAMES.forEach { File(updateDir(), it).delete() }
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
            if (conn.contentLengthLong > MAX_METADATA_BYTES) {
                throw ContentLimitExceededException(MAX_METADATA_BYTES, "GitHub release metadata", conn.contentLengthLong)
            }
            return conn.inputStream.use { input ->
                String(input.readBytesLimited(MAX_METADATA_BYTES, "GitHub release metadata"), Charsets.UTF_8)
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun extractLibraries(
        apkUrl: String,
        abi: String,
        names: List<String>,
        dests: List<File>
    ) {
        val wanted = names.mapIndexed { index, name -> "lib/$abi/$name" to dests[index] }
            .toMap().toMutableMap()
        val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 120_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Xeno-Launcher")
        }
        try {
            check(conn.responseCode in 200..299) { "HTTP ${conn.responseCode} downloading release" }
            if (conn.contentLengthLong > MAX_APK_BYTES) {
                throw ContentLimitExceededException(MAX_APK_BYTES, "MobileGL release APK", conn.contentLengthLong)
            }
            ZipInputStream(conn.inputStream.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null && wanted.isNotEmpty()) {
                    val dest = wanted.remove(entry.name)
                    if (dest != null) {
                        if (entry.size > MAX_LIBRARY_BYTES) {
                            throw ContentLimitExceededException(MAX_LIBRARY_BYTES, "MobileGL library entry", entry.size)
                        }
                        dest.outputStream().use { out ->
                            zip.copyToLimited(out, MAX_LIBRARY_BYTES, "MobileGL library entry")
                        }
                    }
                    entry = zip.nextEntry
                }
            }
            check(wanted.isEmpty()) {
                "Missing in official release APK: ${wanted.keys.joinToString()}"
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun verifyElf(file: File, abi: String, name: String) {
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
        // Core and SFPEW are multi-MB; the IPC server stub is only a few KB
        val minSize = if (name == "libMobileGLServer.so") 1_000L else 1_000_000L
        check(file.length() > minSize) { "Downloaded $name suspiciously small" }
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
