package com.tunisianprayertimes.adhan

import com.tunisianprayertimes.R

/** One line per utterance. The paired takbirs are recited in one breath. */
internal class AdhanTranscript(voice: AdhanVoice) {
    val lines = buildList {
        repeat(2) { add(R.string.adhan_line_takbirs) }
        repeat(2) { add(R.string.adhan_line_testimony) }
        repeat(2) { add(R.string.adhan_line_messenger) }
        repeat(2) { add(R.string.adhan_line_prayer) }
        repeat(2) { add(R.string.adhan_line_success) }
        if (voice.forFajr) repeat(2) { add(R.string.adhan_line_fajr) }
        add(R.string.adhan_line_takbirs)
        add(R.string.adhan_line_closing)
    }

    // Phrase onsets in the shipped Ogg files, in milliseconds. The opening takbirs in the
    // two Qassas edits have no confirmed separate cues. Show both lines until the first testimony.
    private val starts: List<Int?> = when (voice) {
        AdhanVoice.ADHAN_ISLAM_SOBHI -> listOf(
            2100, 18000, 37900, 50200, 66300, 82100, 96150, 106950, 124250, 134800, 148000, 158800,
        )
        AdhanVoice.ADHAN_OMAR_HISHAM_AL_ARABI -> listOf(
            1050, 12450, 28700, 38300, 53750, 66250, 81150, 89950, 114400, 122600, 144500, 157600,
        )
        AdhanVoice.ADHAN_ABDULLAH_AL_ZAILI -> listOf(
            300, 20450, 40200, 63250, 83450, 105100, 125750, 145650, 169600, 193050, 213800, 225250,
        )
        AdhanVoice.ADHAN_MADINAH_MARWAN_QASSAS -> listOf(
            null, null, 22700, 47300, 68000, 91550, 112900, 134050, 153500, 175350, 194200, 211150,
        )
        AdhanVoice.ADHAN_NASSER_AL_QATAMI -> listOf(
            300, 14050, 27250, 38500, 48550, 59600, 68400, 78550, 90000, 99100, 110750, 120450,
        )
        AdhanVoice.FAJR_ALI_MULLA -> listOf(
            3000, 19950, 38550, 52050, 72950, 85900, 105350, 123200, 141900, 160000, 178900, 199300, 218200, 234650,
        )
        AdhanVoice.FAJR_MARWAN_QASSAS -> listOf(
            null, null, 22700, 47300, 68050, 91550, 112950, 134100, 153550, 175350, 194500, 211350, 228000, 244950,
        )
        AdhanVoice.FAJR_ABDULMAJEED_SURAYHI -> listOf(
            700, 18050, 35700, 48800, 61700, 78750, 100050, 119550, 140100, 158600, 178900, 198350, 216850, 229200,
        )
    }

    fun activeLine(positionMillis: Long): Int = starts.indexOfLast { it != null && it <= positionMillis }

    fun nextCueAfter(positionMillis: Long): Int? = starts.firstOrNull { it != null && it > positionMillis }
}
