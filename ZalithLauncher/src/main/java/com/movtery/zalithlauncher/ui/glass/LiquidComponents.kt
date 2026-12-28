/*
 * XenoLauncher - unofficial community fork of ZalithLauncher2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * The liquid-glass component designs (toggle / slider / checkbox / radio)
 * are adapted from the catalog components of Kyant0/AndroidLiquidGlass
 * (https://github.com/Kyant0/AndroidLiquidGlass, Apache License 2.0),
 * recolored to follow the launcher color theme.
 */

package com.movtery.zalithlauncher.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButtonColors
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import kotlin.math.roundToInt

/**
 * 「液态玻璃组件」开关：开启且液态玻璃主题生效时，启动器 UI 组件
 * （按钮/开关/滑杆/复选/单选/芯片）换成 Kyant catalog 的苹果风液态组件，
 * 颜色跟随启动器颜色主题（primary / surface 等），不再用 Material 默认色。
 */
@Composable
fun isLiquidComponentsActive(): Boolean =
    LocalGlassEnabled.current && AllSettings.glassLiquidComponents.state

/** 小组件拇指的玻璃参数：官方 LiquidToggle/LiquidSlider 的轻折射配方。 */
@Composable
private fun Modifier.liquidThumbGlass(shape: RoundedCornerShape, pressProgress: Float = 0f): Modifier {
    val s = glassStyleRecipe(com.movtery.zalithlauncher.setting.AllSettings.glassStyle.state)
    // 官方 LiquidSlider/Toggle 拇指：静止实心白，按下 progress→1 时
    // 白面淡出、blur 8→0、lens(10,14) 长出来并带色散，才有真液态感
    val config = LocalGlassConfig.current.copy(
        blurRadius = 8f * (1f - pressProgress),
        refractionHeight = 10f * pressProgress,
        refractionAmount = 14f * pressProgress,
        saturation = s.saturation,
        tintAlpha = 0f,
        highlightIntensity = s.highlight * pressProgress,
        borderWidth = 1f,
        shadowRadius = 4f,
        innerShadowRadius = 4f * pressProgress,
        innerShadowAlpha = pressProgress,
        chromaticAberration = pressProgress > 0f,
        depthEffect = false
    )
    // 静止时就是实心白拇指，不跑玻璃绘制（设置页一堆开关/滑杆，省很多）
    if (pressProgress < 0.01f) {
        return this.background(Color.White, shape)
    }
    return this
        .background(Color.White.copy(alpha = 1f - pressProgress), shape)
        .glassSurface(shape, config = config, tint = Color.White, scope = GlassScope.Buttons)
}

/**
 * 苹果风液态开关（适配 Kyant LiquidToggle）：胶囊轨道，开 = 主题 primary，
 * 关 = surfaceVariant；玻璃拇指按压/拖动时横向拉长，松手回弹。
 */
@Composable
fun LiquidToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val trackColor by animateColorAsState(
        if (checked) scheme.primary else scheme.surfaceVariant,
        label = "liquidToggleTrack"
    )
    var pressed by remember { mutableStateOf(false) }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    val thumbWidth by animateDpAsState(if (pressed) 36.dp else 27.dp, label = "liquidToggleThumb")
    val pressProgress by animateFloatAsState(if (pressed) 1f else 0f, label = "liquidTogglePress")
    val fraction by animateFloatAsState(if (checked) 1f else 0f, label = "liquidToggleFraction")

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.38f)
            .size(width = 51.dp, height = 31.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .pointerInput(enabled, checked) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { pressed = true; dragTotal = 0f },
                    onDragEnd = {
                        pressed = false
                        if (dragTotal > 12f && !checked) onCheckedChange(true)
                        if (dragTotal < -12f && checked) onCheckedChange(false)
                    },
                    onDragCancel = { pressed = false }
                ) { _, dragAmount -> dragTotal += dragAmount }
            }
    ) {
        val travel = 51.dp - 27.dp - 4.dp
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = 2.dp + travel * fraction - (thumbWidth - 27.dp) * fraction)
                .size(width = thumbWidth, height = 27.dp)
                .liquidThumbGlass(RoundedCornerShape(50), pressProgress)
        )
    }
}

/**
 * 苹果风液态滑杆（适配 Kyant LiquidSlider）：细轨道 + 主题 primary 填充，
 * 玻璃胶囊拇指拖动时放大。支持 steps 吸附与无障碍 setProgress。
 */
