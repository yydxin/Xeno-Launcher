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

package com.movtery.zalithlauncher.game.download.game


import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.coroutine.Task
import com.movtery.zalithlauncher.coroutine.addTask
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.game.addons.modloader.fabriclike.FabricLikeVersion
import com.movtery.zalithlauncher.game.addons.modloader.forgelike.ForgeLikeVersion
import com.movtery.zalithlauncher.game.addons.modloader.forgelike.neoforge.NeoForgeVersion
import com.movtery.zalithlauncher.game.addons.modloader.modlike.ModVersion
import com.movtery.zalithlauncher.game.download.addon.platform.mcim.mapMCIMMirrorUrls
import com.movtery.zalithlauncher.game.download.game.fabric.getFabricLikeCompleterTask
import com.movtery.zalithlauncher.game.download.game.fabric.getFabricLikeDownloadTask
import com.movtery.zalithlauncher.game.download.game.forge.getForgeLikeAnalyseTask
import com.movtery.zalithlauncher.game.download.game.forge.getForgeLikeDownloadTask
import com.movtery.zalithlauncher.game.download.game.forge.getForgeLikeInstallTask
import com.movtery.zalithlauncher.game.download.game.forge.isNeoForge
import com.movtery.zalithlauncher.game.download.game.forge.targetTempForgeLikeInstaller
import com.movtery.zalithlauncher.game.version.download.MinecraftDownloader
import com.movtery.zalithlauncher.game.version.installed.VersionConfig
import com.movtery.zalithlauncher.game.version.installed.VersionFolders
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.ui.AndroidStringText
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.utils.file.copyDirectoryContents
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.network.downloadFileFromSources
import com.movtery.zalithlauncher.utils.network.withSpeedReport
import kotlinx.coroutines.Dispatchers
import org.apache.commons.io.FileUtils
import java.io.File

private const val TAG = "GameInstaller"

/**
 * 获取下载原版 Task
 */
internal fun GameInstaller.createMinecraftDownloadTask(
    tempClientName: String,
    tempVersionsDir: File
): Task {
    val mcDownloader = MinecraftDownloader(
        context = context,
        version = info.gameVersion,
        customName = info.customVersionName,
        downloader = downloader,
        onThrowable = { throw it }
    )

    return mcDownloader.getDownloadTask(tempClientName, tempVersionsDir)
}

/**
 * @param tempFolderName 临时ModLoader版本文件夹名称
 */
internal fun GameInstaller.createForgeLikeTask(
    forgeLikeVersion: ForgeLikeVersion,
    loaderVersion: String = forgeLikeVersion.versionName,
    tempGameDir: File,
    tempMinecraftDir: File,
    tempFolderName: String,
    addTask: (title: AndroidStringText, icon: Int?, task: Task) -> Unit
) {
    //类似 1.19.3-41.2.8 格式，优先使用 Version 中要求的版本而非 Inherit（例如 1.19.3 却使用了 1.19 的 Forge）
    val (processedInherit, processedLoaderVersion) =
        if (
            !forgeLikeVersion.isNeoForge && loaderVersion.startsWith("1.") && loaderVersion.contains("-")
        ) {
            loaderVersion.substringBefore("-") to loaderVersion.substringAfter("-")
        } else {
            forgeLikeVersion.inherit to loaderVersion
        }

    val tempInstaller = targetTempForgeLikeInstaller(tempGameDir)
    //下载安装器
    addTask(
        androidText(
            R.string.download_game_install_base_download_file,
            forgeLikeVersion.loaderName,
            processedLoaderVersion
        ),
        null,
        getForgeLikeDownloadTask(tempInstaller, forgeLikeVersion)
    )
    //分析与安装
    val isNew = forgeLikeVersion is NeoForgeVersion || !forgeLikeVersion.isLegacy

    if (isNew) {
        addTask(
            androidText(
                R.string.download_game_install_forgelike_analyse,
                forgeLikeVersion.loaderName
            ),
            R.drawable.ic_build_outlined,
            getForgeLikeAnalyseTask(
                downloader = downloader,
                targetTempInstaller = tempInstaller,
                removeFromDownload = "${forgeLikeVersion.loaderName.lowercase()}-$processedInherit-$loaderVersion",
                tempMinecraftFolder = tempMinecraftDir,
                sourceInherit = info.gameVersion,
                processedInherit = processedInherit,
            )
        )
    }

    addTask(
        androidText(
            R.string.download_game_install_base_install,
            forgeLikeVersion.loaderName
        ),
        R.drawable.ic_build_outlined,
        getForgeLikeInstallTask(
            isNew = isNew,
            downloader = downloader,
            loaderName = forgeLikeVersion.loaderName,
            tempFolderName = tempFolderName,
            tempInstaller = tempInstaller,
            tempGameFolder = tempGameDir,
            tempMinecraftDir = tempMinecraftDir,
            inherit = processedInherit,
            logOutputHolder = logOutputHolder
        )
    )
}

