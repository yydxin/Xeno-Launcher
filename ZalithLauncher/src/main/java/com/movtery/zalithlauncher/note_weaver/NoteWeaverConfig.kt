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

package com.movtery.zalithlauncher.note_weaver

import com.movtery.noteweaver.NoteWeaverPlaybackMode
import com.movtery.noteweaver.audio.effects.MasterEffectsConfig
import com.movtery.zalithlauncher.setting.catalog.NoteWeaverSettingSpecs

/**
 * NoteWeaver 音频设置读取门面。
 *
 * 键名、默认值、类型与所属页面统一在 [NoteWeaverSettingSpecs] 中登记；
 * 存储仍为独立 MMKV `note_weaver`（单进程模式）。
 */
object NoteWeaverConfig {
    fun loadVolume(): Float = NoteWeaverSettingSpecs.volume.read().coerceIn(0f, 1f)

    fun saveVolume(volume: Float) {
        NoteWeaverSettingSpecs.volume.write(volume.coerceIn(0f, 1f))
    }

    fun loadPlaybackMode(): NoteWeaverPlaybackMode {
        val name = NoteWeaverSettingSpecs.playbackMode.read()
        return runCatching { NoteWeaverPlaybackMode.valueOf(name) }.getOrNull()
            ?: NoteWeaverPlaybackMode.SEQUENTIAL
    }

    fun savePlaybackMode(mode: NoteWeaverPlaybackMode) {
        NoteWeaverSettingSpecs.playbackMode.write(mode.name)
    }

    fun loadEffects(): MasterEffectsConfig {
        val defaults = NoteWeaverSettingSpecs.defaults
        return MasterEffectsConfig(
            filter = defaults.filter.copy(
                enabled = NoteWeaverSettingSpecs.filterEnabled.read(),
                lowpassHz = NoteWeaverSettingSpecs.lowpassHz.read(),
                highpassHz = NoteWeaverSettingSpecs.highpassHz.read()
            ),
            echo = defaults.echo.copy(
                enabled = NoteWeaverSettingSpecs.echoEnabled.read(),
                delayMs = NoteWeaverSettingSpecs.echoDelayMs.read(),
                feedback = NoteWeaverSettingSpecs.echoFeedback.read(),
                wet = NoteWeaverSettingSpecs.echoWet.read()
            ),
            reverb = defaults.reverb.copy(
                enabled = NoteWeaverSettingSpecs.reverbEnabled.read(),
                roomSize = NoteWeaverSettingSpecs.reverbRoomSize.read(),
                damping = NoteWeaverSettingSpecs.reverbDamping.read(),
                wet = NoteWeaverSettingSpecs.reverbWet.read()
            )
        )
    }

    fun saveEffects(config: MasterEffectsConfig) {
        NoteWeaverSettingSpecs.filterEnabled.write(config.filter.enabled)
        NoteWeaverSettingSpecs.lowpassHz.write(config.filter.lowpassHz)
        NoteWeaverSettingSpecs.highpassHz.write(config.filter.highpassHz)
        NoteWeaverSettingSpecs.echoEnabled.write(config.echo.enabled)
        NoteWeaverSettingSpecs.echoDelayMs.write(config.echo.delayMs)
        NoteWeaverSettingSpecs.echoFeedback.write(config.echo.feedback)
        NoteWeaverSettingSpecs.echoWet.write(config.echo.wet)
        NoteWeaverSettingSpecs.reverbEnabled.write(config.reverb.enabled)
        NoteWeaverSettingSpecs.reverbRoomSize.write(config.reverb.roomSize)
        NoteWeaverSettingSpecs.reverbDamping.write(config.reverb.damping)
        NoteWeaverSettingSpecs.reverbWet.write(config.reverb.wet)
    }
}
