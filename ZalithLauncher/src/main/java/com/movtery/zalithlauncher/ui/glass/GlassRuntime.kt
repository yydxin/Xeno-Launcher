/*
 * XenoLauncher - unofficial community fork of ZalithLauncher2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.ui.glass

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.IntSize
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import kotlinx.coroutines.flow.collectLatest

/** 只限制背景重新录制；内容布局、触摸与滚动仍按系统帧率运行。 */
internal class GlassFrameLimiter {
    private var lastRecorded = Long.MIN_VALUE

    fun shouldRecord(now: Long, throttled: Boolean): Boolean {
        if (!throttled || lastRecorded == Long.MIN_VALUE || now - lastRecorded >= 33_000_000L) {
            lastRecorded = now
            return true
        }
        return false
    }
}

@Stable
internal class GlassScrollRuntime : NestedScrollConnection {
    var lastScrollNanos by mutableLongStateOf(0L)
    var frameNanos by mutableLongStateOf(0L)

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (consumed != Offset.Zero || available != Offset.Zero) {
            lastScrollNanos = SystemClock.elapsedRealtimeNanos()
        }
        return Offset.Zero
    }
}

private val LocalGlassScroll = staticCompositionLocalOf<GlassScrollRuntime?> { null }

@Composable
fun GlassRuntimeHost(enabled: Boolean, content: @Composable () -> Unit) {
    RegisterNativeGlassBridge()
    val runtime = remember { GlassScrollRuntime() }
    val throttle = enabled && LocalGlassConfig.current.throttleWhileScrolling
    LaunchedEffect(runtime, throttle) {
        if (throttle) snapshotFlow { runtime.lastScrollNanos }.collectLatest { last ->
            if (last != 0L) {
                // 连续拖动和惯性滚动均会刷新 last；静止后补一帧恢复全速。
                // 1.0.32：frameNanos 只按背景重录的 33ms 节奏更新——以前每帧都更新，
                // 背景层每帧全屏重画一遍；现在重录/刷新频率不变（仍是 33ms），
                // 中间帧不再触发整屏背景重绘，玻璃效果参数与画面不变。
                var lastFrameSet = 0L
                do {
                    withFrameNanos {
                        if (it - lastFrameSet >= 33_000_000L) {
                            lastFrameSet = it
                            runtime.frameNanos = it
                        }
                    }
                } while (SystemClock.elapsedRealtimeNanos() - runtime.lastScrollNanos < 120_000_000L)
                // 静止后补最后一帧，保证玻璃采样到最终位置
                withFrameNanos { runtime.frameNanos = it }
            }
        }
    }
    CompositionLocalProvider(LocalGlassScroll provides runtime) {
        Box(Modifier.fillMaxSize().then(if (throttle) Modifier.nestedScroll(runtime) else Modifier)) {
            content()
            GlassToastHost()
        }
    }
}

/** 背景层录制状态：跨重组保留，避免每次重组都误判为未录制而全屏重录。 */
private class GlassBackgroundRecordState {
    var size: IntSize = IntSize.Zero
    var contentKey: Any? = null
    var recorded: Boolean = false
}

/**
 * 必须只挂在纯背景节点；缓存层与采样该背景的玻璃表面不能互相嵌套。
 *
 * [staticContent] 为 true 时（静态壁纸/无壁纸渐变），背景像素不会自己变化：
 * 只在尺寸或 [contentKey]（壁纸文件/模糊/不透明度/主题色/图片加载完成等）
 * 变化时重新录制，滚动和页面动画期间不再每 33ms 全屏重录一遍。
 * 玻璃采样的是同一张缓存层 + 坐标偏移，画面与效果完全不变。
 * 视频/动图壁纸传 false，保持原来的限频录制。
 */
@Composable
fun Modifier.throttledGlassBackground(
    backdrop: LayerBackdrop,
    staticContent: Boolean = false,
    contentKey: Any? = null
): Modifier {
    val runtime = LocalGlassScroll.current
    val throttle = LocalGlassConfig.current.throttleWhileScrolling
    val wallpaper = LocalGlassWallpaper.current
    val cache = rememberGraphicsLayer()
    DisposableEffect(wallpaper, cache) {
        wallpaper?.layer = cache
        onDispose { wallpaper?.let { if (it.layer === cache) it.layer = null } }
    }
    val limiter = remember(cache) { GlassFrameLimiter() }
    val recordState = remember(cache) { GlassBackgroundRecordState() }
    return onGloballyPositioned {
        val rect = androidx.compose.ui.geometry.Rect(it.positionOnScreen(),
            androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat()))
        if (wallpaper != null && wallpaper.geometry != rect) {
            wallpaper.geometry = rect
        }
    }.drawWithContent {
        // 静态壁纸背景层不需要随滚动重画：不订阅帧时钟，滚动时整屏背景层
        // 不再每帧/每 33ms 重绘。视频/动图壁纸仍订阅，保证画面更新。
        if (!staticContent) runtime?.frameNanos
        val now = SystemClock.elapsedRealtimeNanos()
        val scrolling = throttle && runtime != null && runtime.lastScrollNanos != 0L &&
                now - runtime.lastScrollNanos < 120_000_000L
        val currentSize = IntSize(size.width.toInt(), size.height.toInt())
        val needRecord = !recordState.recorded ||
            recordState.size != currentSize ||
            recordState.contentKey != contentKey ||
            (!staticContent && limiter.shouldRecord(now, scrolling))
        if (needRecord) {
            cache.record { this@drawWithContent.drawContent() }
            recordState.size = currentSize
            recordState.contentKey = contentKey
            recordState.recorded = true
        }
        drawLayer(cache)
    }.layerBackdrop(backdrop)
}
