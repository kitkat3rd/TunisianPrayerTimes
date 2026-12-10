package com.tunisianprayertimes.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranCatalog
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.quranAyah
import com.tunisianprayertimes.quran.hifz.HifzFreshGapMs
import com.tunisianprayertimes.quran.hifz.HifzGrade
import com.tunisianprayertimes.quran.hifz.HifzKind
import com.tunisianprayertimes.quran.hifz.hifzPassageLength
import com.tunisianprayertimes.quran.hifz.showsAnswerOf
import com.tunisianprayertimes.quran.hifz.HifzMasteredStep
import com.tunisianprayertimes.quran.hifz.HifzPoint
import com.tunisianprayertimes.quran.hifz.shows
import com.tunisianprayertimes.quran.hifz.HifzReminder
import com.tunisianprayertimes.quran.hifz.daysAfter
import com.tunisianprayertimes.quran.hifz.epochDay
import com.tunisianprayertimes.quran.hifz.HifzFix
import com.tunisianprayertimes.quran.hifz.hifzFixes
import com.tunisianprayertimes.quran.hifz.hifzQuestion
import com.tunisianprayertimes.quran.hifz.hifzQuestionAbout
import com.tunisianprayertimes.quran.hifz.hifzWaitEnd
import com.tunisianprayertimes.quran.hifz.hifzWords
import com.tunisianprayertimes.quran.hifz.holdsNext
import com.tunisianprayertimes.quran.hifz.recallsAfterAgain
import com.tunisianprayertimes.quran.hifz.spacesNext
import com.tunisianprayertimes.quran.hifz.todayEpochDay
import com.tunisianprayertimes.ui.theme.*

/** What a review card can ask of the reader. */
internal interface HifzReviewActions {
    fun grade(point: HifzPoint, grade: HifzGrade)
    /**
     * The shared session can finish a durable write before the card counts the response. [counted]: R0, whether the
     * answer could count when its card was first looked at; [outcome]: what the answer does, as said when it is given.
     */
    fun tryGrade(point: HifzPoint, grade: HifzGrade, counted: Boolean = true, outcome: String = ""): Boolean {
        grade(point, grade); return true
    }
    /**
     * R0 in a list review: whether [point]'s answer can count now, asked at its card's first look of any kind, before
     * that look is written. In a review of due points every card is due, and counts.
     */
    fun canCount(point: HifzPoint): Boolean = true
    /** The verse before the point, once, as a cue. */
    fun listenBefore(point: HifzPoint)
    /** The right wording, once. */
    fun listen(point: HifzPoint)
    fun drill(point: HifzPoint)
    /** The reader's note on the point, «ما يذكّرك بها», written once the answer is seen. */
    fun note(point: HifzPoint, key: String) {}
    /** Words the verse went wrong at, told after «نسيت أو أخطأت»: added to it, uncounted, the answer having counted. */
    fun addWords(point: HifzPoint, words: Set<Int>) {}
    /** The point leaves the notebook, and with it the review: the next card takes its place. */
    fun delete(point: HifzPoint) {}
    /** The card is left, or the review ends: the audio it started stops. */
    fun leaveCard()
    /** A new review of what is due now that this one could not ask: due since it began, or due again. */
    fun more()
    /**
     * «استمع إلى ما راجعته للتوّ», once the checks are done: hearing them before would have been no check. The points of
     * this review only, those its end lists: an earlier one may be due again.
     */
    fun listenTo(ids: List<Long>)
    /** Of [ids], those that can be heard now: none whose recitation would answer a question still waiting. */
    fun listenable(ids: List<Long>): List<Long> = ids
    /** Closing goes back to the notebook the review was started from, not to the mushaf: the end card says so. */
    fun returnsToNotebook(): Boolean = false
    /** Whether the end card offers each answered point's correction ([correction]). */
    fun offersCorrection(): Boolean = false
    /** [point]'s correction from the end card, behind the question it would answer when another one's waits. */
    fun correction(point: HifzPoint) {}
    /** Verses shown or heard on purpose: their points are not asked right after. */
    fun exposed(verses: Set<QuranVerseReference>) {}
    /** Each time an answer is shown or heard, already exposed or not: a fresh point is asked a while after it. */
    fun seen(verses: Set<QuranVerseReference>) {}
    fun dismiss()
}

/**
 * The answers of a review: added up over «تابع المراجعة», so that the day's count is the day's. [points]: the points
 * answered, when known, for the day's count to say those of earlier reviews apart; not saved with it.
 */
@Immutable
internal data class HifzTally(
    val held: Int = 0, val hesitated: Int = 0, val again: Int = 0, val heldNow: Int = 0, val points: Set<Long> = emptySet(),
) {
    val graded: Int get() = held + hesitated + again
    operator fun plus(other: HifzTally) =
        HifzTally(held + other.held, hesitated + other.hesitated, again + other.again, heldNow + other.heldNow, points + other.points)
    fun encode(): String = "$held|$hesitated|$again|$heldNow"

    companion object {
        fun decode(value: String?): HifzTally =
            value?.split('|')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 4 }?.let { HifzTally(it[0], it[1], it[2], it[3]) } ?: HifzTally()
    }
}

private fun List<String>?.intAt(i: Int): Int = this?.getOrNull(i)?.toIntOrNull() ?: 0
private fun List<String>?.longAt(i: Int): Long? = this?.getOrNull(i)?.toLongOrNull()
private fun List<String>?.idsAt(i: Int): List<Long> = this?.getOrNull(i)?.split(',')?.mapNotNull { it.toLongOrNull() }.orEmpty()
private fun List<String>?.gradesAt(i: Int): Map<Long, HifzGrade> = this?.getOrNull(i)?.split(',')?.mapNotNull { row ->
    val parts = row.split(':')
    val id = parts.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
    val grade = parts.getOrNull(1)?.let { name -> HifzGrade.entries.firstOrNull { it.name == name } } ?: return@mapNotNull null
    id to grade
}.orEmpty().toMap()
private const val ReviewRowSeparator = "\u001E"
private const val ReviewFieldSeparator = "\u001F"
private fun List<String>?.textsAt(i: Int): Map<Long, String> = this?.getOrNull(i)?.takeIf { it.isNotEmpty() }?.split(ReviewRowSeparator)?.mapNotNull { row ->
    val parts = row.split(ReviewFieldSeparator, limit = 2)
    val id = parts.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
    id to parts.getOrNull(1).orEmpty()
}.orEmpty().toMap()
private fun List<String>?.versesAt(i: Int): Set<QuranVerseReference> = this?.getOrNull(i)?.split(',')?.mapNotNull { value ->
    val parts = value.split(':')
    val surah = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
    val ayah = parts.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
    QuranVerseReference(surah, ayah).takeIf { surah > 0 && ayah > 0 }
}.orEmpty().toSet()
private fun Set<QuranVerseReference>.encodeReviewVerses(): String = joinToString(",") { "${it.surah}:${it.ayah}" }
private fun encodeSeenVerses(seen: Map<QuranVerseReference, Long>): String = seen.entries.joinToString(",") { (v, at) -> "${v.surah}:${v.ayah}:$at" }
private fun decodeSeenVerses(value: String): Map<QuranVerseReference, Long> = value.split(',').mapNotNull { row ->
    val parts = row.split(':')
    val surah = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
    val ayah = parts.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
    val at = parts.getOrNull(2)?.toLongOrNull() ?: return@mapNotNull null
    (QuranVerseReference(surah, ayah) to at).takeIf { surah > 0 && ayah > 0 }
}.toMap()
private fun mergeSeen(a: Map<QuranVerseReference, Long>, b: Map<QuranVerseReference, Long>): Map<QuranVerseReference, Long> =
    if (b.isEmpty()) a else (a.keys + b.keys).associateWith { maxOf(a[it] ?: Long.MIN_VALUE, b[it] ?: Long.MIN_VALUE) }

/**
 * The day's questions: the verse covered, recited from memory, then the answer shown and an honest grade. Every
 * question asked counts: a point whose verse was looked at a moment ago, in this review (a look-alike shown with another
 * point's answer, two points on one verse) or before it, is no recall now and waits for the next reminder. Hesitation
 * and forgetting open a short drill; the next reminder is the retest. Audio a card starts stops when the card is left,
 * and every answer given stands. Every way out shows what was answered first.
 *
 * Kept by the reader rather than by a card: the review shows on the page or in a sheet, and goes from one to the other
 * with its place and its answers. Saved as text, so a re-created activity finds it again.
 *
 * One review, whoever starts it (owner, 16 November): the points due now, or a list the reader chose in the notebook
 * ([list]). Before «أظهر» a card can be skipped, and come back to with Back; after «أظهر» it is answered before the
 * review moves on; an answered card shows read-only. In a list review a card's answer counts only when its question
 * could count at its first look (R0), and a card whose answer an earlier one showed is asked all the same, as helped.
 */
