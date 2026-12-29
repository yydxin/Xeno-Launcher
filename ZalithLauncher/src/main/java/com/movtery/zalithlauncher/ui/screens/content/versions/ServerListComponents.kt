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

package com.movtery.zalithlauncher.ui.screens.content.versions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import com.movtery.zalithlauncher.ui.glass.GlassButton as Button
import com.movtery.zalithlauncher.ui.glass.GlassFilledTonalButton as FilledTonalButton
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.ui.glass.GlassSurface as Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.version.multiplayer.ServerData
import com.movtery.zalithlauncher.game.version.multiplayer.description.ComponentDescription
import com.movtery.zalithlauncher.game.version.multiplayer.description.ComponentDescriptionRoot
import com.movtery.zalithlauncher.game.version.multiplayer.description.ServerDescription
import com.movtery.zalithlauncher.game.version.multiplayer.description.StringDescription
import com.movtery.zalithlauncher.ui.components.AppDialog
import com.movtery.zalithlauncher.ui.components.ImePanContainer
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.components.OwnOutlinedTextField
import com.movtery.zalithlauncher.ui.components.ShimmerBox
import com.movtery.zalithlauncher.ui.components.SingleLineTextCheck
import com.movtery.zalithlauncher.ui.components.fadeEdge
import com.movtery.zalithlauncher.ui.components.rememberDialogMaxHeight
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.ComponentText
import com.movtery.zalithlauncher.ui.screens.content.versions.elements.MinecraftColorText
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onCardColor
import com.movtery.zalithlauncher.utils.string.isEmptyOrBlank

/**
 * 服务器信号动态绘制图标
 */
@Composable
fun ServerSignalIcon(
    modifier: Modifier = Modifier,
    signalStrength: Int,
    mainColor: Color = MaterialTheme.colorScheme.primary,
    otherColor: Color = MaterialTheme.colorScheme.background,
    contentPadding: PaddingValues = PaddingValues(vertical = 2.dp)
) {
    require(signalStrength in 1..5) {
        "signalStrength must be between 1 and 5"
    }

    Canvas(modifier = modifier.padding(contentPadding)) {
        val barCount = 5
        val barWidth = size.width / (barCount * 2 - 1)
        val spacing = barWidth

        for (i in 0 until barCount) {
            val barHeight = size.height * (i + 1) / barCount
            val xOffset = i * (barWidth + spacing)
            val yOffset = size.height - barHeight

            drawRect(
                color = if (i < signalStrength) mainColor else otherColor,
                topLeft = Offset(xOffset, yOffset),
                size = Size(barWidth, barHeight)
            )
        }
    }
}

@Composable
internal fun ServerIcon(
    server: ServerData,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val sizeModifier = modifier.size(size)

    if (server.icon == null) {
        Image(
            modifier = sizeModifier,
            painter = painterResource(R.drawable.ic_unknown_icon),
            contentDescription = null
        )
        return
    }

    val context = LocalContext.current

    val density = LocalDensity.current
    val pxSize = with(density) { size.roundToPx() }

    val imageRequest = remember(server, server.refreshUI, pxSize) {
        ImageRequest.Builder(context)
            .data(server.icon)
            .size(pxSize) //固定大小
            .crossfade(true)
            .build()
    }

    val painter = rememberAsyncImagePainter(
        model = imageRequest,
        placeholder = null,
        error = painterResource(R.drawable.ic_unknown_icon)
    )

    val state by painter.state.collectAsStateWithLifecycle()

    when (state) {
        AsyncImagePainter.State.Empty -> {
            Box(modifier = sizeModifier)
        }
        is AsyncImagePainter.State.Loading -> {
            ShimmerBox(
                modifier = sizeModifier
            )
        }
        is AsyncImagePainter.State.Error,
        is AsyncImagePainter.State.Success -> {
            Image(
                painter = painter,
                contentDescription = null,
                alignment = Alignment.Center,
                contentScale = ContentScale.Fit,
                modifier = sizeModifier,
            )
        }
    }
}

