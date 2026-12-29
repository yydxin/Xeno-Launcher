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

package com.movtery.zalithlauncher.filemanager.ui

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import com.movtery.zalithlauncher.ui.glass.GlassIconButton as IconButton
import com.movtery.zalithlauncher.ui.glass.GlassNavigationRailItem as NavigationRailItem
import androidx.compose.material3.Scaffold
import com.movtery.zalithlauncher.ui.glass.GlassSnackbarHost as SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.movtery.zalithlauncher.ui.glass.GlassSurface as Surface
import androidx.compose.material3.Text
import com.movtery.zalithlauncher.ui.glass.GlassTopAppBar as TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.filemanager.logic.ops.ConflictResolution
import com.movtery.zalithlauncher.filemanager.logic.trash.TrashItem
import com.movtery.zalithlauncher.filemanager.ui.components.AppBarSubTexts
import com.movtery.zalithlauncher.filemanager.ui.components.FmCardPosition
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmConflictDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmTrashPropertyDialog
import com.movtery.zalithlauncher.filemanager.ui.theme.FmAnimations
import com.movtery.zalithlauncher.filemanager.ui.theme.fmBackgroundColor
import com.movtery.zalithlauncher.filemanager.ui.theme.fmCardColor
import com.movtery.zalithlauncher.filemanager.ui.theme.fmOnBackgroundColor
import com.movtery.zalithlauncher.filemanager.ui.theme.fmOnCardColor
import com.movtery.zalithlauncher.filemanager.ui.theme.fmSecondaryTextColor
import com.movtery.zalithlauncher.filemanager.ui.theme.fmTopbarColors
import com.movtery.zalithlauncher.filemanager.viewmodel.DialogIntent
import com.movtery.zalithlauncher.filemanager.viewmodel.FileManagerUiState
import com.movtery.zalithlauncher.filemanager.viewmodel.FileManagerViewModel
import com.movtery.zalithlauncher.filemanager.viewmodel.TrashItemView
import com.movtery.zalithlauncher.filemanager.viewmodel.TrashListView
import com.movtery.zalithlauncher.filemanager.viewmodel.TrashViewState
import com.movtery.zalithlauncher.ui.components.PullToRefreshLayout
import com.movtery.zalithlauncher.ui.components.SimpleAlertDialog
import com.movtery.zalithlauncher.utils.file.formatFileSize
import com.movtery.zalithlauncher.utils.formatDate
import kotlin.math.floor

private sealed interface FmTrashOperation {
    data object None : FmTrashOperation
    data class ItemDetail(val item: TrashItem) : FmTrashOperation
    data class RestoreConfirm(val item: TrashItem) : FmTrashOperation
    data class PurgeConfirm(val item: TrashItem) : FmTrashOperation
    data object RestoreAllConfirm : FmTrashOperation
    data object PurgeAllConfirm : FmTrashOperation
    data object ClearConfirm : FmTrashOperation
    data object RangeSelectHelp : FmTrashOperation
}

/**
 * 回收站页面，展示回收站条目并提供恢复、清空等操作
 * @param vm 文件管理器视图模型
 * @param snackHost 全局 Snackbar 宿主
 * @param onBack 返回主页面回调
 * @param onExit 退出文件管理器回调
 * @param onToggleOrientation 横竖屏切换回调
 */