@Stable
internal class HifzReviewState private constructor(
    saved: List<String>?,
    private val clock: () -> Long,
    earlier: HifzTally,
    exposedVerses: Set<QuranVerseReference>,
    seenVerses: Map<QuranVerseReference, Long>,
    private val wallClock: () -> Long,
    list: Boolean,
) {
    internal var inputBlocked = false
    /**
     * [clock]: [SystemClock.uptimeMillis], or a test's. [earlier]: the answers of the day's reviews before this one.
     * [exposedVerses]: the verses looked at today, whose spaced checks wait for tomorrow. [seenVerses]: when each verse's
     * answer was last seen, by [wallClock], for the fresh points. [list]: the points the reader chose, not those due.
     */
    constructor(
        clock: () -> Long = SystemClock::uptimeMillis,
        earlier: HifzTally = HifzTally(),
        exposedVerses: Set<QuranVerseReference> = emptySet(),
        seenVerses: Map<QuranVerseReference, Long> = emptyMap(),
        wallClock: () -> Long = System::currentTimeMillis,
        list: Boolean = false,
    ) : this(null, clock, earlier, exposedVerses, seenVerses, wallClock, list)

    /** The points the reader chose in the notebook, rather than those due now. */
    val list: Boolean = saved?.getOrNull(28)?.let { it == "1" } ?: list

    var held by mutableIntStateOf(saved.intAt(0))
        private set
    var hesitated by mutableIntStateOf(saved.intAt(1))
        private set
    var again by mutableIntStateOf(saved.intAt(2))
        private set
    /** Points that became «ثبتت» in this review. */
    var heldNow by mutableIntStateOf(saved.intAt(3))
        private set
    // The card in view, by its point: a point deleted before it in the queue (from a fix opened over the review)
    // does not move the review on. When the card itself goes, the next one at its place takes over.
    private var cardId by mutableStateOf(saved.longAt(4))
    private var position by mutableIntStateOf(saved.intAt(5))
    // Each card starts hidden: the one revealed is named, so a new card, or a deleted one replaced by the next
    // at the same place, is not.
    private var revealedId by mutableStateOf(saved.longAt(6))
    /** The card answered «بتردد» or «نسيت», kept for its drill until «التالي». */
    private var trainingId by mutableStateOf(saved.longAt(7))
    private var drilledId by mutableStateOf(saved.longAt(8))
    /** The card answered «نسيت أو أخطأت», for the words it went wrong at to be added on its drill. */
    private var missedId by mutableStateOf(saved.longAt(9))
    var howItWorks by mutableStateOf(saved?.getOrNull(10) == "1")
    /**
     * On the page: the card folded down to its title, for the page under it, by the reader or by itself on a page turned
     * to ([pageAway]). A new card opens unfolded.
     */
    var folded by mutableStateOf(saved?.getOrNull(11) == "1")
    /** Folded for a page the reader turned to, not by the reader's own tap: it opens again back on the verse's page. */
    private var foldedAway by mutableStateOf(saved?.getOrNull(27) == "1")
    /**
     * The note being written on the drill, its point's id and its text: here rather than where it is drawn, so that it
     * stays open, as typed, when the review moves between the page and the sheet as the phone turns.
     */
    var noteDraft by mutableStateOf(saved.longAt(22)?.let { it to saved?.getOrNull(23).orEmpty() })
    /** An open word picker and its selection follow the review between the page and sheet, like the note. */
    private var wordDraft by mutableStateOf(saved.longAt(24)?.let { id ->
        id to saved?.getOrNull(25)?.split(',')?.mapNotNull { it.toIntOrNull()?.takeIf { word -> word >= 0 } }.orEmpty().toSet()
    })
    private var wordsAddedId by mutableStateOf(saved.longAt(26))
    /** The day's answers before this review. */
    val earlier: HifzTally = saved?.getOrNull(12)?.let(HifzTally::decode) ?: earlier
    /** Every point answered in this review, in order. */
    var gradedIds by mutableStateOf(saved.idsAt(13))
        private set
    /** «إنهاء» with answers given: what was answered shows first, with «تابع الآن». */
    var stopping by mutableStateOf(saved?.getOrNull(14) == "1")
        private set
    /** The card whose «ضابطي» the reader asked to see before «أظهر», as a hint. */
    private var hintId by mutableStateOf(saved.longAt(15))
    /**
     * The cards a hint, the page's eraser or, in a list review, an earlier card helped before their answer was revealed.
     * One id in states saved before 16 November.
     */
    private var assistedIds by mutableStateOf(saved.idsAt(16).toSet())
    private var exposedVerses by mutableStateOf(saved?.getOrNull(17)?.let { saved.versesAt(17) } ?: exposedVerses)
    private var attemptId by mutableStateOf(saved.longAt(18))
    private var attemptVerse by mutableStateOf(saved.versesAt(19).firstOrNull())
    /** A passage's verses, any of which looked at helps the attempt; not saved: after a process death, [attemptVerse]. */
    private var attemptSpan: Set<QuranVerseReference> = emptySet()
    /** When each verse's answer was last seen, shown or heard, by the wall clock. */
    private var seenAt by mutableStateOf(saved?.getOrNull(20)?.let { decodeSeenVerses(it) } ?: seenVerses)
    /** Points no longer asked in this review: their verse was looked at in it, so they wait for the next reminder. */
    var deferredIds by mutableStateOf(saved.idsAt(21).toSet())
        private set
    /** Each answer given in this review, by its point, for the card come back to. */
    private var answers by mutableStateOf(saved.gradesAt(29))
    /** What each answer did, as said when it was given: the point changes once it is written. */
    private var outcomes by mutableStateOf(saved.textsAt(30))
    /** The cards whose first look of any kind decided R0, and among them those whose answer can count. */
    private var lookedIds by mutableStateOf(saved.idsAt(31).toSet())
    private var countedIds by mutableStateOf(saved.idsAt(32).toSet())
    /** Every verse shown or heard during this review: in a list review, a card among them is asked as helped. */
    private var shownHere by mutableStateOf(saved.versesAt(33))
    /** The point of [attemptId], once drawn; not saved. */
    private var attempt: HifzPoint? = null
    private var shownKey: Any? = null
    private var shownAt = 0L

    fun index(queue: List<HifzPoint>): Int = cardId?.let { id -> queue.indexOfFirst { it.id == id }.takeIf { it >= 0 } } ?: position
    fun point(queue: List<HifzPoint>): HifzPoint? = queue.getOrNull(index(queue))
    /** Its answer shown: by «أظهر» now, or answered earlier in this review. */
    fun revealed(point: HifzPoint?): Boolean = point != null && (revealedId == point.id || point.id in gradedIds)
    fun training(point: HifzPoint?): Boolean = point != null && trainingId == point.id
    /** Answered in this review: come back to, the card shows its answer, read-only (no undo). */
    fun answered(point: HifzPoint?): Boolean = point != null && point.id in gradedIds
    /** The answer given to [point] in this review; null before, or for a review saved before 16 November. */
    fun answer(point: HifzPoint?): HifzGrade? = point?.let { answers[it.id] }
    /** What its answer did, as said when it was given. */
    fun outcome(point: HifzPoint?): String? = point?.let { outcomes[it.id] }
    /** R0: its answer can count. Every card of a review of due points does; in a list review, as decided at its first look. */
    fun counted(point: HifzPoint?): Boolean = point != null && (!list || point.id in countedIds)
    /** Answered «نسيت أو أخطأت», now in its drill: a word it went wrong at this time may be added to it. */
    fun missed(point: HifzPoint?): Boolean = training(point) && missedId == point?.id
    fun wordsOpen(point: HifzPoint): Boolean = wordDraft?.first == point.id
    fun chosenWords(point: HifzPoint): Set<Int> = wordDraft?.takeIf { it.first == point.id }?.second.orEmpty()
    fun wordsAdded(point: HifzPoint): Boolean = wordsAddedId == point.id

    fun openWords(point: HifzPoint) {
        if (missed(point) && !wordsAdded(point) && !wordsOpen(point)) wordDraft = point.id to emptySet()
    }

    fun toggleWord(point: HifzPoint, word: Int) {
        if (!wordsOpen(point) || word < 0) return
        val chosen = chosenWords(point)
        wordDraft = point.id to if (word in chosen) chosen - word else chosen + word
    }

    fun cancelWords(point: HifzPoint) {
        if (wordsOpen(point)) wordDraft = null
    }

    fun addWords(point: HifzPoint, actions: HifzReviewActions) {
        val chosen = chosenWords(point)
        if (!missed(point) || wordsAdded(point) || chosen.isEmpty()) return
        actions.addWords(point, chosen)
        wordsAddedId = point.id
        wordDraft = null
    }

    private fun keepEditorsFor(id: Long?) {
        if (noteDraft?.first != id) noteDraft = null
        if (wordDraft?.first != id) wordDraft = null
        if (wordsAddedId != id) wordsAddedId = null
    }

    fun drilled(point: HifzPoint?): Boolean = point != null && drilledId == point.id
    /** Its drill was started and [audio] still plays or is paused: the strip is its control, in place of its button. */
    fun drillRunning(point: HifzPoint?, audio: HifzAudio?): Boolean = drilled(point) && audio != null && audio.stoppable
    fun hinted(point: HifzPoint?): Boolean = point != null && hintId == point.id
    fun assisted(point: HifzPoint?): Boolean = point != null && point.id in assistedIds
    val tally: HifzTally get() = HifzTally(held, hesitated, again, heldNow)
    val graded: Int get() = tally.graded
    /** The day's answers, this review's with those before it. */
    val day: HifzTally get() = earlier + round
    /** This review's answers. */
    val round: HifzTally get() = tally
    /** The review shows what was answered: its last card is done, or the reader stopped it. */
    fun atEnd(queue: List<HifzPoint>): Boolean = point(queue) == null || stopping

    /** The points still asked, [queue] without those that wait for the next reminder. */
    fun questions(queue: List<HifzPoint>): List<HifzPoint> = if (deferredIds.isEmpty()) queue else queue.filterNot { it.id in deferredIds }

    /**
     * The review's questions as the reader will meet them: [queue] (already [questions]) up to the card in view, then
     * those after it whose answer has not been seen since, nor will be with the card in view or one asked before them;
     * the others are deferred when the review reaches them. For «سؤال 2 من 3» and for «التالي» or «نتيجة المراجعة».
     */
    fun count(queue: List<HifzPoint>): Int = kept(queue).size

    /** The questions still unanswered, a card skipped before the one in view among them. */
    fun unanswered(queue: List<HifzPoint>): Int = kept(queue).count { it.id !in gradedIds }

    private fun kept(queue: List<HifzPoint>): List<HifzPoint> {
        // A list review asks every card it holds: none waits for a reminder.
        if (list) return queue
        val at = index(queue)
        // What the card in view and those kept after it show, as the review reaches each, revealed or not yet.
        val showing = listOfNotNull(queue.getOrNull(at)).toMutableList()
        // A card answered after the one in view, come back to with Back, stays counted.
        return queue.filterIndexed { i, point ->
            i <= at || answered(point) || (!spoiled(point) && showing.none { it.showsAnswerOf(point) }).also { if (it) showing += point }
        }
    }

    /**
     * Notes the card drawn: a second tap meant for the button that was there a moment ago never acts on what
     * replaced it; see [settled]. [audio], what plays: the drill's controls give way to its strip while it plays. A card
     * opened from its fold counts as drawn anew: its buttons come up where the page or the fold button was.
     */
    fun shown(point: HifzPoint?, audio: HifzAudio? = null) {
        beginAttempt(point)
        val key = listOf(point?.id, revealed(point), training(point), drilled(point), drillRunning(point, audio), stopping, folded)
        if (key != shownKey) {
            shownKey = key
            shownAt = clock()
        }
    }

    fun settled(): Boolean = clock() - shownAt >= 400L

    private fun beginAttempt(point: HifzPoint?) {
        if (point == null) return
        if (attemptId == point.id) {
            if (attempt?.id != point.id) { attempt = point; attemptSpan = point.span.toSet() }
            return
        }
        attemptId = point.id
        attempt = point
        attemptVerse = point.verse
        attemptSpan = point.span.toSet()
    }

    /**
     * R0, at the card's first look of any kind («أظهر», a hint, the eraser), before that look is written: in a list
     * review, whether its answer can count now, and whether an earlier card of it showed its answer, which makes it
     * helped. Decided once; a review of due points needs neither.
     */
    private fun firstLook(point: HifzPoint, actions: HifzReviewActions) {
        if (!list || point.id in lookedIds || point.id in gradedIds) return
        lookedIds = lookedIds + point.id
        if (actions.canCount(point)) countedIds = countedIds + point.id
        if (point.span.any { it in shownHere }) assistedIds = assistedIds + point.id
    }

    /** The card can be left without an answer: before «أظهر», a skip, or once answered. After «أظهر», it is answered first. */
    private fun canLeave(point: HifzPoint?): Boolean = point == null || !revealed(point) || answered(point)

    /** Back to the card before: the card in view is not waiting for its answer, after «أظهر». */
    fun canStepBack(queue: List<HifzPoint>): Boolean = !stopping && index(queue) > 0 && canLeave(point(queue))

    /** On to the next card or the end: before «أظهر» this skips the card, which Back can reach again. */
    fun canStepForward(queue: List<HifzPoint>): Boolean = !stopping && point(queue) != null && canLeave(point(queue))

    /**
     * The arrows, a swipe or the car's skip: [delta] 1 on, -1 back. An answered card is come back to read-only; one
     * skipped is asked as it was. Not after «أظهر» before an answer, nor over what was answered after «إنهاء».
     */
    fun step(queue: List<HifzPoint>, actions: HifzReviewActions, delta: Int) {
        if (inputBlocked || delta == 0) return
        if (if (delta > 0) !canStepForward(queue) else !canStepBack(queue)) return
        val index = index(queue)
        actions.leaveCard()
        trainingId = null
        unfold()
        if (delta > 0) moveTo(queue, index + 1) else moveBack(queue, index)
    }

    /** Going on with a list review left at its end, a card skipped there: the first card still unanswered. */
    fun reopen(queue: List<HifzPoint>) {
        if (inputBlocked || stopping || point(queue) != null || unanswered(queue) == 0) return
        unfold()
        moveTo(queue, 0, skipAnswered = true)
    }

    /**
     * Its answer was looked at a moment ago, so a recall now would be none: a fresh point whose wait from its verse last
     * seen is not over ([hifzWaitEnd]), a spaced check whose verse was seen today.
     */
    private fun spoiled(point: HifzPoint): Boolean =
        if (point.fresh > 0) point.seenAt(seenAt)?.let { wallClock() < hifzWaitEnd(it) } == true else point.span.any { it in exposedVerses }

    /**
     * The card at [from] in [queue], or the first after it still to ask; in a review of due points, those passed wait
     * for the next reminder. [skipAnswered], after an answer: the next card not answered yet.
     */
    private fun moveTo(queue: List<HifzPoint>, from: Int, skipAnswered: Boolean = false) {
        var at = from
        while (true) {
            val candidate = queue.getOrNull(at) ?: break
            if (candidate.id in deferredIds || (skipAnswered && answered(candidate))) { at++; continue }
            if (list || answered(candidate) || !spoiled(candidate)) break
            deferredIds = deferredIds + candidate.id
            at++
        }
        val next = queue.getOrNull(at)
        position = at - queue.take(at).count { it.id in deferredIds }
        cardId = next?.id
        keepEditorsFor(cardId)
        beginAttempt(next)
    }

    /** The card before [from], one now spoiled in a review of due points waiting for the next reminder. */
    private fun moveBack(queue: List<HifzPoint>, from: Int) {
        var at = from - 1
        while (at >= 0) {
            val candidate = queue[at]
            if (candidate.id in deferredIds) { at--; continue }
            if (list || answered(candidate) || !spoiled(candidate)) break
            deferredIds = deferredIds + candidate.id
            at--
        }
        val previous = queue.getOrNull(at) ?: return
        position = at - queue.take(at).count { it.id in deferredIds }
        cardId = previous.id
        keepEditorsFor(cardId)
        beginAttempt(previous)
    }

    /** Merge a restored day ledger before a new card starts, without rewriting an attempt already made. */
    fun seedExposed(verses: Set<QuranVerseReference>, seen: Map<QuranVerseReference, Long> = emptyMap()) {
        exposedVerses = exposedVerses + verses
        seenAt = mergeSeen(seenAt, seen)
    }

    /** New playback may have helped an attempt that was already open. */
    fun syncExposed(verses: Set<QuranVerseReference>, actions: HifzReviewActions, seen: Map<QuranVerseReference, Long> = emptyMap()) {
        seenAt = mergeSeen(seenAt, seen)
        noteExposed(verses - exposedVerses, actions)
    }

    /** A deleted notebook point leaves the review's lists. */
    fun forgetPoint(id: Long) {
        deferredIds = deferredIds - id
        if (noteDraft?.first == id) noteDraft = null
        if (wordDraft?.first == id) wordDraft = null
        if (wordsAddedId == id) wordsAddedId = null
    }

    /**
     * [test]: the card's own verses at its «أظهر». They are seen today, but their time is written only once the answer
     * is not a right one without help ([HifzLearning.exposeToday]); the review's own record of them keeps the time.
     */
    fun noteExposed(verses: Set<QuranVerseReference>, actions: HifzReviewActions, test: Boolean = false) {
        if (verses.isEmpty()) return
        // A passage's verses, any of them; restored after a process death, the verse it opens with.
        val attempted = attemptSpan.ifEmpty { setOfNotNull(attemptVerse) }
        val current = attemptId
        if (current != null && attempted.any { it in verses } && revealedId != current && current !in gradedIds) {
            // A first look: R0 decided before it is written.
            attempt?.takeIf { it.id == current }?.let { firstLook(it, actions) }
            assistedIds = assistedIds + current
        }
        shownHere = shownHere + verses
        val added = verses - exposedVerses
        exposedVerses = exposedVerses + verses
        // A time seen within a minute stays: the eraser's every move is no new write.
        val at = wallClock()
        val moved = verses.filter { verse -> seenAt[verse]?.let { it > at - 60_000L } != true }.toSet()
        if (moved.isNotEmpty()) seenAt = seenAt + moved.associateWith { at }
        if (added.isNotEmpty()) actions.exposed(added)
        if (moved.isNotEmpty() && !test) actions.seen(moved)
    }

    /** The fold button: the reader's own choice, which the pages turned after it leave as it is. */
    fun toggleFold() {
        folded = !folded
        foldedAway = false
    }

    /**
     * The reader turned from the verse's page to another: the card folds down to its title, for that page to be seen
     * whole, and opens again back on the verse's page ([pageBack]). A card the reader folded is left as it is, and so is
     * what was answered after «إنهاء», which waits for a choice.
     */
    fun pageAway() {
        if (folded || stopping) return
        folded = true
        foldedAway = true
    }

    /** Back on the verse's page: the card folded for the page turned to opens again. */
    fun pageBack() {
        if (foldedAway) unfold()
    }

    /**
     * Whether the card rests folded once the reader stands on a page: on the verse's page ([versePage]), as [pageBack]
     * leaves it, or on another one, as [pageAway] leaves it. A page swiped to rests from the start where it will stay.
     */
    fun foldedOn(versePage: Boolean): Boolean = if (versePage) folded && !foldedAway else folded || !stopping

    private fun unfold() {
        folded = false
        foldedAway = false
    }

    /** Another card without «التالي»: the one in view was deleted, and its audio stops with it. */
    fun follow(queue: List<HifzPoint>, actions: HifzReviewActions) {
        val index = index(queue)
        val point = queue.getOrNull(index)
        if (cardId != null && point?.id != cardId) actions.leaveCard()
        if (point?.id != cardId) unfold()
        if (point?.id == cardId) {
            // The card stays where it now is, for the one after it to take its place should it go.
            position = index
            beginAttempt(point)
        } else moveTo(queue, index)
    }

    fun reveal(queue: List<HifzPoint>, actions: HifzReviewActions, exposeAnswer: Boolean = true) {
        if (inputBlocked) return
        val point = point(queue) ?: return
        if (!settled() || revealed(point)) return
        // Before the look this is, which would put a due question off.
        firstLook(point, actions)
        actions.leaveCard()
        revealedId = point.id
        unfold()
        if (exposeAnswer) noteExposed(point.span.toSet(), actions, test = true)
    }

    fun showHint(point: HifzPoint, actions: HifzReviewActions? = null) {
        if (inputBlocked) return
        if (actions != null && !revealed(point)) firstLook(point, actions)
        hintId = point.id
        markAssisted(point)
        if (actions != null) noteExposed(point.span.toSet(), actions)
    }

    /** Called only when help actually exposes an answer before «أظهر», never for ordinary reveal. */
    fun markAssisted(point: HifzPoint, actions: HifzReviewActions? = null) {
        if (revealed(point)) return
        if (actions != null) firstLook(point, actions)
        assistedIds = assistedIds + point.id
    }

    /** «التالي» after the drill, or a right answer: on to the next card not answered yet. */
    fun next(queue: List<HifzPoint>, actions: HifzReviewActions) {
        if (inputBlocked) return
        val index = index(queue)
        actions.leaveCard()
        trainingId = null
        unfold()
        moveTo(queue, index + 1, skipAnswered = true)
    }

    /** [outcome]: what the answer does, as said when it is given; shown again when the card is come back to. */
    fun grade(
        queue: List<HifzPoint>, actions: HifzReviewActions, grade: HifzGrade,
        confirmed: Boolean = false, outcome: String = "", finishAfterGrade: Boolean = false,
    ) {
        val shown = point(queue) ?: return
        if ((!confirmed && (inputBlocked || !settled())) || !revealed(shown) || training(shown) || answered(shown)) return
        val answer = if (grade == HifzGrade.Held && assisted(shown)) HifzGrade.Hesitated else grade
        if (!actions.tryGrade(shown, answer, counted(shown), outcome)) return
        count(answer)
        // «ثبتت» this round only for an answer that counted.
        if (answer == HifzGrade.Held && counted(shown) && shown.holdsNext) heldNow++
        missedId = shown.id.takeIf { answer == HifzGrade.Again }
        gradedIds = gradedIds - shown.id + shown.id
        answers = answers + (shown.id to answer)
        outcomes = outcomes + (shown.id to outcome)
        if (answer != HifzGrade.Held && !finishAfterGrade) trainingId = shown.id else next(queue, actions)
    }

    fun drill(point: HifzPoint, actions: HifzReviewActions) {
        if (inputBlocked) return
        // A second tap on the grade lands here: it never starts the drill.
        if (!settled()) return
        drilledId = point.id
        actions.drill(point)
    }

    /**
     * «إنهاء», Back or a swipe: with nothing answered the review simply closes; otherwise what was answered shows
     * first, with «تابع الآن», and a second one leaves.
     */
    fun requestEnd(queue: List<HifzPoint>, actions: HifzReviewActions) {
        if (inputBlocked) return
        actions.leaveCard()
        if (atEnd(queue) || graded == 0) actions.dismiss() else {
            stopping = true
            unfold()
        }
    }

    /** «تابع الآن» after a stop: back to the card where the review stood. */
    fun resume() {
        if (inputBlocked) return
        stopping = false
    }

    private fun count(grade: HifzGrade) = when (grade) {
        HifzGrade.Held -> held++
        HifzGrade.Hesitated -> hesitated++
        HifzGrade.Again -> again++
    }

    companion object {
        val Saver: Saver<HifzReviewState, Any> = listSaver(
            save = { s ->
                listOf(
                    s.held, s.hesitated, s.again, s.heldNow, s.cardId, s.position, s.revealedId, s.trainingId, s.drilledId,
                    s.missedId, if (s.howItWorks) 1 else 0, if (s.folded) 1 else 0, s.earlier.encode(),
                    s.gradedIds.joinToString(","), if (s.stopping) 1 else 0, s.hintId, s.assistedIds.joinToString(","),
                    s.exposedVerses.encodeReviewVerses(), s.attemptId,
                    setOfNotNull(s.attemptVerse).encodeReviewVerses(),
                    encodeSeenVerses(s.seenAt.filterValues { it > s.wallClock() - HifzFreshGapMs }),
                    s.deferredIds.joinToString(","),
                    // Optional trailing fields keep states saved by earlier versions readable.
                    s.noteDraft?.first, s.noteDraft?.second, s.wordDraft?.first,
                    s.wordDraft?.second?.sorted()?.joinToString(","), s.wordsAddedId, if (s.foldedAway) 1 else 0,
                    if (s.list) 1 else 0, s.answers.entries.joinToString(",") { "${it.key}:${it.value.name}" },
                    s.outcomes.entries.joinToString(ReviewRowSeparator) { "${it.key}$ReviewFieldSeparator${it.value}" },
                    s.lookedIds.joinToString(","), s.countedIds.joinToString(","), s.shownHere.encodeReviewVerses(),
                ).map { it?.toString().orEmpty() }
            },
            restore = {
                HifzReviewState(
                    it, SystemClock::uptimeMillis, earlier = HifzTally(), exposedVerses = emptySet(), seenVerses = emptyMap(),
                    wallClock = System::currentTimeMillis, list = false,
                )
            },
        )
    }
}