internal fun GameInstaller.createFabricLikeTask(
    fabricLikeVersion: FabricLikeVersion,
    tempMinecraftDir: File,
    tempFolderName: String,
    addTask: (title: AndroidStringText, icon: Int?, task: Task) -> Unit
) {
    val tempVersionJson = File(tempMinecraftDir, "versions/$tempFolderName/$tempFolderName.json")

    //下载 Json
    addTask(
        androidText(
            R.string.download_game_install_base_download_file,
            fabricLikeVersion.loaderName,
            fabricLikeVersion.version
        ),
        null,
        getFabricLikeDownloadTask(
            fabricLikeVersion = fabricLikeVersion,
            tempVersionJson = tempVersionJson
        )
    )

    //补全游戏库
    addTask(
        androidText(
            R.string.download_game_install_forgelike_analyse,
            fabricLikeVersion.loaderName
        ),
        null,
        getFabricLikeCompleterTask(
            downloader = downloader,
            tempMinecraftDir = tempMinecraftDir,
            tempVersionJson = tempVersionJson
        )
    )
}

internal fun GameInstaller.createModLikeDownloadTask(
    tempModsDir: File,
    modVersion: ModVersion
) = Task.runTask(
    id = "Download.Mods",
    task = { task ->
        withSpeedReport(
            onSpeedReport = { bytes ->
                task.updateSpeed(bytes)
            },
            onClear = {
                task.clearSpeed()
            }
        ) { report ->
            downloadFileFromSources(
                urls = modVersion.file.url.mapMCIMMirrorUrls(),
                sha1 = modVersion.file.hashes.sha1,
                outputFile = File(tempModsDir, modVersion.file.fileName),
                sizeCallback = report
            )
        }
    }
)

/**
 * 游戏带附加内容安装完成，合并版本Json、迁移游戏文件
 * @param createIsolation 是否新创建启用版本隔离的版本配置
 */
internal fun GameInstaller.createGameInstalledTask(
    tempMinecraftDir: File,
    targetMinecraftDir: File,
    targetClientDir: File,
    tempClientDir: File,
    tempModsDir: File,
    createIsolation: Boolean = true,
    optiFineFolder: File? = null,
    forgeFolder: File? = null,
    neoForgeFolder: File? = null,
    fabricFolder: File? = null,
    legacyFabricFolder: File? = null,
    quiltFolder: File? = null,
    onComplete: suspend () -> Unit = {}
) = Task.runTask(
    id = GAME_JSON_MERGER_ID,
    dispatcher = Dispatchers.IO,
    task = { task ->
        //合并版本 Json
        task.updateProgress(0.1f)
        mergeGameJson(
            info = info,
            outputFolder = targetClientDir,
            clientFolder = tempClientDir,
            optiFineFolder = optiFineFolder,
            forgeFolder = forgeFolder,
            neoForgeFolder = neoForgeFolder,
            fabricFolder = fabricFolder,
            legacyFabricFolder = legacyFabricFolder,
            quiltFolder = quiltFolder
        )

        //迁移游戏文件
        copyDirectoryContents(
            File(tempMinecraftDir, "libraries"),
            File(targetMinecraftDir, "libraries"),
            onProgress = { percentage ->
                task.updateProgress(percentage)
            }
        )

        //复制客户端文件
        copyVanillaFiles(
            sourceGameFolder = tempMinecraftDir,
            sourceVersion = info.gameVersion,
            destinationGameFolder = targetGameFolder,
            targetVersion = info.customVersionName
        )

        //复制Mods
        tempModsDir.listFiles()?.let {
            val targetModsDir = VersionFolders.MOD.getDir(targetClientDir)
            it.forEach { modFile ->
                val targetMod = File(targetModsDir, modFile.name)
                if (!targetMod.exists()) {
                    //如果已经安装了，那就不覆盖
                    modFile.copyTo(targetMod)
                }
            }
            if (createIsolation) {
                //开启版本隔离
                VersionConfig.createIsolation(targetClientDir).save()
            }
        }

        //清除临时游戏目录
        task.updateProgress(-1f)
        task.updateMessage(androidText(R.string.download_install_clear_temp))
        clearTempGameDir()

        onComplete()
    }
)

/**
 * 版本修改的最终任务：合并版本 Json、迁移游戏文件，全部成功后才替换目标版本的 Json/Jar
 * @param tempOutputDir 合并结果的临时输出目录
 */
