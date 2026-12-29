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

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import com.movtery.zalithlauncher.ui.glass.GlassButton as Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.ui.glass.GlassSurface as Surface
import androidx.compose.material3.Text
import androidx.compose.material3.nonInteractiveScrollbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.game.download.game.GameDownloadInfo
import com.movtery.zalithlauncher.game.download.game.models.LaunchFor
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionInfo
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.AnimatedLazyColumn
import com.movtery.zalithlauncher.ui.components.TextTransition
import com.movtery.zalithlauncher.ui.components.animated
import com.movtery.zalithlauncher.ui.components.influencedByBackgroundColor
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.screens.content.download.game.FabricList
import com.movtery.zalithlauncher.ui.screens.content.download.game.ForgeList
import com.movtery.zalithlauncher.ui.screens.content.download.game.LegacyFabricList
import com.movtery.zalithlauncher.ui.screens.content.download.game.NeoForgeList
import com.movtery.zalithlauncher.ui.screens.content.download.game.OptiFineList
import com.movtery.zalithlauncher.ui.screens.content.download.game.QuiltList
import com.movtery.zalithlauncher.ui.screens.content.download.game.SelectGameVersionHost
import com.movtery.zalithlauncher.ui.screens.content.download.game.SelectGameVersionScreen
import com.movtery.zalithlauncher.ui.screens.content.download.game.rememberLoaderVerSupports
import com.movtery.zalithlauncher.ui.screens.content.elements.backgroundGlass
import com.movtery.zalithlauncher.ui.screens.navigateTo
import com.movtery.zalithlauncher.ui.screens.onBack
import com.movtery.zalithlauncher.ui.screens.rememberTitledNavBackStack
import com.movtery.zalithlauncher.ui.screens.rememberTransitionSpec
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onCardColor
import com.movtery.zalithlauncher.utils.GSON
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import com.movtery.zalithlauncher.viewmodel.ModifyOperation
import com.movtery.zalithlauncher.viewmodel.ModifyPayload
import com.movtery.zalithlauncher.viewmodel.ModifyVersionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "ModifyVersionScreen"

@Composable
fun ModifyVersionScreen(
    viewModel: ModifyVersionViewModel,
    mainScreenKey: TitledNavKey?,
    versionsScreenKey: TitledNavKey?,
    version: Version,
    eventViewModel: EventViewModel,
    onModify: (ModifyPayload) -> Unit
) {
    val backStack = rememberTitledNavBackStack(NormalNavKey.Versions.ModifyVersion)

    //用户选择的目标 Minecraft 版本；null 表示未变更
    //宿主在嵌套导航期间持续组合，选择结果跨主页与选择屏存活，退出修改标签页时销毁
    var selectedGameVersion by remember { mutableStateOf<String?>(null) }

    NavDisplay(
        backStack = backStack,
        modifier = Modifier.fillMaxSize(),
        onBack = { onBack(backStack) },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        transitionSpec = rememberTransitionSpec(),
        popTransitionSpec = rememberTransitionSpec(),
        entryProvider = entryProvider {
            entry<NormalNavKey.Versions.ModifyVersion> {
                ModifyVersionContent(
                    mainScreenKey = mainScreenKey,
                    versionsScreenKey = versionsScreenKey,
                    version = version,
                    modifyViewModel = viewModel,
                    selectedGameVersion = selectedGameVersion,
                    onSelectGameVersion = {
                        backStack.navigateTo(NormalNavKey.Versions.SelectGameVersion)
                    },
                    onModify = onModify
                )
            }
            entry<NormalNavKey.Versions.SelectGameVersion> {
                SelectGameVersionScreen(
                    host = SelectGameVersionHost.VersionSettings(
                        mainScreenKey = mainScreenKey,
                        versionSettingsScreenKey = versionsScreenKey
                    ),
                    eventViewModel = eventViewModel
                ) { selected ->
                    selectedGameVersion = selected.version.id
                    onBack(backStack)
                }
            }
        }
    )
}