/** The day's review in a sheet: where the page cannot show it, with TalkBack, or with the page on its side. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HifzReviewSheet(
    state: HifzReviewState,
    catalog: QuranCatalog,
    queue: List<HifzPoint>,
    /** The recitation playing now, shown above the buttons since the sheet hides the player; null for none. */
    audio: HifzAudio?,
    audioControls: HifzAudioControls,
    /** The points due now, this review's answered ones being due again only once their wait is over. */
    due: Set<Long>,
    /** Days until the next check of any point, for the end; null without points. */
    nextCheckIn: Long?,
    actions: HifzReviewActions,
    /** When a fresh point answered now is asked again: «اليوم بعد المغرب»; see [HifzReminder.freshAgainLabel]. */
    freshAgain: String = "في تذكير لاحق",
    /** The day's answers, a point counted once a day; null for this review's own sum. */
    day: HifzTally? = null,
    /** When the next fresh point is asked, «اليوم بعد المغرب», when it comes before any spaced check; null for none. */
    nextFresh: String? = null,
    /** «غدًا بعد الفجر»: tomorrow's first reminder; see [HifzReminder.dayFirstLabel]. */
    tomorrow: String = "غدًا",
    /** «غدًا بعد الفجر»: the first reminder of the next spaced check's day; null to say its day only. */
    nextCheckLabel: String? = null,
    /** When each fresh point of the review is asked next, as the reminders will ask it, by its id; see [HifzReminder.nextAsk]. */
    nextFor: Map<Long, String> = emptyMap(),
    /** Other unanswered verses stay covered, even among the earlier context. */
    protectedVerses: Set<QuranVerseReference> = emptySet(),
    sessionFeedback: @Composable () -> Unit = {},
) {
    val point = state.point(queue)
    state.shown(point, audio)
    val contentScroll = rememberScrollState()
    LaunchedEffect(point?.id, state.revealed(point), state.training(point)) { contentScroll.scrollTo(0) }
    // A swipe down with answers given stops on what was answered first, as «إنهاء» does. One lambda for the sheet's
    // life: a new one, at each answer or playback tick, would build a new sheet state and slide the sheet in again.
    val currentQueue by rememberUpdatedState(queue)
    val currentActions by rememberUpdatedState(actions)
    val confirm = remember(state) {
        { value: SheetValue ->
            if (value == SheetValue.Hidden && !state.atEnd(currentQueue) && state.graded > 0) {
                state.requestEnd(currentQueue, currentActions)
                false
            } else true
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = confirm)
    // Closed only once it is hidden: a Back the sheet refused shows what was answered, with «تابع الآن».
    AppModalBottomSheet(onDismissRequest = { if (!sheetState.isVisible) actions.dismiss() }, sheetState = sheetState, containerColor = AppBackground) {
        // Back, predictive or not, stops on what was answered first, without leaving the sheet shrunk.
        BackHandler(enabled = !state.atEnd(queue) && state.graded > 0) { state.requestEnd(queue, actions) }
        // A swipe goes to the next card or back, as the arrows do.
        val swipe = Modifier.hifzStepSwipe(canBack = state.canStepBack(queue), canNext = state.canStepForward(queue)) { delta ->
            if (state.settled()) state.step(queue, actions, delta)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 16.dp).then(swipe).testTag("hifz_review")) {
          Column(Modifier.fillMaxSize()) {
            HifzReviewTitle(state, queue, point, actions)
            sessionFeedback()
            if (point == null || state.stopping) {
                HifzReviewEnd(
                    // A short sheet (large text in landscape) keeps its room for the summary's buttons.
                    state, catalog, queue, due, nextCheckIn, actions,
                    Modifier.weight(1f).padding(vertical = if (this@BoxWithConstraints.maxHeight < 480.dp && largeText()) 8.dp else 32.dp), day, nextFresh,
                    freshAgain, tomorrow, nextCheckLabel, nextFor,
                )
                return@Column
            }
            val fixes = remember(catalog, point) { hifzFixes(catalog, point) }
            val revealed = fixes.isNotEmpty() && state.revealed(point)
            // With large text the answers would fill their window with no button in view: everything scrolls as one then.
            val split = !largeText()
            // Once the answer is shown, the answers, or the training, come first: they are what this step asks. The
            // correction follows, to read.
            if (revealed && split) Column(
                Modifier.heightIn(max = this@BoxWithConstraints.maxHeight * 0.55f).verticalScroll(rememberScrollState()).padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HifzReviewHeading(catalog, point, revealed = true, training = state.training(point))
                HifzReviewControls(
                    state, catalog, queue, point, audio, audioControls, actions, compact = false, freshAgain = freshAgain,
                    tomorrow = tomorrow, fixes = fixes, protectedVerses = protectedVerses,
                )
            }
            Column(Modifier.weight(1f).verticalScroll(contentScroll).padding(top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!revealed) HifzReviewHeading(catalog, point, revealed = false)
                if (fixes.isEmpty()) return@Column
                if (revealed && !split) {
                    HifzReviewHeading(catalog, point, revealed = true, training = state.training(point))
                    HifzReviewControls(
                        state, catalog, queue, point, audio, audioControls, actions, compact = false, freshAgain = freshAgain,
                        tomorrow = tomorrow, fixes = fixes, protectedVerses = protectedVerses,
                    )
                }
                if (!state.revealed(point)) {
                    val talkBack = rememberTouchExploration()
                    val previous = point.verse.takeIf { it.ayah > 1 }?.let { QuranVerseReference(it.surah, it.ayah - 1) }
                    val inText: @Composable () -> Unit = {
                        Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, AppBorder)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                // The question above names the verse before: its text needs no label of its own.
                                previous?.let { HifzReviewCueText(catalog, it) }
                                Text(
                                    when {
                                        point.passage -> "الآيات التي بعدها مغطاة."
                                        previous == null -> "أول آية في السورة مغطاة."
                                        else -> "الآية التي بعدها مغطاة."
                                    },
                                    fontSize = 12.sp, color = QuranHifzViolet,
                                )
                                HifzAnswerSlot()
                            }
                        }
                    }
                    // One representation of the question: the covered mushaf; text is solely the accessibility or
                    // missing-image fallback, never a duplicate below the image.
                    if (!talkBack) QuranVerseExcerpt(
                        catalog, point.verse, "${hifzPointAbout(catalog, point)} مغطاة في المصحف",
                        linesBefore = if (previous != null) 1 else 0, cover = true,
                        showPrevious = true, protectedVerses = protectedVerses, last = point.last, fallback = inText,
                    )
                    if (talkBack) inText()
                    HifzReviewHint(state, point, actions)
                } else {
                    // The words to mind are said above the answers; a look-alike keeps its comparison here.
                    HifzFixBody(catalog, fixes, exactWords = false, practice = false)
                    HifzReviewAnswerActions(state, point, actions)
                }
            }
            if (fixes.isNotEmpty() && !revealed) Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HifzReviewControls(
                    state, catalog, queue, point, audio, audioControls, actions, compact = false, freshAgain = freshAgain, tomorrow = tomorrow,
                    fixes = emptyList(), protectedVerses = protectedVerses,
                )
            }
          }
        }
    }
    if (state.howItWorks) HifzHowItWorksDialog { state.howItWorks = false }
}

