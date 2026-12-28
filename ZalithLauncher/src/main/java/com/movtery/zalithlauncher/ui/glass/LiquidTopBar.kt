/*
 * XenoLauncher - unofficial community fork of ZalithLauncher2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Floating liquid-glass top bar, adapted from the LiquidBottomTabs catalog
 * component of Kyant0/AndroidLiquidGlass
 * (https://github.com/Kyant0/AndroidLiquidGlass, Apache License 2.0):
 * a sliding glass indicator with springy ("Q弹") press/drag motion,
 * recolored to follow the launcher color theme. Only used in
 * liquid-glass mode; the default theme keeps the original top bar.
 */

package com.movtery.zalithlauncher.ui.glass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Q弹弹簧：低阻尼回弹，苹果官方液态玻璃的按压手感。 */
private fun <T> qSpring() = spring<T>(
    dampingRatio = 0.42f,
    stiffness = Spring.StiffnessMediumLow
)

/** 左上角独立悬浮圆形玻璃按钮（返回/主页），按压 Q弹缩放。 */
@Composable
fun LiquidFloatingIconButton(
    painter: Painter,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.86f else 1f,
        animationSpec = qSpring(),
        label = "floatingButtonScale"
    )
    Box(
        modifier = modifier
            .size(42.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .glassScopeSurface(true, CircleShape, GlassScope.Buttons)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            modifier = Modifier.size(22.dp),
            painter = painter,
            contentDescription = contentDescription
        )
    }
}

/** 标题悬浮胶囊：跟在左上角按钮后面的一串字，玻璃打底保证可读。 */
@Composable
fun LiquidFloatingTitle(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .glassScopeSurface(true, RoundedCornerShape(50), GlassScope.TopBar)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

data class LiquidTabItem(val painter: Painter, val label: String)

/**
 * 右上角悬浮液态栏（苹果底栏 LiquidBottomTabs 的做法搬到顶栏）：
 * 胶囊玻璃容器 + 可拖动的玻璃指示器，拖到哪项松手就切到哪项，
 * 点按也可以；指示器移动带 Q弹弹簧，颜色跟随颜色主题 primary。
 * [selectedIndex] 为 -1 时不显示指示器（如首页）。
 */
@Composable
fun LiquidTabBar(
    items: List<LiquidTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val style = glassStyleRecipe(com.movtery.zalithlauncher.setting.AllSettings.glassStyle.state)
    val itemWidth = 62.dp
    val density = LocalDensity.current
    val itemWidthPx = with(density) { itemWidth.toPx() }

    var dragging by remember { mutableStateOf(false) }
    var dragCenterPx by remember { mutableFloatStateOf(0f) }

    val targetCenterPx = when {
        dragging -> dragCenterPx
        selectedIndex >= 0 -> (selectedIndex + 0.5f) * itemWidthPx
        else -> -itemWidthPx
    }
    val indicatorCenterPx by animateFloatAsState(
        targetCenterPx,
        animationSpec = if (dragging) spring(stiffness = Spring.StiffnessHigh) else qSpring(),
        label = "liquidTabIndicator"
    )
    val indicatorScale by animateFloatAsState(
        if (dragging) 1.1f else 1f,
        animationSpec = qSpring(),
        label = "liquidTabIndicatorScale"
    )
    val containerScale by animateFloatAsState(
        if (dragging) 1.03f else 1f,
        animationSpec = qSpring(),
        label = "liquidTabContainerScale"
    )

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = containerScale; scaleY = containerScale }
            .height(54.dp)
            .width(itemWidth * items.size + 8.dp)
            // 真液态玻璃底栏配方：强折射+鲜艳度+高光+内阴影，中性染色不带主题色
            .glassSurface(
                RoundedCornerShape(50),
                config = LocalGlassConfig.current.copy(
                    blurRadius = 8f,
                    refractionHeight = 24f,
                    refractionAmount = 24f,
                    saturation = style.saturation,
                    tintAlpha = 0.18f,
                    highlightIntensity = style.highlight,
                    borderWidth = 1f,
                    shadowRadius = 20f,
                    innerShadowRadius = style.innerShadowRadius + 6f,
                    innerShadowAlpha = style.innerShadowAlpha,
                    chromaticAberration = false,
                    depthEffect = true
                ),
                tint = scheme.surface,
                scope = GlassScope.TopBar
            )
            .pointerInput(items.size) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragCenterPx = offset.x.coerceIn(itemWidthPx / 2, itemWidthPx * items.size - itemWidthPx / 2)
                    },
                    onDragEnd = {
                        dragging = false
                        val index = (dragCenterPx / itemWidthPx).toInt()
                            .coerceIn(0, items.lastIndex)
                        onSelect(index)
                    },
                    onDragCancel = { dragging = false }
                ) { change, _ ->
                    dragCenterPx = change.position.x
                        .coerceIn(itemWidthPx / 2, itemWidthPx * items.size - itemWidthPx / 2)
                }
            }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        // 滑动玻璃指示器
        if (selectedIndex >= 0 || dragging) {
            val indicatorWidth = 58.dp
            val indicatorWidthPx = with(density) { indicatorWidth.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (indicatorCenterPx - indicatorWidthPx / 2).roundToInt(),
                            y = 0
                        )
                    }
                    .size(width = indicatorWidth, height = 46.dp)
                    .graphicsLayer { scaleX = indicatorScale; scaleY = indicatorScale }
                    .background(Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                    .glassSurface(
                        RoundedCornerShape(50),
                        config = LocalGlassConfig.current.copy(
                            blurRadius = style.blur,
                            refractionHeight = style.refractionHeight,
                            refractionAmount = style.refractionAmount,
                            saturation = style.saturation,
                            tintAlpha = 0.25f,
                            highlightIntensity = style.highlight,
                            borderWidth = 1f,
                            shadowRadius = 12f,
                            innerShadowRadius = style.innerShadowRadius,
                            innerShadowAlpha = style.innerShadowAlpha,
                            depthEffect = style.depth
                        ),
                        tint = Color.White,
                        scope = GlassScope.Buttons
                    )
            )
        }
        Row(
            modifier = Modifier.width(itemWidth * items.size),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                Column(
                    modifier = Modifier
                        .width(itemWidth)
                        .height(54.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelect(index) }
                        .semantics {
                            role = Role.Tab
                            this.selected = selected
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        modifier = Modifier.size(21.dp),
                        painter = item.painter,
                        contentDescription = item.label,
                        tint = if (selected) scheme.primary else scheme.onSurface
                    )
                    Text(
                        text = item.label,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = if (selected) scheme.primary else scheme.onSurface
                    )
                }
            }
        }
    }
}