@Composable
private fun ModifyVersionContent(
    mainScreenKey: TitledNavKey?,
    versionsScreenKey: TitledNavKey?,
    version: Version,
    modifyViewModel: ModifyVersionViewModel,
    selectedGameVersion: String?,
    onSelectGameVersion: () -> Unit = {},
    onModify: (ModifyPayload) -> Unit
) {
    val versionInfo = remember(version) {
        version.getVersionInfo() ?: error("Version information is unavailable: ${version.getVersionName()}")
    }
    val originalGameVersion = versionInfo.minecraftVersion
    val targetGameVersion = selectedGameVersion ?: originalGameVersion

    val loaderSupports = rememberLoaderVerSupports(targetGameVersion)
    val installedLoaders = rememberInstalledLoaders(version, versionInfo)

    val addonsVM = viewModel(
        key = version.toString() + "_ModifyVersion_" + targetGameVersion + "_" + installedLoaders
    ) {
        ModifyAddonsViewModel(
            gameVersion = targetGameVersion,
            originalGameVersion = originalGameVersion,
            installedLoaders = installedLoaders,
            loaderSupports = loaderSupports
        )
    }

    BaseScreen(
        levels1 = listOf(
            Pair(NestedNavKey.VersionSettings::class.java, mainScreenKey)
        ),
        Triple(NormalNavKey.Versions.ModifyVersion, versionsScreenKey, false)
    ) { isVisible ->
        val scrollState = rememberLazyListState()
        AnimatedLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nonInteractiveScrollbar(
                    state = scrollState.scrollIndicatorState!!,
                    orientation = Orientation.Vertical,
                ),
            isVisible = isVisible,
            contentPadding = PaddingValues(all = 12.dp),
            state = scrollState,
        ) {
            animatedItem { ctx ->
                MCVersionRow(
                    modifier = Modifier.animated(ctx),
                    current = originalGameVersion,
                    selected = targetGameVersion,
                    onClick = onSelectGameVersion
                )
            }

            // Minecraft 版本变更，给出提示
            if (targetGameVersion != originalGameVersion) {
                animatedItem { ctx ->
                    ModifyTipItem(
                        modifier = Modifier.animated(ctx),
                        title = stringResource(R.string.versions_modify_mc_changed_title),
                        text = stringResource(R.string.versions_modify_mc_changed_tip)
                    )
                }
            }

            //未识别的已安装组件提示
            val unrecognizedInstalled = if (targetGameVersion == originalGameVersion) {
                // 切换 Minecraft 版本后视为移除，不再提示
                installedLoaders.filter { it.loader in addonsVM.unmatchedLoaders }
            } else {
                emptyList()
            }
            if (unrecognizedInstalled.isNotEmpty()) {
                animatedItem { ctx ->
                    ModifyTipItem(
                        modifier = Modifier.animated(ctx),
                        title = stringResource(R.string.versions_modify_unrecognized_title),
                        text = unrecognizedInstalled.joinToString("、") { "${it.loader.displayName} ${it.version}" }
                    )
                }
            }
    
            animatedItem { ctx ->
                OptiFineList(
                    modifier = Modifier.animated(ctx),
                    currentAddon = addonsVM.currentAddon,
                    addonList = addonsVM.addonList,
                    onValueChanged = { addonsVM.updateDiffs() },
                    onReload = { addonsVM.reloadOptiFine() }
                )
            }
    
            animatedItem { ctx ->
                ForgeList(
                    modifier = Modifier.animated(ctx),
                    currentAddon = addonsVM.currentAddon,
                    addonList = addonsVM.addonList,
                    onValueChanged = { addonsVM.updateDiffs() },
                    onReload = { addonsVM.reloadForge() }
                )
            }
    
            if (loaderSupports.isNeoForgeSupports) {
                animatedItem { ctx ->
                    NeoForgeList(
                        modifier = Modifier.animated(ctx),
                        currentAddon = addonsVM.currentAddon,
                        addonList = addonsVM.addonList,
                        onValueChanged = { addonsVM.updateDiffs() },
                        onReload = { addonsVM.reloadNeoForge() }
                    )
                }
            }
    
            if (loaderSupports.isFabricSupports) {
                animatedItem { ctx ->
                    FabricList(
                        modifier = Modifier.animated(ctx),
                        currentAddon = addonsVM.currentAddon,
                        addonList = addonsVM.addonList,
                        onValueChanged = { addonsVM.updateDiffs() },
                        onReload = { addonsVM.reloadFabric() }
                    )
                }
            }
    
            if (loaderSupports.isLegacyFabricSupports) {
                animatedItem { ctx ->
                    LegacyFabricList(
                        modifier = Modifier.animated(ctx),
                        currentAddon = addonsVM.currentAddon,
                        addonList = addonsVM.addonList,
                        onValueChanged = { addonsVM.updateDiffs() },
                        onReload = { addonsVM.reloadLegacyFabric() }
                    )
                }
            }
    
            if (loaderSupports.isQuiltSupports) {
                animatedItem { ctx ->
                    QuiltList(
                        modifier = Modifier.animated(ctx),
                        currentAddon = addonsVM.currentAddon,
                        addonList = addonsVM.addonList,
                        onValueChanged = { addonsVM.updateDiffs() },
                        onReload = { addonsVM.reloadQuilt() }
                    )
                }
            }
    
            animatedItem { ctx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        enabled = addonsVM.currentDiffs != null && modifyViewModel.installOperation is ModifyOperation.None,
                        onClick = {
                            val diffs = addonsVM.currentDiffs ?: return@Button
                            onModify(
                                ModifyPayload(
                                    info = GameDownloadInfo(
                                        gameVersion = targetGameVersion,
                                        customVersionName = version.getVersionName(),
                                        optifine = addonsVM.currentAddon.optifineVersion.value,
                                        forge = addonsVM.currentAddon.forgeVersion.value,
                                        neoforge = addonsVM.currentAddon.neoforgeVersion.value
                                            .takeIf { loaderSupports.isNeoForgeSupports },
                                        fabric = addonsVM.currentAddon.fabricVersion.value
                                            .takeIf { loaderSupports.isFabricSupports },
                                        legacyFabric = addonsVM.currentAddon.legacyFabricVersion.value
                                            .takeIf { loaderSupports.isLegacyFabricSupports },
                                        quilt = addonsVM.currentAddon.quiltVersion.value
                                            .takeIf { loaderSupports.isQuiltSupports }
                                    ),
                                    currentVersion = version,
                                    diffs = diffs
                                )
                            )
                        }
                    ) {
                        Text(text = stringResource(R.string.versions_modify_start))
                    }
                }
            }
        }
    }
}

