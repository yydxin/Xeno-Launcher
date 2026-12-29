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

package com.movtery.zalithlauncher.database.repository

import com.movtery.zalithlauncher.database.DataResult
import com.movtery.zalithlauncher.database.runDataOperation
import com.movtery.zalithlauncher.game.path.GamePath
import com.movtery.zalithlauncher.game.path.GamePathDao

/**
 * 游戏目录数据的本地访问抽象。
 */
interface GamePathRepository {
    suspend fun getAllPaths(): DataResult<List<GamePath>>
    suspend fun savePath(path: GamePath): DataResult<Unit>
    suspend fun deletePath(path: GamePath): DataResult<Unit>
}

class RoomGamePathRepository(
    private val gamePathDao: GamePathDao
) : GamePathRepository {
    override suspend fun getAllPaths(): DataResult<List<GamePath>> =
        runDataOperation("load game paths") { gamePathDao.getAllPaths() }

    override suspend fun savePath(path: GamePath): DataResult<Unit> =
        runDataOperation("save game path") { gamePathDao.savePath(path) }

    override suspend fun deletePath(path: GamePath): DataResult<Unit> =
        runDataOperation("delete game path") { gamePathDao.deletePath(path) }
}