/**
 * The day's review on the page itself: the reader opens each point's page, covers the verse asked and what follows it,
 * and this card floats over the foot of the page with the question and the answers. The cover erases under the
 * finger as in «مراجعة». The whole verse is recalled: the card only asks, and what went wrong is named once «أظهر» is
 * pressed.
 */
@Composable
internal fun HifzReviewCard(
    state: HifzReviewState,
    catalog: QuranCatalog,
    queue: List<HifzPoint>,
    audio: HifzAudio?,
    audioControls: HifzAudioControls,
    /** The points due now; see [HifzReviewSheet]. */
    due: Set<Long>,
    nextCheckIn: Long?,
    actions: HifzReviewActions,
    /** When a fresh point answered now is asked again: «اليوم بعد المغرب»; see [HifzReminder.freshAgainLabel]. */
    freshAgain: String = "في تذكير لاحق",
    /** The day's answers, a point counted once a day; null for this review's own sum. */
    day: HifzTally? = null,
    /** When the next fresh point is asked, when it comes before any spaced check; null for none. */
    nextFresh: String? = null,
    /** The tallest the card grows; correction and actions share one scroll surface. */
    maxHeight: Dp,
    /** The page cannot show the end of the verse before the one asked: the card shows it, under the question. */
    beforeHidden: Boolean,
    /**
     * The page in view is the verse's: its header names the surah, and its cover is what the card's violet square stands
     * for. Paged away, the question names its surah.
     */
    pointInView: Boolean,
    /** The page in view names the verse's surah in its header: not in rows (large text), which draw no header. */
    pageNamesSurah: Boolean = pointInView,
    /** The page's gestures are told once, until closed. */
    eraserHint: Boolean,
    onEraserHintClosed: () -> Unit,
    modifier: Modifier = Modifier,
    /** «غدًا بعد الفجر»: tomorrow's first reminder; see [HifzReminder.dayFirstLabel]. */
    tomorrow: String = "غدًا",
    /** «غدًا بعد الفجر»: the first reminder of the next spaced check's day; null to say its day only. */
    nextCheckLabel: String? = null,
    /** When each fresh point of the review is asked next, as the reminders will ask it, by its id; see [HifzReminder.nextAsk]. */
    nextFor: Map<Long, String> = emptyMap(),
    /** Other unanswered verses stay covered, even among the earlier context. */
    protectedVerses: Set<QuranVerseReference> = emptySet(),
    sessionFeedback: @Composable () -> Unit = {},
) {
    val point = state.point(queue)
    state.shown(point, audio)
    val contentScroll = rememberScrollState()
    LaunchedEffect(point?.id, state.revealed(point), state.training(point)) { contentScroll.scrollTo(0) }
    var deleting by remember { mutableStateOf<HifzPoint?>(null) }
    val gradeDetails = rememberSaveable(point?.id) { mutableStateOf(false) }
    // It scrolls its own middle, between the question and its buttons.
    QuranFloatingCard(modifier.widthIn(max = 560.dp).testTag("hifz_review_card"), scrolls = false) {
        Column(Modifier.heightIn(max = maxHeight).padding(start = 14.dp, end = 4.dp, bottom = 10.dp)) {
            // Quiet over the question, which is what the card asks.
            HifzReviewTitle(state, queue, point, actions, fontSize = 13.sp, color = TextMuted, weight = FontWeight.Medium) {
                HifzReviewCardMenu(state, queue, point, actions, onDelete = { deleting = it }, onGradeDetails = { gradeDetails.value = true })
                IconButton(onClick = state::toggleFold, modifier = Modifier.testTag("hifz_review_fold")) {
                    Icon(
                        painterResource(if (state.folded) R.drawable.ic_expand_less else R.drawable.ic_expand_more),
                        if (state.folded) "عرض بطاقة المراجعة" else "طيّ البطاقة لرؤية الصفحة", Modifier.size(22.dp), tint = AppStrongAccent,
                    )
                }
            }
            Column(Modifier.padding(end = 10.dp)) { sessionFeedback() }
            HifzCardFold(state.folded) {
            if (point == null || state.stopping) {
                HifzReviewEnd(
                    state, catalog, queue, due, nextCheckIn, actions, Modifier.padding(end = 10.dp, top = 4.dp, bottom = 6.dp), day, nextFresh,
                    freshAgain, tomorrow, nextCheckLabel, nextFor,
                )
                return@HifzCardFold
            }
            val fixes = remember(catalog, point) { hifzFixes(catalog, point) }
            val revealed = fixes.isNotEmpty() && state.revealed(point)
            // The question, or once its answer is shown the verse and its slips, then the answers or the training first
            // in what scrolls, before anything to read: they are what this step asks, in view as the card opens on them,
            // and never squeezed out of a card that has reached its height.
            Column(Modifier.padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HifzReviewHeading(catalog, point, onPage = pointInView, surahShown = pageNamesSurah, revealed = revealed, training = state.training(point))
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(contentScroll).padding(end = 10.dp, top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (fixes.isEmpty()) return@Column
                if (!state.revealed(point)) {
                    // What the reader goes on from, when the page cannot show it: the question above names it already.
                    if (beforeHidden && point.verse.ayah > 1) {
                        val previous = QuranVerseReference(point.verse.surah, point.verse.ayah - 1)
                        QuranVerseExcerpt(
                            catalog, previous, "الآية السابقة، ${hifzVerseAbout(catalog, previous)}",
                            mark = QuranExcerptMark.None, showPrevious = true, protectedVerses = protectedVerses,
                            fallback = { HifzReviewCueText(catalog, previous, fontSize = 18.sp) },
                        )
                    }
                    HifzReviewHint(state, point, actions)
                    if (eraserHint) Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(AdhkarTintedSurface).padding(start = 10.dp).testTag("hifz_review_eraser_hint"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("المس الغطاء لتكشف كلمة، ومرّر إصبعك عليه ببطء لتكشف أكثر، أو بسرعة لتقلب الصفحة.", Modifier.weight(1f).padding(vertical = 6.dp), fontSize = 12.sp, color = AppStrongAccent)
                        IconButton(onClick = onEraserHintClosed, modifier = Modifier.size(36.dp)) {
                            Icon(painterResource(R.drawable.ic_adhkar_close), "إخفاء الإرشاد", Modifier.size(14.dp), tint = AppStrongAccent)
                        }
                    }
                } else {
                    HifzReviewControls(
                        state, catalog, queue, point, audio, audioControls, actions, compact = true, freshAgain = freshAgain,
                        tomorrow = tomorrow, fixes = fixes, protectedVerses = protectedVerses, menuGradeDetails = gradeDetails,
                    )
                    // The verse is on the page now; the card adds only what the page cannot show: where a look-alike
                    // parts from it, the words to mind. A look-alike's page opens on demand. Not in the drill: read at
                    // the answer a moment ago, it would hold the card over the page the drill is followed on.
                    if (!state.training(point)) HifzFixBody(
                        catalog, fixes, ownOnPage = false, otherFolded = true, exactWords = false, practice = false,
                    )
                    HifzReviewAnswerActions(state, point, actions)
                }
            }
            // «أظهر» stays in reach under the question, however long.
            if (fixes.isNotEmpty() && !revealed) Column(Modifier.padding(end = 10.dp, top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HifzReviewControls(
                    state, catalog, queue, point, audio, audioControls, actions, compact = true, freshAgain = freshAgain, tomorrow = tomorrow,
                    fixes = emptyList(), protectedVerses = protectedVerses,
                )
            }
            }
        }
    }
    deleting?.let { shown ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("حذف هذا الموضع؟") },
            text = { Text("تُحذف ${hifzPointAbout(catalog, shown)} من دفتر المراجعة، فلا نسألك عنها بعد الآن.") },
            confirmButton = {
                TextButton(onClick = { deleting = null; actions.delete(shown) }, modifier = Modifier.testTag("hifz_review_delete_confirm")) {
                    Text("احذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("إلغاء") } },
        )
    }
    if (point != null && state.training(point) && !state.stopping) HifzReviewNoteDialog(state, point, actions)
    if (state.howItWorks) HifzHowItWorksDialog { state.howItWorks = false }
}

/** A question opened at its cover. The same compact actions fit the page card and the large-text sheet. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun HifzMushafQuestion(
    state: HifzReviewState,
    catalog: QuranCatalog,
    queue: List<HifzPoint>,
    actions: HifzReviewActions,
    onPage: Boolean,
    surahShown: Boolean,
    beforeHidden: Boolean,
    protectedVerses: Set<QuranVerseReference>,
    moreDue: Boolean,
    canAct: Boolean,
    freshAgain: String,
    tomorrow: String,
    maxHeight: Dp,
    sessionFeedback: @Composable () -> Unit,
) {
    val point = state.point(queue)
    state.shown(point)
    val revealed = state.revealed(point)
    val content: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sessionFeedback()
            if (point == null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.graded > 0) Icon(painterResource(R.drawable.ic_adhkar_check), null, Modifier.size(18.dp), tint = AppStrongAccent)
                    Text(if (state.graded > 0) "تمّت مراجعة الموضع" else "لا سؤال مستحقّ الآن", color = AppStrongAccent, fontWeight = FontWeight.SemiBold)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(
                        onClick = actions::dismiss, enabled = canAct,
                        colors = ButtonDefaults.buttonColors(containerColor = AppStrongAccent),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("hifz_mushaf_return"),
                    ) { Text("العودة إلى المصحف", textAlign = TextAlign.Center) }
                    if (moreDue) OutlinedButton(
                        onClick = actions::more, enabled = canAct,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("hifz_mushaf_continue"),
                    ) { Text("متابعة المراجعة", textAlign = TextAlign.Center) }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (surahShown) hifzQuestion(catalog, point) else hifzQuestionAbout(catalog, point),
                        Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent,
                    )
                    IconButton(onClick = actions::dismiss, enabled = canAct, modifier = Modifier.testTag("hifz_mushaf_close")) {
                        Icon(painterResource(R.drawable.ic_adhkar_close), "العودة إلى المصحف", Modifier.size(16.dp), tint = AppStrongAccent)
                    }
                }
                if (!revealed) {
                    val previous = point.verse.takeIf { it.ayah > 1 }?.let { it.copy(ayah = it.ayah - 1) }
                    if (beforeHidden && previous != null && previous !in protectedVerses) {
                        QuranVerseExcerpt(
                            catalog, previous, "الآية السابقة، ${hifzVerseAbout(catalog, previous)}",
                            mark = QuranExcerptMark.None, showPrevious = true, protectedVerses = protectedVerses,
                            fallback = { HifzReviewCueText(catalog, previous, fontSize = 18.sp) },
                        )
                    }
                    Button(
                        onClick = { state.reveal(queue, actions) }, enabled = canAct,
                        colors = ButtonDefaults.buttonColors(containerColor = AppStrongAccent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("hifz_reveal"),
                    ) { Text("أظهر") }
                } else {
                    val fixes = remember(catalog, point) { hifzFixes(catalog, point) }
                    if (!onPage) QuranVerseExcerpt(
                        catalog, point.verse, hifzPointAbout(catalog, point), last = point.last, protectedVerses = protectedVerses,
                    )
                    fixes.filter { it.mistake.kind != HifzKind.Word || it.mistake.slipWords.isNotEmpty() }
                        .forEach { HifzAnswerLine(it) }
                    val assisted = state.assisted(point)
                    if (assisted) Text("كشفت جزءًا من الآية.", fontSize = 13.sp, color = TextMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (grade in HifzGrade.entries) {
                            if (assisted && grade == HifzGrade.Held) continue
                            val label = when (grade) {
                                HifzGrade.Held -> "دون مساعدة"
                                HifzGrade.Hesitated -> if (assisted) "بمساعدة" else "بتردّد"
                                HifzGrade.Again -> "نسيت أو أخطأت"
                            }
                            OutlinedButton(
                                onClick = {
                                    val outcome = hifzAnswerOutcome(point, grade, state.counted(point), freshAgain, tomorrow)
                                    state.grade(queue, actions, grade, outcome = outcome.text(withBack = true, short = false))
                                },
                                enabled = canAct, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("hifz_grade_${grade.name.lowercase()}"),
                            ) { Text(label, textAlign = TextAlign.Center) }
                        }
                    }
                }
            }
        }
    }
    if (onPage) {
        QuranFloatingCard(
            Modifier.widthIn(max = 560.dp).heightIn(max = maxHeight).testTag("hifz_mushaf_question"),
            scrollKey = point?.id to revealed, content = content,
        )
    } else {
        val canDismiss by rememberUpdatedState(canAct)
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true) { it != SheetValue.Hidden || canDismiss }
        AppModalBottomSheet(onDismissRequest = actions::dismiss, sheetState = sheetState, containerColor = AppBackground) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).testTag("hifz_mushaf_question"), content = content)
        }
    }
}

@Composable
private fun HifzReviewCardMenu(
    state: HifzReviewState, queue: List<HifzPoint>, point: HifzPoint?, actions: HifzReviewActions,
    onDelete: (HifzPoint) -> Unit, onGradeDetails: () -> Unit,
) {
    val current = point?.takeUnless { state.stopping }
    val back = state.canStepBack(queue)
    if (current == null && !back) return
    var open by remember(current?.id, state.folded) { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("hifz_review_menu")) {
            Icon(painterResource(R.drawable.ic_quran_more_vert), "خيارات المراجعة", Modifier.size(20.dp), tint = TextMuted)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            @Composable fun item(label: String, tag: String, onClick: () -> Unit) {
                DropdownMenuItem(text = { Text(label) }, modifier = Modifier.testTag(tag), onClick = { open = false; onClick() })
            }
            if (current != null && state.training(current)) item(
                if (current.key.isBlank()) "أضف ملاحظة" else "عدّل ملاحظتك", "hifz_review_note_edit",
            ) { if (state.settled()) state.noteDraft = current.id to current.key }
            if (current != null && state.revealed(current) && !state.answered(current) && !state.folded) {
                item("شرح خيارات الإجابة", "hifz_review_grade_details", onGradeDetails)
            }
            if (back) item("الموضع السابق", "hifz_review_previous") { if (state.settled()) state.step(queue, actions, -1) }
            if (state.count(queue) > 1 && state.canStepForward(queue)) {
                item("الموضع التالي", "hifz_review_next_card") { if (state.settled()) state.step(queue, actions, 1) }
            }
            if (current != null) {
                item("إنهاء المراجعة", "hifz_review_end") { state.requestEnd(queue, actions) }
                item("حذف الموضع", "hifz_review_delete") { onDelete(current) }
            }
        }
    }
}

/**
 * A card on the page under its title: [folded], it slides down into its title, and opens again sliding up, at the pace
 * the page moves for it (QuranCardMillis), never at once. What it shows takes the height left under the title.
 */
@Composable
internal fun ColumnScope.HifzCardFold(folded: Boolean, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(
        visible = !folded,
        modifier = Modifier.weight(1f, fill = false),
        enter = expandVertically(tween(QuranCardMillis, easing = FastOutSlowInEasing), expandFrom = Alignment.Top) +
            fadeIn(tween(QuranCardMillis)),
        exit = shrinkVertically(tween(QuranCardMillis, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top) +
            fadeOut(tween(QuranCardMillis)),
        label = "hifzCardFold",
    ) { Column(content = content) }
}

/** A full preceding verse anchors recall even when a scan is missing or TalkBack uses text. */
@Composable
internal fun HifzReviewCueText(catalog: QuranCatalog, verse: QuranVerseReference, fontSize: TextUnit = 19.sp) {
    val words = remember(catalog, verse) { catalog.verse(verse)?.let(::hifzWords) } ?: return
    val onExposure by rememberUpdatedState(LocalQuranExposure.current)
    var visible by remember(verse) { mutableStateOf(false) }
    LaunchedEffect(verse, visible) { if (visible) onExposure(setOf(verse)) }
    HifzVerseText(words, fontSize = fontSize, modifier = Modifier.onGloballyPositioned { coordinates ->
        val bounds = coordinates.boundsInWindow()
        visible = bounds.width > 0f && bounds.height > 0f
    })
}


/**
 * «سؤال 3 من 5», one title for the whole question, its answer and its drill: the step is said by what the card asks
 * under it. On one line, beside «إنهاء».
 */
@Composable
private fun HifzReviewTitle(
    state: HifzReviewState,
    queue: List<HifzPoint>,
    point: HifzPoint?,
    actions: HifzReviewActions,
    fontSize: TextUnit = 18.sp,
    color: Color = AppStrongAccent,
    weight: FontWeight = FontWeight.SemiBold,
    cardActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val atEnd = state.atEnd(queue)
    Column(Modifier.fillMaxWidth()) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // «سؤال 2 من 5»; a review of one question is not numbered.
        val count = state.count(queue)
        Text(
            when {
                atEnd -> "المراجعة"
                point == null || count < 2 -> "سؤال"
                else -> "سؤال ${state.index(queue) + 1} من $count"
            },
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            fontSize = fontSize, fontWeight = weight, color = color, maxLines = 2,
        )
        if (cardActions != null) {
            cardActions()
            return@Row
        }
        // Back to a card answered, read-only, or skipped; on past a card not shown yet. Not after «أظهر» before an answer.
        if (count > 1 && !state.stopping) {
            IconButton(
                onClick = { if (state.settled()) state.step(queue, actions, -1) }, enabled = state.canStepBack(queue),
                modifier = Modifier.testTag("hifz_review_previous"),
            ) { Icon(painterResource(R.drawable.ic_adhkar_back), "الموضع السابق", Modifier.size(18.dp), tint = AppStrongAccent) }
            IconButton(
                onClick = { if (state.settled()) state.step(queue, actions, 1) }, enabled = state.canStepForward(queue),
                modifier = Modifier.testTag("hifz_review_next_card"),
            ) { Icon(painterResource(R.drawable.ic_adhkar_next), "الموضع التالي", Modifier.size(18.dp), tint = AppStrongAccent) }
        }
        if (!atEnd) TextButton(
            onClick = { state.requestEnd(queue, actions) }, contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier.testTag("hifz_review_end"),
        ) { Text("إنهاء") }
      }
    }
}

/**
 * Before «أظهر», the question and nothing else: «ماذا بعد الآية 39؟», its surah named only where nothing names it: off
 * the page, or on it in rows, which draw no header ([surahShown]: the page's header names it). On the page ([onPage])
 * the verse is covered in the points' colour, which the square after the text stands for. A name of the verse asked
 * above it would give the answer to its own question, and a state such as «يحتاج عناية» would say where to take care,
 * which no one says in prayer. Once the answer is shown ([revealed]): the verse and what went wrong in it, which the
 * answers below already weigh; in the drill after it ([training]), the verse alone, what went wrong having been read.
 * The text starts on the edge every line of the card shares.
 */
@Composable
internal fun HifzReviewHeading(
    catalog: QuranCatalog, point: HifzPoint, onPage: Boolean = false, surahShown: Boolean = onPage, revealed: Boolean,
    training: Boolean = false,
) {
    Column {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onPage && revealed) {
            QuranHifzSquare(12.dp)
            Spacer(Modifier.width(8.dp))
        }
        if (revealed) Text(
            if (training) hifzPointName(catalog, point) else hifzPointTitle(catalog, point), Modifier.weight(1f, fill = false),
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent,
            style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
        ) else Text(
            if (surahShown) hifzQuestion(catalog, point) else hifzQuestionAbout(catalog, point),
            Modifier.weight(1f, fill = false), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextDark,
        )
        if (onPage && !revealed) {
            Spacer(Modifier.width(8.dp))
            QuranHifzSquare(12.dp)
        }
    }
    // A forgotten passage: how much to recite, never its words (owner, 12 November).
    if (!revealed) hifzPassageLength(point)?.let {
        Text(it, fontSize = 13.sp, color = TextMuted, modifier = Modifier.testTag("hifz_review_passage_length"))
    }
    }
}

