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

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.movtery.zalithlauncher.ui.glass.GlassDropdownMenu as DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import com.movtery.zalithlauncher.ui.glass.GlassIconButton as IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.ui.glass.GlassSurface as Surface
import androidx.compose.material3.Text
import androidx.compose.material3.nonInteractiveScrollbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.multiplayer.ServerData
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.CardTitleLayout
import com.movtery.zalithlauncher.ui.components.EdgeDirection
import com.movtery.zalithlauncher.ui.components.IconTextButton
import com.movtery.zalithlauncher.ui.components.PullToRefreshLayout
import com.movtery.zalithlauncher.ui.components.ScalingLabel
import com.movtery.zalithlauncher.ui.components.SimpleAlertDialog
import com.movtery.zalithlauncher.ui.components.SimpleTextInputField
import com.movtery.zalithlauncher.ui.components.animated
import com.movtery.zalithlauncher.ui.components.fadeEdge
import com.movtery.zalithlauncher.ui.components.marquee
import com.movtery.zalithlauncher.ui.components.rememberAnimatedContext
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.screens.content.home.server.ServerCardManager
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.MinecraftColorTextNormal
import com.movtery.zalithlauncher.ui.screens.content.versions.layouts.VersionChunkBackground
import com.movtery.zalithlauncher.ui.theme.itemColor
import com.movtery.zalithlauncher.ui.theme.onItemColor
import com.movtery.zalithlauncher.utils.animation.getAnimateTween
import com.movtery.zalithlauncher.utils.string.stripColorCodes
import java.io.File

