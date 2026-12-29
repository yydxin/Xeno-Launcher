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

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.movtery.zalithlauncher.ui.glass.GlassCheckbox as Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.movtery.zalithlauncher.ui.glass.GlassIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.ui.glass.GlassRichTooltip as RichTooltip
import com.movtery.zalithlauncher.ui.glass.GlassSurface as Surface
import androidx.compose.material3.Text
import androidx.compose.material3.nonInteractiveScrollbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.game.download.addon.platform.Platform
import com.movtery.zalithlauncher.game.download.addon.utils.getMcmodTitle
import com.movtery.zalithlauncher.game.version.mod.LocalMod
import com.movtery.zalithlauncher.game.version.mod.RemoteMod
import com.movtery.zalithlauncher.game.version.mod.isDisabled
import com.movtery.zalithlauncher.game.version.mod.isEnabled
import com.movtery.zalithlauncher.ui.components.LittleTextLabel
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.components.ScalingLabel
import com.movtery.zalithlauncher.ui.components.TooltipIconButton
import com.movtery.zalithlauncher.ui.components.marquee
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.AddonIcon
import com.movtery.zalithlauncher.ui.screens.content.elements.ModLoaderIcon
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.ByteArrayIcon
import com.movtery.zalithlauncher.ui.theme.itemColor
import com.movtery.zalithlauncher.ui.theme.onItemColor
import com.movtery.zalithlauncher.utils.animation.getAnimateTween
import com.movtery.zalithlauncher.utils.file.formatFileSize
import com.movtery.zalithlauncher.utils.string.isNotEmptyOrBlank
import java.util.*