/**
 * Before «أظهر», the reader's note waits behind «استعن بملاحظتك»: shown first it would be a hint, and «دون مساعدة» would
 * then mean «with my note».
 */
@Composable
private fun HifzReviewHint(state: HifzReviewState, point: HifzPoint, actions: HifzReviewActions) {
    if (point.key.isBlank()) return
    if (state.hinted(point)) Text("ملاحظتك: ${point.key}", fontSize = 13.sp, color = QuranHifzViolet)
    // On the edge the question starts on.
    else TextButton(onClick = { state.showHint(point, actions) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.testTag("hifz_review_hint")) {
        Text("استعن بملاحظتك", fontSize = 13.sp, color = QuranHifzViolet)
    }
}

/**
 * After «أظهر»: the right wording heard, in a quiet line under the answers. Not in the drill, whose «استمع وكرّر» plays
 * the right wording already. The correction is the notebook's: opened here, it would show the verses of questions still
 * to come in this review.
 */
@Composable
private fun HifzReviewAnswerActions(state: HifzReviewState, point: HifzPoint, actions: HifzReviewActions) {
    // A second tap on «أظهر», which was where this line now is, waits for the card to settle.
    if (!state.training(point)) TextButton(onClick = { if (state.settled()) actions.listen(point) }, modifier = Modifier.testTag("hifz_review_listen")) {
        Text("استمع للصواب", maxLines = 1)
    }
}

/**
 * The reader's note, «ملاحظتك», under the answer once it is shown; on the drill, after a slip, the moment to write one:
 * «أضف ملاحظة» or «عدّل ملاحظتك», in a dialog over the card.
 */
@Composable
private fun HifzReviewNote(state: HifzReviewState, point: HifzPoint, actions: HifzReviewActions, editable: Boolean) {
    // At the answer, the note as written; on the drill, which no longer shows that answer, the way to write or change
    // it, the dialog opening on it.
    if (!editable) {
        if (point.key.isNotBlank()) Text(withQuranQuotes("ملاحظتك: ${point.key}"), fontSize = 13.sp, color = QuranHifzViolet, modifier = Modifier.testTag("hifz_review_note"))
        return
    }
    // A second tap on the answer that led here waits for the card to settle, as the drill's own buttons do.
    TextButton(
        onClick = { if (state.settled()) state.noteDraft = point.id to point.key },
        contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.testTag("hifz_review_note_edit"),
    ) { Text(if (point.key.isBlank()) "أضف ملاحظة" else "عدّل ملاحظتك", fontSize = 13.sp) }
    HifzReviewNoteDialog(state, point, actions)
}

@Composable
private fun HifzReviewNoteDialog(state: HifzReviewState, point: HifzPoint, actions: HifzReviewActions) {
    val draft = state.noteDraft?.takeIf { it.first == point.id } ?: return
    AlertDialog(
        onDismissRequest = { state.noteDraft = null },
        title = { Text("ملاحظتك") },
        text = {
            OutlinedTextField(
                value = draft.second, onValueChange = { state.noteDraft = point.id to it },
                modifier = Modifier.fillMaxWidth().testTag("hifz_review_note_field"),
                placeholder = { Text(hifzKeyPlaceholder(point)) }, shape = RoundedCornerShape(12.dp),
            )
        },
        confirmButton = { TextButton(onClick = { state.noteDraft = null; actions.note(point, draft.second) }) { Text("احفظ") } },
        dismissButton = { TextButton(onClick = { state.noteDraft = null }) { Text("إلغاء") } },
    )
}

/**
 * The right wording to mind, before the answers, one line for each mistake of the verse: the words that were missed,
 * the ending, where the verse parts from its look-alike, in the mushaf's script, the words to mind marked. The evidence
 * is read before the verdict is given.
 */
@Composable
internal fun HifzAnswerLine(fix: HifzFix) {
    val words = fix.words
    val shown = fix.wordingWords.filter { it in 0 until words.size }
    if (shown.isEmpty()) return
    val label = when (fix.mistake.kind) {
        HifzKind.Word -> "الصواب"
        HifzKind.Ending -> "خاتمتها"
        HifzKind.Similar -> fix.wordingLabel
        HifzKind.Skip, HifzKind.Start, HifzKind.Passage -> "أولها"
    }
    val emphasisColor = AppAccent
    val text = remember(fix, emphasisColor) {
        buildAnnotatedString {
            if (shown.first() > 0) append("… ")
            shown.forEachIndexed { n, i ->
                if (n > 0) append(if (i > shown[n - 1] + 1) " … " else " ")
                if (i in fix.stressed) withStyle(SpanStyle(color = emphasisColor, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline)) {
                    append(words.printed[i])
                } else append(words.printed[i])
            }
            if (fix.mistake.kind != HifzKind.Ending && shown.last() < words.size - 1) append(" …")
        }
    }
    // On the verse's first baseline: the mushaf font is far taller than the label's, and centred they would not line up.
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White).padding(horizontal = 10.dp, vertical = 2.dp)
            .testTag("hifz_answer_line"),
    ) {
        Text(withQuranQuotes("$label:"), Modifier.alignByBaseline(), fontSize = 12.sp, color = TextMuted)
        Spacer(Modifier.width(8.dp))
        Text(text, Modifier.weight(1f).alignByBaseline(), fontFamily = QuranMushafFont, fontSize = 20.sp, lineHeight = 34.sp, color = TextDark)
    }
}

