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

package com.movtery.zalithlauncher.ui.screens.content.settings


import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.movtery.zalithlauncher.ui.glass.GlassIconButton as IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.ui.glass.GlassRadioButton as RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.movtery.layer_controller.observable.ObservableTranslatableString
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.control.ControlData
import com.movtery.zalithlauncher.game.control.ControlManager
import com.movtery.zalithlauncher.setting.ControlSettings
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.components.CardTitleLayout
import com.movtery.zalithlauncher.ui.components.EdgeDirection
import com.movtery.zalithlauncher.ui.components.IconTextButton
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.components.ScalingActionButton
import com.movtery.zalithlauncher.ui.components.ScalingLabel
import com.movtery.zalithlauncher.ui.components.fadeEdge
import com.movtery.zalithlauncher.ui.screens.content.elements.ImportMultipleFileButton
import com.movtery.zalithlauncher.ui.screens.main.control_editor.orUnspecified
import com.movtery.zalithlauncher.ui.theme.itemColor
import com.movtery.zalithlauncher.ui.theme.onItemColor
import com.movtery.zalithlauncher.utils.animation.getAnimateTween
import com.movtery.zalithlauncher.utils.string.isEmptyOrBlank
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import java.util.Locale

/**
 * 左侧：控制布局展示列表
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ControlLayoutList(
    modifier: Modifier = Modifier,
    dataList: List<ControlData>,
    locale: Locale,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onCreate: () -> Unit,
    onCopy: (ControlData) -> Unit,
    onDelete: (ControlData) -> Unit,
    eventViewModel: EventViewModel,
) {
    BackgroundCard(
        modifier = modifier.fillMaxHeight(),
        shape = MaterialTheme.shapes.extraLarge
    ) {
        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                LoadingIndicator()
            }
        } else {
            ControlListHeader(
                modifier = Modifier.fillMaxWidth(),
                onRefresh = onRefresh,
                onCreate = onCreate,
                eventViewModel = eventViewModel,
            )

            if (dataList.isNotEmpty()) {
                val scrollState = rememberLazyListState()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .nonInteractiveScrollbar(
                            state = scrollState.scrollIndicatorState!!,
                            orientation = Orientation.Vertical,
                        ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    state = scrollState,
                ) {
                    items(dataList) { data ->
                        ControlLayoutItem(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            data = data,
                            locale = locale,
                            selected = data.file.name == ControlSettings.controlLayout.state,
                            onSelected = { ControlManager.selectControl(data) },
                            onCopy = { onCopy(data) },
                            onDelete = { onDelete(data) }
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ScalingLabel(text = stringResource(R.string.control_manage_list_empty))
                }
            }
        }
    }
}

/**
 * 左侧：控制布局列表顶部操作栏
 */
