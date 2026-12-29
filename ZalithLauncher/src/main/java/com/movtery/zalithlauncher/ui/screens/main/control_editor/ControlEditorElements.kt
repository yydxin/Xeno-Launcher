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

package com.movtery.zalithlauncher.ui.screens.main.control_editor

import com.movtery.zalithlauncher.utils.string.isNotEmptyOrBlank
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import com.movtery.zalithlauncher.ui.glass.GlassIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.guide.guideLazyList
import com.movtery.guide.guideNode
import com.movtery.layer_controller.data.HideLayerWhen
import com.movtery.layer_controller.data.JoystickTriggerMode
import com.movtery.layer_controller.data.VisibilityType
import com.movtery.layer_controller.observable.ObservableControlLayer
import com.movtery.layer_controller.utils.snap.SnapMode
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.bridge.CURSOR_DISABLED
import com.movtery.zalithlauncher.bridge.CURSOR_ENABLED
import com.movtery.zalithlauncher.setting.GameUiSettings
import com.movtery.zalithlauncher.ui.components.DualMenuSubscreen
import com.movtery.zalithlauncher.ui.components.FloatingBall
import com.movtery.zalithlauncher.ui.components.MenuListLayout
import com.movtery.zalithlauncher.ui.components.MenuState
import com.movtery.zalithlauncher.ui.components.MenuSwitchButton
import com.movtery.zalithlauncher.ui.components.MenuTextButton
import com.movtery.zalithlauncher.ui.components.lazyScrollWithBar
import com.movtery.zalithlauncher.ui.guide.GuideKeys
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onCardColor

/**
 * 预览控制布局的场景
 */
enum class PreviewScenario(
    val textRes: Int,
    val cursorMode: Int,
    val isCursorGrabbing: Boolean = cursorMode == CURSOR_DISABLED
) {
    InGame(R.string.control_editor_menu_preview_mode_in_game, cursorMode = CURSOR_DISABLED),
    InMenu(R.string.control_editor_menu_preview_mode_in_menu, cursorMode = CURSOR_ENABLED)
}

@Composable
fun VisibilityType.getVisibilityText(): String {
    val textRes = when (this) {
        VisibilityType.ALWAYS -> R.string.control_editor_edit_visibility_always
        VisibilityType.IN_GAME -> R.string.control_editor_edit_visibility_in_game
        VisibilityType.IN_MENU -> R.string.control_editor_edit_visibility_in_menu
    }
    return stringResource(textRes)
}

@Composable
fun JoystickTriggerMode.getTriggerModeText(): String {
    val textRes = when (this) {
        JoystickTriggerMode.DRAG -> R.string.control_editor_edit_joystick_trigger_mode_drag
        JoystickTriggerMode.TOUCH -> R.string.control_editor_edit_joystick_trigger_mode_touch
    }
    return stringResource(textRes)
}

/**
 * 文本为空或全空白时，回退显示为“未指定”
 * （移植自上游 2.8：cca0872c 统一空名称文本回退）
 */
@Composable
fun String.orUnspecified(): String {
    return takeIf { it.isNotEmptyOrBlank() } ?: stringResource(R.string.generic_unspecified)
}

@Composable
fun MenuBox(
    modifier: Modifier = Modifier,
    position: Offset,
    onPositionChanged: (Offset) -> Unit,
    opened: Boolean,
    onClick: () -> Unit
) {
    FloatingBall(
        modifier = modifier,
        position = position,
        onPositionChanged = onPositionChanged,
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .padding(all = 2.dp)
                .size(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(opened) { state ->
                Icon(
                    modifier = Modifier.size(24.dp),
                    painter = painterResource(
                        if (state) {
                            R.drawable.ic_menu_open
                        } else {
                            R.drawable.ic_menu
                        }
                    ),
                    contentDescription = null
                )
            }
        }
    }
}

