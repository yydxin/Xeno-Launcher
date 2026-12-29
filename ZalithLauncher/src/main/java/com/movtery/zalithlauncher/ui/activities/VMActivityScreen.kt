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

import android.os.Build
import android.view.Surface
import android.view.TextureView
import android.view.TextureView.SurfaceTextureListener
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.movtery.zalithlauncher.ui.glass.GlassCheckbox as Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.launch.handler.HandlerType
import com.movtery.zalithlauncher.game.sdl.SdlBridge
import com.movtery.zalithlauncher.setting.ControlSettings
import com.movtery.zalithlauncher.setting.RendererSettings
import com.movtery.zalithlauncher.setting.enums.ResolutionRule
import com.movtery.zalithlauncher.ui.components.rememberBoxSize
import com.movtery.zalithlauncher.ui.control.input.InputMagnifier
import com.movtery.zalithlauncher.ui.control.input.TextInputMode
import com.movtery.zalithlauncher.ui.screens.EmptyLoadingScreen
import com.movtery.zalithlauncher.ui.theme.backgroundColor
import com.movtery.zalithlauncher.utils.computeGameDisplayLayout
import com.movtery.zalithlauncher.utils.rememberGameRenderSize
import org.libsdl.app.SDLActivity
import android.view.WindowInsets as AndroidWindowInsets


@Composable
internal fun VMActivityScreen(
    operation: VMOperation,
    vmViewModel: VMViewModel,
    textureListener: SurfaceTextureListener,
    onTextureViewCreated: (TextureView) -> Unit,
    onRequestRefreshWindowSize: (IntSize) -> Unit,
    onCaptureMagnifierFrame: () -> Unit,
    frame: () -> ImageBitmap?,
    frameVersion: () -> Long,
    content: @Composable (VMOperation.Layout) -> Unit
) {
    val imeInsets = WindowInsets.ime
    val layout = operation as? VMOperation.Layout
    val inputArea = layout?.session?.handler?.inputArea?.collectAsStateWithLifecycle()?.value
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val screenSize = rememberBoxSize()

        val changed by vmViewModel.onConfigurationChanged.collectAsStateWithLifecycle()
        LaunchedEffect(screenSize, changed) {
            vmViewModel.updateScreenSize(screenSize)
            if (changed) {
                onRequestRefreshWindowSize(screenSize)
                vmViewModel.onConfigurationChanged(false)
            }
        }

        //游戏模式下使用自定义分辨率时，游戏画面等比缩放居中显示（黑边）
        val letterboxed = layout?.session?.handler?.type == HandlerType.GAME &&
                RendererSettings.resolutionRule.state == ResolutionRule.CUSTOM
        val renderSize = rememberGameRenderSize(screenSize)
        val displaySize = if (letterboxed) computeGameDisplayLayout(screenSize, renderSize).displaySize else screenSize

        AndroidView(
            modifier = Modifier
                .then(
                    if (displaySize == screenSize) Modifier.fillMaxSize()
                    else Modifier
                        .align(Alignment.Center)
                        .size(
                            width = with(density) { displaySize.width.toDp() },
                            height = with(density) { displaySize.height.toDp() }
                        )
                )
                .absoluteOffset {
                    val area = inputArea ?: return@absoluteOffset IntOffset.Zero
                    val imeHeight = imeInsets.getBottom(this@absoluteOffset)
                    val bottomDistance = screenSize.height - area.bottom
                    val bottomPadding = (imeHeight - bottomDistance).coerceAtLeast(0)
                    IntOffset(0, -bottomPadding)
                },
            factory = { context ->
                TextureView(context).apply {
                    isOpaque = true
                    alpha = 1.0f
                    surfaceTextureListener = textureListener
                    setOnApplyWindowInsetsListener { v, insets ->
                        if (SdlBridge.sdlEnabled && Build.VERSION.SDK_INT >= 30) {
                            SDLActivity.notifyImeVisibilityChanged(
                                insets.isVisible(AndroidWindowInsets.Type.ime())
                            )
                        }
                        v.onApplyWindowInsets(insets)
                    }
                }.also { texture ->
                    onTextureViewCreated(texture)
                }
            }
        )

        when (operation) {
            VMOperation.Loading -> {
                EmptyLoadingScreen(
                    modifier = Modifier.background(backgroundColor())
                )
            }
            is VMOperation.Layout -> {
                content(operation)
            }
        }

        InputMagnifier(
            inputEnabled = vmViewModel.textInputMode == TextInputMode.ENABLE,
            state = vmViewModel.inputMagnifierState,
            frame = frame,
            frameVersion = frameVersion,
            floatingContent = {
                InputMagnifierContent(
                    modifier = Modifier
                        .padding(all = 8.dp)
                        .align(Alignment.TopEnd),
                    onClose = { vmViewModel.inputMagnifierState.close() }
                )
            }
        )
        LaunchedEffect(vmViewModel.inputMagnifierState.isVisible) {
            if (vmViewModel.inputMagnifierState.isVisible) onCaptureMagnifierFrame()
        }
    }
}

@Composable
private fun InputMagnifierContent(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = Color.Black.copy(alpha = 0.65f),
        contentColor = Color.White
    ) {
        Row {
            Box {
                IconButton(
                    modifier = Modifier
                        .size(40.dp)
                        .focusProperties { canFocus = false },
                    onClick = { menuExpanded = true }
                ) {
                    Icon(
                        modifier = Modifier.size(18.dp),
                        painter = painterResource(R.drawable.ic_more_vert),
                        contentDescription = stringResource(R.string.generic_more)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = MaterialTheme.shapes.large,
                    properties = PopupProperties(focusable = false)
                ) {
                    DropdownMenuItem(
                        modifier = Modifier.focusProperties { canFocus = false },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.game_menu_option_ime_magnifier_auto_show)
                                )
                                Checkbox(
                                    modifier = Modifier.focusProperties { canFocus = false },
                                    checked = ControlSettings.imeMagnifierAutoShow.state,
                                    onCheckedChange = {
                                        ControlSettings.imeMagnifierAutoShow.save(
                                            !ControlSettings.imeMagnifierAutoShow.flow.value
                                        )
                                    }
                                )
                            }
                        },
                        onClick = {
                            ControlSettings.imeMagnifierAutoShow.save(
                                !ControlSettings.imeMagnifierAutoShow.flow.value
                            )
                        }
                    )
                }
            }
            IconButton(
                modifier = Modifier
                    .size(40.dp)
                    .focusProperties { canFocus = false },
                onClick = onClose,
            ) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.generic_close)
                )
            }
        }
    }
}