@Composable
private fun ServerDataOperation(
    operation: ServerDataOperation,
    onChange: (ServerDataOperation) -> Unit,
    onAddServer: (name: String, ip: String) -> Unit,
    onEditedServer: (ServerData) -> Unit,
    onDeleteServer: (ServerData) -> Unit
) {
    when (operation) {
        is ServerDataOperation.None -> {}
        is ServerDataOperation.AddServer -> {
            ServerEditDialog(
                title = stringResource(R.string.servers_list_add_server),
                name = null,
                address = "",
                onDismissRequest = {
                    onChange(ServerDataOperation.None)
                },
                onApply = onAddServer
            )
        }
        is ServerDataOperation.DeleteServer -> {
            val serverName = remember(operation) {
                operation.data.name.stripColorCodes()
            }

            SimpleAlertDialog(
                title = stringResource(R.string.servers_list_delete_server),
                text = stringResource(R.string.servers_list_delete_server_text, serverName),
                onDismiss = {
                    onChange(ServerDataOperation.None)
                },
                onConfirm = {
                    onDeleteServer(operation.data)
                    onChange(ServerDataOperation.None)
                }
            )
        }
        is ServerDataOperation.EditServer -> {
            val data = operation.data
            ServerEditDialog(
                title = stringResource(R.string.servers_list_edit_server),
                name = data.name,
                address = data.originIp,
                onDismissRequest = {
                    onChange(ServerDataOperation.None)
                },
                onApply = { name, ip ->
                    data.name = name
                    data.originIp = ip
                    onEditedServer(data)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ServerListScreen(
    mainScreenKey: TitledNavKey?,
    versionsScreenKey: TitledNavKey?,
    version: Version,
    onQuickPlay: (Version, String) -> Unit,
    backToMainScreen: () -> Unit,
) {
    if (!version.isValid()) {
        backToMainScreen()
        return
    }

    val dataFile = remember(version) {
        File(version.getGameDir(), "servers.dat")
    }

    BaseScreen(
        levels1 = listOf(
            Pair(NestedNavKey.VersionSettings::class.java, mainScreenKey)
        ),
        Triple(NormalNavKey.Versions.ServerList, versionsScreenKey, false),
    ) { isVisible ->
        val context = LocalContext.current

        val viewModel = rememberServerListViewModel(
            gamePath = version.getGameDir(),
            serverData = dataFile,
            version = version
        )

        val ctx = rememberAnimatedContext(isVisible = isVisible)

        ServerDataOperation(
            operation = viewModel.dataOperation,
            onChange = { viewModel.dataOperation = it },
            onAddServer = { name, ip ->
                viewModel.addServer(
                    serverName = name,
                    serverAddress = ip
                )
            },
            onEditedServer = { data ->
                viewModel.editedServer(
                    data = data
                )
            },
            onDeleteServer = { server ->
                viewModel.deleteServer(
                    data = server
                )
            }
        )

        VersionChunkBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(all = 12.dp)
                .animated(ctx),
            paddingValues = PaddingValues()
        ) {
            Column (modifier = Modifier.fillMaxSize()) {
                ServerListHeader(
                    searchName = viewModel.searchName,
                    onSearchNameChange = {
                        viewModel.searchName = it
                        viewModel.filterServers()
                    },
                    onAddServer = {
                        viewModel.dataOperation = ServerDataOperation.AddServer
                    },
                    refreshServers = {
                        viewModel.loadServer()
                    },
                    enabled = viewModel.operation is ServerListOperation.LoadedData,
                )

                PullToRefreshLayout(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    isRefreshing = false,
                    enabled = viewModel.operation !is ServerListOperation.Loading,
                    onRefresh = viewModel::loadServer,
                ) {
                    when (viewModel.operation) {
                        is ServerListOperation.LoadedData -> {
                            val servers by viewModel.servers.collectAsStateWithLifecycle()

                            ServerListBody(
                                modifier = Modifier.fillMaxSize(),
                                servers = servers,
                                isSavingServer = viewModel.saving,
                                onLoad = { viewModel.loadServer(it) },
                                onRefresh = { viewModel.loadServer(it, true) },
                                onCopy = { viewModel.copy(context, it) },
                                onPlay = { address ->
                                    onQuickPlay(version, address)
                                },
                                onEdit = { data ->
                                    viewModel.dataOperation = ServerDataOperation.EditServer(data)
                                },
                                onDelete = { data ->
                                    viewModel.dataOperation = ServerDataOperation.DeleteServer(data)
                                },
                                onAddToHome = { server ->
                                    ServerCardManager.addCard(
                                        name = server.name,
                                        serverIp = server.originIp,
                                        icon = server.icon
                                    )
                                }
                            )
                        }
                        is ServerListOperation.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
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
private fun ServerListHeader(
    searchName: String,
    onSearchNameChange: (String) -> Unit,
    onAddServer: () -> Unit,
    refreshServers: () -> Unit,
    modifier: Modifier = Modifier,
    inputFieldColor: Color = itemColor(),
    inputFieldContentColor: Color = onItemColor(),
    enabled: Boolean = true,
) {
    CardTitleLayout(modifier = modifier) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .padding(top = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SimpleTextInputField(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp),
                    value = searchName,
                    onValueChange = { onSearchNameChange(it) },
                    hint = {
                        Text(
                            text = stringResource(R.string.generic_search),
                            style = TextStyle(color = LocalContentColor.current).copy(fontSize = 12.sp)
                        )
                    },
                    color = inputFieldColor,
                    contentColor = inputFieldContentColor,
                    singleLine = true,
                    enabled = enabled,
                )

                val scrollState = rememberScrollState()
                LaunchedEffect(Unit) {
                    scrollState.scrollTo(scrollState.maxValue)
                }
                Row(
                    modifier = Modifier
                        .fadeEdge(
                            state = scrollState,
                            length = 32.dp,
                            direction = EdgeDirection.Horizontal
                        )
                        .widthIn(max = this@BoxWithConstraints.maxWidth / 2)
                        .horizontalScroll(scrollState),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(6.dp))

                    //添加服务器
                    IconTextButton(
                        onClick = onAddServer,
                        painter = painterResource(R.drawable.ic_add),
                        text = stringResource(R.string.servers_list_add_server),
                        enabled = enabled,
                    )

                    IconButton(
                        onClick = refreshServers,
                        enabled = enabled,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = stringResource(R.string.generic_refresh)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerListBody(
    servers: List<ServerData>?,
    isSavingServer: Boolean,
    onLoad: (ServerData) -> Unit,
    onRefresh: (ServerData) -> Unit,
    onCopy: (String) -> Unit,
    onPlay: (String) -> Unit,
    onEdit: (ServerData) -> Unit,
    onDelete: (ServerData) -> Unit,
    onAddToHome: (ServerData) -> Unit,
    modifier: Modifier = Modifier,
) {
    servers?.let { list ->
        if (list.isNotEmpty()) {
            val scrollState = rememberLazyListState()
            LazyColumn(
                modifier = modifier.nonInteractiveScrollbar(
                    state = scrollState.scrollIndicatorState!!,
                    orientation = Orientation.Vertical,
                ),
                contentPadding = PaddingValues(all = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                state = scrollState,
            ) {
                items(list) { server ->
                    ServerItem(
                        modifier = Modifier.fillMaxWidth(),
                        item = server,
                        isSavingServer = isSavingServer,
                        onLoad = { onLoad(server) },
                        onRefresh = { onRefresh(server) },
                        onCopy = { onCopy(server.originIp) },
                        onPlay = { onPlay(server.originIp) },
                        onEdit = { onEdit(server) },
                        onDelete = { onDelete(server) },
                        onAddToHome = { onAddToHome(server) }
                    )
                }
            }
        } else {
            //如果列表是空的，则是由搜索导致的
            //展示“无匹配项”文本
            Box(modifier = Modifier.fillMaxSize()) {
                ScalingLabel(
                    modifier = Modifier.align(Alignment.Center),
                    text = stringResource(R.string.generic_no_matching_items)
                )
            }
        }
    } ?: run {
        //如果为null，则代表本身就没有存档可以展示
        Box(modifier = Modifier.fillMaxSize()) {
            ScalingLabel(
                modifier = Modifier.align(Alignment.Center),
                text = stringResource(R.string.servers_list_no_servers)
            )
        }
    }
}

@Composable
private fun ServerItem(
    item: ServerData,
    isSavingServer: Boolean,
    onLoad: () -> Unit,
    onRefresh: () -> Unit,
    onCopy: () -> Unit,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddToHome: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    shape: Shape = MaterialTheme.shapes.large,
    itemColor: Color = itemColor(),
    itemContentColor: Color = onItemColor(),
) {
    val ot = item.operation

    val scale = remember { Animatable(initialValue = 0.95f) }
    LaunchedEffect(Unit) {
        scale.animateTo(targetValue = 1f, animationSpec = getAnimateTween())
    }

    LaunchedEffect(item) {
        onLoad()
    }

    Surface(
        modifier = modifier.graphicsLayer(scaleY = scale.value, scaleX = scale.value),
        onClick = onClick,
        shape = shape,
        color = itemColor,
        contentColor = itemContentColor,
    ) {
        val alphaModifier = Modifier.alpha(0.7f)

        Row(
            modifier = Modifier
                .padding(all = 8.dp)
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            //服务器的图标
            ServerIcon(
                modifier = Modifier
                    .clip(shape = RoundedCornerShape(10.dp)),
                server = item,
                size = 64.dp,
            )

            Column(
                modifier = Modifier.weight(1f),
            ) {
                //服务器名称、状态、描述
                Column(
                    modifier = Modifier.weight(1f),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        //服务器名称
                        MinecraftColorTextNormal(
                            modifier = Modifier.marquee(),
                            inputText = item.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1
                        )

                        //显示服务器的延迟、在线人数
                        if (ot is ServerData.Operation.Loaded) {
                            val undefined = stringResource(R.string.servers_list_undefined)

                            //服务器延迟显示部分
                            val signalStrength = remember(ot) {
                                val pingMs = ot.result.pingMs
                                if (pingMs < 150L) 5
                                else if (pingMs < 300L) 4
                                else if (pingMs < 600L) 3
                                else if (pingMs < 1000L) 2
                                else 1
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ServerSignalIcon(
                                    modifier = Modifier.size(16.dp),
                                    signalStrength = signalStrength
                                )
                                Text(
                                    modifier = alphaModifier,
                                    text = "${ot.result.pingMs} ms",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }

                            //在线人数显示部分
                            val playerFull = stringResource(R.string.servers_list_players_full)

                            val onlineStatus = remember(ot) {
                                val players = ot.result.status.players

                                buildString {
                                    val max = players.max
                                    val online = players.online

                                    //在线玩家数小于0，则认为服务器未定义
                                    if (online < 0) {
                                        append(undefined)
                                    } else {
                                        if (max > 0) {
                                            if (online in 0..players.max) {
                                                append(online)
                                            } else {
                                                append(playerFull)
                                            }
                                            append('/')
                                            append(players.max)
                                        } else {
                                            //服务器未定义最大玩家数
                                            //仅显示当前在线玩家数
                                            append(online)
                                        }
                                    }
                                }
                                "${players.online}/${players.max}"
                            }
                            //在线人数信息
                            Row(
                                modifier = alphaModifier,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    modifier = Modifier.size(16.dp),
                                    painter = painterResource(R.drawable.ic_person_outlined),
                                    contentDescription = null
                                )
                                Text(
                                    text = onlineStatus,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    when (ot) {
                        is ServerData.Operation.Loading -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }

                        is ServerData.Operation.Loaded -> {
                            ot.result.status.description?.let { des ->
                                DescriptionTextRender(
                                    description = des,
                                    fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                    maxLines = 2
                                )
                            }
                        }

                        is ServerData.Operation.Failed -> {
                            Text(
                                text = stringResource(R.string.servers_list_failed_to_connect),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                //服务器ip地址
                Text(
                    modifier = alphaModifier,
                    text = item.originIp,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            Row {

                //快速启动
                IconButton(
                    onClick = onPlay,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play_arrow_filled),
                        contentDescription = stringResource(R.string.main_launch_game)
                    )
                }

                Box {
                    var expanded by remember { mutableStateOf(false) }

                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(
                            modifier = Modifier.size(24.dp),
                            painter = painterResource(R.drawable.ic_more_horiz),
                            contentDescription = stringResource(R.string.generic_more)
                        )
                    }

                    //当前服务器是否正在加载中
                    val isLoading = ot is ServerData.Operation.Loading

                    DropdownMenu(
                        expanded = expanded,
                        shape = MaterialTheme.shapes.large,
                        shadowElevation = 3.dp,
                        onDismissRequest = { expanded = false },
                    ) {
                        //刷新服务器
                        DropdownMenuItem(
                            enabled = !isLoading,
                            text = { Text(text = stringResource(R.string.generic_refresh)) },
                            leadingIcon = {
                                Icon(
                                    modifier = Modifier.size(20.dp),
                                    painter = painterResource(R.drawable.ic_refresh),
                                    contentDescription = stringResource(R.string.generic_refresh)
                                )
                            },
                            onClick = {
                                onRefresh()
                                expanded = false
                            }
                        )

                        //复制服务器ip
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.servers_list_copy_server_address)) },
                            leadingIcon = {
                                Icon(
                                    modifier = Modifier.size(20.dp),
                                    painter = painterResource(R.drawable.ic_copy_all_filled),
                                    contentDescription = stringResource(R.string.servers_list_copy_server_address)
                                )
                            },
                            onClick = {
                                onCopy()
                                expanded = false
                            }
                        )

                        //添加到主页卡片
                        val homeCards by ServerCardManager.cards.collectAsStateWithLifecycle()
                        val addedToHome = remember(homeCards, item.originIp) {
                            homeCards.any { it.record.cardId == item.originIp }
                        }
                        DropdownMenuItem(
                            enabled = !addedToHome,
                            text = {
                                Text(text = stringResource(R.string.home_add_version_card))
                            },
                            leadingIcon = {
                                Icon(
                                    modifier = Modifier.size(20.dp),
                                    painter = painterResource(R.drawable.ic_add_box_filled),
                                    contentDescription = stringResource(R.string.home_add_version_card)
                                )
                            },
                            onClick = {
                                onAddToHome()
                                expanded = false
                            }
                        )

                        //编辑服务器
                        DropdownMenuItem(
                            enabled = !isSavingServer,
                            text = { Text(text = stringResource(R.string.servers_list_edit_server)) },
                            leadingIcon = {
                                Icon(
                                    modifier = Modifier.size(20.dp),
                                    painter = painterResource(R.drawable.ic_edit_filled),
                                    contentDescription = stringResource(R.string.servers_list_edit_server)
                                )
                            },
                            onClick = {
                                onEdit()
                                expanded = false
                            }
                        )

                        //删除服务器
                        DropdownMenuItem(
                            enabled = !isSavingServer,
                            text = { Text(text = stringResource(R.string.servers_list_delete_server)) },
                            leadingIcon = {
                                Icon(
                                    modifier = Modifier.size(20.dp),
                                    painter = painterResource(R.drawable.ic_delete_filled),
                                    contentDescription = stringResource(R.string.servers_list_delete_server)
                                )
                            },
                            onClick = {
                                onDelete()
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}
