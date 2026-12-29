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

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.movtery.zalithlauncher.ui.glass.GlassCheckbox as Checkbox
import com.movtery.zalithlauncher.ui.glass.GlassDropdownMenu as DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.movtery.zalithlauncher.ui.glass.GlassIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.ui.glass.GlassPlainTooltip as PlainTooltip
import com.movtery.zalithlauncher.ui.glass.GlassSurface as Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.filemanager.ui.theme.fmCardColor
import com.movtery.zalithlauncher.filemanager.ui.theme.fmOnCardColor
import com.movtery.zalithlauncher.ui.components.SmallOutlinedEditField
import com.movtery.zalithlauncher.ui.glass.GlassScope
import com.movtery.zalithlauncher.ui.glass.glassPanelBackground
import com.movtery.zalithlauncher.ui.glass.isGlassActive
import io.github.rosemoe.sora.widget.CodeEditor
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 悬浮搜索面板
 */
@Composable
internal fun EditorSearchBar(
    editor: CodeEditor?,
    query: String,
    onQueryChange: (String) -> Unit,
    currentIndex: Int,
    totalCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    replaceExpanded: Boolean,
    onToggleReplace: () -> Unit,
    replaceQuery: String,
    onReplaceQueryChange: (String) -> Unit,
    replaceEnabled: Boolean,
    matchCase: Boolean,
    wholeWord: Boolean,
    useRegex: Boolean,
    onToggleMatchCase: () -> Unit,
    onToggleWholeWord: () -> Unit,
    onToggleRegex: () -> Unit,
    onReplaceOne: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.width(300.dp),
        shape = MaterialTheme.shapes.large,
        shadowElevation = 4.dp,
        color = fmCardColor(),
        contentColor = fmOnCardColor()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(all = 8.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 搜索结果计数
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .defaultMinSize(minWidth = 32.dp),
                    text = if (totalCount > 0) "$currentIndex/$totalCount" else "0",
                    style = MaterialTheme.typography.labelMedium
                )

                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    modifier = Modifier.size(24.dp),
                    onClick = onPrevious,
                    enabled = editor != null && query.isNotEmpty(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_upward),
                        contentDescription = null
                    )
                }

                IconButton(
                    modifier = Modifier.size(24.dp),
                    onClick = onNext,
                    enabled = editor != null && query.isNotEmpty(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_downward),
                        contentDescription = null
                    )
                }

                IconButton(
                    modifier = Modifier.size(24.dp),
                    onClick = onClose,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = null
                    )
                }
            }

            // 展开替换按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    modifier = Modifier.size(24.dp),
                    onClick = onToggleReplace
                ) {
                    Icon(
                        painter = painterResource(
                            if (replaceExpanded) {
                                R.drawable.ic_keyboard_arrow_down
                            } else {
                                R.drawable.ic_keyboard_arrow_right
                            }
                        ),
                        contentDescription = null
                    )
                }

                SmallOutlinedEditField(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    shape = MaterialTheme.shapes.medium,
                    trailingIcon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SearchOptionToggle(
                                iconRes = R.drawable.ic_match_case,
                                contentDescription = stringResource(R.string.fm_editor_search_match_case),
                                checked = matchCase,
                                onToggle = onToggleMatchCase
                            )
                            SearchOptionToggle(
                                iconRes = R.drawable.ic_match_word,
                                contentDescription = stringResource(R.string.fm_editor_search_whole_word),
                                checked = wholeWord,
                                onToggle = onToggleWholeWord
                            )
                            SearchOptionToggle(
                                iconRes = R.drawable.ic_regular_expression,
                                contentDescription = stringResource(R.string.fm_editor_search_regex),
                                checked = useRegex,
                                onToggle = onToggleRegex
                            )
                        }
                    }
                )
            }

            // 替换输入与替换按钮
            if (replaceExpanded) {
                SmallOutlinedEditField(
                    modifier = Modifier
                        .padding(start = 28.dp)
                        .fillMaxWidth()
                        .height(40.dp),
                    value = replaceQuery,
                    onValueChange = onReplaceQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    shape = MaterialTheme.shapes.medium
                )

                // 替换按钮行
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    SmallActionButton(
                        text = stringResource(R.string.fm_editor_replace_all),
                        enabled = replaceEnabled && query.isNotEmpty(),
                        onClick = onReplaceAll
                    )
                    SmallActionButton(
                        text = stringResource(R.string.fm_editor_replace),
                        enabled = replaceEnabled && query.isNotEmpty() && totalCount > 0,
                        onClick = onReplaceOne
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchOptionToggle(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val tooltipState = rememberTooltipState()
    val scope = rememberCoroutineScope()

    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            positioning = TooltipAnchorPosition.Below
        ),
        tooltip = {
            PlainTooltip {
                Text(contentDescription)
            }
        },
        state = tooltipState,
    ) {
        val shape = RoundedCornerShape(8.dp)
        val glass = isGlassActive(GlassScope.Buttons)
        val containerColor = if (checked) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .glassPanelBackground(shape, containerColor, GlassScope.Buttons)
                .then(
                    if (glass && checked) Modifier.background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), shape
                    ) else Modifier
                )
                .combinedClickable(
                    onClick = onToggle,
                    onLongClick = {
                        scope.launch { tooltipState.show() }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                modifier = Modifier.size(16.dp),
                tint = when {
                    glass && checked -> MaterialTheme.colorScheme.primary
                    glass -> MaterialTheme.colorScheme.onSurfaceVariant
                    checked -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                }
            )
        }
    }
}

