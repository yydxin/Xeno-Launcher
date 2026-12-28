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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.movtery.zalithlauncher.setting.AllSettings

/** 当前生效的档位（由 MainActivity 的 Provider 计算后下发） */
val LocalGlassTier = staticCompositionLocalOf { GlassTier.FROST }

/**
 * 给任意表面套上液态玻璃（1.0.15 按 Kyant0/AndroidLiquidGlass 官方 catalog 配方重置）。
 *
 * 效果链顺序与官方一致：`colorControls`（鲜艳度）→ `blur` → `lens`（折射/色散），
 * 再叠染色面、高光、外阴影与内阴影。染色适配启动器内置颜色主题：以主题
 * surface 为底、混入 primaryContainer/primary（见 [themeGlassFill]），换颜色主题
 * 玻璃跟着换色，深色主题自动变深；[tint] 显式传入时以它为准。
 *
 * - 档位 [GlassTier.FROST] 或没有 backdrop 时原样返回，调用方走磨砂降级，绝不崩溃；
 * - 不在 drawBackdrop 外再套同形 clip，否则库自带的外阴影/高光会被裁掉；
 *   Material 组件（Card/Button/Surface）自身会按 shape 裁内容。
 */
@Composable
fun Modifier.glassSurface(
    shape: Shape,
    config: GlassConfig = LocalGlassConfig.current,
    tint: Color? = null,
    tier: GlassTier = LocalGlassTier.current,
    backdrop: com.kyant.backdrop.backdrops.LayerBackdrop? = LocalGlassBackdrop.current,
    plainHighlight: Boolean = false,
    scope: GlassScope = GlassScope.Cards
): Modifier {
    val fill = tint ?: themeGlassFill(scope)
    // 1.0.31 流畅度优化（不砍效果）：drawBackdrop 的各 lambda 与高光/阴影对象
    // 按 config/shape/fill 记住。以前每次重组都新建 lambda，backdrop 节点
    // update 后整块玻璃重绘；参数没变时现在可直接复用，滚动/动画帧少做无谓重绘。
    // 模糊/折射/高光/阴影参数与原来完全一致，视觉不变。
    val shapeProvider = remember(shape) { { shape } }
    val highlightProvider = remember(config, plainHighlight) {
        {
            if (config.highlightIntensity > 0f && config.borderWidth > 0f) Highlight(
                width = config.borderWidth.dp,
                alpha = config.highlightIntensity.coerceIn(0f, 1f),
                // 高光保持中性白：颜色主题只适配按钮，不染整片玻璃
                style = if (plainHighlight) HighlightStyle.Plain(color = Color.White.copy(alpha = 0.38f))
                else HighlightStyle.Default(color = Color.White.copy(alpha = 0.5f))
            ) else null
        }
    }
    val shadowProvider = remember(config) {
        { if (config.shadowRadius > 0f) Shadow(radius = config.shadowRadius.dp) else null }
    }
    val innerShadowProvider = remember(config) {
        {
            if (config.innerShadowRadius > 0f && config.innerShadowAlpha > 0f) InnerShadow(
                radius = config.innerShadowRadius.dp,
                color = Color.Black.copy(alpha = 0.15f),
                alpha = config.innerShadowAlpha
            ) else null
        }
    }
    val effects = remember(config, tier, shape) {
        val effectBlock: BackdropEffectScope.() -> Unit = {
            // 顺序固定：鲜艳度 → 模糊 → 折射，与官方 LiquidButton/LiquidBottomTabs 一致
            colorControls(brightness = config.brightness, saturation = config.saturation)
            if (config.blurRadius > 0f) blur(config.blurRadius.dp.toPx())
            // lens 只支持 CornerBasedShape / RoundedRectangularShape；其它形状传进去会在
            // 绘制阶段抛 UnsupportedOperationException（整个进程闪退），所以这里再兜一层。
            // refractionAmount 是像素量：旧版误传 0..1 强度，几乎没有折射（1.0.15 已改 dp）。
            if (tier == GlassTier.AGSL && shape is CornerBasedShape) {
                // 折射带不能盖满小组件：高度钳到短边的 35%，否则整张卡都在扭曲
                // （首页账号卡/顶栏就是这样糊的），边缘留折射、中间保持清晰。
                val maxHeightPx = size.minDimension * 0.35f
                lens(
                    refractionHeight = minOf(config.refractionHeight.dp.toPx(), maxHeightPx),
                    refractionAmount = minOf(config.refractionAmount.dp.toPx(), maxHeightPx * 1.5f),
                    depthEffect = config.depthEffect,
                    chromaticAberration = config.chromaticAberration
                )
            }
        }
        effectBlock
    }
    val onDrawSurface = remember(fill, config.tintAlpha) {
        val drawBlock: DrawScope.() -> Unit = {
            drawRect(color = fill.copy(alpha = config.tintAlpha))
        }
        drawBlock
    }

    // 1.0.34：整个 drawBackdrop 修饰符记住。库内部每次调用都新建 ShapeProvider，
    // 其 equals 是引用比较，元素每次重组都被判为变化 → update() →
    // invalidateDrawCache() → 整条模糊/鲜艳度/折射 RenderEffect 链重建并让
    // 玻璃层失效。设置页几十个玻璃组件滚动/动画时反复付这笔账，是掉帧主因之一。
    // 参数对象全是上面 remember 的，键不变就复用同一修饰符，库内部不再误判；
    // 任一参数真变了键跟着变，效果照常更新。视觉与效果参数完全不变。
    val backdropModifier = remember(
        backdrop, shapeProvider, highlightProvider, shadowProvider,
        innerShadowProvider, effects, onDrawSurface
    ) {
        if (backdrop == null || tier == GlassTier.FROST) Modifier
        else Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = shapeProvider,
            highlight = highlightProvider,
            shadow = shadowProvider,
            innerShadow = innerShadowProvider,
            effects = effects,
            onDrawSurface = onDrawSurface
        )
    }

    if (backdrop == null || tier == GlassTier.FROST) return this

    return this
        .then(GlassPositionInvalidation)
        .then(backdropModifier)
}