/**
 * 服务器描述文本渲染，尝试模仿 Minecraft 原版对于 Component 文本组件的渲染
 */
@Composable
fun DescriptionTextRender(
    description: ServerDescription,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = TextUnit.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = false,
) {
    when(description) {
        is ComponentDescriptionRoot -> {
            ComponentText(
                modifier = modifier,
                descriptions = description.values,
                fontSize = fontSize,
                maxLines = maxLines,
                softWrap = softWrap
            )
        }
        is ComponentDescription -> {
            ComponentText(
                modifier = modifier,
                descriptions = listOf(description),
                fontSize = fontSize,
                maxLines = maxLines,
                softWrap = softWrap
            )
        }
        is StringDescription -> {
            val value = remember(description) { description.value }
            MinecraftColorText(
                modifier = modifier,
                inputText = value,
                fontSize = fontSize,
                maxLines = maxLines,
                softWrap = softWrap
            )
        }
    }
}

/**
 * 编辑服务器信息对话框
 */
@Composable
internal fun ServerEditDialog(
    title: String,
    onDismissRequest: () -> Unit,
    onApply: (name: String, ip: String) -> Unit,
    name: String? = null,
    address: String = "",
) {
    //默认的服务器名称，不填时使用它
    val defaultName = stringResource(R.string.servers_list_add_server_default_name)
    var name by remember { mutableStateOf(name?.takeIf { it.isNotEmpty() } ?: defaultName) }
    var ip by remember { mutableStateOf(address) }

    //仅检查服务器地址栏是否为空
    val isIpEmpty = remember(ip) {
        ip.isEmptyOrBlank()
    }

    AppDialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(decorFitsSystemWindows = false)
    ) {
        ImePanContainer(
            modifier = Modifier
                .heightIn(max = rememberDialogMaxHeight())
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .padding(all = 6.dp)
                    .heightIn(max = (maxHeight - 12.dp).coerceAtMost(rememberDialogMaxHeight()))
                    .wrapContentHeight(),
                shape = MaterialTheme.shapes.extraLarge,
                color = cardColor(false),
                contentColor = onCardColor(),
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.size(16.dp))

                    val scrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fadeEdge(state = scrollState)
                            .weight(1f, fill = false)
                            .verticalScrollWithBar(state = scrollState)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OwnOutlinedTextField(
                            modifier = Modifier.fillMaxWidth(),
                            value = name,
                            onValueChange = {
                                name = it
                            },
                            label = { Text(text = stringResource(R.string.servers_list_add_server_name)) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.large
                        )

                        Spacer(modifier = Modifier.size(8.dp))

                        SingleLineTextCheck(
                            text = ip,
                            onSingleLined = { ip = it }
                        )

                        OwnOutlinedTextField(
                            modifier = Modifier.fillMaxWidth(),
                            value = ip,
                            onValueChange = {
                                ip = it
                            },
                            isError = isIpEmpty,
                            label = { Text(text = stringResource(R.string.servers_list_add_server_ip)) },
                            supportingText = {
                                if (isIpEmpty) {
                                    Text(text = stringResource(R.string.generic_cannot_empty))
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.large
                        )
                    }
                    Spacer(modifier = Modifier.size(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        FilledTonalButton(
                            modifier = Modifier.weight(1f),
                            onClick = onDismissRequest
                        ) {
                            MarqueeText(text = stringResource(R.string.generic_cancel))
                        }
                        Button(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (!isIpEmpty) {
                                    val name0 = name.ifEmpty { defaultName }

                                    onApply(name0, ip)
                                    onDismissRequest()
                                }
                            }
                        ) {
                            MarqueeText(text = stringResource(R.string.generic_confirm))
                        }
                    }
                }
            }
        }
    }
}