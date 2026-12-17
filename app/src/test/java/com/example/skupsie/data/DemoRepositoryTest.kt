package com.example.skupsie.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class DemoRepositoryTest {
    private fun asset(name: String): String {
        val file = listOf(File("src/main/assets", name), File("app/src/main/assets", name)).first { it.exists() }
        return file.readText()
    }
    @Test fun assetsHaveValidLinkedModels() = runBlocking {
        val data = DemoRepository(::asset).load().getOrThrow()
        assertEquals(3, data.tasks.size)
        assertEquals(4, data.sessions.size)
        assertEquals("Nauka SQL", data.task("sql")?.name)
        assertTrue(data.sessions.all { data.task(it.taskId) != null })
    }
    @Test fun missingFileIsFailureWithoutCrash() = runBlocking {
        assertTrue(DemoRepository { throw java.io.FileNotFoundException() }.load().isFailure)
    }
    @Test fun malformedAndMissingFieldsAreFailures() = runBlocking {
        for (text in listOf("{", "{}", "[{}]", "[null]")) {
            assertTrue(DemoRepository { text }.load().isFailure)
        }
    }
}
