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

import android.content.ContentValues
import android.graphics.BitmapFactory
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.utils.CrashLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import me.sorihiko.dango.music.AudioQuality
import me.sorihiko.dango.music.BodianLogin
import me.sorihiko.dango.music.ExtraSourcePrefs
import me.sorihiko.dango.music.QishuiLogin
import me.sorihiko.dango.music.FnMusicSource
import me.sorihiko.dango.music.FoliaSources
import me.sorihiko.dango.music.LocalMusicSource
import me.sorihiko.dango.music.NavidromeSource
import me.sorihiko.dango.music.MusicSource
import me.sorihiko.dango.music.MusicSources
import me.sorihiko.dango.music.NativeAccounts
import me.sorihiko.dango.music.NativeLogin
import me.sorihiko.dango.music.NeteaseApi
import me.sorihiko.dango.music.NeteaseLogin
import me.sorihiko.dango.music.NeteasePlaylist
import me.sorihiko.dango.music.NeteaseTrack
import me.sorihiko.dango.music.PlaybackQuality
import me.sorihiko.dango.music.SourceArtist

internal enum class MusicPage { HOME, SEARCH, CHARTS, MY_PLAYLISTS, PLAYLIST, ARTIST, NOW_PLAYING, QUEUE }

/**
 * 封面图请求：限制解码尺寸（列表滑动时避免全尺寸大图进内存导致 OOM 杀进程），
 * 异常 URL 直接返回 null 显示占位背景。
 */
@Composable
internal fun coverRequest(url: String?): ImageRequest? {
    val clean = url?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") || it.startsWith("content://") || it.startsWith("file://") }
        ?: return null
    val context = LocalContext.current
    return remember(clean) {
        ImageRequest.Builder(context)
            .data(clean)
            .size(Size(400, 400))
            .build()
    }
}

internal fun sourceLabel(source: MusicSource): String = when (source) {
    MusicSource.NETEASE -> "网易云音乐"
    MusicSource.QQ -> "QQ音乐"
    MusicSource.KUGOU -> "酷狗音乐"
    MusicSource.NAVIDROME -> "Navidrome"
    MusicSource.LOCAL -> "本地音乐"
    MusicSource.FNMUSIC -> "飞牛音乐"
    MusicSource.QISHUI -> "汽水音乐"
    MusicSource.BODIAN -> "波点音乐"
}

internal fun sourceShortLabel(source: MusicSource): String = when (source) {
    MusicSource.NETEASE -> "网易云"
    MusicSource.QQ -> "QQ"
    MusicSource.KUGOU -> "酷狗"
    MusicSource.NAVIDROME -> "Navidrome"
    MusicSource.LOCAL -> "本地"
    MusicSource.FNMUSIC -> "飞牛"
    MusicSource.QISHUI -> "汽水"
    MusicSource.BODIAN -> "波点"
}

internal fun sourceIcon(source: MusicSource): Int = when (source) {
    MusicSource.NETEASE -> R.drawable.ic_source_netease
    MusicSource.QQ -> R.drawable.ic_source_qq
    MusicSource.KUGOU -> R.drawable.ic_source_kugou
    MusicSource.NAVIDROME -> R.drawable.ic_source_navidrome
    MusicSource.LOCAL -> R.drawable.ic_source_local
    MusicSource.FNMUSIC -> R.drawable.ic_source_fnmusic
    MusicSource.QISHUI -> R.drawable.ic_source_qishui
    MusicSource.BODIAN -> R.drawable.ic_source_bodian
}

/**
 * IO 线程执行并捕获异常，但绝不吞 CancellationException：
 * 切音源/切页面时旧协程被取消后若把取消当失败写回状态，
 * 会与新音源的 UI 状态竞态，是切音源小概率闪退的来源之一。
 */
// 全局并发上限：切页取消不了正在阻塞的网络/分页加载，快速连点会叠加
// 多份首页/账号/歌单加载抢内存，是不稳定闪退的主因之一。最多同时跑 2 份，
// 其余排队等待（排队中被取消则直接放弃，不再启动新加载）。
private val musicLoadSemaphore = Semaphore(2)

internal suspend fun <T> ioCatching(block: () -> T): Result<T> =
    musicLoadSemaphore.withPermit {
        withContext(Dispatchers.IO) {
            try {
                Result.success(block())
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Result.failure(error)
            }
        }
    }

