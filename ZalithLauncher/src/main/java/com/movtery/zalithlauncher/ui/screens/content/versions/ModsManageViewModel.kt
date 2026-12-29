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

import com.movtery.zalithlauncher.ui.glass.GlassToast as Toast
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionFolders
import com.movtery.zalithlauncher.game.version.mod.AllModReader
import com.movtery.zalithlauncher.game.version.mod.RemoteMod
import com.movtery.zalithlauncher.game.version.mod.isDisabled
import com.movtery.zalithlauncher.game.version.mod.isEnabled
import com.movtery.zalithlauncher.game.version.mod.update.ModManifest
import com.movtery.zalithlauncher.game.version.mod.update.ModUpdater
import com.movtery.zalithlauncher.game.version.mod.update.SelectableModManifest
import com.movtery.zalithlauncher.game.version.mod.update.toSelectableList
import com.movtery.zalithlauncher.setting.MiscSettings
import com.movtery.zalithlauncher.ui.AndroidStringText
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.screens.content.elements.SortByEnum
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.DeleteAllOperation
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.LoadingState
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.ModStateFilter
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.ModsConfirmOperation
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.ModsUpdateOperation
import com.movtery.zalithlauncher.ui.screens.content.versions.manager.ContentManager
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.*
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

internal class ModsManageViewModel(
    modsDir: File
) : ViewModel() {
    private val modReader = AllModReader(modsDir)

    val contentManager = ContentManager<RemoteMod>(
        scope = viewModelScope,
        contentDir = modsDir,
        readAll = { modReader.readAllForRemote() },
        supportedSortBy = listOf(SortByEnum.FileName, SortByEnum.FileModifiedTime),
        sortKeyProvider = { mod, sortBy ->
            val file = mod.localMod.file
            when (sortBy) {
                // 文件名忽略大小写排序，原始文件名用于细分大小写不同的同名文件
                SortByEnum.FileName -> listOf(file.name.lowercase(Locale.ROOT), file.name)
                // 修改时间在升序时最新优先
                SortByEnum.FileModifiedTime -> listOf(-file.lastModified())
                else -> error("This sorting method is not supported: $sortBy")
            }
        },
        sortByUnit = MiscSettings.modsSortBy,
        ascendingUnit = MiscSettings.modsSortAscending
    )

    /** 模组状态过滤 */
    var stateFilter by mutableStateOf(ModStateFilter.All)
        private set

    fun updateStateFilter(filter: ModStateFilter) {
        stateFilter = filter
        contentManager.setExtraFilter { mod ->
            when (filter) {
                ModStateFilter.All -> true
                ModStateFilter.Enabled -> mod.localMod.file.isEnabled()
                ModStateFilter.Disabled -> mod.localMod.file.isDisabled()
            }
        }
    }

    /** 已启用的模组数量，加载中或未统计时为 -1 */
    val enabledCount: StateFlow<Int> = combine(
        contentManager.allItems,
        contentManager.loadingState,
        contentManager.mutationTick
    ) { mods, state, _ ->
        if (state is LoadingState.Loading) -1
        else mods.count { it.localMod.file.isEnabled() }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = -1
    )

    /** 已禁用的模组数量，加载中或未统计时为 -1 */
    val disabledCount: StateFlow<Int> = combine(
        contentManager.allItems,
        contentManager.loadingState,
        contentManager.mutationTick
    ) { mods, state, _ ->
        if (state is LoadingState.Loading) -1
        else mods.count { it.localMod.file.isDisabled() }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = -1
    )

    /** 是否可以更新选中的模组：列表中存在能检查远端的模组 */
    val canUpdate: StateFlow<Boolean> = contentManager.selected
        .map { selected -> selected.any { it.localMod.checkRemote } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /**
     * 删除所有已选择模组的操作流程
     */
    var deleteAllOperation by mutableStateOf<DeleteAllOperation>(DeleteAllOperation.None)

    /** 作为标记，记录哪些模组已被加载 */
    private val modsToLoad = mutableListOf<RemoteMod>()
    private val loadQueue = LinkedList<Pair<RemoteMod, Boolean>>()
    private val semaphore = Semaphore(8) //一次最多允许同时加载8个模组
    private var initialQueueSize = 0
    private val queueMutex = Mutex()

    /** 在ViewModel的生命周期协程内调用 */
    fun doInScope(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
        }
    }

    private fun startQueueProcessor() {
        viewModelScope.launch {
            while (true) {
                try {
                    ensureActive()
                } catch (_: Exception) {
                    break //取消
                }

                val task = queueMutex.withLock {
                    loadQueue.poll()
                } ?: run {
                    delay(100.milliseconds)
                    continue
                }

                val (mod, loadFromCache) = task
                semaphore.acquire()

                launch {
                    try {
                        mod.load(loadFromCache)
                    } finally {
                        semaphore.release()
                    }
                }
            }
        }
    }

    /** 加载模组远端信息 */
    fun loadMod(mod: RemoteMod, loadFromCache: Boolean = true) {
        //强制刷新：直接加入队列头部并清除旧任务
        if (!loadFromCache) {
            doInScope {
                queueMutex.withLock {
                    loadQueue.removeAll { it.first == mod }
                    loadQueue.addFirst(mod to false) //加入队头优先执行
                }
            }
            if (modsToLoad.contains(mod)) return //已在加载列表
            modsToLoad.add(mod)
            return
        }

        if (modsToLoad.contains(mod)) return

        modsToLoad.add(mod)
        doInScope {
            queueMutex.withLock {
                val canJoin = loadQueue.size <= (initialQueueSize / 2)
                if (canJoin || loadQueue.none { it.first == mod }) {
                    loadQueue.add(mod to true)
                    modsToLoad.add(mod)
                    //若当前是新一轮任务，更新初始队列总数
                    if (initialQueueSize == 0 || canJoin) {
                        initialQueueSize = loadQueue.size
                    }
                }
            }
        }
    }

    override fun onCleared() {
        viewModelScope.cancel()
    }

    init {
        startQueueProcessor()
    }
}

