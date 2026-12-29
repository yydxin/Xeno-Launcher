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

import android.content.Intent
import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.ViewGroup
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.movtery.zalithlauncher.game.launch.GameService
import com.movtery.zalithlauncher.terracotta.TerracottaVPNService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch


internal fun VMActivity.captureMagnifierFrame() {
    if (!vmViewModel.inputMagnifierState.isVisible) return
    val textureView = gameTextureView ?: return
    val width = textureView.width
    val height = textureView.height
    if (!textureView.isAvailable || width <= 0 || height <= 0) return

    val bitmap = magnifierBitmap
        ?.takeIf { it.width == width && it.height == height }
        ?: createBitmap(width, height).also {
            magnifierBitmap = it
            magnifierFrame = it.asImageBitmap()
        }
    val captured = runCatching {
        textureView.getBitmap(bitmap)
    }.getOrNull() ?: return

    if (magnifierFrame == null) magnifierFrame = captured.asImageBitmap()
    magnifierFrameVersion++
}

/**
 * 尺寸刷新的参照屏幕尺寸
 * 自定义分辨率下游戏 Surface 不再铺满全屏，其视图尺寸不能作为参照，此时优先使用全屏布局尺寸
 */
internal fun VMActivity.referenceScreenSize(fallback: IntSize): IntSize {
    return vmViewModel.screenSize.value.takeIf { it.width > 0 && it.height > 0 } ?: fallback
}

internal fun VMActivity.cancelPendingSurfaceLaunch() {
    if (vmViewModel.isRunning) return
    surfaceLaunchJob?.cancel()
    surfaceLaunchJob = null
}

/**
 * 汇合 Session、Surface、首次有效尺寸和前台状态，确保首次启动只执行一次。
 */
internal fun VMActivity.tryStartGame() {
    if (vmViewModel.isRunning || surfaceLaunchJob?.isActive == true) return
    val layout = vmViewModel.currentLayout ?: return
    if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
    val surfaceTexture = availableSurfaceTexture ?: return
    val generation = surfaceGeneration

    surfaceLaunchJob = lifecycleScope.launch {
        // 开始启动前获取到有效的屏幕大小
        val screenSize = vmViewModel.awaitValidScreenSize()
        if (!canStartGame(layout, surfaceTexture, generation)) return@launch

        val currentSize = refreshWindowSize(
            screenSize = screenSize,
            handler = layout.session.handler
        )
        if (!canStartGame(layout, surfaceTexture, generation)) return@launch

        // 在确认仍满足条件后，将启动视为已开始
        // 后续 Surface 重建走复用路径
        vmViewModel.isRunning = true
        val surface = Surface(surfaceTexture)
        lifecycleScope.launch(Dispatchers.Default) {
            layout.session.handler.execute(
                surface = surface,
                screenSize = currentSize,
                scope = lifecycleScope
            )
        }
    }
}

internal fun VMActivity.canStartGame(
    layout: VMOperation.Layout,
    surfaceTexture: SurfaceTexture,
    generation: Long
): Boolean {
    return !vmViewModel.isRunning &&
            vmViewModel.currentLayout === layout &&
            availableSurfaceTexture === surfaceTexture &&
            surfaceGeneration == generation &&
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
}

internal fun VMActivity.stopAllService() {
    stopService(Intent(this, GameService::class.java))
    if (TerracottaVPNService.isRunning()) {
        //停止指令必须用 stopService 下发
        stopService(Intent(this, TerracottaVPNService::class.java))
    }
}
