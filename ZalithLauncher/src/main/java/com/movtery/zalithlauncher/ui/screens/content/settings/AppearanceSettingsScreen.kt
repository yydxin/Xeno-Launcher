/*
 * XenoLauncher - unofficial community fork of ZalithLauncher2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.ui.screens.content.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.setting.enums.GlassTheme
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.AnimatedColumn
import com.movtery.zalithlauncher.ui.components.animated
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import com.movtery.zalithlauncher.ui.glass.GlassTierOverride
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.EnumSettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SettingsCardColumn
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SwitchSettingsCard

/**
 * 外观设置：主题（默认 / 液态玻璃）、玻璃应用范围、性能与档位。
 *
 * 说明：顶栏/底栏目前还没有接入玻璃（见调试工坊的诊断说明），这里保留开关但标注状态，
 * 不做"打开却没效果"的假开关。
 */
@Composable
fun AppearanceSettingsScreen(
    key: NestedNavKey.Settings,
    settingsScreenKey: TitledNavKey?,
    mainScreenKey: TitledNavKey?
) {
    BaseScreen(
        Triple(key, mainScreenKey, false),
        Triple(NormalNavKey.Settings.Appearance, settingsScreenKey, false)
    ) { isVisible ->
        val tier = AllSettings.glassTierOverride.state.resolve()
        // 主题在 AnimatedColumn 外读取：切换默认/液态玻璃时本页立即重组，
        // 工坊区块随之增删，不必离开外观页重进才出现（1.0.30 切换后不灵）。
        val glassTheme = AllSettings.glassTheme.state

        AnimatedColumn(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScrollWithBar(state = rememberScrollState())
                .padding(all = 12.dp),
            isVisible = isVisible
        ) {
            AnimatedItem { ctx ->
                SettingsCardColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx)
                ) {
                    EnumSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Top,
                        unit = AllSettings.glassTheme,
                        entries = GlassTheme.entries,
                        title = "主题",
                        summary = "切换后立即生效，无需重启",
                        getRadioText = { theme ->
                            when (theme) {
                                GlassTheme.DEFAULT -> "默认"
                                GlassTheme.LIQUID_GLASS -> "液态玻璃"
                            }
                        },
                        getRadioEnable = { true }
                    )

                    SettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle,
                        title = "当前渲染档位",
                        summary = tier.displayName,
                        onClick = {}
                    )

                    EnumSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Bottom,
                        unit = AllSettings.animationStyle,
                        entries = com.movtery.zalithlauncher.setting.enums.AnimationStyle.entries,
                        title = "切换动画",
                        summary = "页面切换效果，默认与液态玻璃主题都能用",
                        getRadioText = { style ->
                            when (style) {
                                com.movtery.zalithlauncher.setting.enums.AnimationStyle.FADE -> "淡入淡出"
                                com.movtery.zalithlauncher.setting.enums.AnimationStyle.SLIDE -> "左右滑动"
                                com.movtery.zalithlauncher.setting.enums.AnimationStyle.VERTICAL -> "上下切换"
                                com.movtery.zalithlauncher.setting.enums.AnimationStyle.SCALE -> "缩放"
                                com.movtery.zalithlauncher.setting.enums.AnimationStyle.RISE -> "上浮"
                                com.movtery.zalithlauncher.setting.enums.AnimationStyle.ONESHOT -> "一镜到底（测试）"
                                com.movtery.zalithlauncher.setting.enums.AnimationStyle.NONE -> "无动画"
                            }
                        },
                        getRadioEnable = { true }
                    )
                }
            }

            AnimatedItem { ctx ->
                SettingsCardColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx)
                ) {
                    Text(
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                        text = "玻璃应用范围",
                        style = MaterialTheme.typography.titleSmall
                    )

                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Top,
                        unit = AllSettings.glassScopeCards,
                        title = "卡片",
                        summary = "首页拖拽卡片、设置、下载、账号、文件管理与消息卡片"
                    )

                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle,
                        unit = AllSettings.glassScopeDialogs,
                        title = "对话框与弹出层",
                        summary = "确认框、编辑框、菜单、提示与底部弹层；独立窗口采样同一壁纸"
                    )

                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle,
                        unit = AllSettings.glassScopeTopBar,
                        title = "顶栏",
                        summary = "主界面顶部导航栏，切换立即生效"
                    )

                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle,
                        unit = AllSettings.glassScopeSideBar,
                        title = "侧栏与导航",
                        summary = "设置、下载、版本与文件管理分类导航"
                    )

                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle,
                        unit = AllSettings.glassScopeButtons,
                        title = "按钮",
                        summary = "启动、操作与图标按钮，独立于卡片和顶栏开关"
                    )

                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle,
                        unit = AllSettings.glassLiquidComponents,
                        title = "液态玻璃组件",
                        summary = "开启后按钮、开关、滑杆、复选与单选换成苹果风液态玻璃组件，颜色跟随颜色主题（需先开启液态玻璃主题）"
                    )

                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle,
                        unit = AllSettings.glassFloatingTopBar,
                        title = "悬浮顶栏",
                        summary = "液态玻璃模式下顶栏改悬浮式：左独立返回按钮+标题，右五键滑动液态栏；关掉变回原顶栏"
                    )

                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle,
                        unit = AllSettings.glassFloatingSideBar,
                        title = "悬浮侧栏",
                        summary = "液态玻璃模式下设置/下载左侧竖栏移到顶栏下方横向悬浮栏；关掉变回左侧竖栏"
                    )

                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Bottom,
                        unit = AllSettings.glassNavStyleAlh,
                        title = "悬浮栏样式（实验功能）",
                        summary = "开=清透液态大胶囊（图标上字下）；关=17版紧凑横排"
                    )

                }
            }

            AnimatedItem { ctx ->
                SettingsCardColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx)
                ) {
                    Text(
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                        text = "性能",
                        style = MaterialTheme.typography.titleSmall
                    )

                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Top,
                        unit = AllSettings.glassAutoDowngrade,
                        title = "低性能自动关闭玻璃",
                        summary = "检测到低内存设备时回退为默认主题；游戏运行期间始终暂停玻璃"
                    )

                    EnumSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Bottom,
                        unit = AllSettings.glassTierOverride,
                        entries = GlassTierOverride.entries,
                        title = "渲染档位",
                        summary = "自动 = 按系统版本选择；也可强制降档预览效果",
                        getRadioText = { override ->
                            when (override) {
                                GlassTierOverride.AUTO -> "自动"
                                GlassTierOverride.AGSL -> "强制 AGSL"
                                GlassTierOverride.RENDER_EFFECT -> "强制 RenderEffect"
                                GlassTierOverride.FROST -> "强制磨砂"
                            }
                        },
                        getRadioEnable = { true }
                    )
                }
            }

            if (glassTheme != GlassTheme.DEFAULT) {
                // key(主题)：每次切回液态玻璃都给工坊一份全新组合，等同于重进外观页；
                // 外层不再套 .animated(ctx) 入场动画——工坊内部已有自己的 AnimatedColumn，
                // 双层动画在切换后可能把外层 alpha 卡在 0，表现为往下滑工坊不见了。
                key(glassTheme) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("玻璃调试工坊", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp))
                        GlassStudioScreen(key, settingsScreenKey, mainScreenKey, embedded = true)
                    }
                }
            }
        }
    }
}
