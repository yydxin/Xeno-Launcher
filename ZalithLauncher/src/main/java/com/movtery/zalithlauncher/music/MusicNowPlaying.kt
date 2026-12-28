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
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.utils.CrashLog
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
    LaunchedEffect(Unit) {
        CrashLog.breadcrumb("open now playing lyrics=${controller.lyrics?.lines?.size ?: -1}")
    }
    // 歌词页可见才逐字 30fps 刷新，离开页面立即降频
    DisposableEffect(Unit) {
        controller.setLyricsVisible(true)
        onDispose { controller.setLyricsVisible(false) }
    }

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
                model = coverRequest(track.coverUrl, sizePx = 512),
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
                // derivedStateOf 隔离 30fps 进度更新：只有当前行变化时才重组列表，
                // 长时间游戏后内存紧张时打开歌词页不再整页高频重组
                val currentIndex by remember(lyrics) {
                    derivedStateOf { lyrics.indexAt(controller.positionMs) }
                }
                val listState = rememberLazyListState()
                var firstScrollDone by remember(lyrics) { mutableStateOf(false) }
                LaunchedEffect(currentIndex, lyrics.lines.size) {
                    if (currentIndex >= 0 && lyrics.lines.isNotEmpty()) {
                        val target = (currentIndex - 3).coerceIn(0, lyrics.lines.lastIndex)
                        runCatching {
                            if (!firstScrollDone) {
                                // 首次打开瞬时定位：播了很久时动画滚过上百行会
                                // 逐行组合造成内存峰值，是长时间游戏后开歌词页闪退的嫌疑点
                                listState.scrollToItem(target)
                                firstScrollDone = true
                            } else {
                                listState.animateScrollToItem(target)
                            }
                        }
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(lyrics.lines, key = { index, line -> "$index-${line.timeMs}" }) { index, line ->
                        val isCurrent = index == currentIndex
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { controller.seekTo(line.timeMs) }
                                .padding(vertical = 2.dp)
                        ) {
                            if (isCurrent) {
                                // 逐字渐进点亮：字在演唱时间内从左到右慢慢亮满
                                KaraokeLineText(
                                    line = line,
                                    nextLineTimeMs = lyrics.lines.getOrNull(index + 1)?.timeMs,
                                    positionMs = { controller.positionMs },
                                    sungColor = MaterialTheme.colorScheme.primary,
                                    unsungColor = MaterialTheme.colorScheme.onSurface
                                        .copy(alpha = 0.45f),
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
 * 逐字卡拉OK渐进点亮：每个字在其演唱时间段内从左到右慢慢亮满，
 * 像正常音乐平台的扫字效果，而不是唱到就整字全亮。
 * 有逐字时间（网易云 yrc / QQ QRC / 酷狗 KRC / 汽水 / 波点）时按词内字符
 * 位置插值每个字的起止时间；只有整行 LRC 时按行时长均匀估算。
 * 实现：未唱层全文 + 已唱层全文按当前字位置裁剪（多行时逐行裁剪），
 * 裁剪右边缘随播放进度在当前字内平滑推进。
 */
private data class KaraokeCharTiming(val startMs: Long, val endMs: Long)

private fun karaokeTimings(
    line: me.sorihiko.dango.lyrics.LyricLine,
    nextLineTimeMs: Long?
): Pair<String, List<KaraokeCharTiming>> {
    val words = line.words
    if (!words.isNullOrEmpty()) {
        val text = StringBuilder()
        val timings = mutableListOf<KaraokeCharTiming>()
        words.forEach { word ->
            val chars = word.text.toList()
            if (chars.isEmpty()) return@forEach
            val charDur = if (word.durMs > 0) word.durMs.toFloat() / chars.size else 0f
            chars.forEachIndexed { index, char ->
                text.append(char)
                val start = word.startMs + (charDur * index).toLong()
                val end = if (charDur > 0f) {
                    word.startMs + (charDur * (index + 1)).toLong()
                } else {
                    start
                }
                timings += KaraokeCharTiming(start, maxOf(end, start))
            }
        }
        if (timings.isNotEmpty()) return text.toString() to timings
    }
    val lineDur = ((nextLineTimeMs ?: (line.timeMs + 4000)) - line.timeMs)
        .coerceIn(1000L, 8000L)
    val chars = line.text.toList()
    if (chars.isEmpty()) return line.text to emptyList()
    val charDur = lineDur.toFloat() / chars.size
    val timings = chars.mapIndexed { index, _ ->
        KaraokeCharTiming(
            startMs = line.timeMs + (charDur * index).toLong(),
            endMs = line.timeMs + (charDur * (index + 1)).toLong()
        )
    }
    return line.text to timings
}

@Composable
internal fun KaraokeLineText(
    line: me.sorihiko.dango.lyrics.LyricLine,
    nextLineTimeMs: Long?,
    positionMs: () -> Long,
    sungColor: Color,
    unsungColor: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit = TextUnit.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val (plainText, timings) = remember(line, nextLineTimeMs) {
        karaokeTimings(line, nextLineTimeMs)
    }
    // 已唱进度（字符数，含当前字的小数部分）；在此读取进度状态，
    // 30fps 更新只重组当前行，不波及整个歌词列表/页面
    val position = positionMs()
    var sungFloat = 0f
    for (timing in timings) {
        when {
            position >= timing.endMs && timing.endMs > timing.startMs -> sungFloat += 1f
            position > timing.startMs && timing.endMs > timing.startMs -> {
                sungFloat += (position - timing.startMs).toFloat() /
                    (timing.endMs - timing.startMs).toFloat()
                break
            }
            position >= timing.startMs -> sungFloat += 1f
            else -> break
        }
    }
    var layout by remember(plainText) { mutableStateOf<TextLayoutResult?>(null) }
    Box {
        Text(
            text = plainText,
            color = unsungColor,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            lineHeight = lineHeight,
            maxLines = maxLines,
            overflow = overflow,
            onTextLayout = { layout = it }
        )
        Text(
            text = plainText,
            color = sungColor,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            lineHeight = lineHeight,
            maxLines = maxLines,
            overflow = overflow,
            modifier = Modifier.drawWithContent {
                val result = layout
                if (result == null || sungFloat <= 0f || plainText.isEmpty()) {
                    return@drawWithContent
                }
                if (sungFloat >= plainText.length) {
                    drawContent()
                    return@drawWithContent
                }
                runCatching {
                    val charIndex = sungFloat.toInt().coerceIn(0, plainText.lastIndex)
                    val fraction = (sungFloat - charIndex).coerceIn(0f, 1f)
                    val charLine = result.getLineForOffset(charIndex)
                    // 当前行之前的行整行已唱
                    for (l in 0 until charLine) {
                        clipRect(
                            left = 0f,
                            top = result.getLineTop(l),
                            right = size.width,
                            bottom = result.getLineBottom(l)
                        ) { this@drawWithContent.drawContent() }
                    }
                    // 当前行裁剪到当前字内部的渐进位置
                    val box = result.getBoundingBox(charIndex)
                    val clipRight = (box.left + box.width * fraction)
                        .coerceIn(0f, size.width)
                    clipRect(
                        left = 0f,
                        top = result.getLineTop(charLine),
                        right = clipRight,
                        bottom = result.getLineBottom(charLine)
                    ) { this@drawWithContent.drawContent() }
                }.onFailure {
                    // 布局异常时回退整字高亮，不崩
                    if (sungFloat >= 1f) drawContent()
                }
            }
        )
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
    // 悬浮窗大小倍率（播放器设置里可调）：先轻量加载持久化值，默认 1.0=原大小
    val context = LocalContext.current
    controller.loadUiPrefs(context)
    val scale = controller.islandScale
    val density = LocalDensity.current
    var dragging by remember { mutableStateOf(false) }
    val track = controller.currentTrack
    var expanded by remember { mutableStateOf(false) }
    val visible = controller.islandEnabled && !panelOpen && track != null &&
        (controller.isPlaying || controller.isBuffering)
    // 灵动岛歌词可见时同样需要逐字刷新；隐藏/关歌词时降频
    DisposableEffect(visible, controller.islandLyricsEnabled) {
        controller.setLyricsVisible(visible && controller.islandLyricsEnabled)
        onDispose { controller.setLyricsVisible(false) }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        if (track != null) {
            Surface(
                shape = RoundedCornerShape((28 * scale).dp),
                color = Color.Black.copy(alpha = 0.72f),
                contentColor = Color.White,
                shadowElevation = (if (dragging) 16 * scale else 8 * scale).dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = with(density) { controller.islandOffsetX.dp.roundToPx() },
                            y = with(density) { controller.islandOffsetY.dp.roundToPx() }
                        )
                    }
                    .pointerInput(controller.islandDragEnabled) {
                        if (controller.islandDragEnabled) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { dragging = true },
                                onDragEnd = {
                                    dragging = false
                                    controller.saveIslandOffset(context)
                                },
                                onDragCancel = {
                                    dragging = false
                                    controller.saveIslandOffset(context)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    controller.moveIslandBy(
                                        dxDp = dragAmount.x / density.density,
                                        dyDp = dragAmount.y / density.density
                                    )
                                }
                            )
                        }
                    }
                    .clickable { expanded = !expanded }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = (12 * scale).dp, vertical = (8 * scale).dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = coverRequest(track.coverUrl, sizePx = 128),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size((36 * scale).dp).clip(CircleShape)
                            .background(Color.DarkGray)
                    )
                    Spacer(Modifier.width((10 * scale).dp))
                    Column(modifier = Modifier.width((if (expanded) 220 * scale else 150 * scale).dp)) {
                        Text(track.name, fontSize = (13 * scale).sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val lyricLine by remember(controller.lyrics, controller.islandLyricsEnabled) {
                            derivedStateOf {
                                if (controller.islandLyricsEnabled) {
                                    controller.lyrics?.let { lyrics ->
                                        val index = lyrics.indexAt(controller.positionMs)
                                        lyrics.lines.getOrNull(index)?.let { line ->
                                            line to lyrics.lines.getOrNull(index + 1)?.timeMs
                                        }
                                    }
                                } else null
                            }
                        }
                        val currentLyricLine = lyricLine
                        if (currentLyricLine != null && currentLyricLine.first.text.isNotBlank()) {
                            KaraokeLineText(
                                line = currentLyricLine.first,
                                nextLineTimeMs = currentLyricLine.second,
                                positionMs = { controller.positionMs },
                                sungColor = Color(0xFFFF5C8A),
                                unsungColor = Color.White.copy(alpha = 0.75f),
                                fontSize = (11 * scale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                track.artists.joinToString(" / "),
                                fontSize = (11 * scale).sp,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (expanded && controller.durationMs > 0) {
                            Spacer(Modifier.height((6 * scale).dp))
                            Box(
                                modifier = Modifier.fillMaxWidth().height((3 * scale).dp)
                                    .clip(RoundedCornerShape((2 * scale).dp))
                                    .background(Color.White.copy(alpha = 0.25f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(
                                            (controller.positionMs.toFloat() / controller.durationMs)
                                                .coerceIn(0f, 1f)
                                        )
                                        .height((3 * scale).dp)
                                        .background(Color(0xFFFF5C8A))
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width((6 * scale).dp))
                    IconButton(onClick = { controller.togglePlayPause() }, modifier = Modifier.size((36 * scale).dp)) {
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
                        IconButton(onClick = { controller.next() }, modifier = Modifier.size((36 * scale).dp)) {
                            Icon(
                                painterResource(R.drawable.ic_skip_next_filled),
                                contentDescription = "下一首",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = onOpenPlayer, modifier = Modifier.size((36 * scale).dp)) {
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
