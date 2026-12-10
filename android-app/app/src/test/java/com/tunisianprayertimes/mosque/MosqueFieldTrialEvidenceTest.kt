package com.tunisianprayertimes.mosque

import android.app.Application
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class MosqueFieldTrialEvidenceTest {
    private val reducer = MosqueFieldTrialEvidence
    private val window = "ASR@2026-12-09"
    private val start = 1_000_000L
    private val wall = 1_796_812_345_678L

    private fun trial(pass: Boolean = false, windowKey: String = window, sampled: Boolean = false) =
        reducer.create(windowKey, pass, sampled, wall, start, false, 157, 5, "beta")

    private fun counts(trial: JSONObject, end: Long) =
        reducer.report(trial, start + end).getJSONObject("technical")

    @Test
    fun tappingExitJustAfterDepartureLeavesTimingAmbiguous() {
        val t = trial()
        observe(t, 3_000, inside = true)
        reducer.changed(t, window, start + 5_000, true, true)
        observe(t, 58_000, departed = true)
        reducer.changed(t, window, start + 58_500, false, true)
        reducer.markExit(t, start + 60_000)
        for (after in listOf(62_000L, 90_000L, 125_000L)) observe(t, after)
        val evidence = counts(t, 127_000)
        assertDisposition(evidence, "detector", "exit", "unknown")
        assertDisposition(evidence, "rule", "exit", "unknown")
        assertFalse(evidence.has("field_early_release"))
    }

    @Test
    fun lowAccuracyFixesCanReportAnObservedDetectionButCannotProveItsAbsence() {
        val t = trial(pass = true)
        for (at in listOf(5_000, 30_000, 61_000))
            reducer.observe(t, window, start + at, inside = false, departed = false, accurate = false)
        assertDisposition(counts(t, 62_000), "detector", "pass", "unknown")
        reducer.observe(t, window, start + 63_000, inside = true, departed = false, accurate = false)
        assertDisposition(counts(t, 64_000), "detector", "pass", "mismatch")
    }

    @Test
    fun observationBeforeSilencingIsEligibleCannotBecomeARuleFailure() {
        val t = trial()
        for (at in listOf(5_000, 30_000, 61_000)) {
            reducer.observe(t, window, start + at, inside = true, departed = false, ruleEligible = false)
        }
        val evidence = counts(t, 62_000)
        assertDisposition(evidence, "detector", "entry", "matched")
        assertDisposition(evidence, "rule", "entry", "unknown")
    }

    @Test
    fun boundaryReferenceRequiresOneResolvedCanonicalOwner() {
        val t = trial()
        val public = PublicBoundaryReference("osm:way:42", "0123456789abcdef")
        reducer.attribute(t, public)
        reducer.attribute(t, public)
        reducer.noteBoundaryFix(t, start + 5_000, owner = true)
        t.put("pendingProofs", 1)
        assertFalse(reducer.report(t, start).has("catalogue_id"))
        t.put("pendingProofs", 0)
        val review = reducer.report(t, start)
        assertEquals(public.catalogueId, review.getString("catalogue_id"))
        assertEquals(public.revision, review.getString("boundary_revision"))
        assertEquals("observed_owner", review.getString("boundary_basis"))
        reducer.attribute(t, public.copy(revision = "fedcba9876543210"))
        assertFalse(reducer.report(t, start).has("catalogue_id"))
        reducer.attribute(t, public)
        assertFalse(reducer.report(t, start).has("boundary_revision"))
    }

    @Test
    fun independentlyObservedNearbyCandidateCanExplainAMissWithoutBecomingAConfirmedVisit() {
        val t = trial()
        val public = PublicBoundaryReference("osm:way:42", "0123456789abcdef")
        reducer.attribute(t, public)
        observe(t, 3_000)
        reducer.noteBoundaryFix(t, start + 3_000, false)
        reducer.noteBoundaryFix(t, start + 3_500, false)
        assertFalse(reducer.report(t, start + 4_000).has("catalogue_id"))
        for (elapsed in listOf(20_000L, 62_000L)) {
            observe(t, elapsed)
            reducer.noteBoundaryFix(t, start + elapsed, false)
        }
        val fields = reducer.report(t, start + 63_000)
        assertEquals(public.catalogueId, fields.getString("catalogue_id"))
        assertEquals("nearby_candidate", fields.getString("boundary_basis"))
        assertDisposition(fields.getJSONObject("technical"), "detector", "entry", "mismatch")
        reducer.attribute(t, null)
        assertFalse(reducer.report(t, start + 64_000).has("boundary_basis"))
    }

    private fun observe(trial: JSONObject, after: Long, inside: Boolean = false, departed: Boolean = false) =
        reducer.observe(trial, window, start + after, inside, departed)

    private fun assertDisposition(counts: JSONObject, source: String, stage: String, result: String) {
        val prefix = "field_${source}_${stage}_"
        assertEquals(listOf(prefix + result), counts.keys().asSequence().filter { it.startsWith(prefix) }.toList())
        assertEquals(1, counts.getInt(prefix + result))
    }

    @Test
    fun visitPairsVolunteerMarksWithDetectorAndRuleOnTheirOwnTimelines() {
        val trial = trial(sampled = true)
        observe(trial, 5_000, inside = true)
        reducer.changed(trial, window, start + 12_000, true, true)
        reducer.markExit(trial, start + 110_000)
        observe(trial, 120_000, departed = true)
        reducer.changed(trial, window, start + 182_000, false, true)

        val report = reducer.report(trial, start + 184_000)
        assertEquals("field_v2", report.getString("question"))
        assertEquals("inside", report.getString("answer"))
        assertEquals("random", report.getString("sampling"))
        assertEquals(157, report.getInt("build"))
        assertEquals(5, report.getInt("detector"))
        assertEquals("beta", report.getString("channel"))
        val counts = report.getJSONObject("technical")
        for (stage in listOf("entry", "exit")) {
            assertDisposition(counts, "detector", stage, "matched")
            assertDisposition(counts, "rule", stage, "matched")
        }
        assertEquals(1, counts.getInt("field_entry_lt30"))
        assertEquals(1, counts.getInt("field_exit_ge60"))
        assertFalse(report.toString().contains(window))
        assertFalse(report.toString().contains(wall.toString()))
        assertFalse(report.toString().contains(start.toString()))
    }

    @Test
    fun observedPassCanDetectFalseArrivalWithoutSilencingThePhone() {
        val trial = trial(pass = true)
        observe(trial, 2_000)
        observe(trial, 35_000, inside = true)
        observe(trial, 67_000)
        val counts = counts(trial, 70_000)
        assertDisposition(counts, "detector", "pass", "mismatch")
        assertDisposition(counts, "rule", "pass", "matched")
        assertFalse(counts.has("field_entry"))
        assertFalse(counts.has("field_exit"))
    }

    @Test
    fun passWithGoodCoverageCanBeAControlOrShowAnIncorrectActivation() {
        val trial = trial(pass = true)
        for (after in listOf(0L, 30_000L, 65_000L)) observe(trial, after)
        assertEquals("ordinary", reducer.report(trial, start + 66_000).getString("sampling"))
        assertDisposition(counts(trial, 66_000), "detector", "pass", "matched")
        assertDisposition(counts(trial, 66_000), "rule", "pass", "matched")
        reducer.changed(trial, window, start + 68_000, true, true)
        val counts = counts(trial, 70_000)
        assertDisposition(counts, "detector", "pass", "matched")
        assertDisposition(counts, "rule", "pass", "mismatch")
        assertEquals(1, counts.getInt("field_pass_activated"))
    }

    @Test
    fun enoughUsableEvidenceCanEstablishAMissedArrival() {
        val trial = trial()
        for (after in listOf(0L, 30_000L, 64_000L)) observe(trial, after)
        val counts = counts(trial, 68_000)
        assertDisposition(counts, "detector", "entry", "mismatch")
        assertDisposition(counts, "rule", "entry", "mismatch")
        assertFalse(counts.has("field_exit"))
    }

    @Test
    fun incompleteUsableFixCoverageLeavesNegativeMarkUnknown() {
        val examples = listOf(
            listOf(0L, 20_000L) to 22_000L,
            listOf(30_000L) to 60_000L,
            listOf(35_000L, 65_000L, 100_000L) to 103_000L,
            listOf(1_000L, 67_000L) to 71_000L,
            listOf(1_000L, 30_000L, 64_000L) to 102_000L,
        )
        for ((timestamps, end) in examples) {
            val trial = trial(pass = true)
            for (after in timestamps) observe(trial, after)
            val counts = counts(trial, end)
            assertDisposition(counts, "detector", "pass", "unknown")
            assertDisposition(counts, "rule", "pass", "unknown")
        }
    }

    @Test
    fun aTrialWithoutOneMatchingWindowCannotBorrowNearbyDetectionsOrWrites() {
        for ((bound, observed) in listOf("" to null, "" to window, window to "MAGHRIB@2026-12-09", window to null)) {
            val trial = trial(windowKey = bound)
            for (after in listOf(1_000L, 32_000L, 65_000L))
                reducer.observe(trial, observed, start + after, true, false)
            reducer.changed(trial, observed, start + 22_000, true, true)
            val counts = counts(trial, 70_000)
            assertDisposition(counts, "detector", "entry", "unknown")
            assertDisposition(counts, "rule", "entry", "unknown")
        }
    }

    @Test
    fun earlyReleaseAndFailedActivationStaySeparateFromTheDetectorDecision() {
        val failed = trial()
        observe(failed, 8_000, inside = true)
        reducer.changed(failed, window, start + 9_000, true, false)
        val failedCounts = counts(failed, 15_000)
        assertDisposition(failedCounts, "detector", "entry", "matched")
        assertDisposition(failedCounts, "rule", "entry", "mismatch")
        assertEquals(1, failedCounts.getInt("field_activation_failed"))

        val early = trial()
        observe(early, 8_000, inside = true)
        reducer.changed(early, window, start + 10_000, true, true)
        reducer.changed(early, window, start + 40_000, false, true)
        reducer.markExit(early, start + 63_000)
        observe(early, 76_000, departed = true)
        val earlyCounts = counts(early, 81_000)
        assertDisposition(earlyCounts, "detector", "exit", "matched")
        assertDisposition(earlyCounts, "rule", "exit", "mismatch")
        assertEquals(1, earlyCounts.getInt("field_early_release"))
    }
}