/**
 * 颜色主题只适配按钮：按钮玻璃带主题按钮色（primaryContainer，
 * 与默认主题的「取消/确认」按钮同色）；顶栏/侧栏/卡片/对话框的
 * 玻璃本体保持中性 surface 色，换颜色主题不会整片玻璃变色。
 */
@Composable
private fun themeGlassFill(scope: GlassScope): Color {
    val scheme = MaterialTheme.colorScheme
    return when (scope) {
        GlassScope.Buttons -> scheme.primaryContainer
        GlassScope.TopBar, GlassScope.SideBar,
        GlassScope.Dialogs, GlassScope.Cards -> scheme.surface
    }
}

/**
 * 磨砂降级：低版本（<31）没有 RenderEffect 时，用半透明染色 + 描边模拟毛玻璃。
 * 染色同样跟随主题 surface 色，深色主题不再发白。
 */
@Composable
fun Modifier.frostedSurface(
    shape: Shape,
    config: GlassConfig = LocalGlassConfig.current,
    scope: GlassScope = GlassScope.Cards
): Modifier {
    val base = themeGlassFill(scope)
    // 渐变刷子按颜色/参数记住，避免每次重组新建导致背景重绘（视觉不变）
    val brush = remember(base, config.tintAlpha) {
        Brush.linearGradient(listOf(
            base.copy(alpha = (config.tintAlpha + 0.32f).coerceAtMost(0.75f)),
            base.copy(alpha = (config.tintAlpha + 0.2f).coerceAtMost(0.65f))
        ))
    }
    val frostedModifier = remember(shape, brush, config.borderWidth, config.highlightIntensity) {
        Modifier
            .clip(shape)
            .background(brush)
            .then(if (config.borderWidth > 0f) Modifier.border(
                config.borderWidth.dp,
                Color.White.copy(alpha = (config.highlightIntensity * 0.3f).coerceIn(0f, 0.6f)), shape
            ) else Modifier)
    }
    return this.then(frostedModifier)
}