@Composable
fun FmTrashScreen(
    vm: FileManagerViewModel,
    snackHost: SnackbarHostState,
    /** 返回手势透明度 */
    contentAlpha: Animatable<Float, AnimationVector1D>,
    onBack: () -> Unit,
    onExit: () -> Unit,
    onToggleOrientation: () -> Unit
) {
    val uiState by vm.state.collectAsStateWithLifecycle()
    var trashOperation by remember { mutableStateOf<FmTrashOperation>(FmTrashOperation.None) }
    val updateTrashOperation: (FmTrashOperation) -> Unit = { trashOperation = it }
    val trash = uiState.trashView as? TrashViewState.Opened
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    // 页面加载时加载回收站列表
    LaunchedEffect(Unit) { vm.loadTrashList() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                colors = fmTopbarColors(),
                title = {
                    Column {
                        Text(stringResource(R.string.fm_trash_title))
                        val list = (trash?.trashListView ?: TrashListView())
                        AppBarSubTexts(
                            texts = listOf(
                                stringResource(R.string.fm_trash_items, list.total),
                                stringResource(R.string.fm_trash_size, formatFileSize(list.totalSize))
                            )
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.fm_nav_back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onToggleOrientation) {
                        Icon(
                            painter = if (landscape) {
                                painterResource(R.drawable.ic_fullscreen_exit)
                            } else {
                                painterResource(R.drawable.ic_mobile_rotate_filled)
                            },
                            contentDescription = null
                        )
                    }
                    FmTrashMoreMenu(
                        sortConfig = uiState.trashSortConfig,
                        onRefresh = { vm.refreshTrashList() },
                        onSortChange = { vm.setTrashSortConfig(it) },
                        onExit = onExit
                    )
                }
            )
        },
        bottomBar = {
            if (trash != null && !landscape) {
                FmTrashBottomBar(
                    vm = vm,
                    list = trash.trashListView,
                    updateTrashOperation = updateTrashOperation
                )
            }
        },
        snackbarHost = { SnackbarHost(snackHost) },
        containerColor = fmBackgroundColor(),
        contentColor = fmOnBackgroundColor(),
    ) { inner ->
        if (landscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
            ) {
                if (trash != null) {
                    FmTrashSideBar(
                        vm = vm,
                        list = trash.trashListView,
                        updateTrashOperation = updateTrashOperation
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        TrashContent(
                            vm = vm,
                            trash = trash,
                            updateTrashOperation = updateTrashOperation,
                            contentAlpha = contentAlpha
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
            ) {
                if (trash == null) {
                    TrashStatusBox(stringResource(R.string.generic_loading))
                } else {
                    TrashContent(
                        vm = vm,
                        trash = trash,
                        updateTrashOperation = updateTrashOperation,
                        contentAlpha = contentAlpha
                    )
                }
            }
        }
    }

    TrashDialogs(
        vm = vm,
        uiState = uiState,
        trashOperation = trashOperation,
        updateTrashOperation = updateTrashOperation
    )
}

@Composable
private fun TrashContent(
    vm: FileManagerViewModel,
    trash: TrashViewState.Opened,
    updateTrashOperation: (FmTrashOperation) -> Unit,
    contentAlpha: Animatable<Float, AnimationVector1D>
) {
    val list = trash.trashListView

    val contentState = if (list.loading) null else list.items

    PullToRefreshLayout(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = contentAlpha.value },
        isRefreshing = false,
        enabled = !list.loading,
        onRefresh = vm::refreshTrashList,
    ) {
        AnimatedContent(
            targetState = contentState,
            transitionSpec = {
                fadeIn(tween(FmAnimations.FADE_IN_MS)) togetherWith
                    fadeOut(tween(FmAnimations.FADE_OUT_MS))
            },
            label = "fm-trash-content"
        ) { items ->
            when {
                items == null -> {
                    TrashStatusBox(stringResource(R.string.generic_loading))
                }
                items.isEmpty() -> {
                    TrashStatusBox(stringResource(R.string.fm_trash_empty))
                }
                else -> {
                    val rawItemByUuid = remember(trash.rawItems) {
                        trash.rawItems.associateBy { it.uuid }
                    }
                    val itemContent: @Composable (TrashItemView, FmCardPosition) -> Unit = { item, position ->
                        FmTrashItem(
                            item = item,
                            position = position,
                            multiSelect = list.multiSelect,
                            selected = item.uuid in list.selection,
                            onClick = {
                                if (list.multiSelect) vm.toggleTrashSelection(item.uuid)
                            },
                            onSwipeTrigger = {
                                rawItemByUuid[item.uuid]?.let { vm.trashRangeSelect(it) }
                            },
                            onDetail = {
                                rawItemByUuid[item.uuid]?.let { updateTrashOperation(FmTrashOperation.ItemDetail(it)) }
                            },
                            onMultiRestoreWithConfirm = {
                                updateTrashOperation(FmTrashOperation.RestoreAllConfirm)
                            },
                            onMultiPurgeWithConfirm = {
                                updateTrashOperation(FmTrashOperation.PurgeAllConfirm)
                            },
                            onRestoreWithConfirm = {
                                rawItemByUuid[item.uuid]?.let { updateTrashOperation(FmTrashOperation.RestoreConfirm(it)) }
                            },
                            onPurgeWithConfirm = {
                                rawItemByUuid[item.uuid]?.let { updateTrashOperation(FmTrashOperation.PurgeConfirm(it)) }
                            }
                        )
                    }

                    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
                    if (isLandscape) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val gap = 2.dp
                            val minColumnSize = 280.dp
                            // 与 GridCells.Adaptive 相同的列数公式，保证条目方位与实际网格一致
                            val columns = floor(
                                (maxWidth - 24.dp + gap).value / (minColumnSize + gap).value
                            ).toInt().coerceAtLeast(1)
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                                verticalArrangement = Arrangement.spacedBy(gap)
                            ) {
                                itemsIndexed(items, key = { _, item -> item.uuid }) { index, item ->
                                    itemContent(item, FmCardPosition.of(index, items.size, columns))
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            itemsIndexed(items, key = { _, item -> item.uuid }) { index, item ->
                                itemContent(item, FmCardPosition.of(index, items.size))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrashStatusBox(text: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fmSecondaryTextColor()
        )
    }
}

private data class TrashBarAction(
    @field:DrawableRes
    val iconRes: Int,
    @field:StringRes
    val labelRes: Int,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

private fun trashBarActions(
    list: TrashListView,
    vm: FileManagerViewModel,
    updateTrashOperation: (FmTrashOperation) -> Unit
): List<TrashBarAction> = if (list.multiSelect) {
    listOf(
        TrashBarAction(R.drawable.ic_select_all, R.string.fm_select_all) { vm.selectAllTrash() },
        TrashBarAction(R.drawable.ic_deselect, R.string.fm_clear_selection) { vm.clearTrashSelection() },
        TrashBarAction(R.drawable.ic_swipe, R.string.fm_range_select_help) {
            updateTrashOperation(FmTrashOperation.RangeSelectHelp)
        }
    )
} else {
    // 回收站为空时禁用
    val enabled = list.items.isNotEmpty()
    listOf(
        TrashBarAction(
            iconRes = R.drawable.ic_restore_from_trash_filled,
            labelRes = R.string.fm_trash_restore,
            enabled = enabled
        ) {
            updateTrashOperation(FmTrashOperation.RestoreAllConfirm)
        },
        TrashBarAction(
            iconRes = R.drawable.ic_delete_forever_filled,
            labelRes = R.string.fm_trash_clear,
            enabled = enabled
        ) {
            updateTrashOperation(FmTrashOperation.ClearConfirm)
        }
    )
}

@Composable
private fun FmTrashSideBar(
    vm: FileManagerViewModel,
    list: TrashListView,
    updateTrashOperation: (FmTrashOperation) -> Unit
) {
    val listScroll = rememberScrollState()
    Column(
        Modifier
            .fillMaxHeight()
            .padding(vertical = 8.dp)
            .verticalScroll(listScroll),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        trashBarActions(list, vm, updateTrashOperation).forEach { action ->
            NavigationRailItem(
                selected = false,
                enabled = action.enabled,
                onClick = action.onClick,
                icon = {
                    Icon(
                        painter = painterResource(action.iconRes),
                        contentDescription = null
                    )
                },
                label = {
                    Text(
                        text = stringResource(action.labelRes),
                        maxLines = 1
                    )
                }
            )
        }
    }
}

@Composable
private fun FmTrashBottomBar(
    vm: FileManagerViewModel,
    list: TrashListView,
    updateTrashOperation: (FmTrashOperation) -> Unit
) {
    Surface(
        color = fmCardColor(),
        contentColor = fmOnCardColor(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(all = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            trashBarActions(list, vm, updateTrashOperation).forEach { action ->
                IconButton(onClick = action.onClick, enabled = action.enabled) {
                    Icon(
                        painter = painterResource(action.iconRes),
                        contentDescription = stringResource(action.labelRes)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrashDialogs(
    vm: FileManagerViewModel,
    uiState: FileManagerUiState,
    trashOperation: FmTrashOperation,
    updateTrashOperation: (FmTrashOperation) -> Unit
) {
    when (val intent = uiState.dialogIntent) {
        is DialogIntent.TrashRestoreConflict -> {
            val cur = intent.conflictItems.getOrNull(intent.pendingIndex)
            if (cur == null) {
                vm.dismissDialog()
                vm.trashRestore(intent.trashItems, intent.resolutions)
            } else {
                FmConflictDialog(
                    conflictName = cur.first.meta.name,
                    totalConflicts = intent.conflictItems.size,
                    onSkip = { vm.resolveTrashRestoreConflict(ConflictResolution.SKIP) },
                    onOverwrite = { vm.resolveTrashRestoreConflict(ConflictResolution.OVERWRITE) },
                    onKeepBoth = { vm.resolveTrashRestoreConflict(ConflictResolution.KEEP_BOTH) }
                )
            }
        }

        else -> {}
    }

    when (trashOperation) {
        FmTrashOperation.None -> {}

        is FmTrashOperation.ItemDetail -> {
            val item = trashOperation.item
            if (item.isFolder) {
                LaunchedEffect(item.uuid) {
                    vm.startDirectoryScan(item.contentDir)
                }
            }
            DisposableEffect(item.uuid) {
                onDispose { vm.stopDirectoryScan() }
            }

            val dirScan by vm.dirScan.collectAsStateWithLifecycle()
            FmTrashPropertyDialog(
                name = item.meta.name,
                sourcePath = item.meta.originalPath,
                isDirectory = item.isFolder,
                sizeText = formatFileSize(item.size),
                deletedText = formatDate(item.deletedAt),
                dirScan = if (item.isFolder) dirScan else null,
                onDismiss = { updateTrashOperation(FmTrashOperation.None) }
            )
        }

        is FmTrashOperation.RestoreConfirm -> SimpleAlertDialog(
            title = stringResource(R.string.fm_trash_restore_confirm_title),
            text = stringResource(R.string.fm_trash_restore_confirm_text, trashOperation.item.meta.name),
            onConfirm = {
                updateTrashOperation(FmTrashOperation.None)
                vm.restoreTrashItem(trashOperation.item)
            },
            onDismiss = { updateTrashOperation(FmTrashOperation.None) }
        )

        is FmTrashOperation.PurgeConfirm -> SimpleAlertDialog(
            title = stringResource(R.string.fm_trash_purge_confirm_title),
            text = stringResource(R.string.fm_trash_purge_confirm_text, trashOperation.item.meta.name),
            confirmText = stringResource(R.string.generic_delete),
            onConfirm = {
                updateTrashOperation(FmTrashOperation.None)
                vm.purgeTrashItem(trashOperation.item)
            },
            onDismiss = { updateTrashOperation(FmTrashOperation.None) }
        )

        FmTrashOperation.RestoreAllConfirm -> {
            val total = (uiState.trashView as? TrashViewState.Opened)?.trashListView?.total ?: 0
            val selected = vm.selectedTrashItems()
            SimpleAlertDialog(
                title = stringResource(R.string.fm_trash_restore_all_title),
                text = if (selected.isNotEmpty()) {
                    stringResource(R.string.fm_trash_restore_selected_text, selected.size)
                } else {
                    stringResource(R.string.fm_trash_restore_all_text, total)
                },
                onConfirm = {
                    updateTrashOperation(FmTrashOperation.None)
                    if (selected.isNotEmpty()) {
                        vm.beginTrashRestore(selected)
                    } else {
                        vm.trashRestoreAll()
                    }
                },
                onDismiss = { updateTrashOperation(FmTrashOperation.None) }
            )
        }

        FmTrashOperation.PurgeAllConfirm -> {
            val selected = vm.selectedTrashItems()
            SimpleAlertDialog(
                title = stringResource(R.string.fm_trash_purge_confirm_title),
                text = stringResource(R.string.fm_trash_purge_selected_text, selected.size),
                confirmText = stringResource(R.string.generic_delete),
                onConfirm = {
                    updateTrashOperation(FmTrashOperation.None)
                    vm.trashPurge(selected)
                },
                onDismiss = { updateTrashOperation(FmTrashOperation.None) }
            )
        }

        FmTrashOperation.ClearConfirm -> SimpleAlertDialog(
            title = stringResource(R.string.fm_trash_clear),
            text = stringResource(
                R.string.fm_trash_confirm_purge,
                (uiState.trashView as? TrashViewState.Opened)?.trashListView?.total ?: 0
            ),
            confirmText = stringResource(R.string.generic_delete),
            onConfirm = {
                updateTrashOperation(FmTrashOperation.None)
                vm.trashClear()
            },
            onDismiss = { updateTrashOperation(FmTrashOperation.None) }
        )

        FmTrashOperation.RangeSelectHelp -> SimpleAlertDialog(
            title = stringResource(R.string.fm_range_select_help),
            text = stringResource(R.string.fm_range_select_help_text),
            onDismiss = { updateTrashOperation(FmTrashOperation.None) }
        )
    }
}
