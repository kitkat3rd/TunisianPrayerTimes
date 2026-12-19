package com.tunisianprayertimes.ui

import com.tunisianprayertimes.quran.QuranHighlightRect
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.hifz.HifzCheck
import com.tunisianprayertimes.quran.hifz.HifzFreshGapMs
import com.tunisianprayertimes.quran.hifz.HifzGrade
import com.tunisianprayertimes.quran.hifz.HifzKind
import com.tunisianprayertimes.quran.hifz.HifzMistake
import com.tunisianprayertimes.quran.hifz.HifzPoint
import com.tunisianprayertimes.quran.hifz.answerVerses
import com.tunisianprayertimes.quran.hifz.askable
import com.tunisianprayertimes.quran.hifz.graded
import com.tunisianprayertimes.quran.hifz.hifzPassage
import com.tunisianprayertimes.quran.hifz.relapsed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HifzReviewFirstTest {
    private val today = 100L
    private val verse = QuranVerseReference(2, 67)
    private val other = QuranVerseReference(67, 2)
    private fun point(id: Long = 1L, due: Long = today) = HifzPoint(
        id = id, verse = verse, mistakes = listOf(HifzMistake(HifzKind.Word)),
        key = "", dueDay = due, createdAt = 0L, fresh = 0,
    )

    @Test
    fun onlyEligibleQuestionsAreOfferedOnThePage() {
        val due = point()
        val future = point(2L, today + 1).copy(verse = other)
        assertEquals(listOf(due), hifzReadingGate(listOf(due, future), setOf(due.id), setOf(verse, other), emptySet()))
        assertTrue(hifzReadingGate(listOf(due), setOf(due.id), setOf(verse), setOf(due.id)).isEmpty())
        assertTrue(hifzReadingGate(listOf(due), setOf(due.id), setOf(other), emptySet()).isEmpty())
    }

    @Test
    fun lookAlikeAnswerOnAnotherPageAlsoOffersReviewFirst() {
        val due = point().copy(mistakes = listOf(HifzMistake(HifzKind.Similar, other)))
        assertEquals(listOf(due), hifzReadingGate(listOf(due), setOf(due.id), setOf(other), emptySet()))
    }

    @Test
    fun alreadyExposedQuestionCannotBeOfferedAsUnaidedByTheReadingGate() {
        val due = point()
        // Eligibility is supplied by the normal learning/exposure policy; the UI must not bypass that policy.
        assertTrue(hifzReadingGate(listOf(due), emptySet(), setOf(verse), emptySet()).isEmpty())
    }

    @Test
    fun aPeekKeepsTheCoverAfterSeeingTheVerseMakesItIneligible() {
        val due = point()
        val covers = QuranMushafReadingCovers().keepAfterExposure(listOf(due), setOf(verse))
        val hidden = covers.covered(emptyList(), setOf(verse, other), listOf(due), emptyMap(), null)
        assertEquals(setOf(verse), hidden)
        assertTrue(quranMushafReviewOffers(emptyList(), hidden).isEmpty())
    }

    @Test
    fun openingAReadingCoverRevealsOnlyTheTappedVerseOfAPassage() {
        val next = verse.copy(ayah = verse.ayah + 1)
        val due = point().copy(last = next.ayah)
        val covers = QuranMushafReadingCovers().keepAfterExposure(listOf(due), setOf(verse))
        val page = setOf(verse, next, other)
        assertEquals(setOf(next), covers.covered(emptyList(), page, listOf(due), emptyMap(), verse))
        assertEquals(setOf(verse, next), covers.covered(emptyList(), page, listOf(due), emptyMap(), null))
    }

    @Test
    fun immediateCoverSurvivesPageVisitsAndExposureWithoutOfferingAnEarlyQuestion() {
        val fresh = point().copy(fresh = 3)
        val notebook = listOf(fresh)
        val page = setOf(verse, other)
        fun offers(now: Long, seen: Map<QuranVerseReference, Long> = emptyMap()): List<QuranMushafReviewOffer> {
            val eligible = notebook.askable(today, now, seen).map { it.id }.toSet()
            val due = hifzReadingGate(notebook, eligible, page)
            val covered = QuranMushafReadingCovers().covered(due, page, notebook, immediateReadingCovers(notebook), null)
            assertEquals(setOf(verse), covered)
            assertEquals(setOf(other), page - covered)
            return quranMushafReviewOffers(due, covered)
        }
        assertTrue(offers(0L).isEmpty())
        assertTrue(offers(HifzFreshGapMs - 1).isEmpty())
        assertEquals(fresh.id, offers(HifzFreshGapMs).single().id)
        val seen = mapOf(verse to 30 * 60_000L)
        assertTrue(offers(HifzFreshGapMs, seen).isEmpty())
        assertEquals(fresh.id, offers(HifzFreshGapMs + 30 * 60_000L, seen).single().id)
    }

    @Test
    fun onlyFirstCountedUnaidedRecallLiftsProtectionUntilNextDueOrSlip() {
        val fresh = point().copy(fresh = 3)
        val visit = QuranMushafReadingCovers().keepAfterExposure(listOf(fresh), setOf(verse))
        fun hidden(points: List<HifzPoint>, due: List<HifzPoint> = emptyList()) =
            visit.covered(due, setOf(verse), points, immediateReadingCovers(points), null)
        val assisted = fresh.graded(HifzGrade.Hesitated, today, HifzFreshGapMs)
        val practice = assisted.graded(HifzGrade.Held, today, HifzFreshGapMs + 1, counted = false)
        val held = practice.graded(HifzGrade.Held, today, HifzFreshGapMs * 2)
        assertEquals(setOf(verse), hidden(listOf(assisted)))
        assertEquals(setOf(verse), hidden(listOf(practice)))
        assertEquals(2, held.fresh)
        assertTrue(hidden(listOf(held)).isEmpty())
        assertEquals(setOf(verse), hidden(listOf(held), listOf(held)))
        assertEquals(setOf(verse), hidden(listOf(held.graded(HifzGrade.Again, today + 1, HifzFreshGapMs * 3))))
        assertTrue(hidden(emptyList()).isEmpty()) // Undo or deletion also retires a held cover.
    }

    @Test
    fun repeatedSlipInvalidatesOnlyTheOldRevealIncludingOverlappingPassages() {
        val first = point().copy(fresh = 3)
        val reveal = QuranReadingReveal(verse, first.lastSlipAt)
        val unrelated = point(2L).copy(verse = other, fresh = 3)
        assertEquals(verse, reveal.visibleIn(immediateReadingCovers(listOf(first, unrelated))))
        val again = first.relapsed(today, 100L, askedToday = false)
        assertEquals(null, reveal.visibleIn(immediateReadingCovers(listOf(again))))
        val passage = again.copy(id = 3L, verse = verse.copy(ayah = 66), last = 68)
        val covers = immediateReadingCovers(listOf(passage, first))
        assertEquals(null, reveal.visibleIn(covers))
        assertEquals(passage.span.toSet(), covers.keys)
        assertEquals(setOf(verse), QuranMushafReadingCovers().covered(emptyList(), setOf(verse, other), listOf(passage, first), covers, null))
    }

    @Test
    fun onlyRecordedSpansAreProtectedEarlyEvenWithLinksAndLookAlikes() {
        val similar = point().copy(fresh = 3, mistakes = listOf(HifzMistake(HifzKind.Similar, other)))
        val reverse = point(2L).copy(verse = other, fresh = 3, mistakes = listOf(HifzMistake(HifzKind.Similar, verse)))
        val skipped = point().copy(fresh = 3, mistakes = listOf(HifzMistake(HifzKind.Skip)))
        assertEquals(setOf(verse), immediateReadingCovers(listOf(skipped)).keys)
        assertEquals(setOf(verse), immediateReadingCovers(listOf(similar)).keys)
        assertEquals(setOf(verse, other), immediateReadingCovers(listOf(similar, reverse)).keys)
        assertEquals(setOf(verse, other), QuranMushafReadingCovers().covered(
            listOf(similar), setOf(verse, other), listOf(similar), immediateReadingCovers(listOf(similar)), null,
        ))
    }

    @Test
    fun printedReviewButtonLeavesTheVerseNumberAvailableForRevealing() {
        val first = QuranHighlightRect(0.1f, 0.1f, 0.9f, 0.2f)
        val last = QuranHighlightRect(0.5f, 0.2f, 0.9f, 0.3f)
        val number = QuranHighlightRect(0.5f, 0.21f, 0.6f, 0.29f)
        assertEquals(first, first.reviewButtonArea(number))
        assertEquals(last, last.reviewButtonArea(null))
        assertEquals(last.copy(left = number.right + QuranNumberTouchSlop), last.reviewButtonArea(number))
    }

    @Test
    fun aCoveredVerseOffersItsOwnQuestionAheadOfARelatedOne() {
        val due = point()
        val similar = point(2L).copy(verse = other, mistakes = listOf(HifzMistake(HifzKind.Similar, verse)))
        assertEquals(listOf(QuranMushafReviewOffer(due.id, verse)), quranMushafReviewOffers(listOf(similar, due), setOf(verse)))
    }

    @Test
    fun aLookAlikeCanOfferTheQuestionFromItsOwnPage() {
        val similar = point().copy(mistakes = listOf(HifzMistake(HifzKind.Similar, other)))
        assertEquals(listOf(QuranMushafReviewOffer(similar.id, other)), quranMushafReviewOffers(listOf(similar), setOf(other)))
    }

    @Test
    fun fussilatFirstWordKeepsTheCueVisibleBeforeAndAfterTheWaitAndAfterAPeek() {
        val cue = QuranVerseReference(41, 16)
        val target = QuranVerseReference(41, 17)
        val page = setOf(cue, target)
        val slip = point().copy(verse = target, fresh = 3, mistakes = listOf(HifzMistake(HifzKind.Word, slipWords = setOf(0))))
        val notebook = listOf(slip)
        val immediate = immediateReadingCovers(notebook)
        val visit = QuranMushafReadingCovers()
        assertEquals(setOf(target), visit.covered(emptyList(), page, notebook, immediate, null))

        // Reading the cue cannot postpone the question or cause its own review button.
        val eligible = notebook.askable(today, HifzFreshGapMs, mapOf(cue to HifzFreshGapMs), setOf(cue))
        val due = hifzReadingGate(notebook, eligible.map { it.id }.toSet(), page)
        val hidden = visit.covered(due, page, notebook, immediate, null)
        assertEquals(setOf(target), hidden)
        assertEquals(listOf(QuranMushafReviewOffer(slip.id, target)), quranMushafReviewOffers(due, hidden))
        val peeked = visit.keepAfterExposure(due, setOf(target))
        assertEquals(setOf(target), peeked.covered(emptyList(), page, notebook, immediate, null))
        assertTrue(peeked.covered(emptyList(), page, notebook, immediate, target).isEmpty())
        assertEquals(page, slip.answerVerses())
        assertEquals(cue, hifzPassage(slip).from)
    }

    @Test
    fun aCueOnAnotherPageDoesNotOfferReviewAndAnIndependentMistakeKeepsItsOwnCover() {
        val cue = verse.copy(ayah = verse.ayah - 1)
        val previous = point(2L).copy(verse = cue)
        for (kind in listOf(HifzKind.Start, HifzKind.Skip, HifzKind.Passage)) {
            val due = point().copy(mistakes = listOf(HifzMistake(kind)), last = if (kind == HifzKind.Passage) verse.ayah + 1 else null)
            val page = due.span.toSet() + cue
            assertTrue(hifzReadingGate(listOf(due), setOf(due.id), setOf(cue)).isEmpty())
            assertTrue(quranMushafReviewOffers(listOf(due), setOf(cue)).isEmpty())
            val visit = QuranMushafReadingCovers()
            assertEquals(due.span.toSet(), visit.covered(listOf(due), page, listOf(due), emptyMap(), null))
            val both = listOf(due, previous)
            assertEquals(page, visit.covered(both, page, both, emptyMap(), null))
            assertEquals(listOf(QuranMushafReviewOffer(previous.id, cue)), quranMushafReviewOffers(both, setOf(cue)))
        }
    }

    @Test
    fun deferredListKeepsOverdueSpacedChecksVisibleWithoutListingFutureOrFreshQuestions() {
        val old = point(1L, today - 3)
        val due = point(2L)
        val future = point(3L, today + 1)
        val fresh = point(4L).copy(fresh = 2)
        val unseen = point(5L).copy(verse = other)
        assertEquals(listOf(old, due), hifzExposureDeferred(listOf(due, future, fresh, old, unseen), today, setOf(verse)))
        assertTrue(hifzExposureDeferred(listOf(old), today + 1, emptySet()).isEmpty())
    }

    @Test
    fun goalCountsPersistedGradedQuestionsIncludingRepeatedAttemptsButNotExposure() {
        val checked = point().copy(checks = listOf(
            HifzCheck(today - 1, HifzGrade.Held, 1L),
            HifzCheck(today, HifzGrade.Again, 2L),
            HifzCheck(today, HifzGrade.Hesitated, 3L),
            HifzCheck(today, HifzGrade.Held, 4L),
        ))
        assertEquals(3, hifzGradedToday(listOf(checked, point(2L)), today))
        assertEquals(0, hifzGradedToday(listOf(checked), today + 1))
    }
}
