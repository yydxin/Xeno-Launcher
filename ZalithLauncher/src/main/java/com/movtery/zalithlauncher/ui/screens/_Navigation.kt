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

package com.movtery.zalithlauncher.ui.screens

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.scene.Scene
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.utils.animation.SwapClock
import com.movtery.zalithlauncher.utils.animation.SwapTimeline
import kotlin.reflect.KClass

/**
 * 兼容嵌套NavDisplay的返回事件处理
 */
fun <E: TitledNavKey> onBack(currentBackStack: NavBackStack<E>) {
    when (val key = currentBackStack.lastOrNull()) {
        //普通的屏幕，直接退出当前堆栈的上层
        is NormalNavKey -> currentBackStack.removeLastOrNull()
        is BackStackNavKey<*> -> {
            if (key.backStack.size <= 1) {
                //嵌套屏幕的堆栈处于最后一个屏幕的状态
                //可以退出当前堆栈的上层了
                currentBackStack.removeLastOrNull()
            } else {
                //退出子堆栈的上层屏幕
                key.backStack.removeLastOrNull()
            }
        }
    }
}

fun <E: TitledNavKey> NavBackStack<E>.navigateOnce(key: E) {
    if (key == lastOrNull()) return //防止反复加载
    clearWith(key)
}

fun <E: TitledNavKey> NavBackStack<E>.navigateTo(screenKey: E, useClassEquality: Boolean = false) {
    val current = lastOrNull()
    if (useClassEquality) {
        if (current != null && screenKey::class == current::class) return //防止反复加载
    } else {
        if (screenKey == current) return //防止反复加载
    }
    // 栈里已有同类 key 先移除，避免 Key used multiple times 崩溃
    removeIf { it::class == screenKey::class }
    add(screenKey)
}

fun <E: TitledNavKey> NavBackStack<E>.removeAndNavigateTo(remove: KClass<*>, screenKey: E, useClassEquality: Boolean = false) {
    removeIf { key ->
        key::class == remove
    }
    navigateTo(screenKey, useClassEquality)
}

fun <E: TitledNavKey> NavBackStack<E>.removeAndNavigateTo(removes: List<KClass<*>>, screenKey: E, useClassEquality: Boolean = false) {
    removeIf { key ->
        key::class in removes
    }
    navigateTo(screenKey, useClassEquality)
}

/**
 * 清除所有栈，并加入指定的key
 */
fun <E: TitledNavKey> NavBackStack<E>.clearWith(navKey: E) {
    val targetClass = navKey::class.java
    if (none { it::class.java == targetClass }) {
        //提前加入，避免让 Nav3 看到空帧
        add(navKey)
    }
    removeIf { it::class.java != targetClass }
}

/**
 * 清除指定的key
 */
fun <E: TitledNavKey> NavBackStack<E>.clearKeys(vararg navKeys: E) {
    val classes = navKeys.map { it::class.java }
    removeIf { it::class.java in classes }
}

fun <E: TitledNavKey> NavBackStack<E>.addIfEmpty(navKey: E) {
    if (isEmpty()) {
        add(navKey)
    }
}

@Composable
fun rememberSwapTween(): FiniteAnimationSpec<Float> {
    val level = LauncherSettings.launcherAnimateSpeedLevel.state
    return remember(level) {
        tween(durationMillis = SwapTimeline.time(SwapTimeline.CONTENT_BASE))
    }
}

/**
 * 串行页面切换编排
 */
