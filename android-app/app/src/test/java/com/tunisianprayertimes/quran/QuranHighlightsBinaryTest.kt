package com.tunisianprayertimes.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigDecimal

/**
 * The vector book's verse places as MQP1 (D:\MushafVectorBook\own_rule_1207\S33\FORMAT_PLACES_MQP1.md) give the same
 * places as the JSON they come from: every page, verse, box, number box and tied word, in the same order, to the bit.
 */
class QuranHighlightsBinaryTest {
    private class Verse(val surah: Int, val ayah: Int, val boxes: List<IntArray>, val number: IntArray?)
    private class Page(val number: Int, val verses: List<Verse>, val tied: List<String>)

    /** 603 pages of made-up places, with values whose decimals are hard to carry (0.0568, 0.3333, 0.7071, ...). */
    private val pages = (1..603).map { p ->
        val verses = (0 until 1 + p % 3).map { v ->
            val top = 500 + v * 600 + p % 7
            val boxes = (0..v).map { b -> intArrayOf(568 + b * 101 + p % 11, top + b * 3, 9457 - b * 7 - p % 13, top + 3333 + b) }
            Verse(1 + (p + v) % 114, p * 3 + v, boxes, if ((p + v) % 5 == 0) null else intArrayOf(1, 7071, 9999, 7072 + p % 17))
        }
        Page(p, verses, when (p) { 5 -> listOf("p005L01w0", "p005L02w3"); 147 -> listOf("p147L08w9"); else -> emptyList() })
    }

    private val headings = (1..114).joinToString(",", "{\"headings\":[", "]}") { s ->
        "{\"page\":${1 + (s - 1) * 5},\"surah\":$s,\"rect\":[0.1,0.05,0.9,0.08]}"
    }

    private fun value(k: Int) = BigDecimal(k).movePointLeft(4).toPlainString()

    private fun json(pages: List<Page>): String = pages.joinToString(",", "{\"version\":1,\"pages\":[", "]}") { page ->
        fun box(b: IntArray) = b.joinToString(",", "[", "]") { value(it) }
        val verses = page.verses.joinToString(",", "[", "]") { v ->
            "{\"surah\":${v.surah},\"ayah\":${v.ayah},\"rects\":${v.boxes.joinToString(",", "[", "]") { box(it) }}" +
                (v.number?.let { ",\"number\":${box(it)}" } ?: "") + "}"
        }
        val tied = if (page.tied.isEmpty()) "" else page.tied.joinToString(",", ",\"tied\":[", "]") { "\"$it\"" }
        "{\"page\":${page.number},\"verses\":$verses$tied}"
    }

    private fun mqp1(pages: List<Page>): ByteArray {
        val out = ByteArrayOutputStream()
        fun u8(v: Int) = out.write(v)
        fun u16(v: Int) { out.write(v and 0xFF); out.write(v ushr 8 and 0xFF) }
        out.write("MQP1".toByteArray(Charsets.US_ASCII)); u8(1); u16(pages.size); u16(10000)
        for (page in pages) {
            u16(page.number); u16(page.verses.size)
            for (v in page.verses) {
                u8(v.surah); u16(v.ayah); u8(v.boxes.size); u8(if (v.number != null) 1 else 0)
                (v.boxes + listOfNotNull(v.number)).forEach { box -> box.forEach(::u16) }
            }
            u8(page.tied.size)
            page.tied.forEach { id -> u8(id.length); out.write(id.toByteArray(Charsets.US_ASCII)) }
        }
        return out.toByteArray()
    }

    private fun assertSamePlaces(expected: QuranHighlights, actual: QuranHighlights) {
        assertEquals(expected.vector, actual.vector)
        for (p in 1..603) {
            assertEquals("page $p", expected.versesOn(p).entries.toList(), actual.versesOn(p).entries.toList())
            for (verse in expected.versesOn(p).keys) assertEquals("page $p $verse", expected.numberBox(p, verse), actual.numberBox(p, verse))
            assertEquals("page $p", expected.tiedWords(p), actual.tiedWords(p))
            assertEquals("page $p", expected.headingsOn(p), actual.headingsOn(p))
        }
    }

    @Test
    fun binaryPlaces_areTheJsonsPlaces() {
        val fromJson = QuranHighlightRepository.parse(json(pages), headings, vector = true)
        val fromBinary = QuranHighlightRepository.parseBinary(mqp1(pages), headings, vector = true)
        assertSamePlaces(fromJson, fromBinary)
        assertEquals(setOf("p147L08w9"), fromBinary.tiedWords(147))
        assertEquals(null, fromBinary.numberBox(4, QuranVerseReference(6, 13)))
    }

    @Test
    fun binaryPlaces_notWhole_areRefused() {
        val bytes = mqp1(pages)
        assertThrows(IllegalArgumentException::class.java) {
            QuranHighlightRepository.parseBinary(bytes.copyOf().also { it[3] = '2'.code.toByte() }, headings, vector = true)
        }
        assertThrows(IllegalArgumentException::class.java) {
            QuranHighlightRepository.parseBinary(bytes + 0.toByte(), headings, vector = true)
        }
        assertThrows(RuntimeException::class.java) {
            QuranHighlightRepository.parseBinary(bytes.copyOf(bytes.size - 1), headings, vector = true)
        }
        assertThrows(IllegalArgumentException::class.java) {
            QuranHighlightRepository.parseBinary(mqp1(pages.dropLast(1)), headings, vector = true)
        }
    }

    /**
     * The book's own places: the binary the layout stage wrote from the places stage's JSON reads as that JSON. A local
     * check, skipped where the files are not (QURAN_PLACES_JSON, QURAN_PLACES_BIN). Both defaults are the same build's
     * files (12 Dec 2026: the binary default was S33's S31 copy, so a later build's JSON never matched it).
     */
    @Test
    fun theBooksBinaryPlaces_areItsJsonsPlaces() {
        val json = File(System.getenv("QURAN_PLACES_JSON") ?: "C:\\MushafWork\\own_rule_1207\\book\\places\\highlights.json")
        val binary = File(
            System.getenv("QURAN_PLACES_BIN")
                ?: "C:\\MushafWork\\own_rule_1207\\book\\app\\whole_book_assets\\quran\\vector\\highlights.bin",
        )
        val headings = File(json.parentFile, "headings.json")
        assumeTrue("no book places at $json and $binary", json.isFile && binary.isFile && headings.isFile)
        val fromJson = QuranHighlightRepository.parse(json.readText(), headings.readText(), vector = true)
        val fromBinary = QuranHighlightRepository.parseBinary(binary.readBytes(), headings.readText(), vector = true)
        assertSamePlaces(fromJson, fromBinary)
        assertTrue("the binary is the smaller", binary.length() * 4 < json.length())
    }
}
