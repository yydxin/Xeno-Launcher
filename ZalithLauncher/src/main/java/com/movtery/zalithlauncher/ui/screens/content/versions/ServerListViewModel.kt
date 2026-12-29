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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.movtery.zalithlauncher.context.COPY_LABEL_SERVER_IP
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.multiplayer.AllServers
import com.movtery.zalithlauncher.game.version.multiplayer.ServerData
import com.movtery.zalithlauncher.utils.copyText
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "ServerList"

internal sealed interface ServerListOperation {
    /** 服务器列表刷新中 */
    data object Loading : ServerListOperation
    /** 已加载服务器数据 */
    data object LoadedData : ServerListOperation
}

internal sealed interface ServerDataOperation {
    data object None: ServerDataOperation
    /** 添加一个服务器 */
    data object AddServer : ServerDataOperation
    /** 删除一个服务器 */
    data class DeleteServer(val data: ServerData) : ServerDataOperation
    /** 编辑一个服务器 */
    data class EditServer(val data: ServerData) : ServerDataOperation
}

internal class ServerListViewModel(
    val gamePath: File,
    val serverData: File
) : ViewModel() {
    var operation by mutableStateOf<ServerListOperation>(ServerListOperation.Loading)

    private val _servers = MutableStateFlow<List<ServerData>?>(emptyList())
    val servers = _servers.asStateFlow()

    private val allServers = AllServers()

    /**
     * 搜索服务器的名称
     */
    var searchName by mutableStateOf("")

    /**
     * 所有正在加载中的服务器
     */
    private val allLoadingServer = mutableMapOf<ServerData, Job>()

    private var refreshJob: Job? = null
    private var saveJobQueue = mutableListOf<Job>()
    private val dataMutex = Mutex()

    private var searchJob: Job? = null

    /**
     * 开始加载服务器列表数据
     */
    fun loadServer() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch(Dispatchers.IO) {
            dataMutex.withLock {
                loadServerSuspend()
            }
        }
    }

    private suspend fun loadServerSuspend() {
        withContext(Dispatchers.Main) {
            operation = ServerListOperation.Loading
            _servers.update { emptyList() }
        }

        //取消所有的加载任务
        allLoadingServer.forEach { (_, job) ->
            job.cancel()
        }
        allLoadingServer.clear()

        allServers.loadServers(serverData)

        withContext(Dispatchers.Main) {
            operation = ServerListOperation.LoadedData
            reloadServerList()
        }
    }

    /**
     * 仅重载当前的服务器列表
     */
    private suspend fun reloadServerList() {
        withContext(Dispatchers.Main) {
            _servers.update {
                if (allServers.serverList.isEmpty()) {
                    null
                } else {
                    filteredServers()
                }
            }
        }
    }

    /**
     * 是否正在保存服务器列表
     */
    var saving by mutableStateOf(false)
        private set
    /**
     * 对服务器的各种操作流程
     */
    var dataOperation by mutableStateOf<ServerDataOperation>(ServerDataOperation.None)

    /**
     * 添加一个新的服务器
     * @param serverName 服务器名称
     * @param serverAddress 服务器地址
     */
    fun addServer(
        serverName: String,
        serverAddress: String
    ) {
        saveServers(
            reason = "added server",
            beforeSave = {
                val data = ServerData(name = serverName, originIp = serverAddress)
                allServers.addServer(data)
            }
        )
    }

    /**
     * 删除一个服务器
     */
    fun deleteServer(
        data: ServerData
    ) {
        saveServers(
            reason = "deleted server",
            beforeSave = {
                allServers.removeServer(data)
                allLoadingServer[data]?.cancel()
                allLoadingServer.remove(data)
            }
        )
    }

    /**
     * 编辑过一个服务器
     */
    fun editedServer(
        data: ServerData
    ) {
        saveServers(
            reason = "edited server",
            beforeSave = {
                allLoadingServer[data]?.cancel()
                allLoadingServer.remove(data)
            },
            afterSave = {
                //未对服务器列表做增删，所以需要手动刷新这个服务器
                loadServer(data, true)
            }
        )
    }

    /**
     * 保存服务器列表
     * @param reason 保存服务器列表的理由，方便日志定位
     * @param beforeSave 在保存前可以进行的操作
     * @param beforeSave 在保存后可以进行的操作
     */
    private fun saveServers(
        reason: String? = null,
        reload: Boolean = true,
        beforeSave: suspend () -> Unit = {},
        afterSave: suspend () -> Unit = {}
    ) {
        val job = viewModelScope.launch(Dispatchers.IO) {
            dataMutex.withLock {
                Logger.info(TAG, "Saving server list, reason = $reason, reload UI? = $reload")

                withContext(Dispatchers.Main) { saving = true }
                beforeSave()
                allServers.save(gamePath)
                if (reload) reloadServerList()
                afterSave()
                withContext(Dispatchers.Main) { saving = false }
            }
        }
        saveJobQueue.add(job)
    }

    private fun filteredServers(): List<ServerData> {
        return allServers.serverList.filter { server ->
            server.name.contains(searchName)
        }
    }

    /**
     * 根据现有的搜索名称，刷新显示服务器列表
     */
    fun filterServers() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch(Dispatchers.Default) {
            val servers = filteredServers()
            if (!isActive) return@launch
            _servers.update { servers }
        }
    }

    /**
     * 尝试 Ping 服务器
     * @param isRefresh 是否强制刷新该服务器
     */
    fun loadServer(
        server: ServerData,
        isRefresh: Boolean = false
    ) {
        if (isRefresh) {
            allLoadingServer[server]?.cancel()
            allLoadingServer.remove(server)
        }

        if (server in allLoadingServer) return

        allLoadingServer[server] = viewModelScope.launch {
            server.load { reason ->
                saveServers(
                    reason = reason,
                    reload = false
                )
            }
        }
    }

    /**
     * 复制服务器ip
     */
    fun copy(
        context: Context,
        ip: String
    ) {
        copyText(label = COPY_LABEL_SERVER_IP, text = ip, context = context)
    }

    init {
        loadServer()
    }

    override fun onCleared() {
        refreshJob?.cancel()
        refreshJob = null
        searchJob?.cancel()
        searchJob = null
        saveJobQueue.forEach { it.cancel() }
        saveJobQueue.clear()
    }
}

@Composable
internal fun rememberServerListViewModel(
    gamePath: File,
    serverData: File,
    version: Version
): ServerListViewModel {
    return viewModel(
        key = version.toString() + "_" + "ServerList"
    ) {
        ServerListViewModel(
            gamePath = gamePath,
            serverData = serverData
        )
    }
}
