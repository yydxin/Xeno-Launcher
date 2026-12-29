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
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import com.movtery.zalithlauncher.ui.glass.GlassFilledTonalButton as FilledTonalButton
import androidx.compose.material3.FloatingActionButtonMenu
import com.movtery.zalithlauncher.ui.glass.GlassFloatingActionButtonMenuItem as FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import com.movtery.zalithlauncher.ui.glass.GlassIconButton as IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.ui.glass.GlassSnackbarHost as SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import com.movtery.zalithlauncher.ui.glass.GlassToggleFloatingActionButton as ToggleFloatingActionButton
import com.movtery.zalithlauncher.ui.glass.GlassTopAppBar as TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.filemanager.ui.components.AppBarSubTexts
import com.movtery.zalithlauncher.filemanager.ui.components.FmDialogSurface
import com.movtery.zalithlauncher.filemanager.ui.components.FmEditDialog
import com.movtery.zalithlauncher.filemanager.ui.theme.fmBackgroundColor
import com.movtery.zalithlauncher.filemanager.ui.theme.fmOnBackgroundColor
import com.movtery.zalithlauncher.filemanager.ui.theme.fmSecondaryTextColor
import com.movtery.zalithlauncher.filemanager.ui.theme.fmTopbarColors
import com.movtery.zalithlauncher.filemanager.viewmodel.FileManagerViewModel
import com.movtery.zalithlauncher.setting.enums.isLauncherInDarkTheme
import com.movtery.zalithlauncher.ui.code_editor.EditorState
import com.movtery.zalithlauncher.ui.code_editor.SoraEditor
import com.movtery.zalithlauncher.ui.code_editor.TextMateRegistry
import com.movtery.zalithlauncher.ui.code_editor.scheme.SchemeIDEADark
import com.movtery.zalithlauncher.ui.code_editor.scheme.SchemeIDEALight
import com.movtery.zalithlauncher.ui.components.ButtonPosition
import com.movtery.zalithlauncher.ui.components.PositionButton
import com.movtery.zalithlauncher.ui.components.PositionFilledTonalButton
import java.nio.file.Path

/**
 * 文本编辑器页面
 * @param path 待编辑文件的绝对路径
 * @param vm 文件管理器视图模型
 * @param snackHost 全局 Snackbar 宿主
 * @param onBack 返回主页面回调
 * @param onExit 退出文件管理器回调
 * @param onToggleOrientation 横竖屏切换回调
 */
