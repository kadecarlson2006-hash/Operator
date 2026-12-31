package com.operator.backend.memory

import com.operator.core.memory.MemoryType
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.UUID
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MemoryFileTest {
    private val directory = createTempDirectory("operator-memory").toFile()
    private val path = File(directory, MemoryFile.FILE_NAME)
    private val user = UUID.randomUUID()
    private val vet = NewMemory(MemoryType.entries.first(), "The vet is on Elm Street")

    private fun open() = InMemoryMemoryStore(file = MemoryFile(path))

    @AfterTest
    fun cleanUp() { directory.deleteRecursively() }

    @Test
    fun `memories survive a restart, and forgotten ones stay forgotten`() = runBlocking {
        val first = open()
        val kept = UUID.fromString(first.create(user, vet).id)
        first.putEmbedding(user, kept, EmbeddingInput("m", listOf(1f, 0f)))
        val dropped = first.create(user, vet.copy(content = "The gate code is 1234"))
        first.delete(user, UUID.fromString(dropped.id))

        val second = open()
        assertEquals(listOf("The vet is on Elm Street"), second.search(user, MemorySearch()).map { it.content })
        assertEquals(1, second.searchSimilar(user, SimilaritySearch(listOf(1f, 0f), "m")).size)
        assertTrue("1234" !in path.readText())
    }

    @Test
    fun `an unreadable file is set aside rather than written over`() = runBlocking {
        path.writeText("{ half a fi")
        open().create(user, vet)
        val aside = directory.listFiles()!!.single { "unreadable" in it.name }
        assertEquals("{ half a fi", aside.readText())
        assertEquals(1L, open().count(user))
    }

    @Test
    fun `a database that turns up later is given what was saved`() = runBlocking {
        open().create(user, vet)
        val database = InMemoryMemoryStore()
        MemoryFile(path).moveInto(database)
        MemoryFile(path).moveInto(database)
        assertEquals(1L, database.count(user))
        assertTrue(!path.exists())
    }
}