/**
 * Under the card: what plays, then «أظهر», the answers, or the drill of a verse that still needs it. [compact], on the
 * page: the three answers side by side, so the verse above keeps its room.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.HifzReviewControls(
    state: HifzReviewState,
    catalog: QuranCatalog,
    queue: List<HifzPoint>,
    point: HifzPoint,
    audio: HifzAudio?,
    audioControls: HifzAudioControls,
    actions: HifzReviewActions,
    compact: Boolean,
    freshAgain: String,
    /** «غدًا بعد الفجر»: the first reminder of tomorrow, where a spaced check or a once-a-day question comes. */
    tomorrow: String,
    /** The right wording of each mistake, shown once the answer is, before the answers: what to judge by. */
    fixes: List<HifzFix>,
    /** The verses of questions still waiting: the cue never plays one. */
    protectedVerses: Set<QuranVerseReference> = emptySet(),
    menuGradeDetails: MutableState<Boolean>? = null,
) {
    // A drill recited to its end has no strip: its replay and «التالي» below say it is over.
    if (audio != null) HifzAudioStrip(audio, audioControls, reviewDrill = compact && state.drillRunning(point, audio))
    when {
        // The two side by side as tall as each other, the label of the first on two lines with large text.
        !state.revealed(point) -> Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The verse the question names, which is all it plays: «استمع إلى الآية 39»; never a verse whose own question
            // waits, a card skipped or still to come.
            if (point.verse.ayah > 1 && QuranVerseReference(point.verse.surah, point.verse.ayah - 1) !in protectedVerses) OutlinedButton(
                onClick = { if (state.settled()) actions.listenBefore(point) },
                // The label takes the lines it needs, with large text or on a narrow phone, never cut short: «أظهر» grows
                // with it.
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), shape = wordsSafeShape(ButtonDefaults.outlinedShape),
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("hifz_review_cue"),
            ) { Text("استمع إلى ${quranAyah(point.verse.ayah - 1)}", textAlign = TextAlign.Center) }
            Button(
                onClick = { state.reveal(queue, actions) },
                colors = ButtonDefaults.buttonColors(containerColor = AppAccent), shape = wordsSafeShape(ButtonDefaults.shape),
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("hifz_reveal"),
            ) { Text("أظهر") }
        }
        state.training(point) -> {
            // The drill is the step this card asks, filled until it was played. While it plays, the strip above is its
            // control and says what to do; once it is over, the way on is. When the verse comes back was said by the
            // answer just given, and the end of the review says it again.
            val drilled = state.drilled(point)
            val running = state.drillRunning(point, audio)
            if (!running) {
                val label = if (drilled) "استمع وكرّر مرة أخرى" else "استمع وكرّر"
                val drillModifier = Modifier.fillMaxWidth().testTag("hifz_review_drill")
                if (!drilled) Button(
                    onClick = { state.drill(point, actions) }, colors = ButtonDefaults.buttonColors(containerColor = AppAccent), modifier = drillModifier,
                ) { Text(label) }
                else OutlinedButton(onClick = { state.drill(point, actions) }, modifier = drillModifier) { Text(label) }
            }
            // «انتهيت» at the last question: it leads to what was answered, which ends the review.
            val nextLabel = when {
                state.index(queue) + 1 >= state.count(queue) -> "انتهيت"
                compact -> "السؤال التالي"
                else -> "التالي"
            }
            val nextModifier = Modifier.fillMaxWidth().testTag("hifz_review_next")
            if (drilled && (!running || compact)) Button(
                onClick = { if (state.settled()) state.next(queue, actions) },
                colors = ButtonDefaults.buttonColors(containerColor = AppAccent), modifier = nextModifier,
            ) { Text(nextLabel) }
            else OutlinedButton(onClick = { if (state.settled()) state.next(queue, actions) }, modifier = nextModifier) { Text(nextLabel) }
            // The word it went wrong at this time, after «نسيت أو أخطأت», and the note: side by side, one row.
            val missed = state.missed(point)
            val wordsOpen = state.wordsOpen(point)
            val wordsAdded = state.wordsAdded(point)
            val offerWords = missed && !wordsOpen && !point.passage && !wordsAdded
            if (!compact || wordsAdded || offerWords) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (missed && wordsAdded) Text(
                    "أضفناها.", Modifier.align(Alignment.CenterVertically).testTag("hifz_review_words_added"),
                    fontSize = 12.sp, color = QuranHifzViolet,
                ) else if (offerWords) TextButton(
                    onClick = { state.openWords(point) }, contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.testTag("hifz_review_new_words"),
                ) { Text("أخطأت في كلمة أخرى؟", fontSize = 13.sp) }
                if (!compact) HifzReviewNote(state, point, actions, editable = true)
            }
            if (missed && wordsOpen && !wordsAdded) HifzReviewWordPicker(
                catalog, point, chosen = state.chosenWords(point), onChoose = { state.toggleWord(point, it) },
                onAdd = { state.addWords(point, actions) }, onCancel = { state.cancelWords(point) },
            )
        }
        // Answered earlier in this review, come back to: the answer given and what it did, read-only.
        state.answered(point) -> {
            fixes.forEach { HifzAnswerLine(it) }
            HifzReviewNote(state, point, actions, editable = false)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("hifz_review_answered")) {
                state.answer(point)?.let {
                    Text(hifzAnsweredLabel(it), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
                }
                state.outcome(point)?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 12.sp, color = TextMuted) }
            }
        }
        else -> {
            fixes.forEach { HifzAnswerLine(it) }
            HifzReviewNote(state, point, actions, editable = false)
            val assisted = state.assisted(point)
            val grades = if (assisted) listOf(HifzGrade.Hesitated, HifzGrade.Again) else HifzGrade.entries.toList()
            // An answer whose question could not count names the next review, unchanged (R0).
            val outcomes = grades.associateWith { hifzAnswerOutcome(point, it, state.counted(point), freshAgain, tomorrow) }
            HifzGradeChoices(
                point.id, outcomes, assisted, compact,
                notice = if (!assisted) null else if (state.hinted(point)) "استعنت بملاحظتك قبل أن تكشفها." else "رأيت منها شيئًا قبل أن تكشفها.",
                onHowItWorks = { state.howItWorks = true },
                menuDetails = menuGradeDetails,
            ) { grade ->
                state.grade(queue, actions, grade, outcome = outcomes.getValue(grade).text(withBack = true, short = false))
            }
        }
    }
}

/**
 * «أخطأت في كلمة أخرى؟», after «نسيت أو أخطأت»: the words the verse went wrong at this time, its answer in view, added to
 * what it has; uncounted, the answer having counted. The next correction marks them with the others. What is chosen
 * goes with the picker when it closes.
 */
@Composable
internal fun HifzReviewWordPicker(catalog: QuranCatalog, point: HifzPoint, onAdd: (Set<Int>) -> Unit, onAdded: () -> Unit, onCancel: () -> Unit) {
    var chosen by rememberSaveable(point.id) { mutableStateOf(emptyList<Int>()) }
    HifzReviewWordPicker(
        catalog, point, chosen.toSet(), onChoose = { i -> chosen = if (i in chosen) chosen - i else chosen + i },
        onAdd = { onAdd(chosen.toSet()); onAdded() }, onCancel = onCancel,
    )
}