internal fun GameInstaller.createVersionModifiedTask(
    pathConfig: GameInstaller.InstallationPathConfig,
    tempOutputDir: File,
    onComplete: suspend () -> Unit = {}
) = Task.runTask(
    id = GAME_JSON_MERGER_ID,
    dispatcher = Dispatchers.IO,
    task = { task ->
        val targetClientDir = pathConfig.targetClientDir

        //合并版本 Json 到临时目录，避免直接破坏目标版本
        task.updateProgress(0.1f)
        mergeGameJson(
            info = info,
            outputFolder = tempOutputDir,
            clientFolder = pathConfig.tempClientDir,
            optiFineFolder = pathConfig.optifineDir,
            forgeFolder = pathConfig.forgeDir,
            neoForgeFolder = pathConfig.neoforgeDir,
            fabricFolder = pathConfig.fabricDir,
            legacyFabricFolder = pathConfig.legacyFabricDir,
            quiltFolder = pathConfig.quiltDir
        )

        //迁移游戏库
        copyDirectoryContents(
            File(pathConfig.tempMinecraftDir, "libraries"),
            File(targetGameFolder, "libraries"),
            onProgress = { percentage ->
                task.updateProgress(percentage)
            }
        )

        //复制新增的Mods（不覆盖已存在的文件）
        pathConfig.tempModsDir.listFiles()?.forEach { modFile ->
            val targetModsDir = VersionFolders.MOD.getDir(targetClientDir)
            val targetMod = File(targetModsDir, modFile.name)
            if (!targetMod.exists()) {
                modFile.copyTo(targetMod)
            }
        }

        //替换目标版本的 Json/Jar
        task.updateProgress(-1f)
        swapVersionFiles(targetClientDir, tempOutputDir)

        //清除临时游戏目录
        task.updateMessage(androidText(R.string.download_install_clear_temp))
        clearTempGameDir()

        onComplete()
    }
)

/**
 * 将修改后的版本 Json/Jar 替换进目标版本目录
 * 替换前会备份原文件，替换失败时自动还原，保证目标版本不被破坏
 */
internal fun GameInstaller.swapVersionFiles(targetClientDir: File, tempOutputDir: File) {
    val targetJson = File(targetClientDir, "${info.customVersionName}.json")
    val targetJar = File(targetClientDir, "${info.customVersionName}.jar")
    val newJson = File(tempOutputDir, "${info.customVersionName}.json")
    val newJar = File(tempOutputDir, "${info.customVersionName}.jar")
    val backupJson = File(PathManager.DIR_CACHE, "modify_${info.customVersionName}_json")
    val backupJar = File(PathManager.DIR_CACHE, "modify_${info.customVersionName}_jar")

    //备份原 Json/Jar，替换失败时用于还原
    runCatching {
        targetJson.takeIf { it.exists() }?.let {
            backupJson.delete()
            it.copyTo(backupJson)
        }
        targetJar.takeIf { it.exists() }?.let {
            backupJar.delete()
            it.copyTo(backupJar)
        }
    }.onFailure {
        FileUtils.deleteQuietly(backupJson)
        FileUtils.deleteQuietly(backupJar)
        throw it
    }

    try {
        FileUtils.deleteQuietly(targetJson)
        FileUtils.deleteQuietly(targetJar)
        FileUtils.moveFile(newJson, targetJson)
        FileUtils.moveFile(newJar, targetJar)
    } catch (e: Exception) {
        //替换失败，还原原版本文件
        runCatching {
            if (backupJson.exists()) {
                FileUtils.deleteQuietly(targetJson)
                FileUtils.moveFile(backupJson, targetJson)
            }
            if (backupJar.exists()) {
                FileUtils.deleteQuietly(targetJar)
                FileUtils.moveFile(backupJar, targetJar)
            }
        }.onFailure { restoreError ->
            Logger.error(TAG, "Failed to revert version files: ${restoreError.message}", restoreError)
        }
        throw e
    }

    //替换成功，清理备份
    FileUtils.deleteQuietly(backupJson)
    FileUtils.deleteQuietly(backupJar)
}

/**
 * 仅原本客户端文件复制任务 json、jar
 */
internal fun GameInstaller.createVanillaFilesCopyTask(
    tempMinecraftDir: File,
    onComplete: suspend () -> Unit = {}
): Task {
    return Task.runTask(
        id = "VanillaFilesCopy",
        task = { task ->
            //复制客户端文件
            copyVanillaFiles(
                sourceGameFolder = tempMinecraftDir,
                sourceVersion = info.gameVersion,
                destinationGameFolder = targetGameFolder,
                targetVersion = info.customVersionName
            )

            //清除临时游戏目录
            task.updateProgress(-1f)
            task.updateMessage(androidText(R.string.download_install_clear_temp))
            clearTempGameDir()

            onComplete()
        }
    )
}
