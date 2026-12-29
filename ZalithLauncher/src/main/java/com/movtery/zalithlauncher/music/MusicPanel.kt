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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.ui.glass.GlassSlider as Slider
import com.movtery.zalithlauncher.ui.glass.GlassSwitch as Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import coil3.request.ImageRequest
import coil3.size.Size
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.utils.CrashLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import me.sorihiko.dango.music.MusicSource
import me.sorihiko.dango.music.MusicSources
import me.sorihiko.dango.music.NativeAccounts
import me.sorihiko.dango.music.NeteaseApi
import me.sorihiko.dango.music.NeteasePlaylist

internal enum class MusicPage { HOME, SEARCH, CHARTS, MY_PLAYLISTS, PLAYLIST, ARTIST, NOW_PLAYING, QUEUE }

/**
 * 封面图请求：限制解码尺寸（列表滑动时避免全尺寸大图进内存导致 OOM 杀进程），
 * 异常 URL 直接返回 null 显示占位背景。
 */
@Composable
internal fun coverRequest(url: String?, sizePx: Int = 192): ImageRequest? {
    val clean = url?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") || it.startsWith("content://") || it.startsWith("file://") }
        ?: return null
    val context = LocalContext.current
    // 降采样：列表封面 192px 约 144KB/张（原 400px 约 640KB），
    // 游戏进程里歌单滑动不再堆大图；正在播放大图才用 512px
    return remember(clean, sizePx) {
        ImageRequest.Builder(context)
            .data(clean)
            .size(Size(sizePx, sizePx))
            .build()
    }
}

internal fun sourceLabel(source: MusicSource): String = when (source) {
    MusicSource.NETEASE -> "网易云音乐"
    MusicSource.QQ -> "QQ音乐"
    MusicSource.KUGOU -> "酷狗音乐"
}

internal fun sourceShortLabel(source: MusicSource): String = when (source) {
    MusicSource.NETEASE -> "网易云"
    MusicSource.QQ -> "QQ"
    MusicSource.KUGOU -> "酷狗"
}

internal fun sourceIcon(source: MusicSource): Int = when (source) {
    MusicSource.NETEASE -> R.drawable.ic_source_netease
    MusicSource.QQ -> R.drawable.ic_source_qq
    MusicSource.KUGOU -> R.drawable.ic_source_kugou
}

/**
 * IO 线程执行并捕获异常，但绝不吞 CancellationException：
 * 切音源/切页面时旧协程被取消后若把取消当失败写回状态，
 * 会与新音源的 UI 状态竞态，是切音源小概率闪退的来源之一。
 */
// 全局并发上限：切页取消不了正在阻塞的网络/分页加载，快速连点会叠加
// 多份首页/账号/歌单加载抢内存，是不稳定闪退的主因之一。最多同时跑 2 份，
// 其余排队等待（排队中被取消则直接放弃，不再启动新加载）。
private val musicLoadSemaphore = Semaphore(1)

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
    val openLogin: () -> Unit = { showLogin = true }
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
                "扫码登录${sourceLabel(source)}",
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
            IconButton(onClick = onLogout, modifier = Modifier.size(32.dp)) {
                Icon(
                    painterResource(R.drawable.ic_exit_to_app),
                    contentDescription = "退出登录",
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}


@Composable
private fun MusicSettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val controller = MusicPlayerController
    controller.loadUiPrefs(context)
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
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("音乐悬浮窗大小", fontSize = 14.sp)
                        Text(
                            "游戏内灵动岛胶囊的大小，100% 为原大小，可调到 20%，拖动立即生效",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "${(controller.islandScale * 100).toInt()}%",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = controller.islandScale,
                    onValueChange = { controller.setIslandScale(context, it) },
                    valueRange = 0.2f..1f,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("长按拖动悬浮窗", fontSize = 14.sp)
                        Text(
                            "开启后长按游戏内音乐悬浮窗可拖到任意位置，位置会记住",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = controller.islandDragEnabled,
                        onCheckedChange = { controller.setIslandDragEnabled(context, it) }
                    )
                }
                if (controller.islandOffsetX != 0f || controller.islandOffsetY != 0f) {
                    TextButton(onClick = { controller.resetIslandOffset(context) }) {
                        Text("把悬浮窗放回顶部居中", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("播放器窗口大小", fontSize = 14.sp)
                        Text(
                            "打开播放器时窗口占屏幕的比例，100% 为原大小",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "${(controller.overlayScale * 100).toInt()}%",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = controller.overlayScale,
                    onValueChange = { controller.setOverlayScale(context, it) },
                    valueRange = 0.6f..1f,
                    modifier = Modifier.fillMaxWidth()
                )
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
