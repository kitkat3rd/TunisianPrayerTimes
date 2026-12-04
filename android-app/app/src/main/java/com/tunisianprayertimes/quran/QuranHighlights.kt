package com.tunisianprayertimes.quran

import android.content.Context
import com.tunisianprayertimes.quran.assets.QuranAssets
import com.tunisianprayertimes.quran.assets.open
import com.tunisianprayertimes.quran.vector.QuranVectorFiles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/**
 * Coordinates are relative to the page as it is drawn, before fit/zoom/pan: the original supplied scan, or the vector
 * page where the vector book is installed ([QuranHighlights.vector]).
 */
data class QuranHighlightRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

class QuranHighlights internal constructor(
    private val pages: Map<Int, Map<QuranVerseReference, List<QuranHighlightRect>>>,
    /** By page, each surah heading on it: the frame with the surah's name, not the basmala line under it. */
    private val headings: Map<Int, Map<Int, QuranHighlightRect>> = emptyMap(),
    /** By page, the box of each verse's number on it, where the places know it (the vector book's): its ink. */
    private val numbers: Map<Int, Map<QuranVerseReference, QuranHighlightRect>> = emptyMap(),
    /** By page, the words whose ink touches the next word's, which stay on one row in large text (vector words' ids). */
    private val tied: Map<Int, Set<String>> = emptyMap(),
    /** The places are the vector book's, in the frame of its pages; else the scans'. */
    val vector: Boolean = false,
) {
    fun rectangles(page: Int, surah: Int?, ayah: Int?): List<QuranHighlightRect> =
        if (surah == null || ayah == null) emptyList()
        else pages[page]?.get(QuranVerseReference(surah, ayah)).orEmpty()

    /** The ink of [verse]'s number on [page] (with the sajda sign after it), where the places know it. */
    fun numberBox(page: Int, verse: QuranVerseReference): QuranHighlightRect? = numbers[page]?.get(verse)

    /** The vector words of [page] tied to the word after them ([tied]). */
    fun tiedWords(page: Int): Set<String> = tied[page].orEmpty()

    /** The verses on [page] with their rectangles. */
    fun versesOn(page: Int): Map<QuranVerseReference, List<QuranHighlightRect>> = pages[page].orEmpty()

    /**
     * The same places in the frame of [crop], a part of the page (each coordinate from 0 to 1 of the page): the page
     * drawn without its frame, its text filling the width. What lies outside the crop is cut at its edge.
     */
    fun cropped(crop: QuranHighlightRect): QuranHighlights {
        val w = crop.right - crop.left
        val h = crop.bottom - crop.top
        fun QuranHighlightRect.inCrop() = QuranHighlightRect(
            ((left - crop.left) / w).coerceIn(0f, 1f), ((top - crop.top) / h).coerceIn(0f, 1f),
            ((right - crop.left) / w).coerceIn(0f, 1f), ((bottom - crop.top) / h).coerceIn(0f, 1f),
        )
        return QuranHighlights(
            pages.mapValues { (_, verses) -> verses.mapValues { (_, rects) -> rects.map { it.inCrop() } } },
            headings.mapValues { (_, hs) -> hs.mapValues { (_, r) -> r.inCrop() } },
            numbers.mapValues { (_, ns) -> ns.mapValues { (_, r) -> r.inCrop() } },
            tied,
            vector,
        )
    }

    /**
     * The verse touched at a point of the original scan. A touch in the thin space between two
     * lines or two verses selects the nearest one; page margins and chapter headings select nothing.
     */
    fun verseAt(page: Int, x: Float, y: Float): QuranVerseReference? {
        var nearest: QuranVerseReference? = null
        var nearestDistance = TOUCH_SLOP
        pages[page]?.forEach { (reference, rects) ->
            rects.forEach { rect ->
                val dx = maxOf(rect.left - x, 0f, x - rect.right)
                val dy = maxOf(rect.top - y, 0f, y - rect.bottom)
                if (dx == 0f && dy == 0f) return reference
                val distance = maxOf(dx, dy)
                if (distance < nearestDistance) {
                    nearestDistance = distance
                    nearest = reference
                }
            }
        }
        return nearest
    }

    /** Where the heading of [surah] lies on [page]; null where it is not on that page. */
    fun heading(page: Int, surah: Int): QuranHighlightRect? = headings[page]?.get(surah)

    /** The surahs whose heading is on [page]. */
    fun headingsOn(page: Int): Set<Int> = headings[page]?.keys.orEmpty()

    /**
     * The surah whose heading's frame is at a point of the original scan. A touch near a verse is that verse's:
     * [verseAt] is asked first.
     */
    fun headingAt(page: Int, x: Float, y: Float): Int? =
        headings[page]?.entries?.firstOrNull { (_, r) -> x in r.left..r.right && y in r.top..r.bottom }?.key

    /**
     * The text line at a point of the original scan, as the verse rectangle on it nearest the point: its top
     * and bottom bound that line. The line holding the point comes first, then the nearest one, as near as
     * [verseAt] allows. Null in margins away from the text and in chapter headings.
     */
    fun lineAt(page: Int, x: Float, y: Float): QuranHighlightRect? {
        var nearest: QuranHighlightRect? = null
        var nearestDy = TOUCH_SLOP
        var nearestDx = TOUCH_SLOP
        pages[page]?.values?.forEach { rects ->
            rects.forEach { rect ->
                val dx = maxOf(rect.left - x, 0f, x - rect.right)
                val dy = maxOf(rect.top - y, 0f, y - rect.bottom)
                if (dx < TOUCH_SLOP && dy < TOUCH_SLOP && (dy < nearestDy || (dy == nearestDy && dx <= nearestDx))) {
                    nearestDy = dy
                    nearestDx = dx
                    nearest = rect
                }
            }
        }
        return nearest
    }

    /**
     * [rects], covers on [page], each grown to halfway to the next line box above and below it on the same column: the
     * marks over and under a covered line, which sit between the boxes, are covered with it, and covered lines meet with
     * no seam. A side with no line within a line's height (a margin, a chapter heading) is left as it is. Sideways too,
     * halfway to the box beside it on its line, the next verse's: the paper between two verses, a hair wide, would show
     * as a white bar beside the verse number.
     */
    fun covers(page: Int, rects: List<QuranHighlightRect>): List<QuranHighlightRect> {
        if (rects.isEmpty()) return rects
        val lines = pages[page]?.values?.flatten().orEmpty()
        return rects.map { r ->
            val height = r.bottom - r.top
            val column = lines.filter { it.left < r.right && it.right > r.left }
            val above = column.filter { it.bottom <= r.top + EDGE }.maxOfOrNull { it.bottom }?.takeIf { r.top - it < height }
            val below = column.filter { it.top >= r.bottom - EDGE }.minOfOrNull { it.top }?.takeIf { it - r.bottom < height }
            // The boxes on its own line: more than half of the lower one's height shared.
            val row = lines.filter { minOf(it.bottom, r.bottom) - maxOf(it.top, r.top) > minOf(it.bottom - it.top, height) / 2f }
            val left = row.filter { it.right <= r.left + EDGE }.maxOfOrNull { it.right }?.takeIf { r.left - it < SIDE_GAP }
            val right = row.filter { it.left >= r.right - EDGE }.minOfOrNull { it.left }?.takeIf { it - r.right < SIDE_GAP }
            QuranHighlightRect(
                left?.let { minOf(r.left, (it + r.left) / 2f) } ?: r.left, above?.let { (it + r.top) / 2f } ?: r.top,
                right?.let { maxOf(r.right, (it + r.right) / 2f) } ?: r.right, below?.let { (it + r.bottom) / 2f } ?: r.bottom,
            )
        }
    }

    private companion object {
        /** Boxes of one line may differ by this much at their edges. */
        const val EDGE = 0.002f
        /** Two verses on one line are at most 0.012 of the page apart in the supplied boxes; a wider space is no seam. */
        const val SIDE_GAP = 0.02f
        /** About a fifth of a text line, in the normalized scan coordinates. */
        const val TOUCH_SLOP = 0.012f
    }
}

