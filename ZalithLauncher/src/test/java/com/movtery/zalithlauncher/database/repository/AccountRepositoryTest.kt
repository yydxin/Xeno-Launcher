package com.movtery.zalithlauncher.database.repository

import com.movtery.zalithlauncher.database.DataResult
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountDao
import com.movtery.zalithlauncher.game.account.auth_server.data.AuthServer
import com.movtery.zalithlauncher.game.account.auth_server.data.AuthServerDao
import com.movtery.zalithlauncher.utils.error.ErrorCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountRepositoryTest {

    private fun account(id: String) = Account(
        uniqueUUID = id,
        username = "user-$id",
        profileId = "profile-$id"
    )

    private fun server(url: String) = AuthServer(baseUrl = url, serverName = "server-$url")

    @Test
    fun `load accounts success returns stored rows`() = runTest {
        val dao = FakeAccountDao().apply { accounts += listOf(account("a"), account("b")) }
        val repository = RoomAccountRepository(dao, FakeAuthServerDao())

        val result = repository.getAllAccounts()

        assertTrue(result is DataResult.Success)
        assertEquals(listOf("a", "b"), (result as DataResult.Success).value.map { it.uniqueUUID })
    }

    @Test
    fun `load accounts failure is wrapped as database error`() = runTest {
        val failure = IllegalStateException("db closed")
        val dao = FakeAccountDao().apply { error = failure }
        val repository = RoomAccountRepository(dao, FakeAuthServerDao())

        val result = repository.getAllAccounts()

        assertTrue(result is DataResult.Failure)
        val error = (result as DataResult.Failure).error
        assertEquals(ErrorCategory.DATABASE, error.category)
        assertTrue(error.retryable)
        assertEquals("load accounts: db closed", error.message)
        assertSame(failure, error.cause)
    }

    @Test
    fun `save and delete account success update dao`() = runTest {
        val dao = FakeAccountDao()
        val repository = RoomAccountRepository(dao, FakeAuthServerDao())
        val target = account("a")

        assertTrue(repository.saveAccount(target) is DataResult.Success)
        assertEquals(listOf(target), dao.accounts)

        assertTrue(repository.deleteAccount(target) is DataResult.Success)
        assertTrue(dao.accounts.isEmpty())
    }

    @Test
    fun `write failures expose operation and cause`() = runTest {
        val saveFailure = IllegalArgumentException("duplicate")
        val dao = FakeAccountDao().apply { error = saveFailure }
        val repository = RoomAccountRepository(dao, FakeAuthServerDao())

        val save = repository.saveAccount(account("a"))
        assertTrue(save is DataResult.Failure)
        assertEquals("save account: duplicate", (save as DataResult.Failure).error.message)
        assertSame(saveFailure, save.error.cause)

        val deleteFailure = IllegalStateException("delete failed")
        dao.error = deleteFailure
        val delete = repository.deleteAccount(account("a"))
        assertTrue(delete is DataResult.Failure)
        assertEquals("delete account: delete failed", (delete as DataResult.Failure).error.message)
        assertSame(deleteFailure, delete.error.cause)
    }

    @Test
    fun `cancellation is never swallowed`() = runTest {
        val cancellation = CancellationException("cancelled")
        val repository = RoomAccountRepository(FakeAccountDao().apply { error = cancellation }, FakeAuthServerDao())

        val result = runCatching { repository.getAllAccounts() }

        assertTrue(result.exceptionOrNull() is CancellationException)
        assertSame(cancellation, result.exceptionOrNull())
    }

    @Test
    fun `auth server operations wrap success and failure`() = runTest {
        val dao = FakeAuthServerDao()
        val repository = RoomAccountRepository(FakeAccountDao(), dao)
        val target = server("https://auth.example")

        assertTrue(repository.saveAuthServer(target) is DataResult.Success)
        assertTrue(repository.getAllAuthServers() is DataResult.Success)
        assertEquals(listOf(target), dao.servers)
        assertTrue(repository.deleteAuthServer(target) is DataResult.Success)

        val failure = IllegalStateException("server table locked")
        dao.error = failure
        val loaded = repository.getAllAuthServers()
        assertTrue(loaded is DataResult.Failure)
        assertEquals("load auth servers: server table locked", (loaded as DataResult.Failure).error.message)
        val saved = repository.saveAuthServer(target)
        assertTrue(saved is DataResult.Failure)
        assertSame(failure, (saved as DataResult.Failure).error.cause)
        val deleted = repository.deleteAuthServer(target)
        assertTrue(deleted is DataResult.Failure)
        assertSame(failure, (deleted as DataResult.Failure).error.cause)
    }

    private class FakeAccountDao : AccountDao {
        val accounts = mutableListOf<Account>()
        var error: Throwable? = null

        private fun failIfNeeded() {
            error?.let { throw it }
        }

        override suspend fun getAllAccounts(): List<Account> {
            failIfNeeded()
            return accounts.toList()
        }

        override suspend fun getAccount(uuid: String): Account? {
            failIfNeeded()
            return accounts.firstOrNull { it.uniqueUUID == uuid }
        }

        override suspend fun saveAccount(account: Account) {
            failIfNeeded()
            accounts.removeAll { it.uniqueUUID == account.uniqueUUID }
            accounts += account
        }

        override suspend fun deleteAccount(account: Account) {
            failIfNeeded()
            accounts.removeAll { it.uniqueUUID == account.uniqueUUID }
        }

        override suspend fun getAccountByProfileId(profileId: String): Account? {
            failIfNeeded()
            return accounts.firstOrNull { it.profileId == profileId }
        }
    }

    private class FakeAuthServerDao : AuthServerDao {
        val servers = mutableListOf<AuthServer>()
        var error: Throwable? = null

        private fun failIfNeeded() {
            error?.let { throw it }
        }

        override suspend fun getAllServers(): List<AuthServer> {
            failIfNeeded()
            return servers.toList()
        }

        override suspend fun getServer(baseUrl: String): AuthServer? {
            failIfNeeded()
            return servers.firstOrNull { it.baseUrl == baseUrl }
        }

        override suspend fun saveServer(server: AuthServer) {
            failIfNeeded()
            servers.removeAll { it.baseUrl == server.baseUrl }
            servers += server
        }

        override suspend fun deleteServer(server: AuthServer) {
            failIfNeeded()
            servers.removeAll { it.baseUrl == server.baseUrl }
        }
    }
}
