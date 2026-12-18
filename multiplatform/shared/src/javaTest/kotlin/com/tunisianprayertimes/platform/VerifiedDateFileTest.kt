package com.tunisianprayertimes.platform

import com.tunisianprayertimes.TestDateSigner
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class VerifiedDateFileTest {
    @Test
    fun restartRecoversBothYearsAndAStaleWriterCannotReplaceThem() = withCache { directory, signer ->
        fun open() = VerifiedDateFile(directory) { signer.publicKeyDer }
        val first = open()
        val second = open()
        assertNull(second.read(1448))
        val earlier = signer.envelope(year = 1447, revision = 3)
        val later = signer.envelope(year = 1448, revision = 5)
        first.commit(mapOf(1447 to earlier, 1448 to later))
        assertEquals(earlier, second.read(1447))
        assertEquals(later, second.read(1448))

        val fresh = signer.envelope(year = 1448, revision = 6)
        second.commit(mapOf(1448 to fresh))
        val stale = signer.envelope(year = 1447, revision = 2)
        val proposed = signer.envelope(year = 1448, revision = 7)
        assertFailsWith<IllegalStateException> { first.commit(linkedMapOf(1448 to proposed, 1447 to stale)) }
        val restart = open()
        assertEquals(earlier, restart.read(1447))
        assertEquals(fresh, restart.read(1448))
    }

    @Test
    fun aConflictingRevisionOrBadSignatureRejectsTheWholeWrite() = withCache { directory, signer ->
        val file = VerifiedDateFile(directory) { signer.publicKeyDer }
        val original = signer.envelope(ramadan = "2026-02-19")
        val added = signer.envelope(year = 1448)
        file.commit(mapOf(1447 to original))
        for (rejected in listOf(signer.envelope(), TestDateSigner().envelope(revision = 2))) {
            assertFailsWith<IllegalStateException> { file.commit(linkedMapOf(1448 to added, 1447 to rejected)) }
            assertNull(file.read(1448))
            assertEquals(original, file.read(1447))
        }
    }

    private fun withCache(block: (Path, TestDateSigner) -> Unit) {
        val directory = Files.createTempDirectory("tpt-date-file-")
        try {
            block(directory, TestDateSigner())
        } finally {
            Files.list(directory).use { files -> files.forEach { Files.delete(it) } }
            Files.delete(directory)
        }
    }
}
