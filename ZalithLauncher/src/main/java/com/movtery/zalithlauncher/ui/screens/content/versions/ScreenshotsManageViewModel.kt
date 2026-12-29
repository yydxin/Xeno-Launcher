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

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.game.version.ManagedContent
import com.movtery.zalithlauncher.setting.MiscSettings
import com.movtery.zalithlauncher.ui.screens.content.elements.SortByEnum
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.DeleteAllOperation
import com.movtery.zalithlauncher.ui.screens.content.versions.manager.ContentManager
import com.movtery.zalithlauncher.utils.logging.Logger
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject

private const val TAG = "ScreenshotsManager"

/**
 * 游戏内截图信息
 */
data class ScreenshotInfo(
    override val file: File,
    val name: String = file.nameWithoutExtension,
    val lastModified: Long = file.lastModified(),
    val size: Long = file.length()
) : ManagedContent {
    override val key: String get() = file.absolutePath

    override fun matchesQuery(query: String, context: Context?): Boolean =
        query.isBlank() || name.contains(query, ignoreCase = true)
}

sealed interface ExportOperation {
    data object None : ExportOperation
    data object Ask : ExportOperation
}

@HiltViewModel
class ScreenshotsManageViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private var screenshotDir: File? = null

    var contentManager by mutableStateOf<ContentManager<ScreenshotInfo>?>(null)
        private set

    var deleteAllOperation by mutableStateOf<DeleteAllOperation>(DeleteAllOperation.None)
    var exportOperation by mutableStateOf<ExportOperation>(ExportOperation.None)

    /**
     * 初始化截图文件夹
     */
    fun initDirectory(dir: File) {
        if (screenshotDir != dir) {
            screenshotDir = dir
            contentManager = ContentManager(
                scope = viewModelScope,
                contentDir = dir,
                readAll = {
                    withContext(Dispatchers.IO) {
                        val tempList = mutableListOf<ScreenshotInfo>()
                        if (dir.exists() && dir.isDirectory) {
                            dir.listFiles { file ->
                                file.isFile && file.extension.lowercase() == "png"
                            }?.forEach { file ->
                                ensureActive()
                                tempList.add(ScreenshotInfo(file))
                            }
                        }
                        tempList
                    }
                },
                supportedSortBy = listOf(SortByEnum.Name, SortByEnum.FileModifiedTime),
                sortKeyProvider = { info, sortBy ->
                    when (sortBy) {
                        SortByEnum.Name -> listOf(info.name)
                        SortByEnum.FileModifiedTime -> listOf(info.lastModified)
                        else -> error("This sorting method is not supported: $sortBy")
                    }
                },
                sortByUnit = MiscSettings.screenshotsSortBy,
                ascendingUnit = MiscSettings.screenshotsSortAscending
            )
        }
    }

    /**
     * 发起删除选择的截图的请求，先警告用户
     */
    fun requestDeleteSelected() {
        val manager = contentManager ?: return
        val selected = manager.selected.value
        if (deleteAllOperation == DeleteAllOperation.None && selected.isNotEmpty()) {
            deleteAllOperation = DeleteAllOperation.Warning(selected.map { it.file })
        }
    }

    private var exportsJob: Job? = null

    fun exports(
        onSuccess: suspend () -> Unit,
        onFailed: suspend (e: Exception) -> Unit
    ) {
        val manager = contentManager ?: return
        val infos = manager.selected.value.takeIf { it.isNotEmpty() }?.toList()
            ?: manager.allItems.value
        exportsJob = viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                exportOperation = ExportOperation.None
            }

            try {
                val resolver = context.contentResolver
                for (info in infos) {
                    exportSingleImage(resolver, info.file)
                }
                onSuccess()
            } catch (e: Exception) {
                Logger.error(TAG, "Failed to export screenshots!", e)
                onFailed(e)
            }
        }
    }

    /**
     * 将单个截图导出到公共目录，如果已存在，则覆盖目标截图
     */
    private fun exportSingleImage(
        resolver: ContentResolver,
        file: File
    ) {
        val fileName = file.name
        val relativePath = Environment.DIRECTORY_PICTURES + "/" + BuildKeys.LAUNCHER_IDENTIFIER + "/"

        //如果是已存在的文件，则Uri不为null
        val existingUri = queryExistingUri(resolver, fileName, relativePath)
        val isNewFile = (existingUri == null)

        val uri = if (isNewFile) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                ?: throw IOException("Failed to insert new MediaStore entry for $fileName")
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val pendingValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                resolver.update(existingUri, pendingValues, null, null)
            }
            existingUri
        }

        try {
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: throw IOException("Failed to open output stream for $fileName")
        } catch (e: Exception) {
            //写入失败时清理 pending 状态
            if (isNewFile && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.delete(uri, null, null)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val clearPending = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, clearPending, null, null)
            }
            throw IOException("Failed to write image $fileName", e)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val finalValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, finalValues, null, null)
        }
    }

    private fun queryExistingUri(
        resolver: ContentResolver,
        fileName: String,
        relativePath: String
    ): Uri? {
        val projection = arrayOf(MediaStore.Images.Media._ID)
        val selection = "${MediaStore.Images.Media.DISPLAY_NAME} = ? AND ${MediaStore.Images.Media.RELATIVE_PATH} = ?"
        val selectionArgs = arrayOf(fileName, relativePath)

        resolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID))
                return ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            }
        }
        return null
    }

    override fun onCleared() {
        exportsJob?.cancel()
        exportsJob = null
    }
}
