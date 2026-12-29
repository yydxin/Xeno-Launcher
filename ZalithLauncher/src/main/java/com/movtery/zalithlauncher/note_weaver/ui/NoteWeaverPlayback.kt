/*
 * Zalith Launcher 2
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

package com.movtery.zalithlauncher.note_weaver.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.movtery.noteweaver.NoteWeaverPlaybackMode
import com.movtery.noteweaver.audio.NbsPlayState
import com.movtery.noteweaver.audio.NbsPlaybackState
import com.movtery.noteweaver.controller.NbsPlayerError
import com.movtery.noteweaver.format.NbsSong
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.viewmodel.NoteWeaverViewModel
import kotlin.math.roundToInt

@Composable
internal fun ErrorBanner(
    error: NbsPlayerError,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fileName: String
    val reason: String
    when (error) {
        is NbsPlayerError.ParseFailed -> {
            fileName = error.fileName
            reason = error.reason
        }
        is NbsPlayerError.RefreshFailed -> {
            fileName = error.directory.name
            reason = error.reason
        }
        is NbsPlayerError.LoadFailed -> {
            fileName = error.fileName
            reason = error.reason
        }
    }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Row(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = null
                )
            }

            Column(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .weight(1f)
            ) {
                Text(
                    text = stringResource(R.string.note_weaver_load_failed, fileName),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (reason.isNotBlank()) {
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlaybackProgress(
    songTicks: Int,
    song: NbsSong?,
    playback: NbsPlaybackState,
    selectedPath: String?,
    onSeek: (Int) -> Unit
) {
    // 拖动预览
    var dragTick by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(selectedPath) { dragTick = null }

    // 总tick数
    val totalTicks = songTicks.coerceAtLeast(0)
    // 当前已播放（拖动预览）的tick数
    val currentTick = (dragTick ?: playback.currentTick).coerceIn(0, totalTicks)
    val enabled = song != null && totalTicks > 0

    Column {
        WavyMusicSlider(
            modifier = Modifier.fillMaxWidth(),
            value = currentTick.toFloat(),
            onValueChange = { dragTick = it.roundToInt().coerceIn(0, totalTicks) },
            onValueChangeFinished = {
                dragTick?.let(onSeek)
                dragTick = null
            },
            enabled = enabled,
            valueRange = 0f..totalTicks.coerceAtLeast(1).toFloat(),
            isPlaying = playback.playState == NbsPlayState.PLAYING,
            waveAmplitudeWhenPlaying = 2.dp,
            waveLength = 40.dp,
        )

        Row(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .fillMaxWidth()
        ) {
            Text(
                text = if (song != null) nbsTickTime(song, currentTick) else "00:00:00",
                style = MaterialTheme.typography.labelMedium
            )

            Spacer(Modifier.weight(1f))

            Text(
                text = if (song != null) nbsTickTime(song, totalTicks) else "00:00:00",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
internal fun PlaybackControls(
    viewModel: NoteWeaverViewModel,
    playState: NbsPlayState,
    hasSong: Boolean,
    hasLibrary: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        val mode = viewModel.playbackMode
        IconButton(onClick = viewModel::cyclePlaybackMode) {
            Icon(
                painter = painterResource(
                    when (mode) {
                        NoteWeaverPlaybackMode.SEQUENTIAL -> R.drawable.ic_repeat
                        NoteWeaverPlaybackMode.SHUFFLE -> R.drawable.ic_shuffle
                        NoteWeaverPlaybackMode.REPEAT_ONE -> R.drawable.ic_repeat_one
                        NoteWeaverPlaybackMode.SONG_LOOP -> R.drawable.ic_autorenew
                    }
                ),
                contentDescription = stringResource(
                    when (mode) {
                        NoteWeaverPlaybackMode.SEQUENTIAL -> R.string.note_weaver_mode_sequential
                        NoteWeaverPlaybackMode.SHUFFLE -> R.string.note_weaver_mode_shuffle
                        NoteWeaverPlaybackMode.REPEAT_ONE -> R.string.note_weaver_mode_repeat_one
                        NoteWeaverPlaybackMode.SONG_LOOP -> R.string.note_weaver_mode_song_loop
                    }
                )
            )
        }

        IconButton(
            onClick = viewModel::previousSong,
            enabled = hasLibrary
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_previous_filled),
                contentDescription = stringResource(R.string.note_weaver_previous)
            )
        }

        FilledIconButton(
            modifier = Modifier.size(52.dp),
            onClick = viewModel::playPause,
            enabled = hasSong || hasLibrary
        ) {
            Icon(
                painter = painterResource(
                    if (playState == NbsPlayState.PLAYING) R.drawable.ic_pause_filled
                    else R.drawable.ic_play_arrow_filled
                ),
                contentDescription = stringResource(
                    if (playState == NbsPlayState.PLAYING) R.string.note_weaver_pause
                    else R.string.note_weaver_play
                )
            )
        }

        IconButton(
            onClick = viewModel::nextSong,
            enabled = hasLibrary
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_next_filled),
                contentDescription = stringResource(R.string.note_weaver_next)
            )
        }

        // 主音量
        VolumeControl(viewModel)
    }
}

@Composable
private fun VolumeControl(viewModel: NoteWeaverViewModel) {
    var expanded by remember { mutableStateOf(false) }
    fun dismiss() {
        viewModel.saveVolume()
        expanded = false
    }

    Box {
        IconButton(onClick = { expanded = !expanded }) {
            Icon(
                painter = painterResource(R.drawable.ic_volume_down),
                contentDescription = stringResource(R.string.note_weaver_master_volume)
            )
        }
        if (expanded) {
            Popup(
                alignment = Alignment.BottomCenter,
                offset = IntOffset(0, -12),
                onDismissRequest = ::dismiss,
                properties = PopupProperties(focusable = true)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp
                ) {
                    VerticalSlider(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        title = stringResource(R.string.note_weaver_master_volume),
                        value = viewModel.volume,
                        valueRange = 0f..1f,
                        valueText = "${(viewModel.volume * 100).roundToInt()}%",
                        enabled = true,
                        onValueChange = viewModel::updateVolume,
                        onValueChangeFinished = viewModel::saveVolume
                    )
                }
            }
        }
    }
}
