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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.movtery.zalithlauncher.ui.glass.GlassCheckbox as Checkbox
import com.movtery.zalithlauncher.ui.glass.GlassDropdownMenu as DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import com.movtery.zalithlauncher.ui.glass.GlassIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.ui.glass.GlassSurface as Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.filemanager.config.FmConfig
import com.movtery.zalithlauncher.filemanager.ui.components.FmCardPosition
import com.movtery.zalithlauncher.filemanager.ui.components.FmIcons
import com.movtery.zalithlauncher.filemanager.ui.components.fmSwipeTrigger
import com.movtery.zalithlauncher.filemanager.ui.components.rememberFmCardShape
import com.movtery.zalithlauncher.filemanager.ui.components.rememberFmSwipeTriggerState
import com.movtery.zalithlauncher.filemanager.ui.theme.fmCardColor
import com.movtery.zalithlauncher.filemanager.ui.theme.fmSecondaryTextColor
import com.movtery.zalithlauncher.filemanager.ui.theme.fmSelectionColor
import com.movtery.zalithlauncher.filemanager.viewmodel.TrashItemView
import com.movtery.zalithlauncher.filemanager.viewmodel.TrashSortConfig
import com.movtery.zalithlauncher.utils.formatDate

@Composable
internal fun FmTrashItem(
    item: TrashItemView,
    multiSelect: Boolean,
    selected: Boolean,
    position: FmCardPosition,
    onClick: () -> Unit,
    onSwipeTrigger: () -> Unit,
    onDetail: () -> Unit,
    onRestoreWithConfirm: () -> Unit,
    onPurgeWithConfirm: () -> Unit,
    onMultiRestoreWithConfirm: () -> Unit,
    onMultiPurgeWithConfirm: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val shape = rememberFmCardShape(position)
    val swipeState = rememberFmSwipeTriggerState()
    val selectionColor = fmSelectionColor()
    val unselectionColor = selectionColor.copy(alpha = 0f)
    val bg by animateColorAsState(
        if (selected) selectionColor else unselectionColor
    )

    Surface(
        modifier = Modifier
            .zIndex(if (swipeState.isDragging) 1f else 0f)
            .fillMaxWidth()
            .fmSwipeTrigger(
                state = swipeState,
                triggerable = true,
                onTriggered = onSwipeTrigger
            ),
        shape = shape,
        color = fmCardColor(),
        shadowElevation = 6.dp * swipeState.dragFraction
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bg)
                .combinedClickable(
                    onClick = {
                        if (multiSelect) {
                            onClick()
                        } else {
                            // 非多选模式点击弹条目菜单
                            menuExpanded = true
                        }
                    },
                    onLongClick = { menuExpanded = true }
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FmIcons.IconFor(
                name = item.name,
                isDirectory = item.isFolder,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!multiSelect) {
                    TrashSingleMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        onDetail = onDetail,
                        onRestoreWithConfirm = onRestoreWithConfirm,
                        onPurgeWithConfirm = onPurgeWithConfirm
                    )
                }

                Column {
                    Text(
                        text = if (item.corrupted) {
                            "${item.name} (${stringResource(R.string.fm_trash_corrupted)})"
                        } else {
                            item.name
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.fm_trash_deleted_at, formatDate(item.deletedAt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = fmSecondaryTextColor()
                    )
                }

                if (multiSelect) {
                    TrashMultiMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        onRestoreWithConfirm = onMultiRestoreWithConfirm,
                        onPurgeWithConfirm = onMultiPurgeWithConfirm
                    )
                }
            }
        }
    }
}

@Composable
private fun TrashSingleMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onDetail: () -> Unit,
    onRestoreWithConfirm: () -> Unit,
    onPurgeWithConfirm: () -> Unit
) {
    Box {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            shape = MaterialTheme.shapes.large,
            shadowElevation = 3.dp
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.fm_property)) },
                onClick = {
                    onDismiss()
                    onDetail()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.fm_trash_restore)) },
                onClick = {
                    onDismiss()
                    onRestoreWithConfirm()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.fm_trash_purge)) },
                onClick = {
                    onDismiss()
                    onPurgeWithConfirm()
                }
            )
        }
    }
}

