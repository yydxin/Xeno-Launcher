/*
 * Zalith Launcher 2 / XenoLauncher
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Music player UI adapted for the XenoLauncher in-game NoteWeaver panel,
 * modeled on DangoMusic (https://github.com/Sorihiko/DangoMusic, GPL-3.0,
 * author Sorihiko): home/recommend, charts, playlists, search, artist and
 * album pages, queue and QR-code login for NetEase / QQ Music / Kugou.
 * The 3D in-world lyrics and Listen Together (Firebase) features of
 * DangoMusic are intentionally not included.
 */

package com.movtery.zalithlauncher.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.ui.glass.GlassSlider as Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.movtery.zalithlauncher.R
import kotlinx.coroutines.launch
import me.sorihiko.dango.music.AudioQuality
import me.sorihiko.dango.music.MusicSources
import me.sorihiko.dango.music.PlaybackQuality

/** 底部播放栏 */
@Composable
internal fun MusicPlayerBar(onOpenNowPlaying: () -> Unit) {
    val context = LocalContext.current
    val controller = MusicPlayerController
    val track = controller.currentTrack
    var qualityMenu by remember { mutableStateOf(false) }
    var liked by remember(track?.key) { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(track?.key) {
        liked = null
        val current = track ?: return@LaunchedEffect
        val api = MusicSources.api(current.source)
        if (api.canLike) {
            liked = ioCatching { api.likedState(current) }.getOrNull()
        }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
        controller.errorMessage?.let { message ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(message, fontSize = 12.sp, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f))
                IconButton(onClick = { controller.errorMessage = null }, modifier = Modifier.size(24.dp)) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = "关闭提示",
                        modifier = Modifier.size(14.dp))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = coverRequest(track?.coverUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(enabled = track != null, onClick = onOpenNowPlaying)
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.width(170.dp)
                    .clickable(enabled = track != null, onClick = onOpenNowPlaying)
            ) {
                Text(
                    track?.name ?: "未在播放",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    buildString {
                        append(track?.artists?.joinToString(" / ").orEmpty())
                        if (controller.trialOnly) append(" · 试听片段")
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = { controller.previous() }, enabled = track != null) {
                Icon(painterResource(R.drawable.ic_skip_previous_filled), contentDescription = "上一首")
            }
            FilledIconButton(onClick = { controller.togglePlayPause() }, enabled = controller.queue.isNotEmpty()) {
                if (controller.isBuffering) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        painterResource(
                            if (controller.isPlaying) R.drawable.ic_pause_filled
                            else R.drawable.ic_play_arrow_filled
                        ),
                        contentDescription = if (controller.isPlaying) "暂停" else "播放"
                    )
                }
            }
            IconButton(onClick = { controller.next() }, enabled = track != null) {
                Icon(painterResource(R.drawable.ic_skip_next_filled), contentDescription = "下一首")
            }

            Text(formatMs(controller.positionMs), fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            var scrubbing by remember { mutableStateOf<Float?>(null) }
            Slider(
                value = scrubbing ?: if (controller.durationMs > 0) {
                    (controller.positionMs.toFloat() / controller.durationMs).coerceIn(0f, 1f)
                } else 0f,
                onValueChange = { scrubbing = it },
                onValueChangeFinished = {
                    scrubbing?.let { controller.seekTo((it * controller.durationMs).toLong()) }
                    scrubbing = null
                },
                enabled = track != null && controller.durationMs > 0,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            Text(formatMs(controller.durationMs), fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (liked != null && track != null) {
                IconButton(onClick = {
                    val target = !(liked ?: false)
                    scope.launch {
                        val ok = ioCatching {
                            MusicSources.api(track.source).setLiked(track, target)
                            true
                        }.getOrDefault(false)
                        if (ok) liked = target
                        else controller.errorMessage = "红心操作失败，请重试"
                    }
                }) {
                    Icon(
                        painterResource(
                            if (liked == true) R.drawable.ic_favorite_filled
                            else R.drawable.ic_favorite_outlined
                        ),
                        contentDescription = "我喜欢",
                        tint = if (liked == true) Color(0xFFFF4D6D)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(onClick = { controller.cyclePlayMode(context) }) {
                Icon(
                    painterResource(
                        when (controller.playMode) {
                            MusicPlayMode.SEQUENCE -> R.drawable.ic_repeat
                            MusicPlayMode.SHUFFLE -> R.drawable.ic_shuffle
                            MusicPlayMode.REPEAT_ONE -> R.drawable.ic_repeat_one
                        }
                    ),
                    contentDescription = when (controller.playMode) {
                        MusicPlayMode.SEQUENCE -> "顺序播放"
                        MusicPlayMode.SHUFFLE -> "随机播放"
                        MusicPlayMode.REPEAT_ONE -> "单曲循环"
                    }
                )
            }

            Box {
                TextButton(onClick = { qualityMenu = true }) {
                    Text(
                        when (PlaybackQuality.default) {
                            AudioQuality.STANDARD -> "标准"
                            AudioQuality.HIGH -> "高品质"
                            AudioQuality.LOSSLESS -> "无损"
                        },
                        fontSize = 12.sp
                    )
                }
                DropdownMenu(expanded = qualityMenu, onDismissRequest = { qualityMenu = false }) {
                    listOf(
                        AudioQuality.STANDARD to "标准音质",
                        AudioQuality.HIGH to "高品质",
                        AudioQuality.LOSSLESS to "无损音质"
                    ).forEach { (quality, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                qualityMenu = false
                                controller.selectQuality(context, quality)
                                controller.errorMessage = "音质已切换，下一首生效"
                            }
                        )
                    }
                }
            }
        }
    }
}

