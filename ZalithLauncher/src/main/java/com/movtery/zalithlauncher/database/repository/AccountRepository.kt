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
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountDao
import com.movtery.zalithlauncher.game.account.auth_server.data.AuthServer
import com.movtery.zalithlauncher.game.account.auth_server.data.AuthServerDao

/**
 * 账号与认证服务器的本地数据访问抽象。
 * 所有方法通过 [DataResult] 返回，数据库故障不会直接抛给调用方。
 */
interface AccountRepository {
    suspend fun getAllAccounts(): DataResult<List<Account>>
    suspend fun saveAccount(account: Account): DataResult<Unit>
    suspend fun deleteAccount(account: Account): DataResult<Unit>
    suspend fun getAllAuthServers(): DataResult<List<AuthServer>>
    suspend fun saveAuthServer(server: AuthServer): DataResult<Unit>
    suspend fun deleteAuthServer(server: AuthServer): DataResult<Unit>
}

class RoomAccountRepository(
    private val accountDao: AccountDao,
    private val authServerDao: AuthServerDao
) : AccountRepository {
    override suspend fun getAllAccounts(): DataResult<List<Account>> =
        runDataOperation("load accounts") { accountDao.getAllAccounts() }

    override suspend fun saveAccount(account: Account): DataResult<Unit> =
        runDataOperation("save account") { accountDao.saveAccount(account) }

    override suspend fun deleteAccount(account: Account): DataResult<Unit> =
        runDataOperation("delete account") { accountDao.deleteAccount(account) }

    override suspend fun getAllAuthServers(): DataResult<List<AuthServer>> =
        runDataOperation("load auth servers") { authServerDao.getAllServers() }

    override suspend fun saveAuthServer(server: AuthServer): DataResult<Unit> =
        runDataOperation("save auth server") { authServerDao.saveServer(server) }

    override suspend fun deleteAuthServer(server: AuthServer): DataResult<Unit> =
        runDataOperation("delete auth server") { authServerDao.deleteServer(server) }
}
