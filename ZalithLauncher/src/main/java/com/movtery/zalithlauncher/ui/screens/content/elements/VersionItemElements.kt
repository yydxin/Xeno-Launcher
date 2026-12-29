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

package com.movtery.zalithlauncher.ui.screens.content.elements


import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.movtery.zalithlauncher.ui.glass.GlassDropdownMenu as DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import com.movtery.zalithlauncher.ui.glass.GlassIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.ui.glass.GlassRadioButton as RadioButton
import com.movtery.zalithlauncher.ui.glass.GlassSurface as Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.DefaultAlpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.versioninfo.MinecraftVersion
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.components.LittleTextLabel
import com.movtery.zalithlauncher.ui.components.LocalImage
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.components.rememberLocalImageModel
import com.movtery.zalithlauncher.ui.screens.content.home.version.VersionCardDir
import com.movtery.zalithlauncher.ui.screens.content.home.version.VersionCardManager
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onCardColor
import com.movtery.zalithlauncher.utils.animation.getAnimateTween
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.string.getMessageOrToString
import com.movtery.zalithlauncher.viewmodel.ErrorViewModel
import kotlinx.coroutines.flow.map

private const val TAG = "VersionsManageElements"

@Composable
fun VersionItemLayout(
    version: Version,
    selected: Boolean,
    submitError: (ErrorViewModel.ThrowableMessage) -> Unit,
    modifier: Modifier = Modifier,
    influencedByBackground: Boolean = true,
    color: Color = cardColor(influencedByBackground),
    contentColor: Color = onCardColor(),
    blur: Int = LauncherSettings.backgroundBlur.state,
    onSelected: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onRenameClick: () -> Unit = {},
    onCopyClick: () -> Unit = {},
    onExportClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    onPinned: () -> Unit = {}
) {
    val scale = remember { Animatable(initialValue = 0.95f) }
    LaunchedEffect(Unit) {
        scale.animateTo(targetValue = 1f, animationSpec = getAnimateTween())
    }
    Surface(
        modifier = modifier.graphicsLayer(scaleY = scale.value, scaleX = scale.value),
        color = color,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.large,
        onClick = {
            if (selected) return@Surface
            onSelected()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape = MaterialTheme.shapes.large)
                .backgroundGlass(blur, color, influencedByBackground)
                .padding(all = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = {
                    if (selected) return@RadioButton
                    onSelected()
                }
            )
            CommonVersionInfoLayout(
                modifier = Modifier.weight(1f),
                version = version
            )

            IconButton(
                onClick = {
                    val currentValue = version.pinnedState
                    runCatching {
                        version.setPinnedAndSave(!currentValue)
                    }.onFailure { e ->
                        Logger.error(TAG, "Failed to save version config!", e)
                        submitError(
                            ErrorViewModel.ThrowableMessage(
                                title = androidText(R.string.versions_config_failed_to_save),
                                message = androidText(e.getMessageOrToString())
                            )
                        )
                    }.onSuccess {
                        onPinned()
                    }
                },
                enabled = version.isValid()
            ) {
                Crossfade(
                    targetState = version.pinnedState
                ) { pinned ->
                    val icon = if (pinned) {
                        painterResource(R.drawable.ic_pinned_filled)
                    } else {
                        painterResource(R.drawable.ic_pinned_outlined)
                    }
                    Icon(
                        modifier = Modifier.rotate(45.0f),
                        painter = icon,
                        contentDescription = stringResource(R.string.versions_manage_pin)
                    )
                }
            }

            IconButton(
                onClick = onSettingsClick,
                enabled = version.isValid()
            ) {
                Icon(
                    modifier = Modifier.size(24.dp),
                    painter = painterResource(R.drawable.ic_settings_filled),
                    contentDescription = stringResource(R.string.versions_manage_settings)
                )
            }

            Row {
                var menuExpanded by remember { mutableStateOf(false) }

                IconButton(onClick = { menuExpanded = !menuExpanded }) {
                    Icon(
                        modifier = Modifier.size(24.dp),
                        painter = painterResource(R.drawable.ic_more_horiz),
                        contentDescription = stringResource(R.string.generic_more)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    shape = MaterialTheme.shapes.large,
                    shadowElevation = 3.dp,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.generic_rename)) },
                        leadingIcon = {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                painter = painterResource(R.drawable.ic_edit_filled),
                                contentDescription = stringResource(R.string.generic_rename)
                            )
                        },
                        onClick = {
                            onRenameClick()
                            menuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.generic_copy)) },
                        leadingIcon = {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                painter = painterResource(R.drawable.ic_file_copy_filled),
                                contentDescription = stringResource(R.string.generic_copy)
                            )
                        },
                        onClick = {
                            onCopyClick()
                            menuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.versions_export)) },
                        leadingIcon = {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                painter = painterResource(R.drawable.ic_folder_zip_filled),
                                contentDescription = stringResource(R.string.versions_export)
                            )
                        },
                        onClick = {
                            onExportClick()
                            menuExpanded = false
                        }
                    )
                    //添加卡片到主界面
                    val cardExists by remember(version) {
                        VersionCardManager.cards.map { states ->
                            states.any {
                                it.record.versionName == version.getVersionName() &&
                                        it.record.dir == VersionCardDir.fromGameHome(version.getGameHome())
                            }
                        }
                    }.collectAsStateWithLifecycle(
                        VersionCardManager.hasCard(version.getVersionName(), version.getGameHome())
                    )
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.home_add_version_card)) },
                        leadingIcon = {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                painter = painterResource(R.drawable.ic_add_box_filled),
                                contentDescription = stringResource(R.string.home_add_version_card)
                            )
                        },
                        enabled = version.isValid() && !cardExists,
                        onClick = {
                            VersionCardManager.addCard(version)
                            menuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.generic_delete)) },
                        leadingIcon = {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                painter = painterResource(R.drawable.ic_delete_filled),
                                contentDescription = stringResource(R.string.generic_delete)
                            )
                        },
                        onClick = {
                            onDeleteClick()
                            menuExpanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun CommonVersionInfoLayout(
    version: Version,
    modifier: Modifier = Modifier,
    iconSize: Dp = 34.dp,
    horizontalSpacer: Dp = 16.dp,
    appendContent: (@Composable () -> Unit)? = null,
) {
    val isValid = remember(version) { version.isValid() }
    val versionName = remember(version) { version.getVersionName() }
    val isSummaryValid = remember(version) { version.isSummaryValid() }
    val versionInfo = remember(version) { version.getVersionInfo() }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacer)
    ) {
        VersionIconImage(
            modifier = Modifier.size(iconSize),
            version = version
        )
        Column(
            modifier = Modifier.weight(1f)
        ) {
            //版本名称
            MarqueeText(
                text = versionName,
                style = MaterialTheme.typography.labelLarge
            )
            //版本描述
            if (isValid && isSummaryValid) {
                val versionSummary = remember(version) {
                    version.getVersionSummary()
                }

                MarqueeText(
                    text = versionSummary,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            //版本详细信息
            FlowRow(
                modifier = Modifier.alpha(0.7f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isValid) {
                    LittleTextLabel(
                        text = stringResource(R.string.versions_manage_invalid),
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        textStyle = MaterialTheme.typography.labelSmall
                    )
                } else {
                    versionInfo?.let { versionInfo ->
                        Text(
                            text = versionInfo.minecraftVersion,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        versionInfo.loaderInfos.forEach { loaderInfo ->
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = loaderInfo.loader.displayName,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = loaderInfo.version,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }

            appendContent?.invoke()
        }
    }
}

@Composable
fun VersionIconImage(
    version: Version?,
    modifier: Modifier = Modifier
) {
    val defaultIconRes = remember(version) {
        version?.getVersionInfo()?.let { info ->
            when (val loader = info.primaryLoader?.loader) {
                null -> getGameVersionIconRes(info.type)
                ModLoader.OPTIFINE -> R.drawable.img_loader_optifine
                else -> getLoaderIconRes(loader)
            }
        } ?: R.drawable.img_minecraft
    }

    val iconFile = remember(version) { version?.getVersionIconFile() }
    val iconModel = rememberLocalImageModel(iconFile)

    LocalImage(
        model = iconModel,
        modifier = modifier,
        fallback = painterResource(defaultIconRes),
        contentScale = ContentScale.Fit
    )
}

/**
 * 模组加载器图标展示组件，包装 [Image]
 */
@Composable
fun ModLoaderIcon(
    modloader: ModLoader,
    @DrawableRes
    defaultIcon: Int,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Fit,
    alpha: Float = DefaultAlpha,
    colorFilter: ColorFilter? = null,
) {
    val icon = getLoaderIconRes(modloader, defaultIcon)
    Image(
        modifier = modifier,
        painter = painterResource(icon),
        contentDescription = null,
        alignment = alignment,
        contentScale = contentScale,
        alpha = alpha,
        colorFilter = colorFilter,
    )
}

private fun getLoaderIconRes(
    loader: ModLoader?,
    @DrawableRes
    defaultIcon: Int = R.drawable.img_minecraft,
): Int {
    return when (loader) {
        ModLoader.FABRIC,
        ModLoader.BABRIC -> R.drawable.img_loader_fabric
        ModLoader.LEGACY_FABRIC -> R.drawable.img_loader_legacy_fabric

        ModLoader.FORGE -> R.drawable.img_anvil
        ModLoader.QUILT -> R.drawable.img_loader_quilt
        ModLoader.NEOFORGE -> R.drawable.img_loader_neoforge
        ModLoader.OPTIFINE -> R.drawable.img_loader_optifine
        ModLoader.LITE_LOADER -> R.drawable.img_chicken_old
        else -> defaultIcon
    }
}

@DrawableRes
fun getGameVersionIconRes(type: MinecraftVersion.Type): Int {
    return when (type) {
        MinecraftVersion.Type.Snapshot -> R.drawable.img_command_block
        MinecraftVersion.Type.OldBeta -> R.drawable.img_old_cobblestone
        MinecraftVersion.Type.OldAlpha -> R.drawable.img_old_grass_block
        MinecraftVersion.Type.AprilFools -> R.drawable.img_diamond_block
        else -> R.drawable.img_minecraft
    }
}