@Composable
private fun SmallActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(28.dp),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 编辑器更多菜单
 */
@Composable
internal fun EditorMoreMenu(
    editor: CodeEditor?,
    writable: Boolean,
    wordwrap: Boolean,
    userReadOnly: Boolean,
    completionEnabled: Boolean,
    lineNumberEnabled: Boolean,
    highlightLine: Boolean,
    nonPrintableVisible: Boolean,
    fontSizePx: Float,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onToggleWordwrap: () -> Unit,
    onToggleReadOnly: () -> Unit,
    onToggleCompletion: () -> Unit,
    onToggleLineNumber: () -> Unit,
    onToggleHighlightLine: () -> Unit,
    onToggleNonPrintable: () -> Unit,
    onSearch: () -> Unit,
    onGotoLine: () -> Unit,
    onFontDecrease: () -> Unit,
    onFontIncrease: () -> Unit
) {
    @Composable
    fun MenuItem(
        @StringRes labelRes: Int,
        @DrawableRes iconRes: Int?,
        modifier: Modifier = Modifier,
        enabled: Boolean = true,
        dismissOnClick: Boolean = true,
        onClick: () -> Unit
    ) {
        DropdownMenuItem(
            modifier = modifier,
            enabled = enabled,
            text = { Text(stringResource(labelRes)) },
            leadingIcon = iconRes?.let {
                {
                    Icon(
                        painter = painterResource(it),
                        contentDescription = null
                    )
                }
            },
            onClick = {
                if (dismissOnClick) onExpandedChange(false)
                onClick()
            }
        )
    }

    @Composable
    fun SwitchItem(
        @StringRes labelRes: Int,
        @DrawableRes iconRes: Int,
        checked: Boolean,
        enabled: Boolean = true,
        dismissOnClick: Boolean = false,
        onToggle: () -> Unit
    ) {
        DropdownMenuItem(
            enabled = enabled,
            text = { Text(stringResource(labelRes)) },
            leadingIcon = {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null
                )
            },
            trailingIcon = {
                Checkbox(
                    checked = checked,
                    onCheckedChange = null,
                    enabled = enabled
                )
            },
            onClick = {
                if (dismissOnClick) onExpandedChange(false)
                onToggle()
            }
        )
    }

    Box {
        IconButton(
            onClick = { onExpandedChange(true) }
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.generic_more)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            shape = MaterialTheme.shapes.large,
            shadowElevation = 3.dp
        ) {
            MenuItem(R.string.generic_search, R.drawable.ic_search, enabled = editor != null, onClick = onSearch)
            MenuItem(R.string.fm_editor_goto_line, R.drawable.ic_keyboard_double_arrow_up, enabled = editor != null, onClick = onGotoLine)

            HorizontalDivider()

            SwitchItem(R.string.fm_editor_wordwrap, R.drawable.ic_format_align_left, wordwrap, enabled = editor != null, onToggle = onToggleWordwrap)
            SwitchItem(
                R.string.fm_editor_read_only_mode, R.drawable.ic_block_outlined,
                userReadOnly, enabled = editor != null && writable, onToggle = onToggleReadOnly
            )
            SwitchItem(R.string.fm_editor_completion, R.drawable.ic_code, completionEnabled, enabled = editor != null, onToggle = onToggleCompletion)
            SwitchItem(R.string.fm_editor_line_number, R.drawable.ic_text_format, lineNumberEnabled, enabled = editor != null, onToggle = onToggleLineNumber)
            SwitchItem(R.string.fm_editor_highlight_line, R.drawable.ic_center_focus_strong_outlined, highlightLine, enabled = editor != null, onToggle = onToggleHighlightLine)
            SwitchItem(R.string.fm_editor_non_printable, R.drawable.ic_text_snippet_filled, nonPrintableVisible, enabled = editor != null, onToggle = onToggleNonPrintable)

            HorizontalDivider()

            // 字号
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    modifier = Modifier.size(24.dp),
                    painter = painterResource(R.drawable.ic_text_format),
                    contentDescription = null
                )
                Text(
                    modifier = Modifier.weight(1f),
                    text = "${fontSizePx.roundToInt()} px",
                    style = MaterialTheme.typography.labelLarge,
                )
                IconButton(
                    onClick = onFontDecrease,
                    enabled = editor != null && fontSizePx > MIN_TEXT_SIZE_PX,
                    modifier = Modifier.size(32.dp)
                ) {
                    Text("−", style = MaterialTheme.typography.titleMedium)
                }
                IconButton(
                    onClick = onFontIncrease,
                    enabled = editor != null && fontSizePx < MAX_TEXT_SIZE_PX,
                    modifier = Modifier.size(32.dp)
                ) {
                    Text("+", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
