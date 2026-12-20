/*
 * Zalith Launcher 2 / XenoLauncher
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Now-playing page (cover + scrolling word-by-word lyrics) and the
 * Song card / Dynamic Island style overlay, modeled on DangoMusic
 * (https://github.com/Sorihiko/DangoMusic, GPL-3.0, author Sorihiko).
 * Lyrics are shown on screen only; the 3D in-world lyrics of the
 * original mod are intentionally not included.
 */

package com.movtery.zalithlauncher.music

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.movtery.zalithlauncher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.sorihiko.dango.music.MusicSources
import me.sorihiko.dango.music.NeteasePlaylist

/** 正在播放页：左侧封面，右侧滚动歌词（逐字高亮）。 */
@Composable
internal fun MusicNowPlayingPage(
    onArtistClick: (String) -> Unit,
    onAlbumClick: (NeteasePlaylist) -> Unit
) {
    val controller = MusicPlayerController
    val track = controller.currentTrack
    val scope = rememberCoroutineScope()

    if (track == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("还没有播放歌曲，去首页或搜索里选一首吧。",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    Row(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Column(
            modifier = Modifier.width(300.dp).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AsyncImage(
                model = coverRequest(track.coverUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(260.dp).clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(Modifier.height(16.dp))
            Text(track.name, style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(
                track.artists.joinToString(" / ").ifBlank { "未知歌手" },
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(enabled = track.artists.isNotEmpty()) {
                    val knownId = track.artistIds.firstOrNull { it.isNotBlank() }
                    if (knownId != null) {
                        onArtistClick(knownId)
                    } else {
                        scope.launch {
                            val found = ioCatching {
                                MusicSources.api(track.source)
                                    .findArtist(track.artists.firstOrNull().orEmpty())
                            }.getOrDefault("")
                            if (found.isNotBlank()) onArtistClick(found)
                        }
                    }
                }
            )
            if (track.albumName.isNotBlank()) {
                Text(
                    track.albumName,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable {
                        scope.launch {
                            val album = ioCatching {
                                MusicSources.api(track.source).albumOf(track)
                            }.getOrNull()
                            if (album != null) onAlbumClick(album)
                        }
                    }
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "${sourceLabel(track.source)}${if (controller.trialOnly) " · 试听片段" else ""}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.width(24.dp))

        // 歌词区
        val lyrics = controller.lyrics
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (lyrics == null || lyrics.lines.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (controller.isBuffering) "正在加载…" else "暂无歌词",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val currentIndex = lyrics.indexAt(controller.positionMs)
                val listState = rememberLazyListState()
                LaunchedEffect(currentIndex, lyrics.lines.size) {
                    if (currentIndex >= 0 && lyrics.lines.isNotEmpty()) {
                        runCatching {
                            listState.animateScrollToItem(
                                index = (currentIndex - 3).coerceIn(0, lyrics.lines.lastIndex)
                            )
                        }
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(lyrics.lines) { index, line ->
                        val isCurrent = index == currentIndex
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { controller.seekTo(line.timeMs) }
                                .padding(vertical = 2.dp)
                        ) {
                            if (isCurrent) {
                                // 逐字高亮：唱到哪个字亮哪个字
                                Text(
                                    text = karaokeText(
                                        line = line,
                                        nextLineTimeMs = lyrics.lines.getOrNull(index + 1)?.timeMs,
                                        positionMs = controller.positionMs,
                                        sungColor = MaterialTheme.colorScheme.primary,
                                        unsungColor = MaterialTheme.colorScheme.onSurface
                                            .copy(alpha = 0.45f)
                                    ),
                                    fontSize = 20.sp,
                                    lineHeight = 28.sp
                                )
                            } else {
                                Text(
                                    text = line.text,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                )
                            }
                            line.translation?.takeIf { it.isNotBlank() }?.let { translation ->
                                Text(
                                    translation,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                        .copy(alpha = if (isCurrent) 0.9f else 0.6f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 逐字卡拉OK高亮：唱到哪个字亮哪个字。
 * 有逐字时间（网易云 yrc / QQ QRC / 酷狗 KRC）时按词内字符位置插值每个字的开始时间；
 * 只有整行 LRC 时按行时长（到下一行）把字符均匀摊开估算。
 */
internal fun karaokeText(
    line: me.sorihiko.dango.lyrics.LyricLine,
    nextLineTimeMs: Long?,
    positionMs: Long,
    sungColor: Color,
    unsungColor: Color
): AnnotatedString = buildAnnotatedString {
    val words = line.words
    if (!words.isNullOrEmpty()) {
        words.forEach { word ->
            val chars = word.text.toList()
            if (chars.isEmpty()) return@forEach
            val charDur = if (word.durMs > 0) word.durMs.toFloat() / chars.size else 0f
            chars.forEachIndexed { index, char ->
                val charStart = word.startMs + (charDur * index).toLong()
                withStyle(
                    SpanStyle(
                        color = if (positionMs >= charStart) sungColor else unsungColor,
                        fontWeight = FontWeight.Bold
                    )
                ) { append(char.toString()) }
            }
        }
    } else {
        val lineDur = ((nextLineTimeMs ?: (line.timeMs + 4000)) - line.timeMs)
            .coerceIn(1000L, 8000L)
        val chars = line.text.toList()
        if (chars.isEmpty()) return@buildAnnotatedString
        val charDur = lineDur.toFloat() / chars.size
        chars.forEachIndexed { index, char ->
            val charStart = line.timeMs + (charDur * index).toLong()
            withStyle(
                SpanStyle(
                    color = if (positionMs >= charStart) sungColor else unsungColor,
                    fontWeight = FontWeight.Bold
                )
            ) { append(char.toString()) }
        }
    }
}

/**
 * Song card / 灵动岛式悬浮显示：悬浮窗关闭且正在播放时，
 * 在游戏画面顶部居中显示当前歌曲，可暂停/切歌，点卡片打开播放器。
 */
@Composable
fun MusicSongCard(
    panelOpen: Boolean,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val controller = MusicPlayerController
    val track = controller.currentTrack
    var expanded by remember { mutableStateOf(false) }
    val visible = !panelOpen && track != null && (controller.isPlaying || controller.isBuffering)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        if (track != null) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.Black.copy(alpha = 0.72f),
                contentColor = Color.White,
                shadowElevation = 8.dp,
                modifier = Modifier.clickable { expanded = !expanded }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = coverRequest(track.coverUrl),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(36.dp).clip(CircleShape)
                            .background(Color.DarkGray)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.width(if (expanded) 220.dp else 150.dp)) {
                        Text(track.name, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val lyricLine = if (controller.islandLyricsEnabled) {
                            controller.lyrics?.let { lyrics ->
                                val index = lyrics.indexAt(controller.positionMs)
                                lyrics.lines.getOrNull(index)?.let { line ->
                                    line to lyrics.lines.getOrNull(index + 1)?.timeMs
                                }
                            }
                        } else null
                        if (lyricLine != null && lyricLine.first.text.isNotBlank()) {
                            Text(
                                text = karaokeText(
                                    line = lyricLine.first,
                                    nextLineTimeMs = lyricLine.second,
                                    positionMs = controller.positionMs,
                                    sungColor = Color(0xFFFF5C8A),
                                    unsungColor = Color.White.copy(alpha = 0.75f)
                                ),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                track.artists.joinToString(" / "),
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (expanded && controller.durationMs > 0) {
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier.fillMaxWidth().height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.25f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(
                                            (controller.positionMs.toFloat() / controller.durationMs)
                                                .coerceIn(0f, 1f)
                                        )
                                        .height(3.dp)
                                        .background(Color(0xFFFF5C8A))
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    IconButton(onClick = { controller.togglePlayPause() }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            painterResource(
                                if (controller.isPlaying) R.drawable.ic_pause_filled
                                else R.drawable.ic_play_arrow_filled
                            ),
                            contentDescription = if (controller.isPlaying) "暂停" else "播放",
                            tint = Color.White
                        )
                    }
                    if (expanded) {
                        IconButton(onClick = { controller.next() }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                painterResource(R.drawable.ic_skip_next_filled),
                                contentDescription = "下一首",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = onOpenPlayer, modifier = Modifier.size(36.dp)) {
                            Icon(
                                painterResource(R.drawable.ic_music_note),
                                contentDescription = "打开音乐播放器",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
