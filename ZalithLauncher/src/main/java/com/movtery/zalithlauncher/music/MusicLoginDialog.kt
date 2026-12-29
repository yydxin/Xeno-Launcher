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
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import android.os.Build
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.sorihiko.dango.music.MusicSource
import me.sorihiko.dango.music.NativeLogin
import me.sorihiko.dango.music.NeteaseLogin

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
                listOf(MusicSource.NETEASE, MusicSource.QQ, MusicSource.KUGOU).forEach { entry ->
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
                    title = "用${sourceLabel(loginSource)} App 扫码",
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
                                "二维码已保存到相册，打开${sourceLabel(loginSource)} App 扫相册登录"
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

