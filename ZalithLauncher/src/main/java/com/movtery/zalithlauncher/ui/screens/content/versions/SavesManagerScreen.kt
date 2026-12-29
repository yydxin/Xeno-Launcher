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

package com.movtery.zalithlauncher.ui.screens.content.versions


import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionFolders
import com.movtery.zalithlauncher.game.version.saves.SaveData
import com.movtery.zalithlauncher.game.version.saves.isCompatible
import com.movtery.zalithlauncher.game.version.saves.parseLevelDatFile
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.setting.MiscSettings
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.ProgressDialog
import com.movtery.zalithlauncher.ui.components.PullToRefreshLayout
import com.movtery.zalithlauncher.ui.components.SimpleAlertDialog
import com.movtery.zalithlauncher.ui.components.animated
import com.movtery.zalithlauncher.ui.components.rememberAnimatedContext
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.screens.content.elements.SortByEnum
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.FileNameInputDialog
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.LoadingState
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.SavesCompressOperation
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.SavesFilter
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.SavesOperation
import com.movtery.zalithlauncher.ui.screens.content.versions.layouts.VersionChunkBackground
import com.movtery.zalithlauncher.ui.screens.content.versions.manager.ContentManager
import com.movtery.zalithlauncher.utils.file.shareFile
import com.movtery.zalithlauncher.utils.file.zipDirectory
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.viewmodel.ErrorViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.commons.io.FileUtils
import java.io.File

private const val TAG = "SavesManagerScreen"

private class SavesManageViewModel(
    val minecraftVersion: String,
    private val savesDir: File
) : ViewModel() {
    val contentManager = ContentManager(
        scope = viewModelScope,
        contentDir = savesDir,
        readAll = {
            withContext(Dispatchers.IO) {
                val tempList = mutableListOf<SaveData>()
                savesDir.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
                    ensureActive()
                    // 解析存档 level.dat，读取必要数据
                    val data = parseLevelDatFile(
                        saveFile = dir,
                        levelDatFile = File(dir, "level.dat"),
                        worldGenDatFile = File(dir, "data/minecraft/world_gen_settings.dat")
                            .takeIf { it.isFile && it.exists() }
                    )
                    tempList.add(data)
                }
                tempList
            }
        },
        supportedSortBy = listOf(SortByEnum.Name, SortByEnum.FileName, SortByEnum.LastPlayed),
        sortKeyProvider = { save, sortBy ->
            val file = save.saveFile
            when (sortBy) {
                SortByEnum.Name -> listOf(save.levelName ?: file.name)
                SortByEnum.FileName -> listOf(file.name)
                SortByEnum.LastPlayed -> listOf(-(save.lastPlayed ?: file.lastModified()))
                else -> error("This sorting method is not supported: $sortBy")
            }
        },
        sortByUnit = MiscSettings.savesSortBy,
        ascendingUnit = MiscSettings.savesSortAscending
    )

    var savesFilter by mutableStateOf(SavesFilter(onlyShowCompatible = false, saveName = ""))
        private set

    fun updateFilter(filter: SavesFilter) {
        savesFilter = filter
        contentManager.updateQuery(filter.saveName)
        contentManager.setExtraFilter { !filter.onlyShowCompatible || it.isCompatible(minecraftVersion) }
    }

    var compressOperation by mutableStateOf<SavesCompressOperation>(SavesCompressOperation.None)
        private set

    private var compressJob: Job? = null

    fun updateCompressOperation(operation: SavesCompressOperation) {
        compressOperation = operation
    }

    /**
     * 将指定的存档压缩为 zip 压缩包并存放到缓存目录中，压缩完成后分享压缩包文件
     */
    fun compressAndShare(saveData: SaveData, context: Context) {
        compressJob?.cancel()
        compressJob = viewModelScope.launch {
            try {
                compressOperation = SavesCompressOperation.Compressing(saveData)
                runCatching {
                    val outputFile = withContext(Dispatchers.IO) {
                        File(PathManager.DIR_CACHE_SAVE_EXPORTER, "${saveData.saveFile.name}.zip").also {
                            FileUtils.deleteQuietly(it)
                            zipDirectory(saveData.saveFile, it)
                        }
                    }
                    compressOperation = SavesCompressOperation.None
                    withContext(Dispatchers.Main) {
                        shareFile(context, outputFile)
                    }
                }.onFailure { th ->
                    if (th is CancellationException) throw th
                    compressOperation = SavesCompressOperation.Error(th)
                }
            } finally {
                if (compressJob === coroutineContext[Job]) {
                    compressJob = null
                }
            }
        }
    }

    /** 在 ViewModel 的生命周期协程内调用 */
    fun doInScope(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
        }
    }

    override fun onCleared() {
        viewModelScope.cancel()
    }
}