/**
 * @return 从版本解析出当前已安装的全部加载器
 */
@Composable
private fun rememberInstalledLoaders(
    version: Version,
    versionInfo: VersionInfo
): List<VersionInfo.LoaderInfo> {
    val installedLoaders by produceState(emptyList(), version, versionInfo) {
        value = withContext(Dispatchers.IO) {
            buildList {
                runCatching {
                    val jsonFile = File(version.getVersionPath(), "${version.getVersionName()}.json")
                    GSON.fromJson(jsonFile.readText(), LaunchFor::class.java)
                }.onFailure { e ->
                    Logger.warning(TAG, "Failed to parse the launchFor info of the version.", e)
                }.getOrNull()?.infos?.forEach { info ->
                    if (info.name.equals("Minecraft", ignoreCase = true)) return@forEach
                    ModLoader.entries.find { it.displayName.equals(info.name, ignoreCase = true) }?.let { loader ->
                        add(VersionInfo.LoaderInfo(loader = loader, version = info.version))
                    }
                }
                versionInfo.loaderInfos.forEach { loaderInfo ->
                    if (none { it.loader == loaderInfo.loader }) {
                        add(loaderInfo)
                    }
                }
            }.distinctBy { it.loader }
        }
    }
    return installedLoaders
}

/**
 * Minecraft 版本行
 */
@Composable
private fun MCVersionRow(
    modifier: Modifier = Modifier,
    current: String,
    selected: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        onClick = onClick,
        color = cardColor(),
        contentColor = onCardColor()
    ) {
        Row(
            modifier = Modifier
                .backgroundGlass(
                    blur = LauncherSettings.backgroundBlur.state,
                    color = cardColor()
                )
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(16.dp))
            Image(
                modifier = Modifier.size(34.dp),
                painter = painterResource(R.drawable.img_minecraft),
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(all = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Minecraft",
                    style = MaterialTheme.typography.titleSmall
                )
                if (selected == current) {
                    Text(
                        text = current,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    TextTransition(
                        from = current,
                        to = selected
                    )
                }
            }
            Icon(
                modifier = Modifier.size(34.dp),
                painter = painterResource(R.drawable.ic_arrow_right_rounded),
                contentDescription = stringResource(R.string.versions_modify_select_mc)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
    }
}

/**
 * 修改版本的提醒条目
 */
@Composable
private fun ModifyTipItem(
    title: String,
    text: String,
    modifier: Modifier = Modifier
) {
    val color = influencedByBackgroundColor(
        color = MaterialTheme.colorScheme.secondaryContainer,
        enabled = true
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = color,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier
                .backgroundGlass(LauncherSettings.backgroundBlur.state, color)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                modifier = Modifier.size(20.dp),
                painter = painterResource(R.drawable.ic_info_outlined),
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}