@Composable
internal fun ModsList(
    modifier: Modifier = Modifier,
    hasModLoader: Boolean,
    modsList: List<RemoteMod>?,
    selectedMods: Set<RemoteMod>,
    onToggleSelect: (RemoteMod) -> Unit,
    onLoad: (RemoteMod) -> Unit,
    onForceRefresh: (RemoteMod) -> Unit,
    onEnable: (RemoteMod) -> Unit,
    onDisable: (RemoteMod) -> Unit,
    onSwapMoreInfo: (id: String, Platform) -> Unit,
    onSwapModifyVersion: () -> Unit,
    onDelete: (RemoteMod) -> Unit
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val scrollState = rememberLazyListState()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nonInteractiveScrollbar(
                    state = scrollState.scrollIndicatorState!!,
                    orientation = Orientation.Vertical,
                ),
            contentPadding = PaddingValues(all = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            state = scrollState,
        ) {
            if (!hasModLoader) {
                item(key = "warning_no_modloader") {
                    WarningItem(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onSwapModifyVersion,
                    ) {
                        Text(
                            text = stringResource(R.string.mods_manage_no_loader),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }

            val list = modsList ?: emptyList()
            items(
                items = list,
                key = { it.key }
            ) { mod ->
                ModItemLayout(
                    modifier = Modifier.fillMaxWidth(),
                    mod = mod,
                    onLoad = {
                        onLoad(mod)
                    },
                    onForceRefresh = {
                        onForceRefresh(mod)
                    },
                    onClick = {
                        onToggleSelect(mod)
                    },
                    onEnable = {
                        onEnable(mod)
                    },
                    onDisable = {
                        onDisable(mod)
                    },
                    onSwapMoreInfo = onSwapMoreInfo,
                    onDelete = {
                        onDelete(mod)
                    },
                    selected = selectedMods.contains(mod)
                )
            }
        }

        //一些重要的标签
        if (modsList == null) {
            //如果为null，则代表本身就没有模组可以展示
            ScalingLabel(
                text = stringResource(R.string.mods_manage_no_mods)
            )
        } else if (modsList.isEmpty()) {
            //如果列表是空的，则是由搜索导致的
            //展示“无匹配项”文本
            ScalingLabel(
                text = stringResource(R.string.generic_no_matching_items)
            )
        }
    }
}

@Composable
private fun ModItemLayout(
    modifier: Modifier = Modifier,
    mod: RemoteMod,
    onLoad: () -> Unit = {},
    onForceRefresh: () -> Unit = {},
    onClick: () -> Unit = {},
    onEnable: () -> Unit,
    onDisable: () -> Unit,
    onSwapMoreInfo: (id: String, Platform) -> Unit,
    onDelete: () -> Unit,
    selected: Boolean,
    itemColor: Color = itemColor(),
    itemContentColor: Color = onItemColor(),
    borderColor: Color = MaterialTheme.colorScheme.primary,
    shape: Shape = MaterialTheme.shapes.large,
) {
    val borderWidth by animateDpAsState(
        if (selected) 2.dp
        else (-1).dp
    )

    val scale = remember { Animatable(initialValue = 0.95f) }
    LaunchedEffect(Unit) {
        scale.animateTo(targetValue = 1f, animationSpec = getAnimateTween())
    }
    val context = LocalContext.current

    val projectInfo = mod.projectInfo

    LaunchedEffect(mod) {
        //尝试加载该模组文件在平台上所属的项目
        onLoad()
    }

    Surface(
        modifier = modifier
            .graphicsLayer(scaleY = scale.value, scaleX = scale.value)
            .border(
                width = borderWidth,
                color = borderColor,
                shape = shape
            ),
        onClick = onClick,
        shape = shape,
        color = itemColor,
        contentColor = itemContentColor,
    ) {
        Row(
            modifier = Modifier.padding(all = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            //模组的封面图标
            ModIcon(
                modifier = Modifier.clip(shape = RoundedCornerShape(10.dp)),
                mod = mod,
                iconSize = 48.dp
            )

            val isDisabled = mod.localMod.file.isDisabled()

            val titleDecoration = if (isDisabled) {
                TextDecoration.LineThrough
            } else {
                null
            }
            val titleStyle = if (isDisabled) {
                FontStyle.Italic
            } else {
                null
            }
            val titleAlpha = if (isDisabled) 0.8f else 1f

            //模组简要信息
            Crossfade(
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .weight(1f),
                //在本地是否为未知文件
                targetState = mod.localMod.notMod && projectInfo == null,
                label = "ModItemInfoCrossfade"
            ) { isUnknown ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val localMod = mod.localMod
                    when {
                        isUnknown -> {
                            //非模组，只展示文件名称
                            MarqueeText(
                                modifier = Modifier.alpha(titleAlpha),
                                text = localMod.file.name,
                                style = MaterialTheme.typography.titleSmall,
                                textDecoration = titleDecoration,
                                fontStyle = titleStyle,
                            )

                            if (localMod.loader != ModLoader.UNKNOWN) {
                                LittleTextLabel(
                                    text = localMod.loader.displayName,
                                    shape = MaterialTheme.shapes.small
                                )
                            }
                        }
                        else -> {
                            Row(
                                modifier = Modifier.height(IntrinsicSize.Max),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val displayTitle = if (projectInfo != null) {
                                    val title = projectInfo.title
                                    mod.mcMod?.getMcmodTitle(title, context) ?: title
                                } else {
                                    localMod.name
                                }
                                MarqueeText(
                                    modifier = Modifier
                                        .alpha(titleAlpha)
                                        .weight(1f, fill = false)
                                        .animateContentSize(),
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    textDecoration = titleDecoration,
                                    fontStyle = titleStyle,
                                )

                                Row(
                                    modifier = Modifier
                                        .padding(start = 8.dp)
                                        .marquee()
                                        .animateContentSize(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val remoteLoaders = mod.remoteFile?.loaders
                                    if (!remoteLoaders.isNullOrEmpty()) {
                                        remoteLoaders.forEach { loader ->
                                            LittleTextLabel(
                                                text = loader.getDisplayName(),
                                                shape = MaterialTheme.shapes.small
                                            )
                                        }
                                    } else if (localMod.loader != ModLoader.UNKNOWN) {
                                        LittleTextLabel(
                                            text = localMod.loader.displayName,
                                            shape = MaterialTheme.shapes.small
                                        )
                                    }
                                }
                            }

                            MarqueeText(
                                modifier = Modifier.alpha(0.7f),
                                text = stringResource(R.string.generic_file_name, localMod.file.name),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.align(Alignment.CenterVertically),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (mod.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(18.dp)
                            .alpha(0.7f),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                } else if (mod.isLoaded) {
                    IconButton(
                        modifier = Modifier.size(38.dp),
                        onClick = onForceRefresh
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = stringResource(R.string.generic_refresh)
                        )
                    }
                }

                //启用/禁用
                Checkbox(
                    checked = mod.localMod.file.isEnabled(),
                    onCheckedChange = { checked ->
                        if (checked) onEnable()
                        else onDisable()
                    }
                )

                //详细信息展示
                if (projectInfo == null) {
                    if (!mod.localMod.notMod) {
                        LocalModInfoTooltip(mod.localMod)
                    }
                } else {
                    IconButton(
                        modifier = Modifier.size(38.dp),
                        onClick = {
                            onSwapMoreInfo(projectInfo.id, projectInfo.platform)
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_info_outlined),
                            contentDescription = stringResource(R.string.mods_manage_info)
                        )
                    }
                }

                IconButton(
                    modifier = Modifier.size(38.dp),
                    onClick = onDelete
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete_outlined),
                        contentDescription = stringResource(R.string.generic_delete)
                    )
                }
            }
        }
    }
}

@Composable
private fun ModIcon(
    modifier: Modifier = Modifier,
    mod: RemoteMod,
    iconSize: Dp,
) {
    Box(modifier = modifier) {
        val colorMatrix = remember(mod, mod.localMod.file) { ColorMatrix() }
        colorMatrix.setToSaturation(
            if (mod.localMod.file.isDisabled()) 0f
            else 1f
        )

        val projectInfo = mod.projectInfo
        if (projectInfo == null) {
            if (mod.localMod.icon == null) {
                ModLoaderIcon(
                    modifier = Modifier.size(iconSize),
                    modloader = mod.localMod.loader,
                    defaultIcon = R.drawable.ic_unknown_pack,
                    colorFilter = ColorFilter.colorMatrix(colorMatrix),

                )
            } else {
                ByteArrayIcon(
                    modifier = Modifier.size(iconSize),
                    triggerRefresh = mod,
                    icon = mod.localMod.icon,
                    colorFilter = ColorFilter.colorMatrix(colorMatrix),
                )
            }
        } else {
            AddonIcon(
                iconUrl = projectInfo.iconUrl,
                size = iconSize,
                colorFilter = ColorFilter.colorMatrix(colorMatrix)
            )
        }
    }
}

/**
 * 在模组列表中穿插的警告文本项
 */
@Composable
private fun WarningItem(
    modifier: Modifier = Modifier,
    itemColor: Color = itemColor(),
    itemContentColor: Color = onItemColor(),
    shape: Shape = MaterialTheme.shapes.large,
    onClick: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = remember { Animatable(initialValue = 0.95f) }
    LaunchedEffect(Unit) {
        scale.animateTo(targetValue = 1f, animationSpec = getAnimateTween())
    }

    Surface(
        modifier = modifier.graphicsLayer(scaleY = scale.value, scaleX = scale.value),
        onClick = onClick,
        shape = shape,
        color = itemColor,
        contentColor = itemContentColor,
    ) {
        Row(
            modifier = Modifier.padding(all = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(all = 8.dp),
                    painter = painterResource(R.drawable.ic_warning_filled),
                    contentDescription = stringResource(R.string.generic_warning),
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                content = content
            )

            Icon(
                modifier = Modifier.size(34.dp),
                painter = painterResource(R.drawable.ic_arrow_right_rounded),
                contentDescription = stringResource(R.string.versions_modify_select_mc)
            )
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun LocalModInfoTooltip(
    mod: LocalMod
) {
    TooltipIconButton(
        modifier = Modifier.size(38.dp),
        tooltip = {
            RichTooltip(
                modifier = Modifier.padding(all = 3.dp),
                title = { Text(text = stringResource(R.string.mods_manage_info)) },
                shadowElevation = 3.dp
            ) {
                Column {
                    //文件大小
                    Text(text = stringResource(R.string.generic_file_size, formatFileSize(mod.fileSize)))
                    //模组版本
                    mod.version?.let { version ->
                        Text(text = stringResource(R.string.mods_manage_version, version))
                    }
                    //作者
                    Row {
                        Text(text = stringResource(R.string.mods_manage_authors))
                        FlowRow(
                            modifier = Modifier.weight(1f, fill = false),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            mod.authors.forEach { author ->
                                Text(text = author)
                            }
                        }
                    }
                    //模组描述
                    mod.description?.takeIf { it.isNotEmptyOrBlank() }?.let { description ->
                        Row {
                            Text(text = stringResource(R.string.mods_manage_description))
                            Text(
                                modifier = Modifier.weight(1f, fill = false),
                                text = description
                            )
                        }
                    }
                }
            }
        }
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_info_outlined),
            contentDescription = stringResource(R.string.mods_manage_info)
        )
    }
}

