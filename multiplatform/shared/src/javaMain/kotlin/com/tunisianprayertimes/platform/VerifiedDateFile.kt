package com.tunisianprayertimes.platform

import com.tunisianprayertimes.SignedIslamicDateRecord
import com.tunisianprayertimes.VerifiedYearRecord
import java.io.FileOutputStream
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.util.Properties

/** A complete file is swapped in at once, including corrections that span a Hijri year boundary. */
internal class VerifiedDateFile(private val directory: Path, private val publicKey: () -> ByteArray?) {
    private val path = directory.resolve("verified-islamic-dates.properties")

    fun read(year: Int): String? = readFile().getProperty(year.toString())

    fun commit(years: Map<Int, String>) {
        if (years.isEmpty()) return
        val key = checkNotNull(publicKey()) { "Missing Islamic date verification key" }
        Files.createDirectories(directory)
        synchronized(processLock) {
            FileChannel.open(directory.resolve("verified-islamic-dates.lock"), CREATE, WRITE).use { channel ->
                channel.lock().use {
                    // A second desktop process may have written newer records since our last read.
                    val contents = readFile()
                    val verified = mutableMapOf<Int, VerifiedYearRecord>()
                    for (name in contents.stringPropertyNames()) {
                        val year = name.toIntOrNull() ?: continue
                        SignedIslamicDateRecord.verify(contents.getProperty(name), year, key)?.let { verified[year] = it }
                    }
                    for ((year, envelope) in years) {
                        val next = checkNotNull(SignedIslamicDateRecord.verify(envelope, year, key))
                        val previous = verified[year]
                        check(previous == null || next.revision > previous.revision || next.payload == previous.payload) {
                            "A newer or conflicting revision is already saved for $year"
                        }
                        verified[year] = next
                        contents.setProperty(year.toString(), envelope)
                    }
                    check(SignedIslamicDateRecord.compatible(verified.values.map { it.dates })) {
                        "Saved announcements would have incompatible month starts"
                    }
                    writeFile(contents)
                }
            }
        }
    }

    private fun readFile(): Properties = Properties().apply {
        try {
            Files.newInputStream(path).use { load(it) }
        } catch (_: NoSuchFileException) {
            // This installation has never saved a verified record.
        }
    }

    private fun writeFile(contents: Properties) {
        val temporary = Files.createTempFile(directory, "islamic-dates-", ".tmp")
        try {
            FileOutputStream(temporary.toFile()).use {
                contents.store(it, null)
                it.fd.sync()
            }
            Files.move(temporary, path, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private companion object {
        // FileChannel.lock waits between processes but rejects overlapping locks in the same JVM.
        val processLock = Any()
    }
}
