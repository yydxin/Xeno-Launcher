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
package com.movtery.zalithlauncher.ui.screens.content.versions.elements

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.game.download.modpack.update.ModpackUpdateService
import com.movtery.zalithlauncher.game.version.installed.Version
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 整合包更新卡片的 UI 状态持有者。
 *
 * 状态与全部异步操作（检查、生成计划、执行、回滚、取消）集中在这里；
 * Composable 只读取状态并转发用户事件。生命周期通过 `remember(version)` 绑定到卡片，
 * 与重构前各 `remember` 状态的作用域一致。
 */
class VersionModpackUpdateState(
    private val version: Version,
    private val scope: CoroutineScope
) {
    var status by mutableStateOf<ModpackUpdateService.InstanceStatus?>(null)
        private set
    var loadingStatus by mutableStateOf(true)
        private set

    var checking by mutableStateOf(false)
        private set
    var info by mutableStateOf<ModpackUpdateService.UpdateInfo?>(null)
        private set
    var planning by mutableStateOf(false)
        private set
    var plan by mutableStateOf<ModpackUpdateService.ChangePlan?>(null)
        private set
    var applying by mutableStateOf(false)
        private set
    var progressText by mutableStateOf("")
        private set
    private var applyJob by mutableStateOf<Job?>(null)
    var result by mutableStateOf<ModpackUpdateService.UpdateResult?>(null)
        private set
    var rollbackResult by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var showApplyConfirm by mutableStateOf(false)
        private set
    var showRollbackConfirm by mutableStateOf(false)
        private set

    /** 加载实例状态；由页面进入时的 LaunchedEffect 调用 */
    suspend fun refreshStatus() {
        loadingStatus = true
        status = runCatching { ModpackUpdateService.inspect(version) }.getOrNull()
        loadingStatus = false
    }

    fun check() {
        if (checking) return
        checking = true
        error = null
        result = null
        info = null
        plan = null
        scope.launch {
            try {
                info = ModpackUpdateService.check(version)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = e.message ?: e::class.java.simpleName
            } finally {
                checking = false
            }
        }
    }

    fun makePlan() {
        if (planning) return
        planning = true
        error = null
        scope.launch {
            try {
                plan = ModpackUpdateService.plan(version)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = e.message ?: e::class.java.simpleName
            } finally {
                planning = false
            }
        }
    }

    fun apply() {
        if (applying) return
        applying = true
        error = null
        result = null
        progressText = ""
        applyJob = scope.launch {
            try {
                result = ModpackUpdateService.apply(version) { message -> progressText = message }
                status = runCatching { ModpackUpdateService.inspect(version) }.getOrNull()
                info = null
                plan = null
            } catch (e: CancellationException) {
                progressText = "已取消"
            } catch (e: Throwable) {
                error = e.message ?: e::class.java.simpleName
            } finally {
                applying = false
                applyJob = null
            }
        }
    }

    /** 取消正在执行的更新（对应进度条上的「取消」按钮） */
    fun cancelApply() {
        applyJob?.cancel()
    }

    fun rollback() {
        error = null
        scope.launch {
            try {
                val r = ModpackUpdateService.rollback(version)
                rollbackResult = if (r.ok) {
                    "回滚完成：${r.message}"
                } else {
                    "回滚失败：${r.message}"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = e.message ?: e::class.java.simpleName
            }
        }
    }

    fun dismissPlan() {
        plan = null
    }

    /** 计划弹窗点「执行」：关闭计划并弹出二次确认 */
    fun requestApplyConfirm() {
        plan = null
        showApplyConfirm = true
    }

    fun dismissApplyConfirm() {
        showApplyConfirm = false
    }

    fun confirmApply() {
        showApplyConfirm = false
        apply()
    }

    fun requestRollbackConfirm() {
        showRollbackConfirm = true
    }

    fun dismissRollbackConfirm() {
        showRollbackConfirm = false
    }

    fun confirmRollback() {
        showRollbackConfirm = false
        rollback()
    }
}
