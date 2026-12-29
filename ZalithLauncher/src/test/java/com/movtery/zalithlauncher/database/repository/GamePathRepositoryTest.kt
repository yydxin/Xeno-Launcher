package com.movtery.zalithlauncher.database.repository

import com.movtery.zalithlauncher.database.DataResult
import com.movtery.zalithlauncher.game.path.GamePath
import com.movtery.zalithlauncher.game.path.GamePathDao
import com.movtery.zalithlauncher.utils.error.ErrorCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GamePathRepositoryTest {

    private fun path(id: String) = GamePath(id = id, title = "title-$id", path = "/games/$id")

    @Test
    fun `load paths success and failure`() = runTest {
        val dao = FakeGamePathDao().apply { paths += listOf(path("a"), path("b")) }
        val repository = RoomGamePathRepository(dao)

        val success = repository.getAllPaths()
        assertTrue(success is DataResult.Success)
        assertEquals(listOf("a", "b"), (success as DataResult.Success).value.map { it.id })

        val failure = IllegalStateException("database busy")
        dao.error = failure
        val failed = repository.getAllPaths()
        assertTrue(failed is DataResult.Failure)
        val error = (failed as DataResult.Failure).error
        assertEquals(ErrorCategory.DATABASE, error.category)
        assertTrue(error.retryable)
        assertEquals("load game paths: database busy", error.message)
        assertSame(failure, error.cause)
    }

    @Test
    fun `save and delete path success update dao`() = runTest {
        val dao = FakeGamePathDao()
        val repository = RoomGamePathRepository(dao)
        val target = path("a")

        assertTrue(repository.savePath(target) is DataResult.Success)
        assertEquals(listOf(target), dao.paths)

        assertTrue(repository.deletePath(target) is DataResult.Success)
        assertTrue(dao.paths.isEmpty())
    }

    @Test
    fun `write failures are reported without throwing`() = runTest {
        val dao = FakeGamePathDao()
        val repository = RoomGamePathRepository(dao)
        val failure = IllegalStateException("read only")
        dao.error = failure

        val saved = repository.savePath(path("a"))
        assertTrue(saved is DataResult.Failure)
        assertEquals("save game path: read only", (saved as DataResult.Failure).error.message)
        assertSame(failure, saved.error.cause)

        val deleted = repository.deletePath(path("a"))
        assertTrue(deleted is DataResult.Failure)
        assertEquals("delete game path: read only", (deleted as DataResult.Failure).error.message)
        assertSame(failure, (deleted as DataResult.Failure).error.cause)
    }

    @Test
    fun `cancellation propagates through path repository`() = runTest {
        val cancellation = CancellationException("cancelled")
        val repository = RoomGamePathRepository(FakeGamePathDao().apply { error = cancellation })

        val result = runCatching { repository.savePath(path("a")) }

        assertTrue(result.exceptionOrNull() is CancellationException)
        assertSame(cancellation, result.exceptionOrNull())
    }

    private class FakeGamePathDao : GamePathDao {
        val paths = mutableListOf<GamePath>()
        var error: Throwable? = null

        private fun failIfNeeded() {
            error?.let { throw it }
        }

        override suspend fun getAllPaths(): List<GamePath> {
            failIfNeeded()
            return paths.toList()
        }

        override suspend fun getPath(id: String): GamePath? {
            failIfNeeded()
            return paths.firstOrNull { it.id == id }
        }

        override suspend fun savePath(path: GamePath) {
            failIfNeeded()
            paths.removeAll { it.id == path.id }
            paths += path
        }

        override suspend fun deletePath(path: GamePath) {
            failIfNeeded()
            paths.removeAll { it.id == path.id }
        }
    }
}
