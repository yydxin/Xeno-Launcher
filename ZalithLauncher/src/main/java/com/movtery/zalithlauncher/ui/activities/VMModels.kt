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

package com.movtery.zalithlauncher.ui.activities

import com.movtery.zalithlauncher.game.input.CharacterSenderStrategy
import com.movtery.zalithlauncher.game.launch.Launcher
import com.movtery.zalithlauncher.game.launch.handler.AbstractHandler
import kotlinx.coroutines.sync.Mutex


internal const val INTENT_RUN_GAME = "BUNDLE_RUN_GAME"
internal const val INTENT_RUN_JAR = "INTENT_RUN_JAR"
internal const val INTENT_GAME_CONFIG = "INTENT_GAME_CONFIG"
internal const val INTENT_JAR_INFO = "INTENT_JAR_INFO"

data class LaunchSession(
    val activityTitle: String,
    val launcher: Launcher,
    val handler: AbstractHandler,
    val inputSender: CharacterSenderStrategy
)

/** 初始化状态操作流程 */
sealed interface VMOperation {
    /** 初始化数据中 */
    data object Loading : VMOperation
    /** 初始化完成，进入布局阶段 */
    data class Layout(val session: LaunchSession) : VMOperation
}

/** 串行化进程内的重型初始化，覆盖 Activity 重建和多实例并发。 */
internal val vmInitializationMutex = Mutex()