@Composable
fun <T : Any> rememberTransitionSpec(): AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform {
    val level = LauncherSettings.launcherAnimateSpeedLevel.state
    val style = com.movtery.zalithlauncher.setting.AllSettings.animationStyle.state
    val glass = com.movtery.zalithlauncher.ui.glass.LocalGlassEnabled.current
    return remember(level, style, glass) {
        val transform: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform = {
            val duration = SwapTimeline.time(SwapTimeline.CONTENT_BASE)
            when (style) {
                com.movtery.zalithlauncher.setting.enums.AnimationStyle.SLIDE -> {
                    // 按切换顺序定方向：往后切从右进，往前切从左进
                    val order = listOf(
                        "Render", "Appearance", "GlassStudio", "Game", "Control", "Gesture",
                        "Launcher", "JavaManager", "ControlManager", "AboutInfo",
                        "GameDownload", "ModPack", "Mod", "ResourcePack", "Save", "Shader",
                        "SearchId", "Favorites", "Home", "FileManager", "Multiplayer",
                        "Download", "Settings"
                    )
                    fun idx(s: Any?): Int {
                        val name = s.toString()
                        return order.indexOfFirst { name.contains(it) }
                    }
                    val forward = idx(targetState) >= idx(initialState)
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(tween(duration)) { dir * it / 3 } + fadeIn(tween(duration)) +
                        if (glass) scaleIn(tween(duration), initialScale = 0.97f) else fadeIn(snap())) togetherWith
                        (slideOutHorizontally(tween(duration)) { -dir * it / 3 } + fadeOut(tween(duration)) +
                            if (glass) scaleOut(tween(duration), targetScale = 0.98f) else fadeOut(snap()))
                }
                com.movtery.zalithlauncher.setting.enums.AnimationStyle.VERTICAL -> {
                    // 点上面的按钮动画从上往下，点下面的从下往上
                    val order = listOf(
                        "Render", "Appearance", "GlassStudio", "Game", "Control", "Gesture",
                        "Launcher", "JavaManager", "ControlManager", "AboutInfo",
                        "GameDownload", "ModPack", "Mod", "ResourcePack", "Save", "Shader",
                        "SearchId", "Favorites", "Home", "FileManager", "Multiplayer",
                        "Download", "Settings"
                    )
                    fun idx(s: Any?): Int = order.indexOfFirst { s.toString().contains(it) }
                    val dir = if (idx(targetState) >= idx(initialState)) 1 else -1
                    (slideInVertically(tween(duration)) { dir * it / 3 } + fadeIn(tween(duration)) +
                        if (glass) scaleIn(tween(duration), initialScale = 0.97f) else fadeIn(snap())) togetherWith
                        (slideOutVertically(tween(duration)) { -dir * it / 3 } + fadeOut(tween(duration)) +
                            if (glass) scaleOut(tween(duration), targetScale = 0.98f) else fadeOut(snap()))
                }
                com.movtery.zalithlauncher.setting.enums.AnimationStyle.SCALE ->
                    (scaleIn(tween(duration), initialScale = 0.92f) + fadeIn(tween(duration))) togetherWith
                        (scaleOut(tween(duration), targetScale = 1.04f) + fadeOut(tween(duration)))
                com.movtery.zalithlauncher.setting.enums.AnimationStyle.RISE ->
                    (slideInVertically(tween(duration)) { it / 4 } + fadeIn(tween(duration)) +
                        if (glass) scaleIn(tween(duration), initialScale = 0.96f) else fadeIn(snap())) togetherWith
                        (slideOutVertically(tween(duration)) { -it / 6 } + fadeOut(tween(duration)))
                com.movtery.zalithlauncher.setting.enums.AnimationStyle.ONESHOT ->
                    // 一镜到底（测试）：缩放+滑动连续推进
                    (scaleIn(tween(duration * 2), initialScale = 0.85f) + slideInHorizontally(tween(duration * 2)) { it / 2 } + fadeIn(tween(duration))) togetherWith
                        (scaleOut(tween(duration * 2), targetScale = 1.15f) + slideOutHorizontally(tween(duration * 2)) { -it / 2 } + fadeOut(tween(duration)))
                com.movtery.zalithlauncher.setting.enums.AnimationStyle.NONE ->
                    fadeIn(snap()) togetherWith fadeOut(snap())
                else -> {
                    if (glass) {
                        // 玻璃模式串行淡入会重影，直接瞬时切换
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        val window = SwapClock.record(initialState, targetState)
                        ContentTransform(
                            fadeIn(animationSpec = snap(delayMillis = window.enterDelayMillis)),
                            fadeOut(animationSpec = snap(delayMillis = window.exitDelayMillis)),
                        )
                    }
                }
            }
        }
        transform
    }
}