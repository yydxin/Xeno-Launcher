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

package com.movtery.zalithlauncher.ui.activities

import android.view.WindowManager
import com.movtery.zalithlauncher.ui.glass.GlassToast as Toast
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.theme.showThemed
import com.movtery.zalithlauncher.upgrade.TooFrequentOperationException
import com.movtery.zalithlauncher.utils.compareLangTag
import com.movtery.zalithlauncher.utils.device.VulkanCheckRequest
import com.movtery.zalithlauncher.utils.network.openLinkInternal
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * 检查设备 Vulkan 支持情况
 */
internal suspend fun MainActivity.checkVulkan(request: VulkanCheckRequest) {
    withContext(Dispatchers.Main) {
        vulkanCheckerViewModel.changeOperation(vulkanCheckerViewModel.check(request))
    }
}

/**
 * 检查启动器更新
 */
internal fun MainActivity.checkUpdate() {
    val activity = this
    lifecycleScope.launch(Dispatchers.IO) {
        try {
            val success = launcherUpgradeViewModel.checkManually(
                onInProgress = {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(activity, activity.getString(R.string.generic_in_progress), Toast.LENGTH_SHORT).show()
                    }
                },
                onIsLatest = {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(activity, activity.getString(R.string.upgrade_is_latest), Toast.LENGTH_SHORT).show()
                    }
                }
            )
            if (!success) throw RuntimeException()
        } catch (e: CancellationException) {
            throw e
        } catch (_: TooFrequentOperationException) {
            //太频繁了
            return@launch
        } catch (_: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(activity, activity.getString(R.string.upgrade_get_remote_failed), Toast.LENGTH_SHORT).show()
            }
            return@launch
        }
    }
}

/**
 * 是否保持屏幕不熄屏
 */
internal suspend fun MainActivity.keepScreen(on: Boolean) {
    val activity = this
    withContext(Dispatchers.Main) {
        activity.window?.apply {
            if (on) {
                addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
}

/**
 * 弹出下载插件的链接提示对话框
 */
internal suspend fun MainActivity.showDownloadPlugins(link: EventViewModel.Event.DownloadPlugins.Links) {
    val activity = this
    //匹配当前系统语言可见的网盘链接
    val locale = Locale.getDefault()
    val cloudDrive = link.cloudDrives.sortedByDescending {
        it.language.contains("_")
    }.find { drive ->
        locale.compareLangTag(drive.language)
    }

    withContext(Dispatchers.Main) {
        val builder = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.plugin_download_title)
            .setMessage(R.string.plugin_download_summary)
            .setPositiveButton("Github") { dialog, _ ->
                openLinkInternal(link.github)
                dialog.dismiss()
            }

        cloudDrive?.link?.let { link ->
            builder.setNegativeButton(R.string.upgrade_cloud_drive) { dialog, _ ->
                openLinkInternal(link)
                dialog.dismiss()
            }
        }

        builder.showThemed()
    }
}