@Composable
private fun rememberSavesManageViewModel(
    minecraftVersion: String,
    savesDir: File,
    version: Version
) = viewModel(
    key = version.toString() + "_" + VersionFolders.SAVES.folderName
) {
    SavesManageViewModel(
        minecraftVersion = minecraftVersion,
        savesDir = savesDir
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SavesManagerScreen(
    mainScreenKey: TitledNavKey?,
    versionsScreenKey: TitledNavKey?,
    version: Version,
    onQuickPlay: (Version, String) -> Unit,
    backToMainScreen: () -> Unit,
    swapToDownload: () -> Unit,
    submitError: (ErrorViewModel.ThrowableMessage) -> Unit
) {
    if (!version.isValid()) {
        backToMainScreen()
        return
    }

    val savesDir = remember(version) {
        VersionFolders.SAVES.getDir(version.getGameDir())
    }
    val versionInfo = remember(version) {
        version.getVersionInfo()!!
    }
    val minecraftVersion = remember(versionInfo) {
        versionInfo.minecraftVersion
    }
    val quickPlay = remember(versionInfo) {
        versionInfo.quickPlay
    }

    BaseScreen(
        levels1 = listOf(
            Pair(NestedNavKey.VersionSettings::class.java, mainScreenKey)
        ),
        Triple(NormalNavKey.Versions.SavesManager, versionsScreenKey, false),
    ) { isVisible ->
        val viewModel = rememberSavesManageViewModel(minecraftVersion, savesDir, version)
        val contentManager = viewModel.contentManager

        val loadingState by contentManager.loadingState.collectAsStateWithLifecycle()
        val filteredItems by contentManager.filteredItems.collectAsStateWithLifecycle()

        val context = LocalContext.current
        val ctx = rememberAnimatedContext(isVisible = isVisible)
        val operationScope = rememberCoroutineScope()

        var savesOperation by remember { mutableStateOf<SavesOperation>(SavesOperation.None) }
        fun runProgress(task: () -> Unit) {
            operationScope.launch(Dispatchers.IO) {
                savesOperation = SavesOperation.Progress
                task()
                savesOperation = SavesOperation.None
                contentManager.refresh()
            }
        }
        SaveOperation(
            savesOperation = savesOperation,
            savesDir = savesDir,
            updateOperation = { savesOperation = it },
            quickPlay = { saveName ->
                onQuickPlay(version, saveName)
            },
            renameSave = { saveData, newName ->
                viewModel.doInScope {
                    withContext(Dispatchers.IO) {
                        val newFile = File(savesDir, newName)
                        if (saveData.saveFile.renameTo(newFile)) {
                            //重命名成功后局部替换，不做全量刷新
                            contentManager.replaceItem(saveData, saveData.copy(saveFile = newFile))
                        }
                    }
                }
            },
            backupSave = { saveData, name ->
                // 备份会产生新存档，完成后需要全量刷新
                runProgress {
                    FileUtils.copyDirectory(saveData.saveFile, File(savesDir, name))
                }
            },
            deleteSave = { saveData ->
                viewModel.doInScope {
                    contentManager.delete(saveData)
                }
            }
        )

        SaveCompressOperation(
            operation = viewModel.compressOperation,
            updateOperation = viewModel::updateCompressOperation
        )

        VersionChunkBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(all = 12.dp)
                .animated(ctx),
            paddingValues = PaddingValues()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                SavesActionsHeader(
                    modifier = Modifier.fillMaxWidth(),
                    savesFilter = viewModel.savesFilter,
                    onSavesFilterChange = { viewModel.updateFilter(it) },
                    supportedSortByEnums = contentManager.supportedSortBy,
                    sortByEnum = MiscSettings.savesSortBy.state,
                    onSortByChanged = { contentManager.updateSortBy(it) },
                    isAscending = MiscSettings.savesSortAscending.state,
                    onToggleSortOrder = { contentManager.toggleSortOrder() },
                    savesDir = savesDir,
                    swapToDownload = swapToDownload,
                    refreshSaves = { contentManager.refresh() },
                    submitError = submitError,
                    enabled = loadingState is LoadingState.None,
                )

                PullToRefreshLayout(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    isRefreshing = false,
                    enabled = loadingState !is LoadingState.Loading,
                    onRefresh = { contentManager.refresh() },
                ) {
                    when (loadingState) {
                        is LoadingState.None -> {
                            SavesList(
                                modifier = Modifier.fillMaxSize(),
                                savesList = filteredItems,
                                quickPlay = quickPlay,
                                minecraftVersion = minecraftVersion,
                                updateOperation = { savesOperation = it },
                                onCompressShare = { saveData ->
                                    viewModel.compressAndShare(saveData, context)
                                }
                            )
                        }
                        is LoadingState.Loading -> {
                            Box(
                                Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                LoadingIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SaveOperation(
    savesOperation: SavesOperation,
    savesDir: File,
    updateOperation: (SavesOperation) -> Unit,
    quickPlay: (saveName: String) -> Unit,
    renameSave: (SaveData, String) -> Unit,
    backupSave: (SaveData, String) -> Unit,
    deleteSave: (SaveData) -> Unit
) {
    when (savesOperation) {
        is SavesOperation.None -> {}
        is SavesOperation.Progress -> {
            ProgressDialog()
        }
        is SavesOperation.QuickPlay -> {
            val saveData = savesOperation.saveData
            quickPlay(saveData.saveFile.name)
            updateOperation(SavesOperation.None)
        }
        is SavesOperation.RenameSave -> {
            val saveData = savesOperation.saveData
            SaveNameInputDialog(
                saveData = saveData,
                savesDir = savesDir,
                title = stringResource(R.string.generic_rename),
                onDismissRequest = {
                    updateOperation(SavesOperation.None)
                },
                onConfirm = { value ->
                    renameSave(saveData, value)
                    updateOperation(SavesOperation.None)
                }
            )
        }
        is SavesOperation.BackupSave -> {
            val saveData = savesOperation.saveData
            SaveNameInputDialog(
                saveData = saveData,
                savesDir = savesDir,
                title = stringResource(R.string.saves_manage_backup),
                onDismissRequest = {
                    updateOperation(SavesOperation.None)
                },
                onConfirm = { value ->
                    backupSave(saveData, value)
                    updateOperation(SavesOperation.None)
                }
            )
        }
        is SavesOperation.DeleteSave -> {
            val saveData = savesOperation.saveData
            SimpleAlertDialog(
                title = stringResource(R.string.generic_warning),
                text = stringResource(R.string.saves_manage_delete_warning, saveData.saveFile.name),
                onDismiss = {
                    updateOperation(SavesOperation.None)
                },
                onConfirm = {
                    deleteSave(saveData)
                    updateOperation(SavesOperation.None)
                }
            )
        }
    }
}

@Composable
private fun SaveCompressOperation(
    operation: SavesCompressOperation,
    updateOperation: (SavesCompressOperation) -> Unit
) {
    when (operation) {
        is SavesCompressOperation.None -> {}
        is SavesCompressOperation.Compressing -> {
            ProgressDialog(
                text = stringResource(
                    R.string.saves_manage_compressing, operation.saveData.saveFile.name
                )
            )
        }
        is SavesCompressOperation.Error -> {
            val th = operation.throwable
            Logger.error(TAG, "An exception occurred while compressing the save.", th)
            SimpleAlertDialog(
                title = stringResource(R.string.saves_manage_export_failed),
                text = th.localizedMessage ?: th.message ?: th::class.qualifiedName ?: "Unknown error",
                onDismiss = {
                    updateOperation(SavesCompressOperation.None)
                }
            )
        }
    }
}

@Composable
private fun SaveNameInputDialog(
    saveData: SaveData,
    savesDir: File,
    title: String,
    onDismissRequest: () -> Unit = {},
    onConfirm: (vale: String) -> Unit = {}
) {
    FileNameInputDialog(
        initValue = saveData.saveFile.name,
        existsCheck = { value ->
            if (File(savesDir, value).exists()) {
                stringResource(R.string.saves_manage_exists)
            } else {
                null
            }
        },
        title = title,
        label = stringResource(R.string.saves_manage_save_name),
        onDismissRequest = onDismissRequest,
        onConfirm = onConfirm
    )
}