@Composable
fun EditorMenu(
    state: MenuState,
    closeScreen: () -> Unit,
    layers: List<ObservableControlLayer>,
    onReorder: (from: Int, to: Int) -> Unit,
    selectedLayer: ObservableControlLayer?,
    onLayerSelected: (ObservableControlLayer?) -> Unit,
    createLayer: () -> Unit,
    onAttribute: (ObservableControlLayer) -> Unit,
    onHideSwitch: (ObservableControlLayer) -> Unit,
    addNewButton: () -> Unit,
    addNewText: () -> Unit,
    addNewJoystick: () -> Unit,
    openStyleList: () -> Unit,
    openJoystickStyleList: () -> Unit,
    openStyleCabinet: () -> Unit,
    isLayerFocus: Boolean,
    onLayerFocusChanged: (Boolean) -> Unit,
    isPreviewMode: Boolean,
    onPreviewChanged: (Boolean) -> Unit,
    previewScenario: PreviewScenario,
    onPreviewScenarioChanged: (PreviewScenario) -> Unit,
    previewHideLayerWhen: HideLayerWhen,
    onPreviewHideLayerChanged: (HideLayerWhen) -> Unit,
    onSave: () -> Unit,
    saveAndExit: () -> Unit,
    onExit: () -> Unit
) {
    DualMenuSubscreen(
        state = state,
        closeScreen = closeScreen,
        leftMenuTitle = {
            Text(
                modifier = Modifier.padding(all = 8.dp),
                text = stringResource(R.string.control_editor_menu_title),
                style = MaterialTheme.typography.titleMedium
            )
        },
        leftMenuContent = {
            EditorMenuContent(
                modifier = Modifier.weight(1f),
                closeScreen = closeScreen,
                addNewButton = addNewButton,
                addNewText = addNewText,
                addNewJoystick = addNewJoystick,
                openStyleList = openStyleList,
                openJoystickStyleList = openJoystickStyleList,
                openStyleCabinet = openStyleCabinet,
                isPreviewMode = isPreviewMode,
                onPreviewChanged = onPreviewChanged,
                previewScenario = previewScenario,
                onPreviewScenarioChanged = onPreviewScenarioChanged,
                previewHideLayerWhen = previewHideLayerWhen,
                onPreviewHideLayerChanged = onPreviewHideLayerChanged,
                onSave = onSave,
                saveAndExit = saveAndExit,
                onExit = onExit
            )
        },
        rightMenuTitle = {
            Text(
                modifier = Modifier.padding(all = 8.dp),
                text = stringResource(R.string.control_editor_layers_title),
                style = MaterialTheme.typography.titleMedium
            )
            //切换控件层聚焦
            IconButton(
                modifier = Modifier.align(Alignment.CenterEnd),
                onClick = {
                    onLayerFocusChanged(isLayerFocus.not())
                },
                enabled = isPreviewMode.not() && selectedLayer != null
            ) {
                Crossfade(
                    targetState = isLayerFocus
                ) { isFocus ->
                    Icon(
                        painter = painterResource(
                            if (isFocus) {
                                R.drawable.ic_center_focus_strong_filled
                            } else {
                                R.drawable.ic_center_focus_strong_outlined
                            }
                        ),
                        contentDescription = null
                    )
                }
            }
        },
        rightMenuContent = {
            ControlLayerMenu(
                layers = layers,
                onReorder = onReorder,
                selectedLayer = selectedLayer,
                onLayerSelected = onLayerSelected,
                createLayer = createLayer,
                onAttribute = onAttribute,
                onHideSwitch = onHideSwitch,
                enabled = isPreviewMode.not()
            )
        }
    )
}

