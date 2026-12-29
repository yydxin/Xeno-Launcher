/*
 * Zalith Launcher 2 Community
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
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

package com.movtery.zalithlauncher.game.download.modpack.update

import android.os.StatFs
import com.google.gson.JsonParser
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.game.download.addon.platform.mcim.mapMCIMMirrorUrls
import com.movtery.zalithlauncher.game.download.engine.BatchDownloader
import com.movtery.zalithlauncher.game.download.engine.DownloadRequest
import com.movtery.zalithlauncher.game.download.engine.Fetcher
import com.movtery.zalithlauncher.game.download.modpack.meta.ModpackMeta
import com.movtery.zalithlauncher.game.download.modpack.meta.ModpackPaths
import com.movtery.zalithlauncher.game.path.getGameHome
import com.movtery.zalithlauncher.game.path.getVersionsHome
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.utils.file.formatFileSize
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

internal data class SourceState(
    val versionDir: File,
    val instanceDir: File,
    val metaDir: File,
    val meta: ModpackMeta?,
    val legacy: Boolean,
    val legacyFileExists: Boolean,
    val hint: LocalPackHint?,
    val recordError: String?,
    val hasBackup: Boolean
) {
    val isModpack: Boolean
        get() = meta != null || hint != null || legacyFileExists || hasBackup
}

internal data class Prepared(
    val staged: StagedPack,
    val changes: ChangeSet,
    val archiveBytes: Long
)

// ---------------- 内部流程 ----------------

internal suspend fun ModpackUpdateService.prepare(
    version: Version,
    state: SourceState,
    meta: ModpackMeta,
    remote: PackUpdateSource.RemotePack,
    workRoot: File,
    onProgress: (String) -> Unit
): Prepared {
    onProgress("正在解析新版整合包清单")
    val archive = ArchiveCache.ensure(remote)
    val staged = PackSnapshot.stage(
        archive = archive,
        workDir = workRoot,
        expectedPlatform = meta.platformType()
            ?: throw IllegalStateException("来源记录中的平台无效：${meta.platform}"),
        onProgress = onProgress
    )
    validateCompatibility(version, staged, meta)

    onProgress("正在比较本地文件与新清单")
    val baseline = PackSnapshot.localBaseline(state.instanceDir, meta)
    val changes = PackSnapshot.diff(
        instanceDir = state.instanceDir,
        baseline = baseline,
        staged = staged,
        onProgress = onProgress
    )
    return Prepared(staged = staged, changes = changes, archiveBytes = archive.length())
}

internal fun ModpackUpdateService.validateCompatibility(
    version: Version,
    staged: StagedPack,
    meta: ModpackMeta
) {
    val currentGameVersion = gameVersionFor(version, meta)
    val newGameVersion = staged.gameVersion
    if (!newGameVersion.isNullOrBlank() &&
        !currentGameVersion.isNullOrBlank() &&
        newGameVersion != currentGameVersion
    ) {
        throw IllegalStateException(
            "新版整合包要求 Minecraft $newGameVersion，当前实例是 $currentGameVersion；" +
                    "本工具只做同版本增量更新，请安装新的整合包实例"
        )
    }

    val info = version.getVersionInfo() ?: return
    val currentLoader = info.loaderInfos
        .firstOrNull { it.loader in ONLINE_LOADERS }
        ?.loader
    val newLoader = staged.loader?.let { name ->
        ModLoader.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    } ?: return

    if (newLoader !in ONLINE_LOADERS) return
    if (currentLoader == null) {
        throw IllegalStateException(
            "新版整合包需要 ${newLoader.displayName}，但当前实例没有可识别的模组加载器；" +
                    "请安装新的整合包实例"
        )
    }
    if (currentLoader != newLoader) {
        throw IllegalStateException(
            "新版整合包将加载器从 ${currentLoader.displayName} 更换为 ${newLoader.displayName}；" +
                    "本工具不自动更换加载器，请安装新的整合包实例"
        )
    }
}

internal suspend fun ModpackUpdateService.downloadAll(
    writes: List<WriteOp>,
    workRoot: File,
    onProgress: (String) -> Unit
): Map<String, File> {
    val downloadDir = File(workRoot, "downloads").apply { mkdirs() }
    val requests = writes.map { op ->
        val target = File(downloadDir, op.path)
        DownloadRequest(
            urls = op.entry.urls.flatMap { it.mapMCIMMirrorUrls() },
            targetFile = target,
            sha1 = op.entry.sha1,
            expectedSize = op.entry.size.takeIf { it > 0 } ?: -1L
        )
    }
    val downloader = BatchDownloader(
        requests = requests,
        maxConnections = MAX_DOWNLOAD_CONNECTIONS,
        retryRounds = DOWNLOAD_RETRY_ROUNDS
    )
    downloader.onUpdate = { progress ->
        onProgress(
            "正在下载有变化的文件：${progress.downloadedFiles}/${progress.totalFiles}" +
                    "（${formatFileSize(progress.downloadedBytes)}）"
        )
    }
    try {
        downloader.run()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        throw IllegalStateException("下载更新文件失败：${readableMessage(e)}", e)
    }

    val result = writes.associate { op -> op.path to File(downloadDir, op.path) }
    result.forEach { (path, file) ->
        if (!file.isFile) {
            throw IllegalStateException("下载文件缺失：$path")
        }
    }
    return result
}

internal fun ModpackUpdateService.applyWrites(
    instanceDir: File,
    writes: List<WriteOp>,
    downloaded: Map<String, File>,
    onProgress: (String) -> Unit
) {
    writes.forEachIndexed { index, op ->
        if (ModpackPaths.isProtectedPath(op.destPath) || ModpackPaths.isMetadataPath(op.destPath)) {
            throw IllegalStateException("拒绝写入受保护路径：${op.destPath}")
        }
        val source = downloaded[op.path] ?: op.entry.source
            ?: throw IllegalStateException("缺少待写入的文件内容：${op.path}")
        if (!source.isFile) {
            throw IllegalStateException("待写入的源文件不存在：${source.absolutePath}")
        }
        val target = ModpackPaths.resolve(instanceDir, op.destPath)
            ?: throw IllegalStateException("写入路径越界：${op.destPath}")
        if (target.isDirectory) {
            throw IllegalStateException("写入目标是目录：${op.destPath}")
        }

        ModpackUpdater.copyFile(source, target)

        val expectedSha1 = op.entry.sha1
        if (expectedSha1 != null &&
            !ModpackUpdater.sha1(target).equals(expectedSha1, ignoreCase = true)
        ) {
            throw IllegalStateException("写入后 SHA-1 校验失败：${op.destPath}")
        }
        if (expectedSha1 == null && op.entry.size > 0 && target.length() != op.entry.size) {
            throw IllegalStateException("写入后文件大小校验失败：${op.destPath}")
        }

        if ((index + 1) % 50 == 0 || index + 1 == writes.size) {
            onProgress("正在应用文件变更（${index + 1}/${writes.size}）")
        }
    }
}

internal fun ModpackUpdateService.deleteRemoved(
    instanceDir: File,
    removed: List<String>,
    onProgress: (String) -> Unit
) {
    removed.forEachIndexed { index, rawPath ->
        val path = ModpackPaths.normalize(rawPath)
            ?: throw IllegalStateException("非法的删除路径：$rawPath")
        if (ModpackPaths.isProtectedPath(path) || ModpackPaths.isMetadataPath(path)) {
            throw IllegalStateException("拒绝删除受保护路径：$path")
        }
        val target = ModpackPaths.resolve(instanceDir, path)
            ?: throw IllegalStateException("删除路径越界：$path")
        if (target.isDirectory) {
            throw IllegalStateException("拒绝删除目录：$path")
        }
        if (target.exists() && !target.delete()) {
            throw IllegalStateException("删除文件失败：$path")
        }
        if ((index + 1) % 100 == 0 || index + 1 == removed.size) {
            onProgress("正在清理旧版本文件（${index + 1}/${removed.size}）")
        }
    }
}

internal fun ModpackUpdateService.ensureEnoughSpace(
    instanceDir: File,
    downloadBytes: Long,
    backupBytes: Long
) {
    val available = try {
        StatFs(instanceDir.absolutePath).availableBytes
    } catch (e: Throwable) {
        Logger.warning(TAG, "无法读取存储空间，跳过空间检查。", e)
        return
    }
    val required = downloadBytes.coerceAtLeast(0L) +
            backupBytes.coerceAtLeast(0L) +
            SPACE_MARGIN
    if (available < required) {
        throw IllegalStateException(
            "存储空间不足：需要约 ${formatFileSize(required)}" +
                    "（下载 ${formatFileSize(downloadBytes)} + 备份 ${formatFileSize(backupBytes)}" +
                    " + 安全余量 ${formatFileSize(SPACE_MARGIN)}），" +
                    "当前可用 ${formatFileSize(available)}"
        )
    }
}

internal fun ModpackUpdateService.restoreQuietly(state: SourceState, session: BackupSession?): RestoreOutcome? {
    val active = session ?: return null
    return runCatching {
        ModpackUpdater.restore(
            instanceDir = state.instanceDir,
            sourceDir = state.metaDir,
            backupDir = active.dir
        )
    }.onFailure { error ->
        Logger.error(TAG, "从备份回滚失败：${active.dir.absolutePath}", error)
    }.getOrNull()
}

internal fun ModpackUpdateService.requireUpdateMeta(state: SourceState, version: Version): ModpackMeta {
    if (!state.isModpack) {
        throw IllegalStateException("无法确认来源，不参与更新：未找到来源记录或本地整合包清单")
    }
    if (state.recordError != null && state.meta == null) {
        throw IllegalStateException(state.recordError)
    }
    val meta = state.meta
        ?: throw IllegalStateException("无法确认来源，不参与更新：缺少可用的来源记录")
    val platform = meta.platformType()
        ?: throw IllegalStateException("来源记录中的平台无效：${meta.platform}")
    if (platform !in ONLINE_PLATFORMS) {
        throw UnsupportedOperationException("${platform.displayName} 没有在线更新来源，无法执行更新")
    }
    isolationBlockReason(version, state)?.let { throw IllegalStateException(it) }
    return meta
}

internal fun ModpackUpdateService.sourceState(version: Version): SourceState {
    val instanceDir = version.getGameDir()
    val versionDir = version.getVersionPath()
    val candidates = listOf(versionDir, instanceDir)
        .distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }

    var meta: ModpackMeta? = null
    var metaDir = versionDir
    var legacy = false
    var recordError: String? = null
    for (dir in candidates) {
        val record = try {
            ModpackMeta.loadRecord(dir)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (recordError == null) {
                recordError = "来源记录解析失败：${readableMessage(e)}"
            }
            null
        }
        if (record != null) {
            meta = record.meta
            metaDir = dir
            legacy = record.legacy
            recordError = null
            break
        }
    }

    val hint = PackSnapshot.readLocalHint(instanceDir)
        ?: if (instanceDir.absolutePath != versionDir.absolutePath) {
            PackSnapshot.readLocalHint(versionDir)
        } else null
    val legacyFileExists = ModpackMeta.legacyMetaFile(versionDir).isFile ||
            ModpackMeta.legacyMetaFile(instanceDir).isFile
    val hasBackup = ModpackUpdater.latestBackupDir(instanceDir) != null

    return SourceState(
        versionDir = versionDir,
        instanceDir = instanceDir,
        metaDir = metaDir,
        meta = meta,
        legacy = legacy,
        legacyFileExists = legacyFileExists,
        hint = hint,
        recordError = recordError,
        hasBackup = hasBackup
    )
}

internal fun ModpackUpdateService.isolationBlockReason(version: Version, state: SourceState): String? {
    val instanceRoot = runCatching { state.instanceDir.canonicalFile }.getOrNull() ?: return null
    val versionRoot = runCatching { version.getVersionPath().canonicalFile }.getOrNull()
        ?: return null
    if (instanceRoot.path == versionRoot.path) return null
    return "该实例未启用版本隔离（游戏目录为 ${state.instanceDir.absolutePath}），" +
            "更新会写入共享游戏目录，已阻止操作；请先在版本设置中启用版本隔离"
}

internal fun ModpackUpdateService.gameVersionFor(version: Version, meta: ModpackMeta): String? =
    version.getVersionInfo()?.minecraftVersion?.takeIf { it.isNotBlank() }
        ?: meta.gameVersion?.takeIf { it.isNotBlank() }

internal fun ModpackUpdateService.loaderKeyFor(version: Version, meta: ModpackMeta): String? {
    val fromVersion = version.getVersionInfo()?.loaderInfos
        ?.firstOrNull { it.loader in ONLINE_LOADERS }
        ?.loader
        ?.let { PackUpdateSource.loaderKey(it.name) }
    return fromVersion ?: PackUpdateSource.loaderKey(meta.loader)
}

internal fun ModpackUpdateService.installedVersions(): List<Version> {
    val gameHome = getGameHome()
    if (gameHome.isBlank()) return emptyList()
    val versionsDir = File(getVersionsHome(gameHome))
    return versionsDir.listFiles()
        ?.filter { it.isDirectory }
        ?.mapNotNull { dir -> VersionsManager.loadVersion(gameHome, dir.name) }
        ?.filter { it.isValid() }
        ?.sortedBy { it.getVersionName() }
        .orEmpty()
}

internal fun ModpackUpdateService.lockFor(instanceDir: File): Mutex {
    val key = runCatching { instanceDir.canonicalPath }
        .getOrDefault(instanceDir.absolutePath)
    return instanceLocks.computeIfAbsent(key) { Mutex() }
}

internal fun ModpackUpdateService.createWorkDir(prefix: String): File {
    val root = File(PathManager.DIR_CACHE, "modpack_update_work").apply { mkdirs() }
    if (!root.isDirectory) {
        throw IllegalStateException("无法创建临时目录：${root.absolutePath}")
    }
    val dir = File(root, "$prefix-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}")
    if (!dir.mkdirs()) {
        throw IllegalStateException("无法创建临时目录：${dir.absolutePath}")
    }
    return dir
}

internal fun ModpackUpdateService.buildSuccessMessage(
    remote: PackUpdateSource.RemotePack,
    changes: ChangeSet,
    loaderInstalled: Boolean,
    loaderResultNote: String?,
    loaderNotes: List<String>
): String = buildString {
    append("整合包已更新到 ")
    append(remote.versionName.ifBlank { remote.versionId })
    append("：新增 ")
    append(changes.added.size)
    append("，修改 ")
    append(changes.changed.size)
    append("，删除 ")
    append(changes.removed.size)
    if (changes.conflicts.isNotEmpty()) {
        append("；保留用户配置/用户文件 ")
        append(changes.conflicts.size)
        append(" 个（新版本写入 .new）")
    }
    if (changes.keptUserConfig.isNotEmpty()) {
        append("；保留被用户修改的旧配置 ")
        append(changes.keptUserConfig.size)
        append(" 个")
    }
    if (changes.skippedProtected.isNotEmpty()) {
        append("；跳过受保护路径 ")
        append(changes.skippedProtected.size)
        append(" 个")
    }
    append("；保留用户文件 ")
    append(changes.userFilesKept)
    append(" 个")
    if (loaderInstalled && !loaderResultNote.isNullOrBlank()) {
        append("；")
        append(loaderResultNote)
    } else if (!loaderInstalled) {
        val note = loaderResultNote?.takeIf { it.isNotBlank() }
            ?: loaderNotes.firstOrNull { it.isNotBlank() }
        if (!note.isNullOrBlank()) {
            append("；加载器未更新：")
            append(note)
        }
    }
}

internal fun ModpackUpdateService.buildFailureMessage(error: Throwable, outcome: RestoreOutcome?): String = buildString {
    if (outcome == null) {
        append("更新失败：")
        append(readableMessage(error))
        append("。尚未创建备份，实例文件未被修改")
    } else {
        if (outcome.errors.isEmpty()) {
            append("更新失败，已从备份回滚：")
        } else {
            append("更新失败，回滚未完全成功：")
        }
        append(readableMessage(error))
        append("。已还原 ")
        append(outcome.restored)
        append(" 个文件，删除 ")
        append(outcome.deleted)
        append(" 个更新新增的文件")
        if (outcome.errors.isNotEmpty()) {
            append("。回滚问题：")
            append(outcome.errors.take(3).joinToString("；"))
        }
    }
}

internal fun ModpackUpdateService.buildCancelledMessage(outcome: RestoreOutcome?): String = buildString {
    append("更新已取消")
    if (outcome == null) {
        append("；尚未创建备份，实例文件未被修改")
    } else {
        append("，已从备份回滚（还原 ")
        append(outcome.restored)
        append(" 个文件，删除 ")
        append(outcome.deleted)
        append(" 个更新新增的文件）")
        if (outcome.errors.isNotEmpty()) {
            append("；回滚问题：")
            append(outcome.errors.take(3).joinToString("；"))
        }
    }
}

internal fun ModpackUpdateService.failureReport(
    cancelled: Boolean,
    message: String,
    error: String?
): ModpackUpdateReport = ModpackUpdateReport(
    success = false,
    cancelled = cancelled,
    message = message,
    error = error
)

internal fun ModpackUpdateService.readLoaderUpdated(backupDir: File): Boolean = runCatching {
    val report = File(backupDir, "report.json")
    if (!report.isFile) return false
    JsonParser.parseString(report.readText())
        .asJsonObject
        .get("loaderUpdated")
        ?.takeIf { !it.isJsonNull }
        ?.asBoolean == true
}.getOrDefault(false)

internal fun ModpackUpdateService.readableMessage(error: Throwable): String =
    error.message?.takeIf { it.isNotBlank() } ?: error::class.java.simpleName

/**
 * 新版整合包压缩包的本地缓存：`plan` 下载一次，`apply` 在缓存有效时直接复用。
 */
