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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import com.movtery.zalithlauncher.ui.glass.GlassDropdownMenu as DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import com.movtery.zalithlauncher.ui.glass.GlassIconButton as IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.coroutine.TaskSystem
import com.movtery.zalithlauncher.game.download.addon.platform.Platform
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionFolders
import com.movtery.zalithlauncher.setting.MiscSettings
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.CardTitleLayout
import com.movtery.zalithlauncher.ui.components.EdgeDirection
import com.movtery.zalithlauncher.ui.components.IconTextButton
import com.movtery.zalithlauncher.ui.components.PullToRefreshLayout
import com.movtery.zalithlauncher.ui.components.SimpleTextInputField
import com.movtery.zalithlauncher.ui.components.animated
import com.movtery.zalithlauncher.ui.components.fadeEdge
import com.movtery.zalithlauncher.ui.components.rememberAnimatedContext
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.screens.content.elements.ImportMultipleFileButton
import com.movtery.zalithlauncher.ui.screens.content.elements.SortByDropdownMenu
import com.movtery.zalithlauncher.ui.screens.content.elements.SortByEnum
import com.movtery.zalithlauncher.ui.screens.content.elements.rememberMultipleUriImportTaskBuilder
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.DeleteAllOperation
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.LoadingState
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.ModStateFilter
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.ModsConfirmOperation
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.ModsOperation
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.ModsUpdateOperation
import com.movtery.zalithlauncher.ui.screens.content.versions.layouts.VersionChunkBackground
import com.movtery.zalithlauncher.ui.screens.content.versions.manager.ContentManager
import com.movtery.zalithlauncher.ui.theme.itemColor
import com.movtery.zalithlauncher.ui.theme.onItemColor
import com.movtery.zalithlauncher.viewmodel.ErrorViewModel
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import com.movtery.zalithlauncher.viewmodel.sendKeepScreen
import com.movtery.zalithlauncher.viewmodel.sendToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.*

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ModsManagerScreen(
    mainScreenKey: TitledNavKey?,
    versionsScreenKey: TitledNavKey?,
    version: Version,
    backToMainScreen: () -> Unit,
    swapToDownload: () -> Unit,
    onSwapMoreInfo: (id: String, Platform) -> Unit,
    onSwapModifyVersion: () -> Unit,
    eventViewModel: EventViewModel,
    submitError: (ErrorViewModel.ThrowableMessage) -> Unit
) {
    val context = LocalContext.current

    if (!version.isValid()) {
        backToMainScreen()
        return
    }

    //是否拥有模组加载器
    val hasModLoader = remember(version) {
        version.getVersionInfo()?.loaderInfos?.any { it.loader.isLoader } == true
    }
    val modsDir = remember(version) {
        VersionFolders.MOD.getDir(version.getGameDir())
    }

    BaseScreen(
        levels1 = listOf(
            Pair(NestedNavKey.VersionSettings::class.java, mainScreenKey)
        ),
        Triple(NormalNavKey.Versions.ModsManager, versionsScreenKey, false)
    ) { isVisible ->
        val viewModel = rememberModsManageViewModel(version, modsDir)
        val updaterViewModel = rememberModsUpdaterViewModel(version, modsDir)
        val contentManager = viewModel.contentManager

        val loadingState by contentManager.loadingState.collectAsStateWithLifecycle()
        val allItems by contentManager.allItems.collectAsStateWithLifecycle()
        val filteredItems by contentManager.filteredItems.collectAsStateWithLifecycle()
        val selectedItems by contentManager.selected.collectAsStateWithLifecycle()
        val nameQuery by contentManager.nameQuery.collectAsStateWithLifecycle()
        val enabledCount by viewModel.enabledCount.collectAsStateWithLifecycle()
        val disabledCount by viewModel.disabledCount.collectAsStateWithLifecycle()
        val canUpdate by viewModel.canUpdate.collectAsStateWithLifecycle()

        //页面创建时，检查一次模组数量，如果不同，则说明有增删
        //可自动刷新一次模组列表
        LaunchedEffect(Unit) {
            contentManager.checkCountAndRefresh()
        }

        DeleteAllOperation(
            operation = viewModel.deleteAllOperation,
            changeOperation = { viewModel.deleteAllOperation = it },
            submitError = submitError,
            onDeleted = {
                contentManager.removeAllByFile(selectedItems.map { it.file })
            }
        )

        ModsUpdateOperation(
            operation = updaterViewModel.modsUpdateOperation,
            changeOperation = { updaterViewModel.modsUpdateOperation = it },
            modsUpdater = updaterViewModel.modsUpdater,
            onUpdate = { mods ->
                updaterViewModel.update(
                    mods = mods,
                    refreshMods = {
                        //刷新模组
                        contentManager.refresh()
                    },
                    showToast = { text, duration ->
                        eventViewModel.sendToast(text, duration)
                    },
                    onStart = {
                        eventViewModel.sendKeepScreen(true)
                    },
                    onStop = {
                        eventViewModel.sendKeepScreen(false)
                    }
                )
            },
            onCancel = {
                updaterViewModel.cancel()
                eventViewModel.sendKeepScreen(false)
            }
        )

        ModsConfirmOperation(
            operation = updaterViewModel.modsConfirmOperation,
            onCancel = {
                updaterViewModel.modsUserConfirm(emptyList())
            },
            onConfirm = { manifests ->
                updaterViewModel.modsUserConfirm(manifests)
            }
        )

        val ctx = rememberAnimatedContext(isVisible = isVisible)

        var modsOperation by remember { mutableStateOf<ModsOperation>(ModsOperation.None) }

        ModsOperation(
            modsOperation = modsOperation,
            updateOperation = { modsOperation = it },
            onDelete = { mod ->
                viewModel.doInScope {
                    if (!contentManager.delete(mod)) {
                        eventViewModel.sendToast(androidText(R.string.fm_error_delete_failed), Toast.LENGTH_SHORT)
                    }
                }
            }
        )

        VersionChunkBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(all = 12.dp)
                .animated(ctx),
            paddingValues = PaddingValues()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                ModsActionsHeader(
                    modifier = Modifier.fillMaxWidth(),
                    nameFilter = nameQuery,
                    onNameFilterChange = { contentManager.updateQuery(it, context) },
                    stateFilter = viewModel.stateFilter,
                    onStateFilterChange = { viewModel.updateStateFilter(it) },
                    allModsCount = allItems.size,
                    enabledModsCount = enabledCount.takeIf { it >= 0 },
                    disabledModsCount = disabledCount.takeIf { it >= 0 },
                    supportedSortByEnums = contentManager.supportedSortBy,
                    sortByEnum = MiscSettings.modsSortBy.state,
                    onSortByChanged = { contentManager.updateSortBy(it) },
                    isAscending = MiscSettings.modsSortAscending.state,
                    onToggleSortOrder = { contentManager.toggleSortOrder() },
                    hasModLoader = hasModLoader,
                    onUpdateMods = {
                        if (
                            updaterViewModel.modsUpdateOperation == ModsUpdateOperation.None &&
                            viewModel.deleteAllOperation == DeleteAllOperation.None
                        ) {
                            updaterViewModel.modsUpdateOperation = ModsUpdateOperation.Warning(selectedItems.toList())
                        }
                    },
                    modsDir = modsDir,
                    onDeleteAll = {
                        if (
                            updaterViewModel.modsUpdateOperation == ModsUpdateOperation.None &&
                            viewModel.deleteAllOperation == DeleteAllOperation.None &&
                            selectedItems.isNotEmpty()
                        ) {
                            viewModel.deleteAllOperation = DeleteAllOperation.Warning(
                                files = selectedItems.map { mod ->
                                    mod.localMod.file
                                }
                            )
                        }
                    },
                    isModsSelected = selectedItems.isNotEmpty(),
                    canUpdate = canUpdate,
                    onSelectAll = {
                        contentManager.selectAll()
                    },
                    onClearModsSelected = {
                        contentManager.clearSelection()
                    },
                    swapToDownload = swapToDownload,
                    refresh = { contentManager.refresh() },
                    submitError = submitError,
                    enabled = loadingState is LoadingState.None,
                )

                PullToRefreshLayout(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    isRefreshing = false,
                    enabled = loadingState !is LoadingState.Loading,
                    onRefresh = { contentManager.refresh() }
                ) {
                    when (loadingState) {
                        LoadingState.None -> {
                            ModsList(
                                modifier = Modifier.fillMaxSize(),
                                hasModLoader = hasModLoader,
                                modsList = filteredItems,
                                selectedMods = selectedItems,
                                onToggleSelect = { mod ->
                                    contentManager.toggleSelected(mod)
                                },
                                onLoad = { mod ->
                                    viewModel.loadMod(mod)
                                },
                                onForceRefresh = { mod ->
                                    viewModel.loadMod(mod, loadFromCache = false)
                                },
                                onEnable = { mod ->
                                    //启用和禁用模组应该避免刷新所有模组，否则将会极度影响体验
                                    viewModel.doInScope {
                                        withContext(Dispatchers.IO) {
                                            mod.localMod.enable()
                                        }
                                        contentManager.notifyMutation()
                                    }
                                },
                                onDisable = { mod ->
                                    viewModel.doInScope {
                                        withContext(Dispatchers.IO) {
                                            mod.localMod.disable()
                                        }
                                        contentManager.notifyMutation()
                                    }
                                },
                                onSwapMoreInfo = onSwapMoreInfo,
                                onSwapModifyVersion = onSwapModifyVersion,
                                onDelete = { mod ->
                                    modsOperation = ModsOperation.Delete(mod)
                                }
                            )
                        }
                        LoadingState.Loading -> {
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
private fun ModsActionsHeader(
    modifier: Modifier,
    nameFilter: String,
    onNameFilterChange: (String) -> Unit,
    stateFilter: ModStateFilter,
    onStateFilterChange: (ModStateFilter) -> Unit,
    allModsCount: Int,
    enabledModsCount: Int?,
    disabledModsCount: Int?,
    supportedSortByEnums: List<SortByEnum>,
    sortByEnum: SortByEnum,
    onSortByChanged: (SortByEnum) -> Unit,
    isAscending: Boolean,
    onToggleSortOrder: () -> Unit,
    hasModLoader: Boolean,
    onUpdateMods: () -> Unit,
    modsDir: File,
    onDeleteAll: () -> Unit,
    isModsSelected: Boolean,
    canUpdate: Boolean,
    onSelectAll: () -> Unit,
    onClearModsSelected: () -> Unit,
    swapToDownload: () -> Unit,
    refresh: () -> Unit,
    submitError: (ErrorViewModel.ThrowableMessage) -> Unit = {},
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
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    var expanded by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = { expanded = !expanded },
                        enabled = enabled,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_filter_alt_outlined),
                            contentDescription = stringResource(R.string.mods_update_task_filter)
                        )
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        shape = MaterialTheme.shapes.large
                    ) {
                        ModStateFilter.entries.forEach { filter ->
                            val count = when (filter) {
                                ModStateFilter.Enabled -> enabledModsCount
                                ModStateFilter.Disabled -> disabledModsCount
                                else -> allModsCount
                            }

                            DropdownMenuItem(
                                text = {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(text = stringResource(filter.textRes))
                                        if (count != null) {
                                            Text(text = "($count)")
                                        }
                                    }
                                },
                                enabled = enabled,
                                onClick = {
                                    onStateFilterChange(filter)
                                    expanded = false
                                },
                                trailingIcon = if (filter == stateFilter) {
                                    {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_check),
                                            contentDescription = null
                                        )
                                    }
                                } else null
                            )
                        }
                    }
                }

                Box {
                    var expanded by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = { expanded = !expanded },
                        enabled = enabled,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sort),
                            contentDescription = stringResource(R.string.sort_by)
                        )
                    }
                    SortByDropdownMenu(
                        expanded = expanded,
                        onClose = { expanded = false },
                        enums = supportedSortByEnums,
                        currentEnum = sortByEnum,
                        onEnumChanged = onSortByChanged,
                        isAscending = isAscending,
                        onToggleSortOrder = onToggleSortOrder,
                        enabled = enabled,
                    )
                }

                SimpleTextInputField(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp),
                    value = nameFilter,
                    onValueChange = { onNameFilterChange(it) },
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

                AnimatedVisibility(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    visible = isModsSelected
                ) {
                    Row {
                        if (hasModLoader && canUpdate) {
                            IconButton(
                                onClick = onUpdateMods,
                                enabled = enabled,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_update),
                                    contentDescription = null
                                )
                            }
                        }

                        IconButton(
                            onClick = onDeleteAll,
                            enabled = enabled,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete_outlined),
                                contentDescription = null
                            )
                        }

                        IconButton(
                            onClick = onSelectAll,
                            enabled = enabled,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_select_all),
                                contentDescription = null
                            )
                        }

                        IconButton(
                            enabled = enabled,
                            onClick = {
                                if (isModsSelected) onClearModsSelected()
                            }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_deselect),
                                contentDescription = null
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        VerticalDivider(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = 12.dp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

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
                    val taskBuilder = rememberMultipleUriImportTaskBuilder(
                        id = "ContentManager.Mods.Import",
                        targetDir = modsDir,
                        checkExtension = listOf("jar"),
                        submitError = submitError,
                        onImported = refresh
                    )
                    ImportMultipleFileButton(
                        extension = "jar",
                        progressUris = { uris ->
                            TaskSystem.submitTask(
                                taskBuilder(uris)
                            )
                        },
                        enabled = enabled,
                    )

                    IconTextButton(
                        onClick = swapToDownload,
                        painter = painterResource(R.drawable.ic_download_2_filled),
                        text = stringResource(R.string.generic_download),
                        enabled = enabled,
                    )

                    IconButton(
                        onClick = refresh,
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