@Composable
fun LiquidSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    var widthPx by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val thumbWidth by animateDpAsState(if (dragging) 40.dp else 28.dp, label = "liquidSliderThumb")
    val pressProgress by animateFloatAsState(if (dragging) 1f else 0f, label = "liquidSliderPress")
    val thumbHeight by animateDpAsState(if (dragging) 24.dp else 20.dp, label = "liquidSliderThumbH")

    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    fun valueAt(xPx: Float): Float {
        if (widthPx <= 0f) return value
        var f = (xPx / widthPx).coerceIn(0f, 1f)
        if (steps > 0) f = (f * (steps + 1)).roundToInt().toFloat() / (steps + 1)
        return valueRange.start + f * span
    }

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.38f)
            .fillMaxWidth()
            .height(32.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .semantics {
                progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(
                    value, valueRange, steps
                )
                if (enabled) setProgress { target ->
                    onValueChange(target.coerceIn(valueRange.start, valueRange.endInclusive))
                    onValueChangeFinished?.invoke()
                    true
                }
            }
            // 只认横向拖动：竖着划页面时不抢手势、不误改参数；
            // 拖动按增量走不跳变，点按轨道才跳到点的位置
            .pointerInput(enabled, valueRange, steps) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    onValueChange(valueAt(offset.x))
                    onValueChangeFinished?.invoke()
                }
            }
            .pointerInput(enabled, valueRange, steps) {
                if (!enabled) return@pointerInput
                var startValue = value
                var dragTotal = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragging = true
                        startValue = value
                        dragTotal = 0f
                    },
                    onDragEnd = {
                        dragging = false
                        onValueChangeFinished?.invoke()
                    },
                    onDragCancel = { dragging = false }
                ) { change, dragAmount ->
                    change.consume()
                    dragTotal += dragAmount
                    if (widthPx > 0f) {
                        var f = ((startValue - valueRange.start) / span + dragTotal / widthPx)
                            .coerceIn(0f, 1f)
                        if (steps > 0) f = (f * (steps + 1)).roundToInt().toFloat() / (steps + 1)
                        onValueChange(valueRange.start + f * span)
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // 轨道
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(scheme.surfaceVariant)
        )
        // 已填充部分（主题 primary）
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(scheme.primary)
        )
        // 玻璃拇指
        val thumbWidthPx = with(density) { thumbWidth.toPx() }
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (fraction * widthPx - thumbWidthPx / 2f).roundToInt()
                            .coerceIn(0, (widthPx - thumbWidthPx).roundToInt().coerceAtLeast(0)),
                        y = 0
                    )
                }
                .size(width = thumbWidth, height = thumbHeight)
                .liquidThumbGlass(RoundedCornerShape(50), pressProgress)
        )
    }
}

/** 苹果风圆形复选：选中 = 主题 primary 实心圆 + 白勾，未选 = 玻璃圆环。 */
@Composable
fun LiquidCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(
        if (checked) scheme.primary else Color.Transparent,
        label = "liquidCheckbox"
    )
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.38f)
            .size(40.dp)
            .toggleable(
                value = checked,
                enabled = enabled && onCheckedChange != null,
                role = Role.Checkbox,
                onValueChange = { onCheckedChange?.invoke(it) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(fill)
                .border(
                    1.5.dp,
                    if (checked) scheme.primary else scheme.outline,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    modifier = Modifier.size(16.dp),
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = scheme.onPrimary
                )
            }
        }
    }
}

/** 苹果风单选：玻璃圆环 + 主题 primary 内点。 */
@Composable
fun LiquidRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val dotScale by animateFloatAsState(if (selected) 1f else 0f, label = "liquidRadio")
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.38f)
            .size(40.dp)
            .selectable(
                selected = selected,
                enabled = enabled && onClick != null,
                role = Role.RadioButton,
                onClick = { onClick?.invoke() }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .border(
                    1.5.dp,
                    if (selected) scheme.primary else scheme.outline,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (dotScale > 0f) {
                Box(
                    modifier = Modifier
                        .size((12 * dotScale).dp)
                        .clip(CircleShape)
                        .background(scheme.primary)
                )
            }
        }
    }
}

// ---- Material 兼容入口：全项目 import 以别名指向这里 ----
// 「液态玻璃组件」开启时用上面的液态组件（颜色跟随颜色主题），
// 关闭时原样委托 Material，行为与旧版一致。

@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    thumbContent: (@Composable () -> Unit)? = null,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null
) {
    if (isLiquidComponentsActive() && onCheckedChange != null) {
        LiquidToggle(checked, onCheckedChange, modifier, enabled)
    } else {
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            thumbContent = thumbContent,
            colors = colors,
            interactionSource = interactionSource
        )
    }
}

@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
    steps: Int = 0,
    // Material value 版 Slider 已无 thumb/track 参数；保留入参兼容旧调用，液态模式下忽略
    thumb: (@Composable (SliderState) -> Unit)? = null,
    track: (@Composable (SliderState) -> Unit)? = null,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f
) {
    if (isLiquidComponentsActive()) {
        LiquidSlider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished
        )
    } else {
        androidx.compose.material3.Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
            colors = colors,
            interactionSource = interactionSource ?: remember { MutableInteractionSource() }
        )
    }
}

/** SliderState 版（NoteWeaver 等自定义轨道调用方）：液态模式换液态滑杆，其余原样委托。 */
@Composable
fun GlassSlider(
    state: SliderState,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
    thumb: @Composable (SliderState) -> Unit = { SliderDefaults.Thumb(interactionSource = remember { MutableInteractionSource() }, colors = colors, enabled = enabled) },
    track: @Composable (SliderState) -> Unit = { SliderDefaults.Track(sliderState = it, colors = colors, enabled = enabled) }
) {
    if (isLiquidComponentsActive()) {
        LiquidSlider(
            value = state.value,
            onValueChange = { state.value = it; onValueChange(it) },
            modifier = modifier,
            enabled = enabled,
            valueRange = state.trackRange,
            steps = state.steps,
            onValueChangeFinished = onValueChangeFinished
        )
    } else {
        androidx.compose.material3.Slider(
            state = state,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
            colors = colors,
            interactionSource = interactionSource ?: remember { MutableInteractionSource() },
            thumb = thumb,
            track = track
        )
    }
}

@Composable
fun GlassCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: CheckboxColors = CheckboxDefaults.colors(),
    interactionSource: MutableInteractionSource? = null
) {
    if (isLiquidComponentsActive()) {
        LiquidCheckbox(checked, onCheckedChange, modifier, enabled)
    } else {
        androidx.compose.material3.Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            interactionSource = interactionSource
        )
    }
}

@Composable
fun GlassRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: RadioButtonColors = RadioButtonDefaults.colors(),
    interactionSource: MutableInteractionSource? = null
) {
    if (isLiquidComponentsActive()) {
        LiquidRadioButton(selected, onClick, modifier, enabled)
    } else {
        androidx.compose.material3.RadioButton(
            selected = selected,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            interactionSource = interactionSource
        )
    }
}
