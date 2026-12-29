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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.utils.CrashLog
import kotlinx.coroutines.launch
import me.sorihiko.dango.music.MusicSource
import me.sorihiko.dango.music.MusicSources
import me.sorihiko.dango.music.NeteasePlaylist
import me.sorihiko.dango.music.NeteaseTrack
import me.sorihiko.dango.music.SourceArtist

@Composable
private fun LoadingBox(message: String = "加载中…") {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(10.dp))
            Text(message, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ErrorBox(message: String, onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onRetry) { Text("重试") }
        }
    }
}

@Composable
internal fun PlaylistGridPage(
    source: MusicSource,
    title: String,
    loader: () -> List<NeteasePlaylist>,
    onOpen: (NeteasePlaylist) -> Unit
) {
    var playlists by remember(source, title) { mutableStateOf<List<NeteasePlaylist>?>(null) }
    var error by remember(source, title) { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(source, title, reloadKey) {
        playlists = null
        error = null
        val result = ioCatching { loader() }
        result.onSuccess { playlists = it.take(300) }
            .onFailure { error = "加载失败：${it.message ?: it.javaClass.simpleName}" }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        when {
            error != null -> ErrorBox(error.orEmpty()) { reloadKey++ }
            playlists == null -> LoadingBox()
            playlists.orEmpty().isEmpty() -> Text(
                "暂无内容（可能需要先扫码登录）",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 132.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                itemsIndexed(playlists.orEmpty(), key = { index, playlist -> "$index-${playlist.id}" }) { _, playlist ->
                    PlaylistCard(playlist) { onOpen(playlist) }
                }
            }
        }
    }
}

@Composable
internal fun MyPlaylistsPage(
    source: MusicSource,
    accountVersion: Int,
    onOpen: (NeteasePlaylist) -> Unit,
    onLoginClick: () -> Unit
) {
    var playlists by remember(source, accountVersion) { mutableStateOf<List<NeteasePlaylist>?>(null) }
    var savedAlbums by remember(source, accountVersion) { mutableStateOf<List<NeteasePlaylist>>(emptyList()) }
    var error by remember(source, accountVersion) { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(source, accountVersion, reloadKey) {
        playlists = null
        error = null
        val result = ioCatching {
                val api = MusicSources.api(source)
                val lists = api.playlists()
                // 酷狗收藏专辑就是云歌单里挑 album 的，从已拉列表拆分，
                // 不再把整套分页跑第二遍（首页未完时点我的歌单最危险）
                lists to when {
                    !api.hasSavedAlbums -> emptyList()
                    source == MusicSource.KUGOU -> lists.filter { it.album }
                    else -> runCatching { api.savedAlbums() }.getOrDefault(emptyList())
                }
            }
        result.onSuccess { (lists, albums) ->
            playlists = lists.take(300)
            savedAlbums = albums.take(300)
        }.onFailure { error = "加载失败：${it.message ?: it.javaClass.simpleName}" }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("我的歌单", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        when {
            error != null -> ErrorBox(error.orEmpty()) { reloadKey++ }
            playlists == null -> LoadingBox()
            playlists.orEmpty().isEmpty() && savedAlbums.isEmpty() -> Column {
                Text("还没有歌单，先扫码登录后这里会显示你的歌单和收藏专辑。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Button(onClick = onLoginClick) { Text("扫码登录") }
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 132.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                itemsIndexed(playlists.orEmpty(), key = { index, playlist -> "pl-$index-${playlist.id}" }) { _, playlist ->
                    PlaylistCard(playlist) { onOpen(playlist) }
                }
                itemsIndexed(savedAlbums, key = { index, album -> "al-$index-${album.id}" }) { _, album ->
                    PlaylistCard(album) { onOpen(album) }
                }
            }
        }
    }
}

@Composable
internal fun PlaylistCard(playlist: NeteasePlaylist, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        Box {
            AsyncImage(
                model = coverRequest(playlist.coverUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            if (playlist.trackCount > 0) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.55f),
                    contentColor = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                ) {
                    Text(
                        "${playlist.trackCount} 首",
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            playlist.name,
            fontSize = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 16.sp
        )
    }
}

@Composable
internal fun PlaylistDetailPage(
    source: MusicSource,
    playlist: NeteasePlaylist,
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (NeteasePlaylist) -> Unit
) {
    var tracks by remember(source, playlist.id) { mutableStateOf<List<NeteaseTrack>?>(null) }
    var error by remember(source, playlist.id) { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    val controller = MusicPlayerController

    LaunchedEffect(source, playlist.id, reloadKey) {
        tracks = null
        error = null
        val result = ioCatching { MusicSources.api(source).playlistTracks(playlist.id) }
        result.onSuccess { tracks = it.take(500) }
            .onFailure { error = "加载失败：${it.message ?: it.javaClass.simpleName}" }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "返回")
            }
            AsyncImage(
                model = coverRequest(playlist.coverUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${sourceLabel(source)} · ${tracks?.size ?: playlist.trackCount} 首",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { tracks?.takeIf { it.isNotEmpty() }?.let { controller.playQueue(it, 0) } },
                enabled = !tracks.isNullOrEmpty()
            ) {
                Icon(painterResource(R.drawable.ic_play_arrow_filled), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("播放全部")
            }
        }
        Spacer(Modifier.height(10.dp))
        when {
            error != null -> ErrorBox(error.orEmpty()) { reloadKey++ }
            tracks == null -> LoadingBox("正在加载歌曲…")
            tracks.orEmpty().isEmpty() -> Text("歌单里没有歌曲", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> TrackList(
                tracks = tracks.orEmpty(),
                onPlay = { index -> controller.playQueue(tracks.orEmpty(), index) },
                onArtistClick = onArtistClick,
                onAlbumClick = onAlbumClick
            )
        }
    }
}

@Composable
internal fun SearchPage(
    source: MusicSource,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (NeteasePlaylist) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember(source) { mutableStateOf<List<NeteaseTrack>?>(null) }
    var searching by remember(source) { mutableStateOf(false) }
    var error by remember(source) { mutableStateOf<String?>(null) }
    var searchGeneration by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val controller = MusicPlayerController

    fun doSearch() {
        val keyword = query.trim()
        if (keyword.isEmpty() || searching) return
        // 捕获音源与代次：切音源后旧搜索结果绝不写回新音源页面
        val searchSource = source
        CrashLog.breadcrumb("search source=${searchSource.key}")
        val generation = ++searchGeneration
        searching = true
        error = null
        scope.launch {
            val result = ioCatching { MusicSources.api(searchSource).search(keyword) }
            if (generation != searchGeneration || searchSource != source) return@launch
            searching = false
            result.onSuccess { results = it.take(300) }
                .onFailure { error = "搜索失败：${it.message ?: it.javaClass.simpleName}" }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("搜索歌曲", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("在${sourceLabel(source)}搜索歌曲、歌手") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            Button(onClick = { doSearch() }, enabled = !searching) {
                Icon(painterResource(R.drawable.ic_search), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("搜索")
            }
        }
        Spacer(Modifier.height(12.dp))
        when {
            searching -> LoadingBox("搜索中…")
            error != null -> ErrorBox(error.orEmpty()) { doSearch() }
            results == null -> Text(
                "输入关键词后点搜索，点歌曲即可播放。",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            results.orEmpty().isEmpty() -> Text("没有搜到相关歌曲", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> TrackList(
                tracks = results.orEmpty(),
                onPlay = { index -> controller.playQueue(results.orEmpty(), index) },
                onArtistClick = onArtistClick,
                onAlbumClick = onAlbumClick
            )
        }
    }
}

@Composable
internal fun ArtistPage(
    source: MusicSource,
    artistId: String,
    onBack: () -> Unit,
    onOpenAlbum: (NeteasePlaylist) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (NeteasePlaylist) -> Unit
) {
    var artist by remember(source, artistId) { mutableStateOf<SourceArtist?>(null) }
    var albums by remember(source, artistId) { mutableStateOf<List<NeteasePlaylist>>(emptyList()) }
    var error by remember(source, artistId) { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    val controller = MusicPlayerController

    LaunchedEffect(source, artistId, reloadKey) {
        artist = null
        error = null
        val result = ioCatching {
                val api = MusicSources.api(source)
                val info = api.artist(artistId) ?: error("找不到这位歌手")
                info to runCatching { api.artistAlbums(artistId) }.getOrDefault(emptyList())
            }
        result.onSuccess { (info, albumList) ->
            artist = info
            albums = albumList
        }.onFailure { error = "加载失败：${it.message ?: it.javaClass.simpleName}" }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "返回")
            }
            Text("歌手", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        when {
            error != null -> ErrorBox(error.orEmpty()) { reloadKey++ }
            artist == null -> LoadingBox()
            else -> {
                val info = artist ?: return@Column
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(
                                model = coverRequest(info.picUrl),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(84.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(info.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                if (info.alias.isNotEmpty()) {
                                    Text(
                                        info.alias.joinToString(" / "),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "${info.songCount} 首歌曲 · ${info.albumCount} 张专辑",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (info.brief.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        info.brief,
                                        fontSize = 12.sp,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (info.hotSongs.isNotEmpty()) {
                                Button(onClick = { controller.playQueue(info.hotSongs, 0) }) {
                                    Icon(painterResource(R.drawable.ic_play_arrow_filled), contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("播放热门")
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("热门歌曲", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    itemsIndexed(info.hotSongs, key = { index, track -> "$index-${track.key}" }) { index, track ->
                        TrackRow(
                            track = track,
                            index = index,
                            onPlay = { controller.playQueue(info.hotSongs, index) },
                            onArtistClick = onArtistClick,
                            onAlbumClick = onAlbumClick
                        )
                    }
                    if (albums.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(14.dp))
                            Text("专辑", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                        }
                        itemsIndexed(albums, key = { index, album -> "$index-${album.id}" }) { _, album ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenAlbum(album) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = coverRequest(album.coverUrl),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(album.name, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (album.trackCount > 0) {
                                        Text("${album.trackCount} 首", fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Icon(painterResource(R.drawable.ic_keyboard_arrow_right), contentDescription = null)
                            }
                        }
                    }
                }
            }
        }
    }
}