/** The caller owns this editor so changing the review layout does not discard a selection. */
@Composable
internal fun HifzReviewWordPicker(
    catalog: QuranCatalog,
    point: HifzPoint,
    chosen: Set<Int>,
    onChoose: (Int) -> Unit,
    onAdd: () -> Unit,
    onCancel: () -> Unit,
) {
    val words = remember(catalog, point.verse) { catalog.verse(point.verse)?.let { hifzWords(it) } } ?: return
    Text("أي كلمة؟", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
    HifzWordPicker(words, chosen, suggested = null, multi = true, onSelect = onChoose)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(
            onClick = onAdd, enabled = chosen.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = AppAccent), modifier = Modifier.testTag("hifz_review_words_add"),
        ) { Text("أضفها") }
        TextButton(onClick = onCancel) { Text("إلغاء") }
    }
}

/**
 * Where an answered point stands now, for the end of the review, in sentences: «الملك · الآية 2: بقي أن تتذكّرها مرتين،
 * ونسألك عنها غدًا الساعة 15:35.», the step its last right answer of the daily questions reached, «الملك · الآية 3:
 * تذكّرتها 3 مرات دون مساعدة. نسألك عنها غدًا بعد الفجر، ثم تتباعد مواعيد مراجعتها.», or its next spaced check. That
 * check says why it comes when it does: a right answer puts it further off, with what is left before «ثبتت» in the
 * notebook's words, «… تثبت إن تذكّرتها في 3 أسئلة أخرى، أولها بعد 3 أيام.»; a hesitation brings it closer,
 * «… تذكّرتها بتردّد أو بمساعدة، فنسألك عنها بعد يومين.». [next]: the time it names, to say it once when the review's
 * own next question is the same.
 */
@Immutable
internal data class HifzRoundLine(val text: String, val next: String?, val milestone: Boolean)

internal fun hifzRoundLine(
    catalog: QuranCatalog, point: HifzPoint, today: Long, again: String, tomorrow: String,
    /** When the reminders ask this point next, from its own answer and its verse last seen; see [HifzReminder.nextAsk]. */
    own: String? = null,
): HifzRoundLine {
    val name = hifzPointName(catalog, point)
    // The answer the line is about: the last counted one, given today. A milestone is never said of an answer that
    // moved nothing.
    val last = point.checks.lastOrNull { it.counted }?.takeIf { it.day == today }
    val back = hifzWhen(point.dueDay - today)
    return when {
        point.fresh > 0 -> {
            val next = own ?: if (point.daily || point.dueDay > today) tomorrow else again
            HifzRoundLine("$name: ${HifzReminder.daysLeftPhrase(point.fresh)}، ونسألك عنها $next.", next, milestone = false)
        }
        // Its daily questions ended with this answer: the step it reached is said, and when it comes back.
        point.step == 0 && last?.grade == HifzGrade.Held -> HifzRoundLine(
            "$name: تذكّرتها دون مساعدة${if (point.recalls == 1) "" else " " + HifzReminder.differentDaysPhrase(point.recalls)}. نسألك عنها $tomorrow، ثم تتباعد مواعيد مراجعتها.",
            tomorrow, milestone = true,
        )
        point.mastered && point.masteredAt?.let { epochDay(it) } == today ->
            HifzRoundLine("$name: ثبتت. نسألك عنها $back للتأكد.", null, milestone = true)
        // A step down: from the first step of «ثبتت», a hesitation takes the point out of it.
        last?.grade == HifzGrade.Hesitated -> HifzRoundLine(
            "$name: تذكّرتها بتردّد أو بمساعدة، " + when {
                point.mastered -> "فنسألك عنها $back للتأكد."
                point.step == HifzMasteredStep - 1 -> "فخرجت من «ثبتت»، ونسألك عنها $back."
                else -> "فنسألك عنها $back."
            },
            null, milestone = false,
        )
        point.mastered -> HifzRoundLine("$name: نسألك عنها $back للتأكد.", null, milestone = false)
        // The check it names is the first of those left: said as such, or it reads as one more.
        last?.grade == HifzGrade.Held -> HifzRoundLine(
            "$name: " + when (val left = point.checksToHold) {
                1 -> "تثبت إن تذكّرتها حين نسألك عنها $back."
                2 -> "تثبت إن تذكّرتها في سؤالين آخرين، أولهما $back."
                else -> "تثبت إن تذكّرتها في $left${HifzReminder.NB}أسئلة أخرى، أولها $back."
            },
            null, milestone = false,
        )
        else -> HifzRoundLine("$name: نسألك عنها $back.", null, milestone = false)
    }
}

/**
 * The day in a sentence, each point counted once: «راجعت اليوم 5 مواضع، وتذكّرتها كلها دون مساعدة.», «راجعت اليوم 7
 * مواضع، تذكّرت منها 5 مواضع دون مساعدة، ونسيت أو أخطأت في موضعين.». The [before] of them answered before this review
 * are said apart, so that the count meets the review's lines above it: «راجعت اليوم 7 مواضع، منها موضعان قبل هذه
 * المراجعة. تذكّرتها كلها دون مساعدة.»
 */
internal fun hifzDaySummary(day: HifzTally, before: Int): String {
    val dual = day.graded == 2
    val single = listOf(day.held, day.hesitated, day.again).count { it > 0 } == 1
    val grades = if (single) {
        val them = if (dual) "هما" else "ها كلها"
        when {
            day.held > 0 -> "تذكّرت$them دون مساعدة"
            day.hesitated > 0 -> "تذكّرت$them بتردّد أو بمساعدة"
            else -> "نسيت أو أخطأت في$them"
        }
    } else listOfNotNull(
        "تذكّرت ${if (dual) "منهما" else "منها"} ${HifzReminder.pointsObject(day.held)} دون مساعدة".takeIf { day.held > 0 },
        "تذكّرت ${HifzReminder.pointsObject(day.hesitated)} بتردّد أو بمساعدة".takeIf { day.hesitated > 0 },
        "نسيت أو أخطأت في ${HifzReminder.pointsAbout(day.again)}".takeIf { day.again > 0 },
    ).mapIndexed { i, part -> if (i == 0) part else "و$part" }.joinToString("، ")
    val head = "راجعت اليوم ${HifzReminder.pointsObject(day.graded)}"
    return if (before > 0) "$head، ${if (dual) "منهما" else "منها"} ${HifzReminder.pointsLabel(before)} قبل هذه المراجعة. $grades."
    else "$head، ${if (single) "و" else ""}$grades."
}

/** This review alone: earlier reviews and future checks belong in the optional details. */
internal fun hifzRoundSummary(round: HifzTally): String {
    if (round.graded == 0) return "لم تُسجَّل إجابات في هذه المراجعة."
    return "راجعت ${HifzReminder.pointsObject(round.graded)}."
}

/** The three self-reported results, including zero counts, stay easy to compare without a paragraph. */
@Composable
private fun HifzRoundResults(round: HifzTally) {
    Row(Modifier.fillMaxWidth().testTag("hifz_review_results"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            round.held to "دون مساعدة",
            round.hesitated to "بتردّد أو بمساعدة",
            round.again to "نسيت أو أخطأت",
        ).forEach { (count, label) ->
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(count.toString(), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
                Text(label, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center, color = TextDark)
            }
        }
    }
}

/**
 * The review's end, or its stop: what was answered first, with what is left; individual schedules, the day's totals
 * and listening stay behind details. Actions stay visible when details scroll.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HifzReviewEnd(
    state: HifzReviewState,
    catalog: QuranCatalog,
    queue: List<HifzPoint>,
    due: Set<Long>,
    nextCheckIn: Long?,
    actions: HifzReviewActions,
    modifier: Modifier = Modifier,
    /** The day's answers, a point counted once a day, a fresh one asked at several reminders too. */
    dayTally: HifzTally? = null,
    nextFresh: String? = null,
    freshAgain: String = "في تذكير لاحق",
    tomorrow: String = "غدًا",
    nextCheckLabel: String? = null,
    nextFor: Map<Long, String> = emptyMap(),
) {
    val stopped = state.stopping && state.point(queue) != null
    val stillDue = due.size
    val deferred = state.deferredIds.size
    var details by rememberSaveable(state.gradedIds.joinToString(",")) { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Column(
          Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
          horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val day = dayTally ?: state.day
        val remaining = state.unanswered(queue)
        val today = todayEpochDay()
        val answered = state.gradedIds.mapNotNull { id -> queue.firstOrNull { it.id == id } }
        val lines = remember(answered, today, freshAgain, tomorrow, nextFor) {
            answered.map { hifzRoundLine(catalog, it, today, freshAgain, tomorrow, nextFor[it.id]) }
        }
        when {
            stopped -> {
                Text("توقّفت المراجعة", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
                Text(hifzRoundSummary(state.round), fontSize = 14.sp, color = TextDark, textAlign = TextAlign.Center)
                if (remaining > 0) Text("بقي أن نسألك عن ${HifzReminder.pointsAbout(remaining)}.", fontSize = 14.sp, color = TextMuted)
            }
            state.graded > 0 -> {
                // A card skipped and never answered: the review ended, but was not completed.
                Text(if (remaining > 0) "انتهت المراجعة" else "أكملت المراجعة", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent, textAlign = TextAlign.Center)
                Text(hifzRoundSummary(state.round), fontSize = 14.sp, color = TextDark, textAlign = TextAlign.Center)
            }
            else -> Text(if (stillDue > 0 || remaining > 0) "انتهت المراجعة" else "لا أسئلة الآن", fontSize = 16.sp, color = AppStrongAccent)
        }
        // A list review's cards skipped, which Back reaches; in a review of due points they are still due, said below.
        if (!stopped && state.list && remaining > 0) Text(
            "بقي أن نسألك عن ${HifzReminder.pointsAbout(remaining)}.", fontSize = 14.sp, color = TextMuted,
            modifier = Modifier.testTag("hifz_review_unanswered"),
        )
        if (state.graded > 0) HifzRoundResults(state.round)
        if (!stopped) {
            val next = when {
                stillDue > 0 -> null
                nextFresh != null -> nextFresh
                nextCheckIn != null -> nextCheckLabel ?: hifzWhen(nextCheckIn)
                else -> null
            }
            // Due now, yet not in this review: due since it began, or due again.
            if (stillDue > 0) Text(
                "ينتظرك الآن ${HifzReminder.otherPoints(stillDue)}.",
                fontSize = 14.sp, color = AppStrongAccent, textAlign = TextAlign.Center,
                modifier = Modifier.testTag("hifz_review_remaining"),
            )
            else if (next != null) Text("المراجعة القادمة $next", fontSize = 14.sp, color = TextMuted, textAlign = TextAlign.Center)
        }
        // Deferrals explain what was not answered, even when the individual schedules are hidden.
        if (deferred > 0) Text(
            if (deferred == 1) "موضع واحد ظهرت آيته أثناء المراجعة؛ نسألك عنه في تذكير لاحق."
            else if (deferred == 2) "موضعان ظهرت آيتاهما أثناء المراجعة؛ نسألك عنهما في تذكير لاحق." else "${hifzCountLabel(deferred)} ظهرت آياتها أثناء المراجعة؛ نسألك عنها في تذكير لاحق.",
            fontSize = 13.sp, color = TextMuted, textAlign = TextAlign.Center,
            modifier = Modifier.testTag("hifz_review_deferred"),
        )
        if (state.graded > 0 && details) {
            // Future recall requirements describe these answers, not the work still due now. Each answered point's
            // correction is one tap away, as from its notebook row (owner's plan, 16 November).
            val corrections = actions.offersCorrection()
            lines.forEachIndexed { index, line ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        line.text, Modifier.weight(1f).testTag("hifz_review_progress"), fontSize = 14.sp, textAlign = TextAlign.Center,
                        fontWeight = if (line.milestone) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (line.milestone) AppAccent else TextDark,
                    )
                    val point = answered.getOrNull(index)
                    if (corrections && point != null) IconButton(
                        onClick = { actions.correction(point) }, modifier = Modifier.testTag("hifz_review_correction_${point.id}"),
                    ) { Icon(painterResource(R.drawable.ic_adhkar_info), "التصحيح", Modifier.size(20.dp), tint = AppStrongAccent) }
                }
            }
            if (day.points.any { it !in state.gradedIds } || day.graded > state.graded) Text(
                hifzDaySummary(day, before = day.points.count { it !in state.gradedIds }),
                fontSize = 13.sp, color = TextMuted, textAlign = TextAlign.Center,
            )
            // Only what can be heard now: never the recitation that would answer a question still waiting.
            val listenIds = remember(state.gradedIds, due) { actions.listenable(state.gradedIds) }
            if (!stopped && listenIds.isNotEmpty()) TextButton(
                onClick = { actions.listenTo(listenIds) }, modifier = Modifier.testTag("hifz_review_listen_done"),
            ) { Text("استمع إلى ما راجعته") }
        }
      }
        // Outside the scroll surface: details can be closed from any scroll position.
        if (state.graded > 0) TextButton(
            onClick = { details = !details }, modifier = Modifier.testTag("hifz_review_details_toggle"),
        ) { Text(if (details) "إخفاء التفاصيل" else "تفاصيل النتائج") }
        // Where closing goes: the notebook the review was started from, else the mushaf.
        val back = if (actions.returnsToNotebook()) "العودة إلى الدفتر" else "العودة إلى المصحف"
        if (stopped) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = state::resume, colors = ButtonDefaults.buttonColors(containerColor = AppAccent), modifier = Modifier.testTag("hifz_review_resume")) {
                    Text("تابع الآن")
                }
                OutlinedButton(onClick = actions::dismiss, modifier = Modifier.testTag("hifz_review_later")) { Text(back) }
            }
            return@Column
        }
        // The way on is the widest: those questions when some are due, else back to the reading.
        if (stillDue > 0) Button(
            onClick = actions::more, colors = ButtonDefaults.buttonColors(containerColor = AppAccent),
            modifier = Modifier.fillMaxWidth().testTag("hifz_review_more"),
        ) { Text(when (stillDue) { 1 -> "راجعه الآن"; 2 -> "راجعهما الآن"; else -> "راجعها الآن" }) }
        else Button(
            onClick = actions::dismiss, colors = ButtonDefaults.buttonColors(containerColor = AppAccent),
            modifier = Modifier.fillMaxWidth().testTag("hifz_review_done"),
        ) { Text(back) }
        if (stillDue > 0) TextButton(onClick = actions::dismiss, modifier = Modifier.testTag("hifz_review_done")) { Text(back) }
    }
}

