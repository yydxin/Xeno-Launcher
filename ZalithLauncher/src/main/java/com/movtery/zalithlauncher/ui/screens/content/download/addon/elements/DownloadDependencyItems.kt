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

package com.movtery.zalithlauncher.ui.screens.content.download.addon.elements

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.ui.glass.GlassSurface as Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.download.addon.platform.Platform
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformClasses
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformDisplayLabel
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformProject
import com.movtery.zalithlauncher.game.download.addon.platform.cacheKey
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.components.marquee
import com.movtery.zalithlauncher.ui.theme.itemColor
import com.movtery.zalithlauncher.ui.theme.onItemColor
import com.movtery.zalithlauncher.utils.formatNumberByLocale

internal fun LazyListScope.dependencyLayout(
    list: List<DependencyEntry>,
    titleRes: Int,
    defaultClasses: PlatformClasses,
    selectedKeys: List<String>,
    onSelectedChange: (String, Boolean) -> Unit,
    installedProjects: Map<Platform, Set<String>>,
    onDependencyClicked: (Platform, String, PlatformClasses) -> Unit
) {
    if (list.isEmpty()) return

    item {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.labelLarge
        )
    }
    //前置项目列表
    items(list) { entry ->
        val dependency = entry.dependency
        val project = entry.project
        if (project == null) {
            //依赖项目信息获取失败，展示占位项且不可选
            AddonUnavailableDependencyItem(
                modifier = Modifier.fillMaxWidth(),
                title = dependency.projectId ?: dependency.versionId.orEmpty(),
                statusRes = if (entry.notFound) {
                    R.string.download_addon_id_not_found
                } else {
                    R.string.download_addon_dependency_project_unavailable
                }
            )
            return@items
        }

        val key = dependency.cacheKey()
        val dependencyClasses = project.platformClasses(defaultClasses)
        AddonVersionDependencyItem(
            modifier = Modifier.fillMaxWidth(),
            project = project,
            defaultClasses = defaultClasses,
            checked = selectedKeys.contains(key),
            onCheckedChange = { onSelectedChange(key, it) },
            installed = dependencyClasses == PlatformClasses.MOD &&
                    installedProjects[dependency.platform]?.contains(project.platformId()) == true,
            onClick = {
                onDependencyClicked(dependency.platform, project.platformId(), dependencyClasses)
            }
        )
    }
}

/**
 * 依赖项目信息获取失败时的占位项
 */
@Composable
private fun AddonUnavailableDependencyItem(
    modifier: Modifier = Modifier,
    title: String,
    @StringRes statusRes: Int,
    shape: Shape = MaterialTheme.shapes.large,
    color: Color = itemColor(false),
    contentColor: Color = onItemColor(),
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = color,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(all = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AddonIcon(
                    modifier = Modifier.clip(shape = RoundedCornerShape(10.dp)),
                    size = 48.dp,
                    iconUrl = null
                )
                Text(
                    modifier = Modifier.weight(1f),
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    modifier = Modifier.height(28.dp),
                    checked = false,
                    onCheckedChange = null
                )
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(statusRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AddonVersionDependencyItem(
    modifier: Modifier = Modifier,
    project: PlatformProject,
    defaultClasses: PlatformClasses,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    installed: Boolean,
    onClick: () -> Unit = {},
    shape: Shape = MaterialTheme.shapes.large,
    color: Color = itemColor(false),
    contentColor: Color = onItemColor(),
) {
    val context = LocalContext.current

    //项目基本信息
    val platform = remember { project.platform() }
    val title = remember { project.platformTitle() }
    val summary = remember { project.platformSummary() }
    val iconUrl = remember { project.platformIconUrl() }
    val authors = remember { project.platformAuthors() }
    val downloads = remember { project.platformDownloadCount() }
    val followsCount = remember { project.platformFollows() }
    val modLoaders = remember { project.platformModLoaders() }
    val classes = remember { project.platformClasses(defaultClasses) }

    Surface(
        modifier = modifier,
        onClick = onClick,
        shape = shape,
        color = color,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .padding(all = 8.dp)
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxHeight()
            ) {
                AddonIcon(
                    modifier = Modifier.clip(shape = RoundedCornerShape(10.dp)),
                    size = 48.dp,
                    iconUrl = iconUrl
                )
                Spacer(modifier = Modifier.weight(1f))
                Checkbox(
                    modifier = Modifier.height(24.dp),
                    checked = checked,
                    onCheckedChange = onCheckedChange
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ProjectTitleHead(
                    platform = platform,
                    title = title,
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .alpha(0.7f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 作者
                        authors?.let {
                            Row(
                                modifier = Modifier.weight(1f, fill = false),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    modifier = Modifier.size(14.dp),
                                    painter = painterResource(R.drawable.ic_person_filled),
                                    contentDescription = null
                                )
                                MarqueeText(
                                    text = it.joinToString(", "),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }

                        // 下载量
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                modifier = Modifier.size(14.dp),
                                painter = painterResource(R.drawable.ic_download_2_filled),
                                contentDescription = null
                            )
                            Text(
                                text = formatNumberByLocale(context, downloads),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        // 收藏数量（Modrinth）
                        followsCount?.let {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    modifier = Modifier.size(14.dp),
                                    painter = painterResource(R.drawable.ic_star_filled),
                                    contentDescription = null
                                )
                                Text(
                                    text = formatNumberByLocale(context, it),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    //描述
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                //加载器标签与已安装标注
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AddonDependencyTags(
                        modifier = Modifier.weight(1f),
                        modLoaders = modLoaders
                    )

                    ClassesIdentifier(classes)

                    if (installed) {
                        InstalledModBadge()
                    }
                }
            }
        }
    }
}

/**
 * 依赖项目支持的模组加载器标签
 */
@Composable
private fun AddonDependencyTags(
    modifier: Modifier = Modifier,
    modLoaders: List<PlatformDisplayLabel>?
) {
    Row(
        modifier = modifier
            .alpha(0.7f)
            .marquee(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        modLoaders?.forEach { modLoader ->
            Text(
                text = modLoader.getDisplayName(),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
