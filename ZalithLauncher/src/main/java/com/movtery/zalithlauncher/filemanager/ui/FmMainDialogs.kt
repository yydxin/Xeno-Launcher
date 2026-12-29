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

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.filemanager.logic.ops.ConflictResolution
import com.movtery.zalithlauncher.filemanager.os.FmLog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmBulkActionsDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmCompressDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmCompressOutputChoiceDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmConflictDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmCreateDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmDeleteConfirmDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmExtractDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmExtractPasswordDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmJumpDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmPropertyDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmRenameDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmSearchResultDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmSearchSetupDialog
import com.movtery.zalithlauncher.filemanager.ui.dialogs.FmSearchTaskDialog
import com.movtery.zalithlauncher.filemanager.viewmodel.DialogIntent
import com.movtery.zalithlauncher.filemanager.viewmodel.FileManagerUiState
import com.movtery.zalithlauncher.filemanager.viewmodel.FileManagerViewModel
import com.movtery.zalithlauncher.filemanager.viewmodel.SearchUiState
import com.movtery.zalithlauncher.ui.components.SimpleAlertDialog
import com.movtery.zalithlauncher.utils.file.formatFileSize
import com.movtery.zalithlauncher.utils.formatDate
import java.nio.file.Path

@Composable
internal fun FmMainDialogs(
    vm: FileManagerViewModel,
    uiState: FileManagerUiState,
    searchUi: SearchUiState,
    operation: FmOperation,
    updateOperation: (FmOperation) -> Unit,
    onOpenEditor: (Path) -> Unit
) {
    val intent = uiState.dialogIntent

    fun grantReadPermissions(uris: List<Uri>) {
        val resolver = vm.appContext().contentResolver
        for (uri in uris) {
            runCatching {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    // 处理 SAF 选择导入完整目录
    val safDirLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        if (uri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                vm.appContext().contentResolver.takePersistableUriPermission(uri, flags)
            }.onFailure {
                FmLog.warn("FmMainDialogs", "takePersistableUriPermission failed for $uri", it)
            }
            when (intent) {
                DialogIntent.CompressOutputPick -> vm.onCompressOutputPicked(uri)
                DialogIntent.ExtractOutputPick -> vm.onExtractOutputPicked(uri)
                DialogIntent.ImportDir -> vm.onImportDir(uri)
                else -> Unit
            }
        } else {
            when (intent) {
                DialogIntent.CompressOutputPick -> vm.onCompressOutputPickedCancelled()
                DialogIntent.ExtractOutputPick -> vm.onExtractOutputPickedCancelled()
                DialogIntent.ImportDir -> vm.onImportCancelled()
                else -> Unit
            }
        }
    }

    // 处理 SAF 导入文件
    val safFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (data != null) {
            val uris = ArrayList<Uri>()
            val clipData = data.clipData
            if (clipData != null) {
                for (i in 0 until clipData.itemCount) {
                    clipData.getItemAt(i)?.uri?.let { uris.add(it) }
                }
            } else {
                data.data?.let { uris.add(it) }
            }
            grantReadPermissions(uris)
            vm.onImportFiles(uris)
        } else {
            vm.onImportCancelled()
        }
    }
    LaunchedEffect(intent) {
        when (intent) {
            DialogIntent.CompressOutputPick,
            DialogIntent.ExtractOutputPick,
            DialogIntent.ImportDir -> {
                val pickIntent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                    addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    )
                }
                safDirLauncher.launch(pickIntent)
            }
            DialogIntent.ImportFiles -> {
                val pickIntent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                safFilesLauncher.launch(pickIntent)
            }
            else -> Unit
        }
    }

    when (intent) {
        is DialogIntent.Search -> FmSearchSetupDialog(
            initialKeyword = searchUi.lastKeyword,
            onDismiss = { vm.dismissDialog() },
            onSearch = { keyword, caseSensitive -> vm.submitSearch(keyword, caseSensitive) }
        )

        is DialogIntent.SearchTask -> FmSearchTaskDialog(
            searchUi = searchUi,
            onCancel = { vm.cancelCurrentTask() }
        )

        is DialogIntent.SearchResult -> FmSearchResultDialog(
            searchUi = searchUi,
            onDismiss = { vm.dismissDialog() },
            onClear = { vm.clearSearch() },
            onResumeSearch = { vm.backToSearchSetup() },
            onSelect = { hit -> vm.navigateToSearchHit(hit) }
        )

        is DialogIntent.CompressSetup -> FmCompressDialog(
            defaultName = intent.defaultName,
            onDismiss = { vm.dismissDialog() },
            onConfirm = { name, options -> vm.onCompressSetupConfirmed(name, intent.sources, options) }
        )

        DialogIntent.CompressOutputChoice -> FmCompressOutputChoiceDialog(
            onDismiss = { vm.dismissDialog() },
            onCurrentDir = { vm.onCompressOutputChoiceCurrent() },
            onSaf = { vm.onCompressOutputChoiceSaf() }
        )

        DialogIntent.CompressOutputPick -> {
            // SAF 选择器已由 LaunchedEffect 启动
        }

        is DialogIntent.CompressConflict -> FmConflictDialog(
            conflictName = intent.fileName,
            totalConflicts = 1,
            onSkip = { vm.resolveCompressConflict(ConflictResolution.SKIP) },
            onOverwrite = { vm.resolveCompressConflict(ConflictResolution.OVERWRITE) },
            onKeepBoth = { vm.resolveCompressConflict(ConflictResolution.KEEP_BOTH) }
        )

        is DialogIntent.ExtractSetup -> FmExtractDialog(
            archiveName = intent.archiveName,
            onDismiss = { vm.dismissDialog() },
            onConfirm = { independent -> vm.onExtractSetupConfirmed(independent) }
        )

        is DialogIntent.ExtractPassword -> FmExtractPasswordDialog(
            errorText = intent.errorText,
            onDismiss = { vm.dismissDialog() },
            onConfirm = { password -> vm.onExtractPasswordConfirmed(password) }
        )

        DialogIntent.ExtractOutputChoice -> FmCompressOutputChoiceDialog(
            onDismiss = { vm.dismissDialog() },
            onCurrentDir = { vm.onExtractOutputChoiceCurrent() },
            onSaf = { vm.onExtractOutputChoiceSaf() }
        )

        DialogIntent.ExtractOutputPick -> {
            // SAF 选择器已由 LaunchedEffect 启动
        }

        is DialogIntent.ExtractConflict -> FmConflictDialog(
            conflictName = intent.name,
            totalConflicts = 1,
            onSkip = { vm.resolveExtractConflict(ConflictResolution.SKIP) },
            onOverwrite = { vm.resolveExtractConflict(ConflictResolution.OVERWRITE) },
            onKeepBoth = { vm.resolveExtractConflict(ConflictResolution.KEEP_BOTH) }
        )

        DialogIntent.ImportFiles -> {
            // SAF 选择器已由 LaunchedEffect 启动
        }
        DialogIntent.ImportDir -> {
            // SAF 选择器已由 LaunchedEffect 启动
        }

        is DialogIntent.PasteConflict -> {
            val req = intent.request
            val idx = intent.currentIndex
            val conflict = req.conflicts.getOrNull(idx)
            if (conflict == null) {
                vm.dismissDialog()
            } else {
                FmConflictDialog(
                    conflictName = conflict.source.fileName?.toString() ?: "",
                    totalConflicts = req.conflicts.count { it != null },
                    onSkip = { vm.resolvePasteConflict(ConflictResolution.SKIP) },
                    onOverwrite = { vm.resolvePasteConflict(ConflictResolution.OVERWRITE) },
                    onKeepBoth = { vm.resolvePasteConflict(ConflictResolution.KEEP_BOTH) }
                )
            }
        }

        is DialogIntent.TrashRestoreConflict -> {
            // 由回收站页分派
        }

        else -> {}
    }

    when (operation) {
        FmOperation.None -> Unit

        FmOperation.Create -> FmCreateDialog(
            onDismiss = { updateOperation(FmOperation.None) },
            onConfirmFile = { name ->
                vm.submitCreate(name, isFolder = false) { success ->
                    if (success) updateOperation(FmOperation.None)
                }
            },
            onConfirmFolder = { name ->
                vm.submitCreate(name, isFolder = true) { success ->
                    if (success) updateOperation(FmOperation.None)
                }
            }
        )

        is FmOperation.Jump -> FmJumpDialog(
            currentPath = operation.currentPath,
            onDismiss = { updateOperation(FmOperation.None) },
            onConfirm = { target ->
                updateOperation(FmOperation.None)
                vm.submitJump(target)
            }
        )

        is FmOperation.Rename -> FmRenameDialog(
            entry = operation.entry,
            initialName = operation.entry.name,
            isFile = operation.entry.isDirectory.not(),
            onDismiss = { updateOperation(FmOperation.None) },
            onConfirm = { newName ->
                vm.submitRename(operation.entry, newName) {
                    updateOperation(FmOperation.None)
                }
            },
            validate = { _, candidate -> vm.validateRename(operation.entry, candidate) }
        )

        is FmOperation.Property -> {
            val entry = operation.entry
            if (entry.isDirectory) {
                // 启动异步扫描，对话框关闭时停止
                LaunchedEffect(entry.path) {
                    vm.startDirectoryScan(entry.path)
                }
            }
            DisposableEffect(entry.path) {
                onDispose { vm.stopDirectoryScan() }
            }
            val dirScan by vm.dirScan.collectAsStateWithLifecycle()
            FmPropertyDialog(
                name = entry.name,
                path = entry.path.toString(),
                isDirectory = entry.isDirectory,
                sizeText = formatFileSize(entry.size),
                modifiedText = formatDate(entry.modifiedMs),
                dirScan = if (entry.isDirectory) dirScan else null,
                onDismiss = { updateOperation(FmOperation.None) }
            )
        }

        is FmOperation.DeleteConfirm -> FmDeleteConfirmDialog(
            count = operation.count,
            onDismiss = {
                vm.cancelStagedDelete()
                updateOperation(FmOperation.None)
            },
            onConfirm = { toTrash ->
                vm.deleteSelected(toTrash)
                updateOperation(FmOperation.None)
            }
        )

        FmOperation.BulkActions -> FmBulkActionsDialog(
            selectedCount = uiState.selection.size,
            onDismiss = { updateOperation(FmOperation.None) },
            onCopy = {
                vm.bulkCopy()
                updateOperation(FmOperation.None)
            },
            onCut = {
                vm.bulkCut()
                updateOperation(FmOperation.None)
            },
            onDelete = {
                // 批量对话框先关闭，再弹删除确认
                updateOperation(FmOperation.DeleteConfirm(uiState.selection.size))
            },
            onCompress = {
                vm.bulkCompress()
                updateOperation(FmOperation.None)
            }
        )

        FmOperation.RangeSelectHelp -> SimpleAlertDialog(
            title = stringResource(R.string.fm_range_select_help),
            text = stringResource(R.string.fm_range_select_help_text),
            onDismiss = { updateOperation(FmOperation.None) }
        )

        is FmOperation.EditConfirm -> SimpleAlertDialog(
            title = stringResource(R.string.fm_edit_unknown_title),
            text = stringResource(R.string.fm_edit_unknown_message),
            onConfirm = {
                updateOperation(FmOperation.None)
                onOpenEditor(operation.entry.path)
            },
            onDismiss = { updateOperation(FmOperation.None) }
        )
    }
}