/** The blank the reader fills aloud: a dashed box, never dots that read like a cut verse. */
@Composable
internal fun HifzAnswerSlot() {
    Box(
        Modifier.fillMaxWidth().height(52.dp).testTag("hifz_answer_slot").drawBehind {
            val width = 1.5.dp.toPx()
            val corner = CornerRadius(10.dp.toPx())
            drawRoundRect(QuranHifzViolet.copy(alpha = 0.06f), cornerRadius = corner)
            drawRoundRect(
                QuranHifzViolet, Offset(width / 2, width / 2), Size(size.width - width, size.height - width), corner,
                style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
            )
        },
        contentAlignment = Alignment.Center,
    ) { Text("؟", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = QuranHifzViolet) }
}

/** Complete answers to the recall question, shared by scheduled reviews and notebook practice. */
internal fun hifzGradeLabel(grade: HifzGrade, assisted: Boolean = false): String = when (grade) {
    HifzGrade.Held -> "تذكّرتها وحدي"
    HifzGrade.Hesitated -> if (assisted) "تذكّرتها بمساعدة" else "تردّدت أو استعنت بتلميح"
    HifzGrade.Again -> if (assisted) "لم أتذكّرها" else "نسيتها أو أخطأت فيها"
}

/**
 * What an answer does to a point ([effect], none when it only comes back later), and when the verse comes back
 * after it ([back]): «اليوم بعد المغرب», «غدًا بعد الفجر», «بعد 3 أيام». Apart, so that a time every answer shares is
 * said once.
 */
@Immutable
internal data class HifzGradeOutcome(val effect: String?, val back: String) {
    /**
     * With [withBack], name the next review on a separate line so it cannot read as the time of a repeated mistake.
     * [short] leaves out the sentence-ending period on compact buttons.
     */
    fun text(withBack: Boolean, short: Boolean): String = when {
        !withBack -> effect.orEmpty()
        short -> listOfNotNull(effect, "المراجعة القادمة: $back").joinToString("\n")
        effect == null -> "المراجعة القادمة: $back"
        else -> "$effect.\nالمراجعة القادمة: $back"
    }
}

/**
 * What answering [grade] means for [point]. A fresh point is asked again [again], «اليوم بعد المغرب», or, asked once a
 * day, [tomorrow], «غدًا بعد الفجر», until its last right answer spaces its questions out from [tomorrow]; a failed
 * answer makes any point fresh again, with more right answers when the mistake came back, and says why. [short]: in a
 * few words, for the answers side by side.
 */
internal fun hifzGradeOutcome(
    point: HifzPoint, grade: HifzGrade, again: String = "في تذكير لاحق", tomorrow: String = "غدًا", short: Boolean = false,
): HifzGradeOutcome {
    // [again] is the point's own next reminder, at its own times, once a day on another day.
    val next = again
    if (grade == HifzGrade.Again) {
        val count = point.recallsAfterAgain
        // A count that grows is said with its reason: it is no penalty, the mistake came back.
        val raised = !point.mastered && count > point.recalls
        val effect = when {
            point.mastered -> if (short) "نثبّت حفظها من جديد" else "نثبّت حفظها من جديد حتى تتذكّرها دون مساعدة ${HifzReminder.differentDaysPhrase(count)}"
            point.restartsOnAgain -> "نراجعها من جديد حتى تتذكّرها دون مساعدة ${HifzReminder.differentDaysPhrase(count)}" +
                (if (raised && !short) " بدل ${HifzReminder.daysPhrase(point.recalls)}، لأن الخطأ تكرّر" else "")
            else -> "نُسجّل خطأً جديدًا"
        }
        return HifzGradeOutcome(effect, next)
    }
    if (point.fresh > 0) return when {
        grade == HifzGrade.Hesitated -> HifzGradeOutcome(if (short) "لا تُحتسب ضمن أيام التذكّر دون مساعدة" else "نُسجّل المحاولة، لكنها لا تُحتسب يومًا من أيام التذكّر دون مساعدة", next)
        point.spacesNext -> HifzGradeOutcome(if (short) "نراجعها على فترات أطول" else "اكتملت محاولات التثبيت؛ نراجعها الآن على فترات أطول", tomorrow)
        else -> HifzGradeOutcome(hifzFreshLeft(point.fresh - 1), if (point.daysAfter(grade) > 0) tomorrow else next)
    }
    val back = hifzWhen(point.daysAfter(grade).toLong())
    return when (grade) {
        HifzGrade.Held -> when {
            point.holdsNext -> HifzGradeOutcome("يُعدّ حفظها ثابتًا", "$back للتأكد")
            point.mastered -> HifzGradeOutcome(null, "$back للتأكد")
            else -> HifzGradeOutcome(null, back)
        }
        else -> HifzGradeOutcome("تحتاج إلى تثبيت الحفظ مجدّدًا".takeIf { point.mastered && point.step - 1 < HifzMasteredStep }, back)
    }
}

/**
 * What an answer does: as [hifzGradeOutcome] says, for a point whose question could count when it was asked ([counted],
 * R0) and for a verse forgotten, counted as the slip it is. Another answer is saved and moves nothing: its line names
 * the next review, unchanged, with no explanation (owner's rule, 15 November).
 */
internal fun hifzAnswerOutcome(point: HifzPoint, grade: HifzGrade, counted: Boolean, again: String, tomorrow: String): HifzGradeOutcome =
    if (counted || grade == HifzGrade.Again) hifzGradeOutcome(point, grade, again, tomorrow)
    else HifzGradeOutcome(null, hifzUnchangedNext(point, again, tomorrow))

/** The next review of [point] as it stands, for an answer that moved nothing: «غدًا», «بعد 4 أيام», [again]. */
internal fun hifzUnchangedNext(point: HifzPoint, again: String, tomorrow: String, today: Long = todayEpochDay()): String = when {
    point.fresh > 0 -> if (point.dueDay > today) tomorrow else again
    point.dueDay == today + 1 -> tomorrow
    else -> hifzWhen((point.dueDay - today).coerceAtLeast(0L))
}

/** «تذكّرتها دون مساعدة»: an answer given, said back on its card come back to. */
internal fun hifzAnsweredLabel(grade: HifzGrade): String = when (grade) {
    HifzGrade.Held -> "تذكّرتها دون مساعدة"
    HifzGrade.Hesitated -> "تذكّرتها بتردّد أو بمساعدة"
    HifzGrade.Again -> "نسيتها أو أخطأت فيها"
}

/** [hifzGradeOutcome] said whole, with the next review named separately. */
internal fun hifzGradeDetail(point: HifzPoint, grade: HifzGrade, again: String = "في تذكير لاحق", tomorrow: String = "غدًا"): String =
    hifzGradeOutcome(point, grade, again, tomorrow).text(withBack = true, short = false)

/**
 * [hifzGradeDetail] in a few words, for the answers side by side: what the answer does over when the verse comes
 * back: «بقي أن تتذكّرها مرتين» over «المراجعة القادمة: اليوم بعد المغرب».
 */
internal fun hifzGradeShort(point: HifzPoint, grade: HifzGrade, again: String = "في تذكير لاحق", tomorrow: String = "غدًا"): String =
    hifzGradeOutcome(point, grade, again, tomorrow, short = true).text(withBack = true, short = true)

/** «بقي أن تتذكّرها في يومين آخرين»: the days [left] still needed after this one, said as what is left to do. */
private fun hifzFreshLeft(left: Int): String = HifzReminder.daysLeftPhrase(left)

/**
 * «نسيت» now starts the right answers over: it sets back counted progress (a right answer of the fresh phase, or a step
 * of the spaced checks), or, counted as the slip coming back, asks for more of them than the plan did. Only a point
 * whose count stays as it was, never answered right since its slip, just adds a slip («خطأ آخر»).
 */
private val HifzPoint.restartsOnAgain: Boolean get() = step > 0 || fresh in 1 until recalls || (fresh == 0 && step == 0) ||
    recallsAfterAgain != recalls

/**
 * Each answer has a label and a distinct colour for the grade.
 */
@Immutable
private data class HifzGradeTone(val container: Color, val border: Color, val content: Color)

@Composable
private fun hifzGradeTone(grade: HifzGrade): HifzGradeTone = when (grade) {
    HifzGrade.Held -> HifzGradeTone(AdhkarTintedSurface, AppAccent.copy(alpha = 0.55f), AppStrongAccent)
    HifzGrade.Hesitated -> HifzGradeTone(Color.White, AppBorder, TextDark)
    HifzGrade.Again -> HifzGradeTone(BannerBg, BannerStroke.copy(alpha = 0.75f), Color(0xFF7A3B12))
}

/** A grade: its name and, unless every answer shares it, when the verse comes back. */
@Composable
internal fun HifzGradeButton(label: String, detail: String, grade: HifzGrade, tag: String, onClick: () -> Unit) {
    val tone = hifzGradeTone(grade)
    val padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    val content: @Composable RowScope.() -> Unit = {
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.SemiBold)
            if (detail.isNotEmpty()) Text(detail, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
    OutlinedButton(
        // A pill; with large text, taller, its corners stay round without cutting the words.
        onClick = onClick, contentPadding = padding, shape = wordsSafeShape(ButtonDefaults.outlinedShape), border = BorderStroke(1.dp, tone.border),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = tone.container, contentColor = tone.content),
        modifier = Modifier.fillMaxWidth().testTag(tag), content = content,
    )
}

/** Equal-height choices on the page's card, with only the label and next review visible. */
@Composable
internal fun HifzGradeChip(label: String, detail: String, grade: HifzGrade, tag: String, modifier: Modifier, onClick: () -> Unit) {
    val tone = hifzGradeTone(grade)
    val padding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
    val content: @Composable RowScope.() -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, textAlign = TextAlign.Center)
            // Whole, however many lines: the answers side by side grow together.
            if (detail.isNotEmpty()) Text(detail, fontSize = 11.sp, lineHeight = 14.sp, textAlign = TextAlign.Center)
        }
    }
    OutlinedButton(
        onClick = onClick, contentPadding = padding, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, tone.border),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = tone.container, contentColor = tone.content),
        modifier = modifier.fillMaxHeight().testTag(tag), content = content,
    )
}