private object ArchiveCache {
    private val cacheLocks = ConcurrentHashMap<String, Mutex>()
    private val cacheDir = File(PathManager.DIR_CACHE, "modpack_update")

    suspend fun ensure(remote: PackUpdateSource.RemotePack): File {
        val safeName = remote.fileName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .takeLast(80)
            .ifBlank { "pack.zip" }
        val target = File(cacheDir, "${remote.platform.id}-${remote.versionId}-$safeName")
        val lock = cacheLocks.computeIfAbsent(target.absolutePath) { Mutex() }
        return lock.withLock {
            if (isValid(target, remote)) return@withLock target

            cacheDir.mkdirs()
            if (!cacheDir.isDirectory) {
                throw IllegalStateException("无法创建更新缓存目录：${cacheDir.absolutePath}")
            }
            val temp = File(cacheDir, "${target.name}.part")
            try {
                Fetcher.downloadFile(
                    urls = remote.downloadUrl.mapMCIMMirrorUrls(),
                    targetFile = temp,
                    sha1 = remote.downloadSha1,
                    retry = 3
                )
                if (!temp.isFile) {
                    throw IllegalStateException("新版整合包下载后文件缺失")
                }
                if (remote.downloadSha1 != null &&
                    !ModpackUpdater.sha1(temp).equals(remote.downloadSha1, ignoreCase = true)
                ) {
                    throw IllegalStateException("新版整合包 SHA-1 校验失败")
                }
                if (remote.downloadSize > 0 && temp.length() != remote.downloadSize) {
                    throw IllegalStateException(
                        "新版整合包大小校验失败：期望 ${remote.downloadSize}，实际 ${temp.length()}"
                    )
                }
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                prune(target)
                target
            } catch (e: CancellationException) {
                temp.delete()
                throw e
            } catch (e: Throwable) {
                temp.delete()
                if (e is IllegalStateException) throw e
                throw IllegalStateException("下载新版整合包失败：${ModpackUpdateService.readableMessage(e)}", e)
            }
        }
    }

    private fun isValid(file: File, remote: PackUpdateSource.RemotePack): Boolean {
        if (!file.isFile) return false
        if (remote.downloadSha1 != null) {
            return ModpackUpdater.sha1(file).equals(remote.downloadSha1, ignoreCase = true)
        }
        if (remote.downloadSize > 0) {
            return file.length() == remote.downloadSize
        }
        return true
    }

    private fun prune(keep: File) {
        val others = cacheDir.listFiles()
            ?.filter { it.isFile && it.absolutePath != keep.absolutePath }
            ?: return
        others.sortedByDescending { it.lastModified() }
            .drop(2)
            .forEach { it.delete() }
    }
}
