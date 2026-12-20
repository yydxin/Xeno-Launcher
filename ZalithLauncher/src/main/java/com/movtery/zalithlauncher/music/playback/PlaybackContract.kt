/*
 * Zalith Launcher 2 / XenoLauncher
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

package com.movtery.zalithlauncher.music.playback

import android.os.Build
import android.os.Bundle
import android.os.Parcel
import android.os.Parcelable

/**
 * 跨进程播放契约：游戏进程（:game）的 UI 客户端与音乐进程（:music）的
 * 播放服务之间通过 Messenger + Bundle 通信，命令低频、串行处理，
 * 不需要 AIDL。播放地址与请求头由客户端解析音源后传入，
 * 服务只负责播放、队列与状态持久化，不碰账号逻辑。
 */
data class PlaybackTrack(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val durationMs: Long = 0L,
    /** 播放直链所需的请求头，JSON 对象字符串，如 {"Referer":"..."} */
    val headersJson: String = ""
) : Parcelable {
    constructor(parcel: Parcel) : this(
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readLong(),
        parcel.readString() ?: ""
    )

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(id)
        dest.writeString(uri)
        dest.writeString(title)
        dest.writeString(artist)
        dest.writeLong(durationMs)
        dest.writeString(headersJson)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<PlaybackTrack> {
        override fun createFromParcel(parcel: Parcel): PlaybackTrack = PlaybackTrack(parcel)
        override fun newArray(size: Int): Array<PlaybackTrack?> = arrayOfNulls(size)
    }
}

object PlaybackContract {
    // UI -> Service
    const val MSG_REGISTER = 1
    const val MSG_UNREGISTER = 2
    const val MSG_PLAY = 3
    const val MSG_PAUSE = 4
    const val MSG_RESUME = 5
    const val MSG_SEEK = 6
    const val MSG_NEXT = 7
    const val MSG_PREVIOUS = 8
    const val MSG_STOP = 9
    const val MSG_GET_STATE = 10
    const val MSG_SET_REPEAT = 11
    const val MSG_SET_SHUFFLE = 12

    // Service -> UI
    const val MSG_STATE_CHANGED = 100
    const val MSG_ERROR = 101
    /** 当前曲目播放结束；队列推进由客户端（队列所有者）决定，服务不自动切歌 */
    const val MSG_TRACK_ENDED = 102

    /** 服务暂停满 1 分钟自释放进程前通知客户端解绑，避免绑定把进程拉回来 */
    const val MSG_IDLE_SHUTDOWN = 103

    const val KEY_QUEUE = "queue"
    const val KEY_INDEX = "index"
    const val KEY_POSITION_MS = "position_ms"
    const val KEY_DURATION_MS = "duration_ms"
    const val KEY_TRACK_ID = "track_id"
    const val KEY_TITLE = "title"
    const val KEY_ARTIST = "artist"
    const val KEY_IS_PLAYING = "is_playing"
    const val KEY_IS_BUFFERING = "is_buffering"
    const val KEY_WAS_PLAYING = "was_playing"
    const val KEY_RESTORED = "restored"
    const val KEY_REPEAT_MODE = "repeat_mode"
    const val KEY_SHUFFLE = "shuffle"
    const val KEY_AUTOPLAY = "autoplay"
    const val KEY_ERROR_MESSAGE = "error_message"

    const val REPEAT_OFF = 0
    const val REPEAT_ALL = 1
    const val REPEAT_ONE = 2

    @Suppress("DEPRECATION")
    fun readQueue(bundle: Bundle): ArrayList<PlaybackTrack>? =
        if (Build.VERSION.SDK_INT >= 33) {
            bundle.getParcelableArrayList(KEY_QUEUE, PlaybackTrack::class.java)
        } else {
            bundle.getParcelableArrayList(KEY_QUEUE)
        }
}

data class PlaybackSnapshot(
    /** null 表示本次快照未带队列（进度推送），沿用上一份 */
    val queue: List<PlaybackTrack>?,
    val currentIndex: Int,
    val trackId: String?,
    val title: String?,
    val artist: String?,
    val positionMs: Long,
    val durationMs: Long,
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val wasPlaying: Boolean,
    val restored: Boolean,
    val repeatMode: Int,
    val shuffle: Boolean
) {
    companion object {
        fun fromBundle(bundle: Bundle): PlaybackSnapshot {
            bundle.classLoader = PlaybackTrack::class.java.classLoader
            return PlaybackSnapshot(
                queue = PlaybackContract.readQueue(bundle),
                currentIndex = bundle.getInt(PlaybackContract.KEY_INDEX, -1),
                trackId = bundle.getString(PlaybackContract.KEY_TRACK_ID),
                title = bundle.getString(PlaybackContract.KEY_TITLE),
                artist = bundle.getString(PlaybackContract.KEY_ARTIST),
                positionMs = bundle.getLong(PlaybackContract.KEY_POSITION_MS),
                durationMs = bundle.getLong(PlaybackContract.KEY_DURATION_MS),
                isPlaying = bundle.getBoolean(PlaybackContract.KEY_IS_PLAYING),
                isBuffering = bundle.getBoolean(PlaybackContract.KEY_IS_BUFFERING),
                wasPlaying = bundle.getBoolean(PlaybackContract.KEY_WAS_PLAYING),
                restored = bundle.getBoolean(PlaybackContract.KEY_RESTORED),
                repeatMode = bundle.getInt(PlaybackContract.KEY_REPEAT_MODE),
                shuffle = bundle.getBoolean(PlaybackContract.KEY_SHUFFLE)
            )
        }
    }
}
