package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.AdaptiveObservation
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class RecordedWalkReplayTest {
    /** Balanced readings arrive about twice a minute. Which moment of the walk they catch must not matter. */
    private val intervals = listOf(25_000L, 27_000L, 29_000L, 31_000L, 34_000L)
    private val motion = { engine: AdaptiveObservation, at: Long -> engine.motion(at); Unit }

    private fun walks(folder: File) = folder.listFiles { f -> f.name.matches(Regex("walk-\\d+\\.txt")) }.orEmpty()
        .sortedBy { it.name }.map { RecordedWalk.read(it.bufferedReader()) }

    /**
     * Visits recorded on one phone at one mosque, moved into an invented metre grid and cut to the stretch beside
     * the building. Each begins with precise readings already requested, as they are once a walker is this
     * close. AdaptiveApproachSamplingTest covers how they come to be requested on the way there. The recordings
     * are kept out of the repository, and the test is skipped where they are absent.
     */
    @Test fun everyRecordedVisitIsSilencedOnArrivalAndReleasedSoonAfterWalkingOut() {
        val folder = javaClass.getResource("/mosque-walks")?.let { File(it.toURI()) }
        assumeTrue("the recorded walks are not bundled", folder != null)
        val walks = walks(requireNotNull(folder))
        assertTrue(walks.isNotEmpty())
        val waits = mutableListOf<Long>()
        var beforeTheWall = 0
        var runs = 0
        for (walk in walks) for (interval in intervals) for (sensor in listOf(false, true)) {
            val replay = WalkReplay(walk, interval, motion.takeIf { sensor }).run()
            val run = "walk ${walk.id} with a balanced reading every ${interval / 1000} s" +
                if (sensor) " and the motion sensor" else ""
            val entered = requireNotNull(walk.firstInside)
            val left = requireNotNull(walk.leftAt)
            // One walk out follows the wall and ends back over the outline. It is measured from first leaving.
            val gone = walk.goneAt ?: left
            assertEquals("$run: the sound changed at ${replay.changes.map { it.at }}", 2, replay.changes.size)
            val (silenced, released) = replay.changes.map { it.at }
            // Silence usually starts on the approach, some seconds before the first reading indoors.
            assertTrue("$run: silenced ${silenced - entered} ms after the first reading inside",
                silenced - entered in -15_000L..5_000L)
            runs++
            if (silenced < entered) beforeTheWall++
            assertTrue("$run: released ${left - released} ms before the first reading outside", released >= left)
            assertTrue("$run: released ${released - gone} ms after the last reading inside", released - gone <= 16_000L)
            waits += released - gone
        }
        // The fixtures begin 25 m from the wall, which leaves some walks too short an approach to measure.
        assertTrue("silent before the wall in $beforeTheWall of $runs replays", beforeTheWall >= runs / 2)
        waits.sort()
        assertTrue("half of all releases come within eight seconds, in fact ${waits[waits.size / 2]} ms",
            waits[waits.size / 2] <= 8_000L)
    }

    private fun seconds(millis: Long?) = if (millis == null) "     -" else "%6.1f".format(millis / 1000.0)

    private class Tally(val name: String) {
        val values = mutableListOf<Long>()
        operator fun plusAssign(value: Long?) { if (value != null) values += value }
        override fun toString(): String {
            if (values.isEmpty()) return "$name: none"
            val sorted = values.sorted()
            fun at(share: Double) = sorted[((sorted.size - 1) * share).toInt()] / 1000.0
            return "%s: median %.1f s, 90%% within %.1f s, worst %.1f s (%d runs)".format(name, at(0.5), at(0.9), sorted.last() / 1000.0, sorted.size)
        }
    }

    /** Set MOSQUE_WALKS_DIR to a folder of recorded walks to print how each one would be handled. */
    @Test fun reportRecordedWalks() {
        val folder = System.getenv("MOSQUE_WALKS_DIR")?.let(::File)
        assumeTrue(folder?.isDirectory == true)
        val out = StringBuilder()
        // "18,2@25" lists every change of walk 18 at the usual 27 s interval and of walk 2 at 25 s.
        val detail = System.getenv("MOSQUE_WALKS_DETAIL")?.split(',')?.mapNotNull { item ->
            val parts = item.trim().split('@')
            parts[0].toIntOrNull()?.let { it to (parts.getOrNull(1)?.toLongOrNull() ?: 27L) * 1000 }
        }.orEmpty()
        val visitInterval = System.getenv("MOSQUE_VISIT_INTERVAL_MS")?.toLongOrNull()?.takeIf { it > 0 }
        val summary = StringBuilder()
        for (coarse in listOf(false, true)) for (sensor in listOf(false, true)) {
            val silenced = Tally("silenced after the first reading inside")
            val audible = Tally("audible while inside")
            val quiet = Tally("silent after leaving")
            val early = Tally("silent before arriving")
            val elsewhere = Tally("silent without a visit")
            val precise = Tally("precise sampling per visit")
            val preciseElsewhere = Tally("precise sampling without a visit")
            val changes = Tally("sound changes per visit (thousandths)")
            val title = (if (coarse) "coarse balanced readings, " else "") +
                if (sensor) "with the motion sensor" else "location readings only"
            out.append("=== $title ===\n")
            for (walk in walks(requireNotNull(folder))) {
                val entered = walk.firstInside
                val left = walk.leftAt
                out.append("walk %2d  inside at %s  left at %s  recorded: silenced %s released %s\n".format(walk.id,
                    seconds(entered), seconds(left),
                    seconds(if (entered != null) walk.actualSilenced?.minus(entered) else null),
                    seconds(if (left != null) walk.actualReleased?.minus(left) else null)))
                for (interval in intervals) {
                    // A recording that starts inside the wake circle sees it entered at once and dwelt in a minute on.
                    val replay = WalkReplay(walk, interval, motion.takeIf { sensor },
                        geofences = listOf(14_000L to 1, 75_000L to 4), coarseBalanced = coarse,
                        visitBalancedIntervalMillis = visitInterval ?: interval).run()
                    val end = replay.stoppedAt ?: walk.end
                    out.append("   every %2d s: ".format(interval / 1000))
                    if (entered == null) {
                        out.append("silent %s s in all".format(seconds(replay.silent(0, end))))
                        elsewhere += replay.silent(0, end)
                        preciseElsewhere += replay.preciseMillis
                    } else {
                        val first = replay.changes.firstOrNull { it.silent && it.at >= entered - 30_000 }?.at
                        out.append("silenced +%s".format(seconds(first?.minus(entered))))
                        if (walk.actualSilenced != null) {
                            silenced += first?.minus(entered) ?: (end - entered)
                            early += replay.silent(0, entered)
                        }
                        if (left != null) {
                            val released = replay.changes.firstOrNull { !it.silent && it.at >= left - 5_000 }?.at
                            out.append("  audible inside %s  released +%s  silent after leaving %s  early silence %s".format(
                                seconds(replay.audible(entered, left)), seconds(released?.minus(left)),
                                seconds(replay.silent(left, end)), seconds(replay.silent(0, entered))))
                            audible += replay.audible(entered, left)
                            quiet += replay.silent(left, end)
                            precise += replay.preciseMillis
                            changes += replay.changes.size * 1000L
                        }
                    }
                    out.append("  precise %s s  readings %d  changes %d\n".format(seconds(replay.preciseMillis), replay.delivered,
                        replay.changes.size))
                    if (walk.id to interval in detail) {
                        replay.changes.forEach { out.append("        ${seconds(it.at)} ${if (it.silent) "SILENT " else "AUDIBLE"} ${it.state}\n") }
                        replay.notes.forEach { out.append("        . $it\n") }
                    }
                }
            }
            summary.append(title.replaceFirstChar(Char::uppercase)).append('\n')
            for (tally in listOf(silenced, audible, quiet, early, elsewhere, precise, preciseElsewhere, changes)) summary.append("  ").append(tally).append('\n')
        }
        out.append(summary)
        File(folder, "replay-report.txt").writeText(out.toString())
        println(summary)
    }
}