object QuranHighlightRepository {
    private val current = MutableStateFlow<QuranHighlights?>(null)

    /**
     * The places this process has read last, as they change: the vector book's once the whole book is on the device
     * (its pack downloaded), the scans' again once it is gone.
     */
    val places: StateFlow<QuranHighlights?> = current

    /** What this process has already read, without waiting for anything. */
    fun loaded(): QuranHighlights? = current.value

    /**
     * Call on IO, alongside loading the Quran text, and again when the pages' pack arrives or goes: the places are read
     * again when the vector book has arrived or gone since, as the pages are then drawn from it, or no longer.
     */
    fun load(context: Context): QuranHighlights {
        val vector = QuranVectorFiles.complete(context)
        current.value?.takeIf { it.vector == vector }?.let { return it }
        return synchronized(this) {
            current.value?.takeIf { it.vector == vector } ?: read(context, vector).also { current.value = it }
        }
    }

    /** [vector]: the vector book's own places, where the whole book is installed, as its pages are then drawn from it. */
    private fun read(context: Context, vector: Boolean): QuranHighlights {
        fun text(path: String): String =
            if (vector) checkNotNull(QuranAssets.resolve(context, "quran/vector/$path")) { "no $path" }.open(context).bufferedReader().use { it.readText() }
            else context.assets.open("quran/$path").bufferedReader().use { it.readText() }
        return parse(text("highlights.json"), text("headings.json"), vector)
    }