internal fun formatMs(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSeconds = ms / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

/** Dango Music 独立页面（游戏菜单 NoteWeaver 下方入口，横屏悬浮窗适配）。 */
@Composable
fun MusicPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val controller = MusicPlayerController
    LaunchedEffect(Unit) { controller.init(context) }

    var page by remember { mutableStateOf(MusicPage.HOME) }
    // 面包屑：记录切页（只记页面名与音源），崩溃日志里能看到崩前在哪个页面
    LaunchedEffect(page, controller.source) {
        CrashLog.breadcrumb("page=$page source=${controller.source.key}")
    }
    var selectedPlaylist by remember { mutableStateOf<NeteasePlaylist?>(null) }
    var selectedArtistId by remember { mutableStateOf<String?>(null) }
    var showLogin by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showConfig by remember { mutableStateOf(false) }
    val openLogin: () -> Unit = {
        when (controller.source) {
            MusicSource.NAVIDROME, MusicSource.FNMUSIC -> showConfig = true
            MusicSource.LOCAL -> {}
            else -> showLogin = true
        }
    }
    var accountVersion by remember { mutableStateOf(0) }

    val source = controller.source

    Row(modifier = modifier.fillMaxSize()) {
        // 左侧导航栏整体可上下滑动（手机横屏高度不足时登录/设置滑得到、点得到），
        // 账号区与设置按钮在栏内底部；标题下不加副标题文字，顶部留白收紧。
        Column(
            modifier = Modifier
                .width(204.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "Dango Music",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))

            // 音源切换（两列，带各平台图标）
            MusicSource.entries.chunked(2).forEach { rowEntries ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    rowEntries.forEach { entry ->
                        val selected = entry == source
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).clickable {
                                if (entry != source) {
                                    controller.selectSource(context, entry)
                                    page = MusicPage.HOME
                                    selectedPlaylist = null
                                    selectedArtistId = null
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painterResource(sourceIcon(entry)),
                                    contentDescription = null,
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = sourceShortLabel(entry),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (rowEntries.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(4.dp))
            HorizontalDivider()

            // 导航区可滚动：高度不够时滚动，不挤占底部账号/设置
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                NavItem("首页推荐", R.drawable.ic_home_filled, page == MusicPage.HOME) { page = MusicPage.HOME }
                NavItem("搜索歌曲", R.drawable.ic_search, page == MusicPage.SEARCH) { page = MusicPage.SEARCH }
                NavItem("排行榜", R.drawable.ic_star_filled, page == MusicPage.CHARTS) { page = MusicPage.CHARTS }
                NavItem("我的歌单", R.drawable.ic_list_down, page == MusicPage.MY_PLAYLISTS) { page = MusicPage.MY_PLAYLISTS }
                NavItem("播放队列", R.drawable.ic_menu, page == MusicPage.QUEUE) { page = MusicPage.QUEUE }
                NavItem("正在播放", R.drawable.ic_music_note, page == MusicPage.NOW_PLAYING) { page = MusicPage.NOW_PLAYING }
            }
            HorizontalDivider()

            // 账号区（栏内底部，滑动可达）
            AccountSection(
                source = source,
                accountVersion = accountVersion,
                onLoginClick = openLogin,
                onLogout = {
                    CrashLog.breadcrumb("logout source=${source.key}")
                    when (source) {
                        MusicSource.NETEASE -> NeteaseApi.logout()
                        MusicSource.NAVIDROME -> FoliaSources.clearNavidrome()
                        MusicSource.FNMUSIC -> Thread {
                            runCatching { FnMusicSource.logout() }
                        }.apply { isDaemon = true; start() }
                        MusicSource.QISHUI -> ExtraSourcePrefs.clearQishui()
                        MusicSource.BODIAN -> ExtraSourcePrefs.clearBodian()
                        MusicSource.LOCAL -> {}
                        else -> NativeAccounts.logout(source)
                    }
                    accountVersion++
                },
                onRefresh = { accountVersion++ }
            )
            // 播放器设置按钮（栏内底部，滑动可达）
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().clickable { showSettings = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painterResource(R.drawable.ic_settings_filled),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("播放器设置", fontSize = 13.sp)
                }
            }
        }

        VerticalDivider()

        // 右侧内容 + 底部播放栏
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (page) {
                    MusicPage.HOME -> PlaylistGridPage(
                        source = source,
                        title = "推荐歌单",
                        loader = { MusicSources.api(source).recommend() },
                        onOpen = { selectedPlaylist = it; page = MusicPage.PLAYLIST }
                    )
                    MusicPage.CHARTS -> PlaylistGridPage(
                        source = source,
                        title = "排行榜",
                        loader = { MusicSources.api(source).charts() },
                        onOpen = { selectedPlaylist = it; page = MusicPage.PLAYLIST }
                    )
                    MusicPage.MY_PLAYLISTS -> MyPlaylistsPage(
                        source = source,
                        accountVersion = accountVersion,
                        onOpen = { selectedPlaylist = it; page = MusicPage.PLAYLIST },
                        onLoginClick = openLogin
                    )
                    MusicPage.SEARCH -> SearchPage(
                        source = source,
                        onArtistClick = { selectedArtistId = it; page = MusicPage.ARTIST },
                        onAlbumClick = { selectedPlaylist = it; page = MusicPage.PLAYLIST }
                    )
                    MusicPage.PLAYLIST -> selectedPlaylist?.let { playlist ->
                        PlaylistDetailPage(
                            source = source,
                            playlist = playlist,
                            onBack = { page = MusicPage.HOME },
                            onArtistClick = { selectedArtistId = it; page = MusicPage.ARTIST },
                            onAlbumClick = { selectedPlaylist = it; page = MusicPage.PLAYLIST }
                        )
                    }
                    MusicPage.ARTIST -> selectedArtistId?.let { artistId ->
                        ArtistPage(
                            source = source,
                            artistId = artistId,
                            onBack = { page = MusicPage.HOME },
                            onOpenAlbum = { selectedPlaylist = it; page = MusicPage.PLAYLIST },
                            onArtistClick = { selectedArtistId = it },
                            onAlbumClick = { selectedPlaylist = it; page = MusicPage.PLAYLIST }
                        )
                    }
                    MusicPage.NOW_PLAYING -> MusicNowPlayingPage(
                        onArtistClick = { selectedArtistId = it; page = MusicPage.ARTIST },
                        onAlbumClick = { selectedPlaylist = it; page = MusicPage.PLAYLIST }
                    )
                    MusicPage.QUEUE -> QueuePage()
                }
            }
            HorizontalDivider()
            MusicPlayerBar(onOpenNowPlaying = { page = MusicPage.NOW_PLAYING })
        }
    }

    if (showSettings) {
        MusicSettingsDialog(onDismiss = { showSettings = false })
    }
    if (showConfig) {
        ServerConfigDialog(
            source = source,
            onDismiss = { showConfig = false },
            onSuccess = {
                CrashLog.breadcrumb("server config saved source=${source.key}")
                showConfig = false
                accountVersion++
            }
        )
    }
    if (showLogin) {
        MusicLoginDialog(
            initialSource = source,
            onDismiss = { showLogin = false },
            onSuccess = {
                CrashLog.breadcrumb("login success source=${source.key}")
                showLogin = false
                accountVersion++
            }
        )
    }
}

