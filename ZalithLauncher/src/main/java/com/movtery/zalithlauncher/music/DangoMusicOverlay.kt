/*
 * Zalith Launcher 2 / XenoLauncher
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Dango Music overlay window, modeled on DangoMusic
 * (https://github.com/Sorihiko/DangoMusic, GPL-3.0, author Sorihiko),
 * opened from the in-game menu entry below NoteWeaver.
 */

package com.movtery.zalithlauncher.music

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onCardColor

/** Dango Music 悬浮窗开关状态（游戏菜单入口与 Song card 共用）。 */
object DangoMusicUiState {
    var open by mutableStateOf(false)
}

/** Dango Music 悬浮窗：与 NoteWeaver 相同的悬浮窗形态，独立页面。 */
@Composable
fun DangoMusicOverlay() {
    val open = DangoMusicUiState.open
    // 播放器窗口大小倍率（播放器设置里可调）：默认 1.0=原大小 95%×92%
    MusicPlayerController.loadUiPrefs(LocalContext.current)
    val overlayScale = MusicPlayerController.overlayScale
    BackHandler(enabled = open) {
        DangoMusicUiState.open = false
    }
    AnimatedVisibility(
        visible = open,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            // 背景层：点击关闭（播放不中断，可通过 Song card 控制）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = { DangoMusicUiState.open = false }
                    )
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.95f * overlayScale)
                    .fillMaxHeight(0.92f * overlayScale),
                shape = MaterialTheme.shapes.extraLarge,
                color = cardColor(false),
                contentColor = onCardColor(),
                shadowElevation = 6.dp
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    MusicPanel(modifier = Modifier.fillMaxSize())
                    IconButton(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(all = 8.dp),
                        onClick = { DangoMusicUiState.open = false }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "关闭 Dango Music"
                        )
                    }
                }
            }
        }
    }
}
