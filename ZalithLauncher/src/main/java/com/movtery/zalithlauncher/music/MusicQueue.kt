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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.movtery.zalithlauncher.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.sorihiko.dango.music.MusicSources
import me.sorihiko.dango.music.NeteasePlaylist
import me.sorihiko.dango.music.NeteaseTrack

@Composable
internal fun QueuePage() {
    val controller = MusicPlayerController
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("播放队列", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${controller.queue.size} 首", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (controller.queue.isNotEmpty()) {
                TextButton(onClick = { controller.clearQueue() }) { Text("清空队列") }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (controller.queue.isEmpty()) {
            Text("队列是空的，去首页或搜索里点一首歌开始播放。",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(controller.queue, key = { index, track -> "$index-${track.key}" }) { index, track ->
                    val isCurrent = index == controller.queueIndex
                    Surface(
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.clickable { controller.playAt(index) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = coverRequest(track.coverUrl),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.name, fontSize = 14.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal)
                                Text(track.artists.joinToString(" / "), fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (isCurrent) {
                                Icon(
                                    painterResource(
                                        if (controller.isPlaying) R.drawable.ic_pause_filled
                                        else R.drawable.ic_play_arrow_filled
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { controller.removeFromQueue(index) }) {
                                Icon(painterResource(R.drawable.ic_close), contentDescription = "移出队列",
                                    modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrackList(
    tracks: List<NeteaseTrack>,
    onPlay: (Int) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (NeteasePlaylist) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        itemsIndexed(tracks, key = { index, track -> "$index-${track.key}" }) { index, track ->
            TrackRow(
                track = track,
                index = index,
                onPlay = { onPlay(index) },
                onArtistClick = onArtistClick,
                onAlbumClick = onAlbumClick
            )
        }
    }
}

@Composable
internal fun TrackRow(
    track: NeteaseTrack,
    index: Int,
    onPlay: () -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (NeteasePlaylist) -> Unit
) {
    val controller = MusicPlayerController
    val isCurrent = controller.currentTrack?.key == track.key
    var menuExpanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var menuMessage by remember { mutableStateOf<String?>(null) }

    Surface(
        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.clickable(onClick = onPlay)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${index + 1}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(28.dp)
            )
            AsyncImage(
                model = coverRequest(track.coverUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(track.name, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal)
                Text(
                    buildString {
                        append(track.artists.joinToString(" / ").ifBlank { "未知歌手" })
                        if (track.albumName.isNotBlank()) append(" · ${track.albumName}")
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                formatMs(track.durationMs),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "更多",
                        modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("下一首播放") },
                        onClick = { menuExpanded = false; controller.playNext(track) }
                    )
                    DropdownMenuItem(
                        text = { Text("加入队列") },
                        onClick = { menuExpanded = false; controller.addToQueue(track) }
                    )
                    if (track.artists.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text("查看歌手") },
                            onClick = {
                                menuExpanded = false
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
                                        else menuMessage = "找不到这位歌手"
                                    }
                                }
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("查看专辑") },
                        onClick = {
                            menuExpanded = false
                            scope.launch {
                                val album = ioCatching {
                                    MusicSources.api(track.source).albumOf(track)
                                }.getOrNull()
                                if (album != null) onAlbumClick(album)
                                else menuMessage = "这首歌没有专辑信息"
                            }
                        }
                    )
                }
            }
        }
    }
    menuMessage?.let { message ->
        LaunchedEffect(message) {
            delay(2500)
            menuMessage = null
        }
        Text(message, fontSize = 12.sp, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(start = 48.dp, bottom = 4.dp))
    }
}