/**
 * 按场景套用官方配方比例（以工坊参数为基准缩放，工坊调参对所有场景生效）：
 * - 按钮/芯片：官方 LiquidButton blur 2、lens(12, 24)
 * - 顶栏/侧栏：官方导航栏 blur 4、lens(16, 32)
 * - 卡片：blur 8、lens(24, 32)（基准本身）
 * - 对话框：官方 DialogContent blur 16、lens(24, 48, depth)、Plain 高光、染色更实
 */
private fun GlassConfig.forScope(scope: GlassScope, style: Int = 0): GlassConfig = when (scope) {
    GlassScope.Buttons -> {
        val s = glassStyleRecipe(style)
        copy(
            // 按钮色保底：工坊染色调到 0 时按钮仍带主题按钮色
            tintAlpha = maxOf(tintAlpha, s.tintAlpha, 0.3f),
            blurRadius = s.blur,
            refractionHeight = s.refractionHeight.coerceAtMost(12f),
            refractionAmount = s.refractionAmount.coerceAtMost(24f),
            saturation = s.saturation,
            highlightIntensity = s.highlight,
            innerShadowRadius = s.innerShadowRadius,
            innerShadowAlpha = s.innerShadowAlpha,
            depthEffect = s.depth,
            shadowRadius = shadowRadius * 0.5f
        )
    }
    GlassScope.TopBar, GlassScope.SideBar -> copy(
        blurRadius = blurRadius * 0.5f,
        refractionHeight = (refractionHeight * (2f / 3f)).coerceAtMost(12f),
        refractionAmount = refractionAmount.coerceAtMost(20f),
        // 顶栏压在亮壁纸上，染色太淡图标/标题看不清
        tintAlpha = tintAlpha.coerceAtLeast(0.45f),
        innerShadowRadius = innerShadowRadius.coerceAtMost(6f),
        innerShadowAlpha = innerShadowAlpha.coerceAtMost(0.18f),
        shadowRadius = shadowRadius * 0.5f
    )
    GlassScope.Dialogs -> copy(
        blurRadius = blurRadius * 2f,
        refractionAmount = refractionAmount * 1.5f,
        depthEffect = true,
        tintAlpha = tintAlpha.coerceAtLeast(0.4f),
        innerShadowRadius = innerShadowRadius.coerceAtMost(10f),
        innerShadowAlpha = innerShadowAlpha.coerceAtMost(0.22f)
    )
    // 卡片（账号卡/版本卡/设置卡）折射只留边缘，染色保底保证文字可读；
    // 模糊减半：设置/关于列表卡片多，blur 是最贵的一步，减半样子几乎不变
    GlassScope.Cards -> copy(
        // 恢复完整玻璃：阴影/内阴影/模糊不砍（18 为掉帧砍过，效果变差，用户要求改回）
        blurRadius = maxOf(blurRadius, 2f),
        refractionHeight = refractionHeight.coerceIn(16f, 24f),
        refractionAmount = refractionAmount.coerceIn(24f, 32f),
        saturation = maxOf(saturation, 1.1f),
        tintAlpha = tintAlpha.coerceAtLeast(0.3f)
    )
}


/** 玻璃样式（工坊可切换）：决定按钮/拖动条/悬浮栏的液态质感配方。 */
data class GlassStyleRecipe(
    val blur: Float, val refractionHeight: Float, val refractionAmount: Float,
    val saturation: Float, val tintAlpha: Float, val highlight: Float,
    val innerShadowRadius: Float, val innerShadowAlpha: Float, val depth: Boolean
)

fun glassStyleRecipe(style: Int): GlassStyleRecipe = when (style) {
    1 -> GlassStyleRecipe(1f, 10f, 18f, 1.3f, 0.2f, 0.9f, 6f, 0.15f, false)   // 样式二 清透
    2 -> GlassStyleRecipe(4f, 16f, 36f, 1.8f, 0.45f, 1f, 14f, 0.32f, true)  // 样式三 厚玻璃
    else -> GlassStyleRecipe(2f, 12f, 24f, 1.5f, 0.35f, 1f, 8f, 0.22f, false) // 样式一 苹果原味=官方 LiquidButton vibrancy+blur2+lens(12,24)
}