@Composable
private fun ControlListHeader(
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit,
    onCreate: () -> Unit,
    eventViewModel: EventViewModel,
) {
    CardTitleLayout {
        val scrollState = rememberScrollState()

        Row(
            modifier = Modifier
                .fadeEdge(
                    state = scrollState,
                    length = 32.dp,
                    direction = EdgeDirection.Horizontal
                )
                .then(
                    modifier
                        .horizontalScroll(state = scrollState)
                        .padding(all = 8.dp)
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconTextButton(
                onClick = onRefresh,
                painter = painterResource(R.drawable.ic_refresh),
                contentDescription = stringResource(R.string.generic_refresh),
                text = stringResource(R.string.generic_refresh),
            )
            ImportMultipleFileButton(
                extension = "json",
                progressUris = { uris ->
                    eventViewModel.sendEvent(EventViewModel.Event.ImportControls(uris))
                }
            )
            IconTextButton(
                onClick = onCreate,
                painter = painterResource(R.drawable.ic_add_box_outlined),
                contentDescription = stringResource(R.string.control_manage_create_new),
                text = stringResource(R.string.control_manage_create_new),
            )
        }
    }
}

/**
 * 控制布局单项外观
 */
@Composable
private fun ControlLayoutItem(
    modifier: Modifier = Modifier,
    data: ControlData,
    locale: Locale,
    selected: Boolean,
    onSelected: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    color: Color = itemColor(),
    contentColor: Color = onItemColor(),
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
                .padding(all = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                enabled = data.isSupport,
                onClick = {
                    if (selected) return@RadioButton
                    onSelected()
                }
            )
            Column(
                modifier = Modifier.weight(1f)
            ) {
                val info = data.controlLayout.info
                Row(
                    modifier = modifier.height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MarqueeText(
                        modifier = Modifier.weight(1f, fill = false),
                        text = if (data.isSupport) {
                            info.name.translate(locale).orUnspecified()
                        } else {
                            data.file.name
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (data.isSupport) {
                    if (!info.versionName.isEmptyOrBlank()) {
                        MarqueeText(
                            text = info.versionName,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    MarqueeText(
                        text = stringResource(R.string.control_manage_info_unsupport),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            //复制
            IconButton(
                onClick = onCopy
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_copy_all_outlined),
                    contentDescription = stringResource(R.string.generic_copy)
                )
            }
            //删除
            IconButton(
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

/**
 * 右侧：控制布局详细信息
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ControlLayoutInfo(
    modifier: Modifier = Modifier,
    isLoading: Boolean,
    data: ControlData? = null,
    locale: Locale,
    onShareLayout: (ControlData) -> Unit,
    onEditLayout: (ControlData) -> Unit,
    onEditText: (ControlData, ObservableTranslatableString, type: EditTextType) -> Unit,
    onEditDescription: (ControlData) -> Unit,
    onEditVersion: (ControlData) -> Unit
) {
    BackgroundCard(
        modifier = modifier.fillMaxHeight(),
        shape = MaterialTheme.shapes.extraLarge
    ) {
        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                LoadingIndicator()
            }
        } else if (data == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                ScalingLabel(text = stringResource(R.string.control_manage_info_empty))
            }
        } else if (!data.isSupport) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                ScalingLabel(text = stringResource(R.string.control_manage_info_unsupport))
            }
        } else {
            val info = data.controlLayout.info
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(all = 12.dp)
            ) {
                item {
                    ControlInfoItem(
                        modifier = Modifier.fillMaxWidth(),
                        title = stringResource(R.string.control_manage_create_new_name),
                        value = info.name.translate(locale).orUnspecified(),
                        onEdit = {
                            onEditText(data, info.name, EditTextType.NAME)
                        }
                    )
                }

                item {
                    ControlInfoItem(
                        modifier = Modifier.fillMaxWidth(),
                        title = stringResource(R.string.control_manage_create_new_author),
                        value = info.author.translate(locale).orUnspecified(),
                        onEdit = {
                            onEditText(data, info.author, EditTextType.AUTHOR)
                        }
                    )
                }

                item {
                    ControlInfoItem(
                        modifier = Modifier.fillMaxWidth(),
                        title = stringResource(R.string.control_manage_create_new_version_name),
                        value = info.versionName.orUnspecified(),
                        onEdit = {
                            onEditVersion(data)
                        }
                    )
                }

                val description = info.description.translate(locale)
                if (description.isEmptyOrBlank()) {
                    item {
                        ControlInfoItem(
                            modifier = Modifier.fillMaxWidth(),
                            title = stringResource(R.string.control_manage_info_description),
                            value = stringResource(R.string.control_manage_info_description_empty),
                            onEdit = {
                                onEditDescription(data)
                            }
                        )
                    }
                } else {
                    item {
                        Spacer(Modifier.height(4.dp))
                        ControlInfoItem(
                            modifier = Modifier.fillMaxWidth(),
                            onEdit = {
                                onEditDescription(data)
                            }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.control_manage_info_description),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                HorizontalDivider(
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ScalingActionButton(
                    modifier = Modifier
                        .weight(1f, fill = false),
                    onClick = { onShareLayout(data) }
                ) {
                    MarqueeText(
                        text = stringResource(R.string.generic_share)
                    )
                }

                ScalingActionButton(
                    modifier = Modifier
                        .weight(1f, fill = false),
                    onClick = { onEditLayout(data) }
                ) {
                    MarqueeText(
                        text = stringResource(R.string.control_manage_info_edit)
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlInfoItem(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    onEdit: () -> Unit,
    color: Color = itemColor(),
    contentColor: Color = onItemColor(),
) {
    ControlInfoItem(
        modifier = modifier,
        onEdit = onEdit,
        color = color,
        contentColor = contentColor,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium
        )
        MarqueeText(
            modifier = Modifier.weight(1f),
            text = value,
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun ControlInfoItem(
    modifier: Modifier = Modifier,
    onEdit: () -> Unit,
    color: Color = itemColor(),
    contentColor: Color = onItemColor(),
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        color = color,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.large,
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape = MaterialTheme.shapes.large)
                .padding(all = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}