// ------------
// 模组更新
// ------------
internal class ModsUpdaterViewModel(
    private val modsDir: File,
    private val version: Version
) : ViewModel() {
    var modsUpdateOperation by mutableStateOf<ModsUpdateOperation>(ModsUpdateOperation.None)
    var modsConfirmOperation by mutableStateOf<ModsConfirmOperation>(ModsConfirmOperation.None)
        private set

    //等待用户确认模组更新
    private var waitingUserContinuation: (Continuation<List<SelectableModManifest>>)? = null
    suspend fun waitingForUserConfirm(list: List<ModManifest>): List<SelectableModManifest> {
        return suspendCancellableCoroutine { cont ->
            waitingUserContinuation = cont
            modsConfirmOperation = ModsConfirmOperation.WaitingConfirm(list.toSelectableList())
        }
    }

    /**
     * 用户确认更新模组
     */
    fun modsUserConfirm(manifests: List<SelectableModManifest>) {
        waitingUserContinuation?.resume(manifests)
        waitingUserContinuation = null
        modsConfirmOperation = ModsConfirmOperation.None
    }

    /**
     * 模组更新器
     */
    var modsUpdater by mutableStateOf<ModUpdater?>(null)

    fun update(
        mods: List<RemoteMod>,
        refreshMods: () -> Unit,
        showToast: (AndroidStringText, duration: Int) -> Unit,
        onStart: () -> Unit = {},
        onStop: () -> Unit = {}
    ) {
        val minecraftVer = version.getVersionInfo()!!.minecraftVersion
        //模组更新按主加载器过滤
        val modLoader = version.getVersionInfo()!!.primaryLoader?.loader ?: ModLoader.UNKNOWN

        modsUpdater = ModUpdater(
            mods = mods,
            modsDir = modsDir,
            minecraft = minecraftVer,
            modLoader = modLoader,
            scope = viewModelScope,
            waitForUserConfirm = ::waitingForUserConfirm
        ).also {
            modsUpdateOperation = ModsUpdateOperation.Update
            it.updateAll(
                onUpdated = {
                    modsUpdater = null
                    refreshMods()
                    modsUpdateOperation = ModsUpdateOperation.Success
                    onStop()
                },
                onNoModUpdates = {
                    showToast(androidText(R.string.mods_update_no_mods_update), Toast.LENGTH_SHORT)
                    modsUpdater = null
                    modsUpdateOperation = ModsUpdateOperation.None
                    onStop()
                },
                onCancelled = {
                    modsUpdater = null
                    modsUpdateOperation = ModsUpdateOperation.None
                    onStop()
                },
                onError = { th ->
                    modsUpdater = null
                    refreshMods()
                    modsUpdateOperation = ModsUpdateOperation.Error(th)
                    onStop()
                }
            )
        }
        onStart()
    }

    fun cancel() {
        modsUpdater?.cancel()
        modsUpdater = null
        modsUpdateOperation = ModsUpdateOperation.None
    }

    override fun onCleared() {
        cancel()
    }
}

@Composable
internal fun rememberModsManageViewModel(
    version: Version,
    modsDir: File
): ModsManageViewModel {
    return viewModel(
        key = version.toString() + "_" + VersionFolders.MOD.folderName
    ) {
        ModsManageViewModel(modsDir)
    }
}

@Composable
internal fun rememberModsUpdaterViewModel(
    version: Version,
    modsDir: File
): ModsUpdaterViewModel {
    return viewModel(
        key = version.toString() + "_ModsUpdater"
    ) {
        ModsUpdaterViewModel(modsDir = modsDir, version = version)
    }
}