/** 已接入的表面统一遵循主题、游戏暂停与设备档位；[scope] 决定官方配方比例。 */
@Composable
fun Modifier.glassScopeSurface(
    enabled: Boolean,
    shape: Shape,
    scope: GlassScope = LocalGlassSurfaceScope.current
): Modifier {
    val outline = glassShape(shape, true)
    val baseConfig = LocalGlassConfig.current
    val style = com.movtery.zalithlauncher.setting.AllSettings.glassStyle.state
    // 场景配方 copy 按参数记住：config 对象稳定后，下游 glassSurface 的
    // remember 才能命中，不再每帧新建 config 触发整块玻璃重绘（配方不变）。
    val config = remember(baseConfig, scope, style) { baseConfig.forScope(scope, style) }
    if (!enabled || !LocalGlassEnabled.current) return this
    return if (LocalGlassTier.current == GlassTier.FROST || LocalGlassBackdrop.current == null) {
        frostedSurface(outline, config, scope)
    } else {
        glassSurface(outline, config = config, plainHighlight = scope == GlassScope.Dialogs, scope = scope)
    }
}

/**
 * 保留组件原有圆角（旧版把所有圆角统一改成 28dp，设置卡片被撑得过圆），
 * 只用工坊的 cornerRadius 做上限钳制；矩形换成 0 圆角的 [RoundedCornerShape]，
 * 视觉仍是矩形，但它是 CornerBasedShape，backdrop 的 lens 才能接受
 * （直接传 RectangleShape 会在 AGSL 档位绘制时闪退）。
 */
@Composable
fun glassShape(shape: Shape, active: Boolean): Shape {
    val maxRadius = LocalGlassConfig.current.cornerRadius.dp
    val density = LocalDensity.current
    // 钳制后的形状按原形状/圆角上限/密度记住，对象稳定下游才不会反复重绘
    return remember(shape, active, maxRadius, density) {
        when {
            !active -> shape
            shape == androidx.compose.foundation.shape.CircleShape -> shape
            shape == androidx.compose.ui.graphics.RectangleShape -> RoundedCornerShape(0.dp)
            shape !is CornerBasedShape -> shape
            else -> {
                fun clamp(corner: androidx.compose.foundation.shape.CornerSize): androidx.compose.foundation.shape.CornerSize {
                    val px = corner.toPx(Size(4000f, 4000f), density)
                    val maxPx = with(density) { maxRadius.toPx() }
                    return if (px > maxPx) androidx.compose.foundation.shape.CornerSize(maxRadius) else corner
                }
                RoundedCornerShape(
                    topStart = clamp(shape.topStart),
                    topEnd = clamp(shape.topEnd),
                    bottomEnd = clamp(shape.bottomEnd),
                    bottomStart = clamp(shape.bottomStart)
                )
            }
        }
    }
}

/**
 * Items that belong to an already-glassy bar must not stack a second refraction layer on it.
 * Explicit bars mark their own content, so cards keep their buttons even inside a glass card.
 */
val LocalInsideGlassBar = staticCompositionLocalOf { false }

/** A Box/list panel gets the same renderer without hard-coded alpha in callers. */
@Composable
fun Modifier.glassPanelBackground(shape: Shape, color: Color, scope: GlassScope = LocalGlassSurfaceScope.current): Modifier =
    if (isGlassActive(scope)) glassScopeSurface(true, shape, scope) else clip(shape).background(color)

/** Scope is selected by the semantic container, never inferred from its color/alpha. */
enum class GlassScope { Cards, Buttons, TopBar, SideBar, Dialogs }

/** Independent windows override the default surface scope without coupling button switches. */
val LocalGlassSurfaceScope = staticCompositionLocalOf { GlassScope.Cards }

@Composable
fun isGlassActive(scope: GlassScope): Boolean = LocalGlassEnabled.current && when (scope) {
    GlassScope.Cards -> AllSettings.glassScopeCards.state
    GlassScope.Buttons -> AllSettings.glassScopeButtons.state
    GlassScope.TopBar -> AllSettings.glassScopeTopBar.state
    GlassScope.SideBar -> AllSettings.glassScopeSideBar.state
    GlassScope.Dialogs -> AllSettings.glassScopeDialogs.state
}
