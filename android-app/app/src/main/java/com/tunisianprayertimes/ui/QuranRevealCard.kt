package com.tunisianprayertimes.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tunisianprayertimes.quran.QuranVerseReference
import kotlin.math.floor
import kotlin.math.roundToInt

/** Coordinates are local to the page viewport, excluding the app bars already outside it. */
internal data class QuranCardRoom(val head: Int, val foot: Int, val height: Int, val gap: Int) {
    val bottom get() = (foot - height).coerceAtLeast(head)
}

internal data class QuranCardPosition(val y: Int, val movePageBy: Float)

/** Prefer a stationary page, with room for the next line. Only scroll when neither side fits. */
internal fun QuranCardRoom.placeVerse(
    first: Float, last: Float, line: Float, previous: Int?, numbers: List<IntRange> = emptyList(),
): QuranCardPosition {
    val room = (bottom - head).coerceAtLeast(0)
    val clearance = gap.coerceAtMost(room / 4)
    val context = line.roundToInt().coerceIn(0, room / 3)
    val above = floor(first - height - clearance).toInt()
    val below = last + clearance <= bottom
    val inView = first >= head && last <= foot
    if (inView) {
        if (previous != null && previous in head..bottom &&
            (previous + height + clearance + context <= first || previous >= last + clearance + context)
        ) return QuranCardPosition(previous, 0f)
        if (below && (last + clearance + context <= bottom || above < head + context)) {
            return QuranCardPosition(bottom, 0f)
        }
        if (above >= head) {
            val middle = head + ((foot - head) * 0.39f - height / 2f).roundToInt()
            val limit = (above - context).coerceAtLeast(head)
            val ideal = middle.coerceIn(head, limit)
            // The surface is inset by the card's padding. Nudge it by up to two lines to
            // keep its two visible edges from cutting through another verse number.
            fun clear(y: Int) = y in head..limit && numbers.none {
                y + gap in it || y + height - gap in it
            }
            for (shift in 0..2 * context) {
                if (clear(ideal - shift)) return QuranCardPosition(ideal - shift, 0f)
                if (clear(ideal + shift)) return QuranCardPosition(ideal + shift, 0f)
            }
            return QuranCardPosition(ideal, 0f)
        }
    }
    // At large sizes a verse can be taller than the available space. Start it at the top
    // and leave the rest reachable by scrolling, with the controls fixed at the bottom.
    val start = head.toFloat()
    val end = (bottom - clearance).toFloat()
    val move = if (last - first > end - start || first < start) start - first
        else (end - last).coerceAtMost(0f)
    return QuranCardPosition(bottom, move)
}

/** One measurement per selection or viewport change. A manual scroll never chases the card. */
internal class QuranRevealCard(val verse: QuranVerseReference, private val previous: Int?) {
    var room by mutableStateOf<QuranCardRoom?>(null)
    var y by mutableStateOf<Int?>(null)
        private set

    fun place(area: QuranCardRoom, first: Float, last: Float, line: Float, numbers: List<IntRange> = emptyList()): Float {
        val result = area.placeVerse(first, last, line, previous, numbers)
        y = result.y
        return result.movePageBy
    }
}
