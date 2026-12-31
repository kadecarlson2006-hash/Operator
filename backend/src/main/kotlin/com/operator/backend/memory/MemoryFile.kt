package com.operator.backend.memory

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

@Serializable
data class MemorySnapshot(
    val memories: List<Memory> = emptyList(),
    val embeddings: Map<String, EmbeddingInput> = emptyMap(),
    val people: List<Person> = emptyList(),
    val projects: List<Project> = emptyList(),
    val organizations: List<Organization> = emptyList(),
)

/**
 * Where memories live on a computer with no database (ADR-057). "Remember that..." used to last until
 * the backend was next closed, which is every evening. Beside `.env`, never committed, and readable
 * only by whoever owns it.
 */
class MemoryFile(private val file: File) {
    val name: String get() = file.name

    fun read(): MemorySnapshot {
        if (!file.isFile) return MemorySnapshot()
        return try {
            JSON.decodeFromString<MemorySnapshot>(file.readText())
        } catch (e: Exception) {
            // Set aside, not overwritten: someone may be able to rescue it.
            val aside = File(file.path + ".unreadable-" + System.currentTimeMillis())
            file.renameTo(aside)
            log.error("Could not read saved memories; kept them as {} and starting empty", aside.name)
            MemorySnapshot()
        }
    }

    /** Written beside the old one and swapped in, so a power cut leaves one or the other. */
    fun write(snapshot: MemorySnapshot) {
        val next = File(file.path + ".new")
        next.writeText("")
        next.setReadable(false, false)
        next.setReadable(true, true)
        next.writeText(JSON.encodeToString(MemorySnapshot.serializer(), snapshot))
        try {
            Files.move(next.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(next.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /**
     * Moves what was saved here into a database that has since become available. The file is kept
     * under another name. Links to people and projects are not carried over.
     */
    suspend fun moveInto(store: MemoryStore) {
        if (!file.isFile) return
        var moved = 0
        val saved = read()
        for (m in saved.memories.filter { it.isActive }) {
            try {
                val made = store.create(
                    UUID.fromString(m.userId),
                    NewMemory(
                        m.memoryType, m.content, m.sourceType, m.sourceReference, m.importance, m.confidence,
                        m.expiresAt, privacyScope = m.privacyScope, metadata = m.metadata,
                    ),
                )
                saved.embeddings[m.id]?.let { store.putEmbedding(UUID.fromString(m.userId), UUID.fromString(made.id), it) }
                moved++
            } catch (_: DuplicateMemoryException) {
                // Already there.
            }
        }
        if (file.renameTo(File(file.path + ".moved-" + System.currentTimeMillis()))) {
            log.info("Moved {} saved memories into the database", moved)
        }
    }

    companion object {
        const val FILE_NAME = ".operator-memory.json"
        private val log = LoggerFactory.getLogger("operator-memory")
        private val JSON = Json { ignoreUnknownKeys = true }
    }
}