@Composable
private fun NavItem(label: String, iconRes: Int, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, fontSize = 13.sp)
        }
    }
}

@Composable
private fun AccountSection(
    source: MusicSource,
    accountVersion: Int,
    onLoginClick: () -> Unit,
    onLogout: () -> Unit,
    onRefresh: () -> Unit = {}
) {
    var nickname by remember(source, accountVersion) { mutableStateOf<String?>(null) }
    var avatarUrl by remember(source, accountVersion) { mutableStateOf("") }
    var checked by remember(source, accountVersion) { mutableStateOf(false) }

    LaunchedEffect(source, accountVersion) {
        val result = ioCatching {
                when (source) {
                    MusicSource.NETEASE -> {
                        if (!NeteaseApi.loggedIn) null
                        else {
                            NeteaseApi.resolveUser()
                            NeteaseApi.nickname.ifBlank { "网易云用户" } to NeteaseApi.avatarUrl
                        }
                    }
                    MusicSource.NAVIDROME ->
                        if (FoliaSources.navidromeConfigured) {
                            FoliaSources.navidromeUser to ""
                        } else null
                    MusicSource.FNMUSIC ->
                        if (FoliaSources.fnConfigured) {
                            FoliaSources.fnUser.ifBlank { "飞牛用户" } to ""
                        } else null
                    MusicSource.LOCAL -> "本地音乐库（${LocalMusicSource.trackCount()} 首）" to ""
                    MusicSource.QISHUI ->
                        if (ExtraSourcePrefs.qishuiLoggedIn) {
                            ExtraSourcePrefs.qishuiNickname.ifBlank { "汽水用户" } to
                                ExtraSourcePrefs.qishuiAvatar
                        } else null
                    MusicSource.BODIAN ->
                        if (ExtraSourcePrefs.bodianLoggedIn) {
                            ExtraSourcePrefs.bodianNickname.ifBlank { "波点用户" } to
                                ExtraSourcePrefs.bodianAvatar
                        } else null
                    else -> NativeAccounts.get(source)?.let {
                        it.nickname.ifBlank { "已登录" } to it.avatarUrl
                    }
                }
        }.getOrNull()
        nickname = result?.first
        avatarUrl = result?.second.orEmpty()
        checked = true
    }

    if (!checked) {
        Text("正在读取账号…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    if (nickname == null) {
        Button(onClick = onLoginClick, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_login), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                when (source) {
                    MusicSource.NAVIDROME -> "配置 Navidrome 服务器"
                    MusicSource.FNMUSIC -> "登录飞牛音乐"
                    MusicSource.QISHUI -> "扫码登录汽水（抖音 App）"
                    MusicSource.BODIAN -> "扫码登录波点音乐"
                    else -> "扫码登录${sourceLabel(source)}"
                },
                fontSize = 12.sp
            )
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (avatarUrl.isNotBlank()) {
                AsyncImage(
                    model = coverRequest(avatarUrl),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(28.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            } else {
                Icon(
                    painterResource(sourceIcon(source)),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(nickname.orEmpty(), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sourceLabel(source), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (source != MusicSource.LOCAL) {
                IconButton(onClick = onLogout, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painterResource(R.drawable.ic_exit_to_app),
                        contentDescription = if (source == MusicSource.NAVIDROME) {
                            "清除服务器配置"
                        } else "退出登录",
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
        if (source == MusicSource.LOCAL) {
            val context = LocalContext.current
            val permission = if (Build.VERSION.SDK_INT >= 33) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else Manifest.permission.READ_EXTERNAL_STORAGE
            val launcher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) {
                LocalMusicSource.invalidate()
                onRefresh()
            }
            val granted = context.checkSelfPermission(permission) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) {
                TextButton(onClick = { launcher.launch(permission) }) {
                    Text("授予读取本地音乐权限", fontSize = 12.sp)
                }
            }
        }
    }
}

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
private fun PlaylistGridPage(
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
        result.onSuccess { playlists = it.take(500) }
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
private fun MyPlaylistsPage(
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
            playlists = lists.take(500)
            savedAlbums = albums.take(500)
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
private fun PlaylistDetailPage(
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
        result.onSuccess { tracks = it.take(2000) }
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
private fun SearchPage(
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
            result.onSuccess { results = it.take(500) }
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
private fun ArtistPage(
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

@Composable
private fun QueuePage() {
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

/** 扫码登录弹窗（三音源；酷狗含概念版双码） */
@Composable
internal fun MusicLoginDialog(
    initialSource: MusicSource,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    var loginSource by remember { mutableStateOf(initialSource) }
    var state by remember { mutableStateOf(NeteaseLogin.State.LOADING) }
    var liteState by remember { mutableStateOf(NeteaseLogin.State.IDLE) }
    var qrBytes by remember { mutableStateOf<ByteArray?>(null) }
    var liteBytes by remember { mutableStateOf<ByteArray?>(null) }
    var message by remember { mutableStateOf("") }
    var refreshKey by remember { mutableStateOf(0) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(loginSource, refreshKey) {
        // 捕获启动时的音源：旧 effect 的 finally 只取消自己的会话，
        // 不误杀切换/刷新后新启动的登录会话
        val effectSource = loginSource
        state = NeteaseLogin.State.LOADING
        qrBytes = null
        liteBytes = null
        message = ""
        saveMessage = null
        runCatching {
            when (effectSource) {
                MusicSource.NETEASE -> NeteaseLogin.start()
                MusicSource.QISHUI -> QishuiLogin.start()
                MusicSource.BODIAN -> BodianLogin.start()
                else -> NativeLogin.start(effectSource)
            }
        }.onFailure {
            state = NeteaseLogin.State.ERROR
            message = "登录启动失败，请刷新重试"
        }
        try {
            while (true) {
                delay(500)
                when (effectSource) {
                    MusicSource.NETEASE -> {
                        state = NeteaseLogin.state
                        qrBytes = NeteaseLogin.qrImage
                    }
                    MusicSource.QISHUI -> {
                        state = QishuiLogin.state
                        qrBytes = QishuiLogin.qrImage
                        message = QishuiLogin.message
                    }
                    MusicSource.BODIAN -> {
                        state = BodianLogin.state
                        qrBytes = BodianLogin.qrImage
                        message = BodianLogin.message
                    }
                    else -> {
                        state = NativeLogin.state
                        qrBytes = NativeLogin.qrImage
                        liteState = NativeLogin.liteState
                        liteBytes = NativeLogin.liteImage
                        message = NativeLogin.message
                    }
                }
                if (state == NeteaseLogin.State.SUCCESS) {
                    onSuccess()
                    break
                }
            }
        } finally {
            if (state != NeteaseLogin.State.SUCCESS) {
                runCatching {
                    when (effectSource) {
                        MusicSource.NETEASE -> NeteaseLogin.cancel()
                        MusicSource.QISHUI -> QishuiLogin.cancel()
                        MusicSource.BODIAN -> BodianLogin.cancel()
                        else -> NativeLogin.cancel()
                    }
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxSize().padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("扫码登录", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = "关闭")
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(MusicSource.NETEASE, MusicSource.QQ, MusicSource.KUGOU, MusicSource.QISHUI, MusicSource.BODIAN).forEach { entry ->
                    val selected = entry == loginSource
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable { loginSource = entry }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painterResource(sourceIcon(entry)),
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(sourceShortLabel(entry), fontSize = 13.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.Top
            ) {
                QrCodeBox(
                    title = if (loginSource == MusicSource.QISHUI) "用抖音 App 扫码登录汽水" else "用${sourceLabel(loginSource)} App 扫码",
                    bytes = qrBytes,
                    state = state
                )
                if (loginSource == MusicSource.KUGOU) {
                    QrCodeBox(
                        title = "酷狗概念版扫码",
                        bytes = liteBytes,
                        state = liteState
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = when (state) {
                    NeteaseLogin.State.LOADING -> "正在生成二维码…"
                    NeteaseLogin.State.WAITING -> "等待扫码"
                    NeteaseLogin.State.SCANNED -> "已扫码，请在手机上确认登录"
                    NeteaseLogin.State.SUCCESS -> "登录成功"
                    NeteaseLogin.State.EXPIRED -> "二维码已过期，请刷新"
                    NeteaseLogin.State.ERROR -> message.ifBlank { "登录失败，请刷新重试" }
                    NeteaseLogin.State.IDLE -> ""
                },
                fontSize = 14.sp,
                color = if (state == NeteaseLogin.State.ERROR) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { refreshKey++ }) {
                    Icon(painterResource(R.drawable.ic_refresh), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("刷新二维码")
                }
                // 手机同机登录：保存二维码到相册，再用对应 App 扫相册
                Button(
                    onClick = {
                        val main = qrBytes
                        val lite = liteBytes
                        scope.launch {
                            val saved = ioCatching {
                                var count = 0
                                if (main != null) {
                                    if (saveQrToGallery(context, main, sourceShortLabel(loginSource))) count++
                                }
                                if (lite != null) {
                                    if (saveQrToGallery(context, lite, "酷狗概念版")) count++
                                }
                                count
                            }.getOrDefault(0)
                            saveMessage = if (saved > 0) {
                                "二维码已保存到相册，打开${if (loginSource == MusicSource.QISHUI) "抖音" else sourceLabel(loginSource)} App 扫相册登录"
                            } else "保存失败，请重试"
                            Toast.makeText(context, saveMessage, Toast.LENGTH_LONG).show()
                        }
                    },
                    enabled = qrBytes != null || liteBytes != null
                ) {
                    Icon(painterResource(R.drawable.ic_save_filled), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("保存二维码到相册")
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
            saveMessage?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "登录凭证只保存在应用私有目录，不会上传。接口为各平台非官方接口。",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QrCodeBox(title: String, bytes: ByteArray?, state: NeteaseLogin.State) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier.size(208.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            val bitmap = remember(bytes) {
                bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            }
            when {
                bitmap != null -> Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "登录二维码",
                    modifier = Modifier.size(192.dp)
                )
                state == NeteaseLogin.State.ERROR || state == NeteaseLogin.State.EXPIRED ->
                    Text("二维码不可用", color = Color.Gray, fontSize = 13.sp)
                else -> CircularProgressIndicator()
            }
        }
    }
}


/** 把登录二维码 PNG 保存到系统相册（Pictures/DangoMusic），供手机同机扫相册登录。 */
private fun saveQrToGallery(context: android.content.Context, bytes: ByteArray, label: String): Boolean {
    val fileName = "DangoMusic-${label}登录二维码-${System.currentTimeMillis()}.png"
    return runCatching {
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/DangoMusic"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false
            resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return false
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } else {
            @Suppress("DEPRECATION")
            val dir = java.io.File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "DangoMusic"
            ).apply { mkdirs() }
            java.io.File(dir, fileName).writeBytes(bytes)
            android.media.MediaScannerConnection.scanFile(
                context, arrayOf(java.io.File(dir, fileName).absolutePath), null, null
            )
            true
        }
    }.getOrDefault(false)
}

@Composable
private fun MusicSettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val controller = MusicPlayerController
    var exportResult by remember { mutableStateOf<String?>(null) }
    val latestCrash = remember { CrashLog.latestCrashTime(context) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("播放器设置") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("灵动岛显示", fontSize = 14.sp)
                        Text(
                            "关闭后游戏界面不再显示音乐悬浮窗，后台继续播放",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = controller.islandEnabled,
                        onCheckedChange = { controller.setIslandEnabled(context, it) }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("灵动岛歌词显示", fontSize = 14.sp)
                        Text(
                            "关闭后灵动岛只显示歌手，不显示歌词行",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = controller.islandLyricsEnabled,
                        onCheckedChange = { controller.setIslandLyricsEnabled(context, it) }
                    )
                }
                Spacer(Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))
                Text("崩溃日志", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (latestCrash != null) {
                        val time = java.text.SimpleDateFormat(
                            "yyyy-MM-dd HH:mm:ss", java.util.Locale.US
                        ).format(java.util.Date(latestCrash))
                        "最近一次崩溃：$time。导出后把文件发给开发者定位闪退原因。"
                    } else {
                        "暂无崩溃日志。闪退后重新打开播放器，在这里导出日志发给开发者。"
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.Button(
                    onClick = {
                        val path = CrashLog.export(context)
                        exportResult = if (path != null) {
                            "已保存到 $path，请把这个文件发给开发者"
                        } else if (CrashLog.hasLogs(context)) {
                            "导出失败，请重试"
                        } else {
                            "暂无崩溃日志可导出"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("导出崩溃日志") }
                exportResult?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        it,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        }
    )
}

@Composable
private fun ServerConfigDialog(
    source: MusicSource,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var server by remember(source) {
        mutableStateOf(
            if (source == MusicSource.NAVIDROME) FoliaSources.navidromeServer
            else FoliaSources.fnServer
        )
    }
    var username by remember(source) {
        mutableStateOf(
            if (source == MusicSource.NAVIDROME) FoliaSources.navidromeUser
            else FoliaSources.fnUser
        )
    }
    var password by remember(source) {
        mutableStateOf(
            if (source == MusicSource.NAVIDROME) FoliaSources.navidromePassword else ""
        )
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(sourceLabel(source)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (source == MusicSource.NAVIDROME) {
                        "填写你自己的 Navidrome 服务器地址和账号（凭据只保存在应用私有目录）"
                    } else {
                        "填写飞牛 NAS 地址（局域网 IP、域名或 FN ID）和账号（凭据只保存在应用私有目录）"
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = server, onValueChange = { server = it },
                    label = { Text("服务器地址") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username, onValueChange = { username = it },
                    label = { Text("用户名") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text("密码") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && server.isNotBlank() && username.isNotBlank(),
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        val result = ioCatching {
                                if (source == MusicSource.NAVIDROME) {
                                    FoliaSources.navidromeServer = server
                                    FoliaSources.navidromeUser = username
                                    FoliaSources.navidromePassword = password
                                    check(NavidromeSource.testConnection()) {
                                        "连接失败：检查服务器地址、账号和密码"
                                    }
                                } else {
                                    FnMusicSource.login(server, username, password)
                                }
                        }
                        busy = false
                        result.onSuccess { onSuccess() }
                            .onFailure { error = it.message ?: "连接失败" }
                    }
                }
            ) { Text(if (busy) "连接中…" else "保存并连接") }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("取消") }
        }
    )
}