data class LiquidFloatingTab(val iconRes: Int, val labelRes: Int)

/**
 * 悬浮横向液态栏：设置/下载的左侧竖栏移到顶栏下方时的样子。
 * 胶囊玻璃容器 + 横向滑动，选中项是主题按钮色胶囊。
 */
@Composable
fun LiquidFloatingTabRow(
    tabs: List<LiquidFloatingTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val style = glassStyleRecipe(com.movtery.zalithlauncher.setting.AllSettings.glassStyle.state)
    val alhStyle = com.movtery.zalithlauncher.setting.AllSettings.glassNavStyleAlh.state
    val smallCapsule = com.movtery.zalithlauncher.setting.AllSettings.glassNavSmallCapsule.state
    var rowWidth by androidx.compose.runtime.remember { mutableStateOf(0) }
    var pressed by androidx.compose.runtime.remember { mutableStateOf(false) }
    val labelsOnPress = com.movtery.zalithlauncher.setting.AllSettings.glassNavLabelsOnPress.state
    val showLabels = !labelsOnPress || pressed
    // 跟手弹性：拖动时选中泡跟手指走，松手弹簧吸附到最近项
    var dragOffset by androidx.compose.runtime.remember { mutableStateOf(0f) }
    val animatedOffset by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) dragOffset else 0f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.55f,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
        ),
        label = "navDragOffset"
    )
    Row(
        modifier = modifier
            .padding(horizontal = 10.dp, vertical = 2.dp)
            .background(scheme.surfaceVariant.copy(alpha = if (LocalGlassEnabled.current) 0f else com.movtery.zalithlauncher.setting.LauncherSettings.launcherBackgroundOpacity.state / 100f), RoundedCornerShape(50))
            .glassSurface(
                RoundedCornerShape(50),
                config = LocalGlassConfig.current.copy(
                    blurRadius = if (alhStyle) 2f else 8f,
                    refractionHeight = 20f,
                    refractionAmount = 20f,
                    saturation = minOf(style.saturation, 1.2f),
                    tintAlpha = if (alhStyle) 0.3f else 0.18f,
                    highlightIntensity = style.highlight,
                    borderWidth = 1f,
                    shadowRadius = 16f,
                    innerShadowRadius = style.innerShadowRadius + 4f,
                    innerShadowAlpha = style.innerShadowAlpha,
                    depthEffect = true,
                    chromaticAberration = alhStyle
                ),
                tint = scheme.surface,
                scope = GlassScope.TopBar
            )
            .onSizeChanged { rowWidth = it.width }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    pressed = true
                    try { awaitRelease() } finally { pressed = false }
                })
            }
            .pointerInput(tabs.size, rowWidth) {
                // 拖动滑动切换：在栏上横向拖，手指到哪项就切哪项
                detectHorizontalDragGestures(
                    onDragStart = { pressed = true },
                    onDragEnd = { pressed = false; dragOffset = 0f },
                    onDragCancel = { pressed = false; dragOffset = 0f }
                ) { change, dragAmount ->
                    dragOffset += dragAmount
                    if (rowWidth > 0 && tabs.isNotEmpty()) {
                        val itemW = rowWidth.toFloat() / tabs.size
                        val idx = (selectedIndex + (dragOffset / itemW).toInt())
                            .coerceIn(0, tabs.lastIndex)
                        if (idx != selectedIndex) {
                            onSelect(idx)
                            dragOffset -= (idx - selectedIndex) * itemW
                        }
                    }
                    change.consume()
                }
            }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEachIndexed { index, tab ->
            val selected = index == selectedIndex
            if (alhStyle) {
                // 图3式：图标上字下；只有玻璃泡跟手移动，图标文字不动
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .weight(1f)
                        .zIndex(if (selected) 1f else 0f)
                        .clickable { onSelect(index) }
                ) {
                    if (selected) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer(
                                    scaleX = 1f,
                                    scaleY = 1f,
                                    translationX = animatedOffset
                                )
                                .glassSurface(
                                    RoundedCornerShape(50),
                                    config = LocalGlassConfig.current.copy(
                                        blurRadius = 2f,
                                        refractionHeight = 24f,
                                        refractionAmount = 32f,
                                        saturation = 1.6f,
                                        tintAlpha = 0.3f,
                                        highlightIntensity = 1f,
                                        borderWidth = 1f,
                                        shadowRadius = 18f,
                                        innerShadowRadius = 12f,
                                        innerShadowAlpha = 0.3f,
                                        depthEffect = true,
                                        chromaticAberration = true
                                    ),
                                    tint = Color.White,
                                    scope = GlassScope.TopBar
                                )
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = if (smallCapsule) 1.dp else 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Icon(
                            modifier = Modifier.size(if (smallCapsule) 16.dp else if (LocalGlassEnabled.current) 16.dp else 22.dp),
                            painter = painterResource(tab.iconRes),
                            contentDescription = stringResource(tab.labelRes),
                            tint = scheme.onSurface
                        )
                        if (showLabels && !smallCapsule) {
                            Text(
                                text = stringResource(tab.labelRes),
                                fontSize = if (LocalGlassEnabled.current) 9.sp else 11.sp,
                                color = scheme.onSurface,
                                softWrap = false,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (selected) scheme.primaryContainer else Color.Transparent,
                            RoundedCornerShape(50)
                        )
                        .clickable { onSelect(index) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        modifier = Modifier.size(18.dp),
                        painter = painterResource(tab.iconRes),
                        contentDescription = stringResource(tab.labelRes),
                        tint = if (selected) scheme.onPrimaryContainer else scheme.onSurface
                    )
                    Text(
                        text = stringResource(tab.labelRes),
                        fontSize = 12.sp,
                        color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                        softWrap = false
                    )
                }
            }
        }
    }
}