@Composable
private fun EditorMenuContent(
    closeScreen: () -> Unit,
    addNewButton: () -> Unit,
    addNewText: () -> Unit,
    addNewJoystick: () -> Unit,
    openStyleList: () -> Unit,
    openJoystickStyleList: () -> Unit,
    openStyleCabinet: () -> Unit,
    isPreviewMode: Boolean,
    onPreviewChanged: (Boolean) -> Unit,
    previewScenario: PreviewScenario,
    onPreviewScenarioChanged: (PreviewScenario) -> Unit,
    previewHideLayerWhen: HideLayerWhen,
    onPreviewHideLayerChanged: (HideLayerWhen) -> Unit,
    onSave: () -> Unit,
    saveAndExit: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = cardColor(false),
    contentColor: Color = onCardColor()
) {
    val listState = rememberLazyListState()
    LazyColumn(
        modifier = modifier
            .guideLazyList(listState) { key ->
                when (key) {
                    GuideKeys.Editor.Step.CreateLayer -> "add_button"
                    GuideKeys.Editor.Step.AddStyles -> "joystick_style_list"
                    GuideKeys.Editor.Step.StyleCabinet -> "style_cabinet"
                    GuideKeys.Editor.Step.Preview -> "using_gamepad"
                    GuideKeys.Editor.Step.Save -> "save_and_exit"
                    else -> null
                }
            }
            .lazyScrollWithBar(listState),
        state = listState,
        contentPadding = PaddingValues(all = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        //添加按钮
        item(key = "add_button") {
            MenuTextButton(
                modifier = Modifier
                    .guideNode(
                        key = GuideKeys.Editor.Step.AddButtons,
                        holeShape = MaterialTheme.shapes.large
                    )
                    .fillMaxWidth(),
                enabled = isPreviewMode.not(),
                text = stringResource(R.string.control_editor_menu_new_widget_button),
                onClick = addNewButton,
                color = color,
                contentColor = contentColor,
            )
        }

        //添加文本框
        item(key = "add_textbox") {
            MenuTextButton(
                modifier = Modifier
                    .guideNode(
                        key = GuideKeys.Editor.Step.AddButtons,
                        holeShape = MaterialTheme.shapes.large
                    )
                    .fillMaxWidth(),
                enabled = isPreviewMode.not(),
                text = stringResource(R.string.control_editor_menu_new_widget_text),
                onClick = addNewText,
                color = color,
                contentColor = contentColor,
            )
        }

        //添加摇杆
        item(key = "add_joystick") {
            MenuTextButton(
                modifier = Modifier
                    .guideNode(
                        key = GuideKeys.Editor.Step.AddButtons,
                        holeShape = MaterialTheme.shapes.large
                    )
                    .fillMaxWidth(),
                enabled = isPreviewMode.not(),
                text = stringResource(R.string.control_editor_menu_new_widget_joystick),
                onClick = addNewJoystick,
                color = color,
                contentColor = contentColor,
            )
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }

        //控件外观列表
        item(key = "control_appearance_list") {
            MenuTextButton(
                modifier = Modifier
                    .guideNode(
                        key = GuideKeys.Editor.Step.AddStyles,
                        holeShape = MaterialTheme.shapes.large
                    )
                    .fillMaxWidth(),
                text = stringResource(R.string.control_editor_edit_style_config),
                enabled = isPreviewMode.not(),
                onClick = {
                    openStyleList()
                    closeScreen()
                },
                color = color,
                contentColor = contentColor,
            )
        }

        //摇杆样式列表
        item(key = "joystick_style_list") {
            MenuTextButton(
                modifier = Modifier
                    .guideNode(
                        key = GuideKeys.Editor.Step.AddStyles,
                        holeShape = MaterialTheme.shapes.large
                    )
                    .fillMaxWidth(),
                text = stringResource(R.string.control_editor_edit_joystick_style_list),
                enabled = isPreviewMode.not(),
                onClick = {
                    openJoystickStyleList()
                    closeScreen()
                },
                color = color,
                contentColor = contentColor,
            )
        }

        // 样式收藏柜
        item(key = "style_cabinet") {
            MenuTextButton(
                modifier = Modifier
                    .guideNode(
                        key = GuideKeys.Editor.Step.StyleCabinet,
                        holeShape = MaterialTheme.shapes.large
                    )
                    .fillMaxWidth(),
                text = stringResource(R.string.control_editor_style_cabinet),
                enabled = isPreviewMode.not(),
                onClick = {
                    openStyleCabinet()
                    closeScreen()
                },
                color = color,
                contentColor = contentColor,
            )
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }

        //预览控制布局
        item(key = "preview_control_layout") {
            MenuSwitchButton(
                modifier = Modifier
                    .guideNode(
                        key = GuideKeys.Editor.Step.Preview,
                        holeShape = MaterialTheme.shapes.large
                    )
                    .fillMaxWidth(),
                text = stringResource(R.string.control_editor_menu_preview_mode),
                switch = isPreviewMode,
                onSwitch = { onPreviewChanged(it) },
                color = color,
                contentColor = contentColor,
            )
        }

        //预览场景
        item(key = "preview_scenario") {
            MenuListLayout(
                modifier = Modifier
                    .guideNode(
                        key = GuideKeys.Editor.Step.Preview,
                        holeShape = MaterialTheme.shapes.large
                    )
                    .fillMaxWidth(),
                title = stringResource(R.string.control_editor_menu_preview_mode_scenario),
                items = PreviewScenario.entries,
                currentItem = previewScenario,
                onItemChange = onPreviewScenarioChanged,
                getItemText = { scenario ->
                    stringResource(scenario.textRes)
                },
                color = color,
                contentColor = contentColor,
                enabled = isPreviewMode
            )
        }

        //正在使用实体鼠标
        item(key = "using_physical_mouse") {
            MenuSwitchButton(
                modifier = Modifier
                    .guideNode(
                        key = GuideKeys.Editor.Step.Preview,
                        holeShape = MaterialTheme.shapes.large
                    )
                    .fillMaxWidth(),
                text = stringResource(R.string.control_editor_menu_preview_is_mouse),
                switch = previewHideLayerWhen == HideLayerWhen.WhenMouse,
                onSwitch = { value ->
                    onPreviewHideLayerChanged(
                        if (value) HideLayerWhen.WhenMouse
                        else HideLayerWhen.None
                    )
                },
                color = color,
                contentColor = contentColor,
                enabled = isPreviewMode
            )
        }

        //正在使用手柄
        item(key = "using_gamepad") {
            MenuSwitchButton(
                modifier = Modifier
                    .guideNode(
                        key = GuideKeys.Editor.Step.Preview,
                        holeShape = MaterialTheme.shapes.large
                    )
                    .fillMaxWidth(),
                text = stringResource(R.string.control_editor_menu_preview_is_gamepad),
                switch = previewHideLayerWhen == HideLayerWhen.WhenGamepad,
                onSwitch = { value ->
                    onPreviewHideLayerChanged(
                        if (value) HideLayerWhen.WhenGamepad
                        else HideLayerWhen.None
                    )
                },
                color = color,
                contentColor = contentColor,
                enabled = isPreviewMode
            )
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }

        //控件吸附
        item {
            MenuSwitchButton(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(R.string.control_editor_menu_widget_snap),
                switch = GameUiSettings.editorEnableWidgetSnap.state,
                onSwitch = { GameUiSettings.editorEnableWidgetSnap.save(it) },
                color = color,
                contentColor = contentColor,
            )
        }

        //所有控制层范围吸附
        item {
            MenuSwitchButton(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(R.string.control_editor_menu_widget_snap_all_layers),
                switch = GameUiSettings.editorSnapInAllLayers.state,
                onSwitch = { GameUiSettings.editorSnapInAllLayers.save(it) },
                color = color,
                contentColor = contentColor,
            )
        }

        //控件吸附模式
        item {
            MenuListLayout(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.control_editor_menu_widget_snap_mode),
                items = SnapMode.entries,
                currentItem = GameUiSettings.editorWidgetSnapMode.state,
                onItemChange = { GameUiSettings.editorWidgetSnapMode.save(it) },
                getItemText = { mode ->
                    val textRes = when (mode) {
                        SnapMode.FullScreen -> R.string.control_editor_menu_widget_snap_mode_fullscreen
                        SnapMode.Local -> R.string.control_editor_menu_widget_snap_mode_local
                    }
                    stringResource(textRes)
                },
                color = color,
                contentColor = contentColor,
            )
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }

        //保存
        item(key = "save") {
            MenuTextButton(
                modifier = Modifier
                    .guideNode(
                        key = GuideKeys.Editor.Step.Save,
                        holeShape = MaterialTheme.shapes.large
                    )
                    .fillMaxWidth(),
                text = stringResource(R.string.generic_save),
                onClick = onSave,
                color = color,
                contentColor = contentColor,
            )
        }

        //保存并退出
        item(key = "save_and_exit") {
            MenuTextButton(
                modifier = Modifier
                    .guideNode(
                        key = GuideKeys.Editor.Step.Save,
                        holeShape = MaterialTheme.shapes.large
                    )
                    .fillMaxWidth(),
                text = stringResource(R.string.control_editor_menu_save_and_exit),
                onClick = saveAndExit,
                color = color,
                contentColor = contentColor,
            )
        }

        //直接退出
        item(key = "exit_directly") {
            MenuTextButton(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(R.string.control_editor_exit_confirm),
                onClick = onExit,
                color = color,
                contentColor = contentColor,
            )
        }
    }
}