@Composable
private fun TrashMultiMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onRestoreWithConfirm: () -> Unit,
    onPurgeWithConfirm: () -> Unit
) {
    Box {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            shape = MaterialTheme.shapes.large,
            shadowElevation = 3.dp
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.fm_trash_restore)) },
                onClick = {
                    onDismiss()
                    onRestoreWithConfirm()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.fm_trash_purge)) },
                onClick = {
                    onDismiss()
                    onPurgeWithConfirm()
                }
            )
        }
    }
}

@Composable
internal fun FmTrashMoreMenu(
    sortConfig: TrashSortConfig,
    onRefresh: () -> Unit,
    onSortChange: (TrashSortConfig) -> Unit,
    onExit: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var sortExpanded by remember { mutableStateOf(false) }

    IconButton(onClick = { menuExpanded = true }) {
        Icon(
            painter = painterResource(R.drawable.ic_more_vert),
            contentDescription = stringResource(R.string.generic_more)
        )
    }

    DropdownMenu(
        expanded = menuExpanded,
        onDismissRequest = {
            menuExpanded = false
            sortExpanded = false
        },
        shape = MaterialTheme.shapes.large,
        shadowElevation = 3.dp
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.generic_refresh)) },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_refresh),
                    contentDescription = null
                )
            },
            onClick = {
                menuExpanded = false
                onRefresh()
            }
        )

        DropdownMenuItem(
            text = { Text(stringResource(R.string.sort_by)) },
            trailingIcon = {
                val rotation by animateFloatAsState(
                    if (sortExpanded) 180f else 0f
                )
                Icon(
                    modifier = Modifier.rotate(rotation),
                    painter = painterResource(R.drawable.ic_arrow_drop_down_rounded),
                    contentDescription = null
                )
            },
            onClick = { sortExpanded = true }
        )

        DropdownMenu(
            expanded = sortExpanded,
            onDismissRequest = { sortExpanded = false },
            shape = MaterialTheme.shapes.large,
            shadowElevation = 3.dp
        ) {
            FmTrashSortMenuItem(
                labelRes = R.string.fm_sort_name,
                candidate = sortConfig.copy(field = FmConfig.TrashSortField.NAME),
                current = sortConfig,
                onSortChange = onSortChange
            )
            FmTrashSortMenuItem(
                labelRes = R.string.fm_trash_sort_deleted,
                candidate = sortConfig.copy(field = FmConfig.TrashSortField.DELETED),
                current = sortConfig,
                onSortChange = onSortChange
            )
            TrashSortToggle(
                text = stringResource(R.string.fm_sort_ascending),
                checked = sortConfig.ascending
            ) {
                onSortChange(sortConfig.copy(ascending = !sortConfig.ascending))
            }
            TrashSortToggle(
                text = stringResource(R.string.fm_sort_folder_first),
                checked = sortConfig.folderFirst
            ) {
                onSortChange(sortConfig.copy(folderFirst = !sortConfig.folderFirst))
            }
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.fm_exit)) },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_exit_to_app),
                    contentDescription = null
                )
            },
            onClick = {
                menuExpanded = false
                onExit()
            }
        )
    }
}

@Composable
private fun FmTrashSortMenuItem(
    labelRes: Int,
    candidate: TrashSortConfig,
    current: TrashSortConfig,
    onSortChange: (TrashSortConfig) -> Unit
) {
    DropdownMenuItem(
        text = { Text(stringResource(labelRes)) },
        trailingIcon = {
            if (candidate.field == current.field) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null
                )
            }
        },
        onClick = { onSortChange(candidate) }
    )
}

@Composable
private fun TrashSortToggle(
    text: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(text) },
        trailingIcon = {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() }
            )
        },
        onClick = onToggle
    )
}