@Composable
fun FmEditorScreen(
    path: Path,
    vm: FileManagerViewModel,
    snackHost: SnackbarHostState,
    contentAlpha: Animatable<Float, AnimationVector1D>,
    onBack: () -> Unit,
    onExit: () -> Unit,
    onToggleOrientation: () -> Unit
) {
    val editorUi by vm.editorUi.collectAsStateWithLifecycle()
    val isDark = isLauncherInDarkTheme()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val context = LocalContext.current

    LaunchedEffect(path) {
        vm.editorOpen(path)
    }

    val editorState = remember { FmEditorUiState(DefaultFmEditorPreferences) }
    val fallbackScheme = remember(isDark) {
        if (isDark) SchemeIDEADark() else SchemeIDEALight()
    }
    LaunchedEffect(path, isDark) {
        editorState.updateLanguageAndScheme(
            language = TextMateRegistry.editorLanguageFor(path.fileName?.toString() ?: "", context),
            scheme = TextMateRegistry.colorScheme(isDark, context)
        )
    }

    val writable = editorUi.writable
    val effectiveReadOnly = !writable || editorState.userReadOnly

    val requestExit: () -> Unit = {
        if (vm.editorHasDirty()) {
            vm.editorRequestExitConfirm()
        } else {
            onBack()
        }
    }

    val editorTopBar: @Composable () -> Unit = {
        TopAppBar(
            colors = fmTopbarColors(),
            title = {
                Column {
                    Text(
                        text = path.fileName?.toString() ?: "",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AppBarSubTexts(
                        texts = listOfNotNull(
                            if (effectiveReadOnly) stringResource(R.string.fm_editor_read_only) else null
                        )
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = requestExit) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.fm_nav_back)
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = onToggleOrientation
                ) {
                    Icon(
                        painter = if (isLandscape) {
                            painterResource(R.drawable.ic_fullscreen_exit)
                        } else {
                            painterResource(R.drawable.ic_mobile_rotate_filled)
                        },
                        contentDescription = null
                    )
                }

                EditorMoreMenu(
                    editor = editorState.editor,
                    writable = writable,
                    wordwrap = editorState.wordwrap,
                    userReadOnly = editorState.userReadOnly,
                    completionEnabled = editorState.completionEnabled,
                    lineNumberEnabled = editorState.lineNumberEnabled,
                    highlightLine = editorState.highlightLine,
                    nonPrintableVisible = editorState.nonPrintableVisible,
                    fontSizePx = editorState.fontSizePx,
                    expanded = editorState.menuExpanded,
                    onExpandedChange = editorState::onMenuExpandedChange,
                    onToggleWordwrap = editorState::toggleWordwrap,
                    onToggleReadOnly = editorState::toggleReadOnly,
                    onToggleCompletion = editorState::toggleCompletion,
                    onToggleLineNumber = editorState::toggleLineNumber,
                    onToggleHighlightLine = editorState::toggleHighlightLine,
                    onToggleNonPrintable = editorState::toggleNonPrintable,
                    onSearch = editorState::openSearch,
                    onGotoLine = editorState::openGotoDialog,
                    onFontDecrease = editorState::decreaseFontSize,
                    onFontIncrease = editorState::increaseFontSize
                )
            }
        )
    }

    val error = editorUi.error
    if (error != null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = contentAlpha.value }
        ) {
            editorTopBar()
            EditorErrorContent(error, onBack)
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = contentAlpha.value }
        ) {
            SoraEditor(
                modifier = Modifier.fillMaxSize(),
                state = editorUi.state,
                isReadOnly = effectiveReadOnly,
                language = editorState.language,
                scheme = editorState.scheme ?: fallbackScheme,
                onSaveClick = { vm.editorSave() },
                onTextChange = { vm.editorTextChanged() },
                onEditorCreated = editorState::onEditorCreated,
                containerColor = fmBackgroundColor(),
                contentColor = fmOnBackgroundColor(),
                topBar = editorTopBar,
                snackbarHost = {
                    SnackbarHost(snackHost)
                },
                floatingActionButton = {
                    FloatingActionButtonMenu(
                        expanded = editorState.fabMenuExpanded,
                        button = {
                            ToggleFloatingActionButton(
                                checked = editorState.fabMenuExpanded,
                                onCheckedChange = editorState::onFabMenuExpandedChange,
                                content = {
                                    Crossfade(
                                        editorState.fabMenuExpanded
                                    ) { isExpanded ->
                                        Icon(
                                            painter = painterResource(
                                                if (isExpanded) {
                                                    R.drawable.ic_close
                                                } else {
                                                    R.drawable.ic_more_horiz
                                                }
                                            ),
                                            contentDescription = null,
                                            tint = if (isExpanded) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }
                                }
                            )
                        }
                    ) {
                        FloatingActionButtonMenuItem(
                            onClick = { editorState.editor?.undo() },
                            text = { Text(stringResource(R.string.fm_editor_undo)) },
                            icon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_undo),
                                    contentDescription = null
                                )
                            }
                        )
                        FloatingActionButtonMenuItem(
                            onClick = { editorState.editor?.redo() },
                            text = { Text(stringResource(R.string.fm_editor_redo)) },
                            icon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_redo),
                                    contentDescription = null
                                )
                            }
                        )
                        if (!effectiveReadOnly && editorUi.state is EditorState.Success) {
                            FloatingActionButtonMenuItem(
                                onClick = { vm.editorSave() },
                                text = { Text(stringResource(R.string.generic_save)) },
                                icon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_save_filled),
                                        contentDescription = null
                                    )
                                }
                            )
                        }
                    }
                },
                content = if (!editorState.searchVisible) null else {
                    {
                        EditorSearchBar(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp),
                            editor = editorState.editor,
                            query = editorState.searchQuery,
                            onQueryChange = editorState::onSearchQueryChange,
                            currentIndex = editorState.searchCurrent,
                            totalCount = editorState.searchTotal,
                            onPrevious = editorState::gotoPrevious,
                            onNext = editorState::gotoNext,
                            replaceExpanded = editorState.replaceExpanded,
                            onToggleReplace = editorState::toggleReplaceExpanded,
                            replaceQuery = editorState.replaceQuery,
                            onReplaceQueryChange = editorState::onReplaceQueryChange,
                            replaceEnabled = !effectiveReadOnly,
                            matchCase = editorState.matchCase,
                            wholeWord = editorState.wholeWord,
                            useRegex = editorState.useRegex,
                            onToggleMatchCase = editorState::toggleMatchCase,
                            onToggleWholeWord = editorState::toggleWholeWord,
                            onToggleRegex = editorState::toggleRegex,
                            onReplaceOne = editorState::replaceCurrent,
                            onReplaceAll = editorState::replaceAll,
                            onClose = editorState::closeSearch,
                        )
                    }
                }
            )
        }
    }

    // 转到指定行对话框
    if (editorState.gotoDialog) {
        FmGotoLineDialog(
            maxLine = editorState.editor?.lineCount ?: 1,
            onDismiss = editorState::dismissGotoDialog,
            onConfirm = { line ->
                editorState.jumpToLine(line)
                editorState.dismissGotoDialog()
            }
        )
    }

    // 保存中
    if (editorUi.saving) {
        FmDialogSurface(
            onDismissRequest = { vm.editorCancelSave() }
        ) {
            Text(
                text = stringResource(R.string.generic_saving),
                style = MaterialTheme.typography.titleMedium
            )
            LinearWavyProgressIndicator(
                modifier = Modifier.fillMaxWidth()
            )
            FilledTonalButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { vm.editorCancelSave() }
            ) {
                Text(stringResource(R.string.generic_cancel))
            }
        }
    }

    // 未保存修改的退出确认框
    if (editorUi.exitConfirm) {
        FmDialogSurface(
            onDismissRequest = { vm.editorCancelExitConfirm() }
        ) {
            Text(
                text = stringResource(R.string.generic_save),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.fm_editor_save_changes_message),
                style = MaterialTheme.typography.bodyMedium
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                PositionButton(
                    modifier = Modifier.fillMaxWidth(),
                    position = ButtonPosition.Top,
                    onClick = {
                        vm.editorSave { success ->
                            // 保存成功后才退出
                            if (success) {
                                vm.editorCancelExitConfirm()
                                onBack()
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.fm_editor_save_and_exit))
                }
                PositionFilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    position = ButtonPosition.Middle,
                    onClick = {
                        vm.editorCancelExitConfirm()
                        onBack()
                    }
                ) {
                    Text(stringResource(R.string.fm_editor_discard))
                }
                PositionFilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    position = ButtonPosition.Bottom,
                    onClick = {
                        vm.editorCancelExitConfirm()
                    }
                ) {
                    Text(stringResource(R.string.generic_cancel))
                }
            }
        }
    }
}

/**
 * 转到指定行对话框
 * @param maxLine 最大行数（1 起始）
 * @param onConfirm 确认跳转，参数为 1 起始行号
 */
@Composable
private fun FmGotoLineDialog(
    maxLine: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val invalidError = stringResource(R.string.fm_editor_goto_invalid)

    FmEditDialog(
        title = stringResource(R.string.fm_editor_goto_line),
        value = input,
        onValueChange = {
            input = it.filter(Char::isDigit)
            error = null
        },
        label = {
            Text(stringResource(R.string.fm_editor_goto_hint, maxLine))
        },
        isError = error != null,
        supportingText = error?.let {
            { Text(it) }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        confirmEnabled = input.isNotEmpty() && error == null,
        onDismissRequest = onDismiss,
        onCancel = onDismiss,
        onConfirm = {
            val line = input.toIntOrNull()
            if (line == null || line < 1 || line > maxLine) {
                error = invalidError
            } else {
                onConfirm(line)
            }
        }
    )
}

@Composable
private fun EditorErrorContent(
    error: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = fmSecondaryTextColor(),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )

        FilledTonalButton(onClick = onBack) {
            Text(stringResource(R.string.generic_back))
        }
    }
}