    /** The places from highlights.json and headings.json; [vector]: the vector book's. */
    internal fun parse(highlightsJson: String, headingsJson: String, vector: Boolean): QuranHighlights {
        fun rect(box: org.json.JSONArray) =
            QuranHighlightRect(box.getDouble(0).toFloat(), box.getDouble(1).toFloat(), box.getDouble(2).toFloat(), box.getDouble(3).toFloat()).also {
                require(it.left >= 0 && it.top >= 0 && it.right <= 1 && it.bottom <= 1 && it.left < it.right && it.top < it.bottom)
            }
        val source = JSONObject(highlightsJson)
        val pages = source.getJSONArray("pages")
        val numbers = mutableMapOf<Int, MutableMap<QuranVerseReference, QuranHighlightRect>>()
        val tied = mutableMapOf<Int, Set<String>>()
        val result = buildMap {
            for (i in 0 until pages.length()) {
                val page = pages.getJSONObject(i)
                val number = page.getInt("page")
                val verses = page.getJSONArray("verses")
                page.optJSONArray("tied")?.let { ids -> tied[number] = List(ids.length()) { ids.getString(it) }.toSet() }
                put(number, buildMap {
                    for (j in 0 until verses.length()) {
                        val verse = verses.getJSONObject(j)
                        val boxes = verse.getJSONArray("rects")
                        val reference = QuranVerseReference(verse.getInt("surah"), verse.getInt("ayah"))
                        put(reference, List(boxes.length()) { k -> rect(boxes.getJSONArray(k)) })
                        verse.optJSONArray("number")?.let { numbers.getOrPut(number) { mutableMapOf() }[reference] = rect(it) }
                    }
                })
            }
        }
        require(result.keys == (1..603).toSet()) { "Incomplete Quran highlight pages" }
        return QuranHighlights(result, readHeadings(headingsJson), numbers, tied, vector)
    }

    /** headings.json: measured on the scans by scripts/mushaf_headings, or the vector book's. */
    private fun readHeadings(json: String): Map<Int, Map<Int, QuranHighlightRect>> {
        val list = JSONObject(json).getJSONArray("headings")
        val byPage = mutableMapOf<Int, MutableMap<Int, QuranHighlightRect>>()
        for (i in 0 until list.length()) {
            val heading = list.getJSONObject(i)
            val box = heading.getJSONArray("rect")
            val rect = QuranHighlightRect(box.getDouble(0).toFloat(), box.getDouble(1).toFloat(), box.getDouble(2).toFloat(), box.getDouble(3).toFloat())
            require(rect.left >= 0 && rect.top >= 0 && rect.right <= 1 && rect.bottom <= 1 && rect.left < rect.right && rect.top < rect.bottom)
            byPage.getOrPut(heading.getInt("page")) { mutableMapOf() }[heading.getInt("surah")] = rect
        }
        require(byPage.values.flatMap { it.keys }.sorted() == (1..114).toList()) { "One heading per surah expected" }
        return byPage
    }
}
