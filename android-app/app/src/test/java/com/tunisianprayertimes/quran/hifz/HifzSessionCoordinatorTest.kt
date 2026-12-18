package com.tunisianprayertimes.quran.hifz

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.Looper
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.audio.*
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.test.StandardTestDispatcher
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class HifzSessionCoordinatorTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val notebook get() = File(context.filesDir, "hifz/hifz.json")
    private var clock = System.currentTimeMillis()
    private val sessions = mutableListOf<HifzSessionCoordinator>()
    private val played = mutableListOf<QuranPlaylist>()
    private fun point(id: Long = 1, ayah: Int = 2, due: Long = epochDay(clock) - 1) = HifzPoint(
        id, QuranVerseReference(67, ayah), listOf(HifzMistake(HifzKind.Word)), dueDay = due, createdAt = clock - 86_400_000L,
    )

    @Before fun prepare() {
        listOf("hifz_shared_session", "hifz_learning", "quran_hifz", QuranPlaybackService.PREFERENCES).forEach {
            context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit()
        }
        notebook.parentFile!!.mkdirs()
        notebook.writeText(encodeHifzPoints(emptyList()))
        HifzRepository.reload(context)
        QuranAudioController.publish(QuranPlaybackState())
    }

    @After fun dispose() { sessions.forEach { it.dispose() } }

    private fun install(vararg points: HifzPoint) {
        notebook.writeText(encodeHifzPoints(points.toList()))
        HifzRepository.reload(context)
    }

    private fun coordinator(
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        sessionContext: Context = context,
    ): HifzSessionCoordinator {
        val coordinator = HifzSessionCoordinator(sessionContext, scope, now = { clock })
        sessions += coordinator
        runBlocking { coordinator.initialize() }
        coordinator.phoneAudio = object : HifzSessionAudio {
            override fun play(list: QuranPlaylist) { played += list }
            override fun pause() = Unit
            override fun restore(place: String?) = Unit
        }
        return coordinator
    }

    private fun adapter(coordinator: HifzSessionCoordinator, scope: CoroutineScope) =
        QuranAutoReview(context, coordinator, scope, object : QuranAutoReview.Player {
            override fun foreground() = Unit
            override fun idle() = Unit
            override fun pause() = Unit
            override fun resume() = Unit
            override fun play(list: QuranPlaylist, reciter: String, index: Int, round: Int, position: Long?, surah: Int?) = Unit
            override fun restore(place: String?) = Unit
            override fun refresh() = Unit
        })

    private fun settle() { shadowOf(Looper.getMainLooper()).idleFor(500, TimeUnit.MILLISECONDS) }
    private fun reveal(coordinator: HifzSessionCoordinator) {
        settle()
        assertTrue(coordinator.reveal())
        settle()
    }
    private fun await(condition: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (!condition() && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue("Shared session did not complete its write", condition())
    }

    @Test fun carReviewArtworkStaysWithEachActionWhenContinueAppears() {
        install(point())
        val sessions = coordinator()
        val icons = mapOf(
            QuranAutoReview.LISTEN_ID to R.drawable.quran_auto_review_listen,
            QuranAutoReview.DAILY_ID to R.drawable.quran_auto_review_daily,
            QuranAutoReview.NOTEBOOK_ID to R.drawable.quran_auto_review_notebook,
        )
        fun checkChoices(expected: Map<String, Int>) {
            val rows = QuranAutoReview.choices(context, sessions)
            assertTrue(rows.all { it.isPlayable && !it.isBrowsable })
            assertEquals(expected.mapValues { QuranAutoBrowse.iconUri(context, it.value) },
                rows.associate { it.mediaId to it.description.iconUri })
        }
        checkChoices(icons)
        assertTrue(sessions.startDaily())
        checkChoices(icons + (QuranAutoReview.CONTINUE_ID to R.drawable.quran_auto_review_continue))
    }

    @Test fun confirmedDailyAnswerUsesTheExistingGradingAlgorithmAndAdvancesOnce() {
        val first = point()
        install(first, point(2, 3))
        val coordinator = coordinator()
        assertTrue(coordinator.startDaily())
        reveal(coordinator)
        coordinator.assess(HifzGrade.Held)
        await { !coordinator.savingAnswer && HifzRepository.points.value.first().checks.isNotEmpty() }
        val actual = HifzRepository.points.value.first()
        val expected = first.graded(HifzGrade.Held, epochDay(clock), actual.checks.single().at)
        assertEquals(expected, actual)
        assertEquals(1, coordinator.view().tally.held)
        assertEquals(2L, coordinator.view().point!!.id)
    }

    @Test fun aMushafQuestionEndsAfterOneGradeEvenWhenAnotherIsDue() {
        val first = point()
        val next = point(2, 4)
        install(first, next)
        val coordinator = coordinator()

        assertTrue(coordinator.startMushafQuestion(first.id))
        coordinator.resume()
        assertEquals(HifzReviewOrigin.Mushaf, coordinator.view().origin)
        assertEquals(listOf(first.id), coordinator.reviewIds.value)
        reveal(coordinator)
        coordinator.assess(HifzGrade.Again)
        await { !coordinator.savingAnswer && coordinator.view().phase == HifzSessionPhase.Finished }

        assertEquals(HifzGrade.Again, HifzRepository.points.value.first { it.id == first.id }.checks.single().grade)
        assertTrue(HifzRepository.points.value.first { it.id == next.id }.checks.isEmpty())
        assertTrue(coordinator.startDaily(restart = true))
        assertEquals(next.id, coordinator.view().point?.id)
    }

    @Test fun returningFromARevealedMushafQuestionRecordsReadingWithoutAnAnswer() {
        val first = point()
        install(first)
        val coordinator = coordinator()
        assertTrue(coordinator.startMushafQuestion(first.id))
        reveal(coordinator)

        coordinator.close()

        assertFalse(coordinator.hasSession)
        assertTrue(HifzRepository.points.value.single().checks.isEmpty())
        assertTrue(first.verse in HifzLearning.read(context, epochDay(clock)).seen)
    }

    /** Mid-morning today: a review and the 45 minutes after it stay within the day. */
    private fun midMorning() = java.time.LocalDate.now().atTime(10, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test fun anUnfinishedReviewRollsOverSilentlyWithoutLosingAnswers() = overnight(recreate = false)

    @Test fun reopeningYesterdaysReviewKeepsAnswersAndAsksTheUnfinishedPointsWithoutAPopup() = overnight(recreate = true)

    private fun overnight(recreate: Boolean) {
        clock = midMorning()
        val yesterday = epochDay(clock)
        install(point(), point(2, 5), point(3, 9))
        val original = coordinator()
        assertTrue(original.startDaily())
        reveal(original)
        original.assess(HifzGrade.Held)
        await { !original.savingAnswer && original.view().tally.held == 1 }
        val savedPoints = HifzRepository.points.value
        assertTrue(savedPoints.first().dueDay > yesterday + 1)
        original.cue()
        assertNotNull(original.resumableClip())
        original.pause()
        runBlocking { original.persist() }
        if (recreate) original.dispose()
        clock += 86_400_000L
        val current = if (recreate) coordinator() else original.also { it.refresh() }
        assertNull(current.error)
        assertNull(current.notice)
        assertFalse(current.hasSession)
        assertTrue(current.reviewIds.value.isEmpty())
        assertNull(current.resumableClip())
        assertEquals(savedPoints, HifzRepository.points.value)
        assertEquals(0, current.dayTally().graded)
        assertTrue(current.startDaily())
        assertEquals(setOf(2L, 3L), current.reviewIds.value.toSet())
        assertEquals(0, current.view().tally.graded)
        assertEquals(1, HifzRepository.points.value.first().checks.size)
    }

    @Test fun anEmptyNotebookAndNoDueQuestionsAreNotErrorsOnPhoneOrCar() {
        val coordinator = coordinator()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        try {
            val adapter = adapter(coordinator, scope)
            assertFalse(coordinator.startDaily())
            assertNotNull(coordinator.notice)
            assertNull(coordinator.error)
            assertNotEquals(android.media.session.PlaybackState.STATE_ERROR, adapter.playbackState().state)
            assertFalse(adapter.playbackState().customActions.any { it.action.endsWith("/retry") })
            val metadata = adapter.metadata()
            assertEquals("\u2068${coordinator.notice}\u2069", metadata.description.subtitle)
            assertEquals("quran_auto_lit_pages", metadata.description.iconUri?.lastPathSegment)
            assertEquals(metadata.description.iconUri.toString(), metadata.getString(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART_URI))
            assertFalse(metadata.containsKey(android.media.MediaMetadata.METADATA_KEY_DURATION))
            coordinator.dismissNotice()
            assertNull(coordinator.notice)
            assertFalse(coordinator.startList())
            assertNotNull(coordinator.notice)
            assertNull(coordinator.error)
        } finally { scope.cancel() }
    }

    @Test fun noDueQuestionsLeavesFutureReviewDatesUnchanged() {
        val future = point(due = epochDay(clock) + 5)
        install(future)
        val coordinator = coordinator()
        assertFalse(coordinator.startDaily())
        assertNull(coordinator.problem)
        assertNotNull(coordinator.notice)
        assertEquals(listOf(future), HifzRepository.points.value)
        assertFalse(coordinator.hasSession)
        assertTrue(coordinator.startList())
        assertNull(coordinator.notice)
    }

    @Test fun anUnreadableSessionPreservesTheNotebookAndDoesNotOfferAMeaninglessSaveRetry() {
        val first = point()
        install(first)
        context.getSharedPreferences("hifz_shared_session", Context.MODE_PRIVATE).edit().putString("session", "{broken").commit()
        val coordinator = coordinator()
        assertEquals(HifzSessionProblemKind.Restore, coordinator.problem!!.kind)
        assertFalse(coordinator.problem!!.retrySave)
        assertEquals(listOf(first), HifzRepository.points.value)
        coordinator.retry()
        settle()
        assertEquals(HifzSessionProblemKind.Restore, coordinator.problem!!.kind)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        try {
            val adapter = adapter(coordinator, scope)
            adapter.onPlay()
            assertFalse(adapter.playbackState().customActions.any { it.action.endsWith("/retry") })
            assertTrue(adapter.customAction(adapter.playbackState().customActions.single { it.action.endsWith("/dismiss") }.action))
            assertNull(coordinator.error)
            assertTrue(coordinator.startDaily())
        } finally { scope.cancel() }
    }

    @Test fun aDailyReviewAsksEveryPointDueNow() {
        install(*(1..7).map { point(it.toLong(), ayah = it * 2) }.toTypedArray())
        val coordinator = coordinator()
        assertTrue(coordinator.startDaily())
        assertEquals(7, coordinator.view().total)
    }

    @Test fun goingOnTakesInWhatFellDueSinceTheReviewBegan() {
        clock = midMorning()
        val spaced = point()
        install(spaced, point(2, 5).copy(fresh = 2, lastSlipAt = clock, dueDay = epochDay(clock)))
        val coordinator = coordinator()
        assertTrue(coordinator.startDaily())
        assertEquals(1, coordinator.view().total)
        coordinator.pause()
        clock += HifzFreshGapMs + 60_000L
        assertTrue(coordinator.dailyCanContinue(setOf(spaced.id, 2L)))
        assertTrue(coordinator.startDaily())
        assertEquals(2, coordinator.view().total)
        assertEquals(spaced.id, coordinator.view().point!!.id)
    }

    @Test fun aPointAnsweredAndDueAgainStartsANewReview() {
        clock = midMorning()
        val fresh = point().copy(fresh = 3, lastSlipAt = clock - 7_200_000L, dueDay = epochDay(clock))
        install(fresh, point(2, 9))
        val coordinator = coordinator()
        assertTrue(coordinator.startDaily())
        assertEquals(fresh.id, coordinator.view().point!!.id)
        reveal(coordinator)
        // A hesitation counts no day: the fresh point is due again at its next reminder, today.
        coordinator.assess(HifzGrade.Hesitated)
        await { !coordinator.savingAnswer && coordinator.view().tally.hesitated == 1 }
        coordinator.pause()
        clock += HifzFreshGapMs + 60_000L
        assertFalse(coordinator.dailyCanContinue(setOf(fresh.id, 2L)))
        assertTrue(coordinator.startDaily())
        // The answered point again, with the one left: the day keeps the earlier answer.
        assertEquals(0, coordinator.view().tally.graded)
        assertEquals(2, coordinator.view().total)
        assertEquals(1, coordinator.dayTally().graded)
    }

    @Test fun aFinishedCarReviewOffersMoreOnlyOnceSomethingFellDue() {
        clock = midMorning()
        install(point(), point(2, 5).copy(fresh = 2, lastSlipAt = clock, dueDay = epochDay(clock)))
        val coordinator = coordinator()
        assertTrue(coordinator.startDaily())
        reveal(coordinator)
        coordinator.assess(HifzGrade.Held)
        await { !coordinator.savingAnswer && coordinator.view().phase == HifzSessionPhase.Finished }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        try {
            val adapter = adapter(coordinator, scope)
            fun offersMore() = adapter.playbackState().customActions.any { it.action.endsWith("/more") }
            assertFalse(offersMore())
            clock += HifzFreshGapMs + 60_000L
            assertTrue(offersMore())
        } finally { scope.cancel() }
    }

    @Test fun playbackPauseAndMediaNextSkipWithoutSupplyingAnAssessment() {
        val first = point()
        install(first, point(2, 5))
        val coordinator = coordinator()
        assertTrue(coordinator.startDaily())
        coordinator.cue()
        assertEquals(1, played.size)
        coordinator.pause()
        coordinator.resume()
        // Before «أظهر», next skips the card; back finds it as it was.
        coordinator.next()
        assertEquals(2L, coordinator.view().point!!.id)
        coordinator.previous()
        assertEquals(first.id, coordinator.view().point!!.id)
        assertTrue(HifzRepository.points.value.all { it.checks.isEmpty() })
        assertEquals(0, coordinator.view().tally.graded)
        assertEquals(HifzSessionPhase.Question, coordinator.view().phase)
    }

    @Test fun pausingAudioSavesTheLatestPositionEvenAfterThePlaybackScopeIsCancelled() {
        install(point())
        val dispatcher = StandardTestDispatcher()
        val coordinator = coordinator(CoroutineScope(SupervisorJob() + dispatcher))
        assertTrue(coordinator.startDaily())
        coordinator.cue()
        val list = played.single()
        QuranAudioController.publish(QuranPlaybackState(surah = 67, playlist = list, positionMs = 12_345L))
        val playbackScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        try {
            adapter(coordinator, playbackScope).pauseAudio()
            playbackScope.cancel()
            await { playbackScope.coroutineContext[Job]!!.isCompleted }
            assertNull(coordinator.error)
            await {
                dispatcher.scheduler.runCurrent()
                context.getSharedPreferences("hifz_shared_session", Context.MODE_PRIVATE).getString("session", null)
                    ?.let { JSONObject(it).optLong("position") == 12_345L } == true
            }
            coordinator.dispose()
            val recovered = coordinator()
            assertEquals(12_345L, recovered.savedClipPosition())
            assertEquals(list.requestId, recovered.resumableClip()!!.first.requestId)
            assertEquals(1L, recovered.view().point!!.id)
            assertEquals(0, recovered.view().tally.graded)
            assertNull(recovered.error)
        } finally { playbackScope.cancel() }
    }

    @Test fun detachingTheCarAdapterDoesNotPauseAnActivePhoneReview() {
        install(point())
        val coordinator = coordinator()
        assertTrue(coordinator.startDaily())
        coordinator.usePhone()
        coordinator.cue()
        val question = coordinator.view().token
        val playbackScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        try {
            adapter(coordinator, playbackScope).detach()
            assertTrue(coordinator.active)
            assertFalse(coordinator.carActive)
            assertTrue(coordinator.reviewAudio.value)
            assertEquals(question, coordinator.view().token)
            assertNull(coordinator.error)
        } finally { playbackScope.cancel() }
    }

    @Test fun detachingAfterACarToPhoneHandoffDoesNotPauseThePhoneReview() {
        install(point(ayah = 1))
        val coordinator = coordinator()
        assertTrue(coordinator.startDaily())
        val playbackScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val adapter = adapter(coordinator, playbackScope)
        try {
            adapter.onPlay()
            assertTrue(coordinator.carActive)
            coordinator.usePhone()
            adapter.detach()
            assertTrue(coordinator.active)
            assertFalse(coordinator.carActive)
            assertNull(coordinator.error)
        } finally { playbackScope.cancel() }
    }

    @Test fun cancellingACoordinatorSaveDoesNotReportAStorageFailure() {
        install(point())
        val coordinator = coordinator()
        assertTrue(coordinator.startDaily())
        // The write waits on the coordinator's lock, held here, so the save is still under way when it is cancelled:
        // a write that finished at once (withContext's fast path) left nothing to cancel, and the test failed at random.
        val lock = HifzSessionCoordinator::class.java.getDeclaredField("persistenceLock").apply { isAccessible = true }.get(coordinator)!!
        val save = synchronized(lock) { coordinator.persistAsync().also { it.cancel() } }
        await { save.isCompleted }
        assertTrue(save.isCancelled)
        assertNull(coordinator.error)
    }

    @Test fun detachingACarReviewKeepsItsAnswerAndPlaybackPositionWithoutAnError() {
        install(point())
        val coordinator = coordinator()
        assertTrue(coordinator.startDaily())
        reveal(coordinator)
        coordinator.assess(HifzGrade.Again)
        await { !coordinator.savingAnswer && coordinator.view().tally.again == 1 }
        settle()
        coordinator.drill()
        val list = played.single()
        QuranAudioController.publish(QuranPlaybackState(surah = 67, playlist = list, positionMs = 23_456L))
        val playbackScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val adapter = adapter(coordinator, playbackScope)
        coordinator.carAudio = adapter
        coordinator.useCar()
        try {
            adapter.detach()
            playbackScope.cancel()
            await { playbackScope.coroutineContext[Job]!!.isCompleted }
            assertTrue(coordinator.paused)
            assertFalse(coordinator.carActive)
            assertNull(coordinator.error)
            await {
                context.getSharedPreferences("hifz_shared_session", Context.MODE_PRIVATE).getString("session", null)
                    ?.let { JSONObject(it).optLong("position") == 23_456L } == true
            }
            coordinator.dispose()
            val recovered = coordinator()
            assertEquals(23_456L, recovered.savedClipPosition())
            assertEquals(HifzSessionPhase.Training, recovered.view().phase)
            assertEquals(1, recovered.view().tally.again)
            assertEquals(1, HifzRepository.points.value.single().checks.size)
            assertNull(recovered.error)
        } finally { playbackScope.cancel() }
    }

    @Test fun carRevealDoesNotRecordAnAnswerThatHasNotActuallyBeenHeard() {
        val first = point()
        install(first)
        val coordinator = coordinator()
        coordinator.startDaily()
        settle()
        assertTrue(coordinator.reveal(exposeAnswer = false))
        assertFalse(first.verse in HifzLearning.read(context, epochDay(clock)).exposed)
        HifzLearning.recordExposure(context, first.verse, epochDay(clock))
        coordinator.refresh()
        assertFalse(coordinator.view().assisted)
    }

    @Test fun aListReviewUpdatesTheSameDayTotalsAsTheDueReview() {
        install(point(), point(2, 3))
        val coordinator = coordinator()
        coordinator.startDaily()
        reveal(coordinator)
        coordinator.assess(HifzGrade.Held)
        await { !coordinator.savingAnswer && coordinator.view().tally.held == 1 }
        assertTrue(coordinator.startList(listOf(2L)))
        reveal(coordinator)
        coordinator.assess(HifzGrade.Hesitated)
        await { !coordinator.savingAnswer && HifzRepository.points.value[1].checks.isNotEmpty() }
        assertEquals(2, coordinator.dayTally().graded)
    }

    @Test fun carActionsCannotGradeAnUnrevealedOrDifferentQuestion() {
        install(point(), point(2, 3))
        val coordinator = coordinator()
        coordinator.startDaily()
        val player = object : QuranAutoReview.Player {
            override fun foreground() = Unit
            override fun idle() = Unit
            override fun pause() = Unit
            override fun resume() = Unit
            override fun play(list: QuranPlaylist, reciter: String, index: Int, round: Int, position: Long?, surah: Int?) = Unit
            override fun restore(place: String?) = Unit
            override fun refresh() = Unit
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val adapter = QuranAutoReview(context, coordinator, scope, player)
        try {
            reveal(coordinator)
            // After «أظهر», no skip in the car either: the card is answered first.
            assertEquals(0L, adapter.playbackState().actions and android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT)
            assertEquals(0L, adapter.playbackState().actions and android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS)
            adapter.next()
            assertEquals(1L, coordinator.view().point!!.id)
            val oldActions = adapter.playbackState().customActions
            val held = oldActions.single { it.action.endsWith("/held") }.action
            val again = oldActions.single { it.action.endsWith("/again") }.action
            assertTrue(adapter.customAction(held))
            await { !coordinator.savingAnswer && coordinator.view().point?.id == 2L }
            reveal(coordinator)
            assertTrue(adapter.customAction(again))
            assertTrue(HifzRepository.points.value[1].checks.isEmpty())
            assertEquals(1, coordinator.view().tally.graded)
        } finally { scope.cancel() }
    }

    @Test fun phoneControlsForAnotherQuestionCannotSubmitOrPlayTheWrongAnswer() {
        val first = point()
        val second = point(2, 3)
        install(first, second)
        val coordinator = coordinator()
        coordinator.startList(listOf(first.id))
        settle()
        assertTrue(coordinator.reveal(exposeAnswer = false))
        assertTrue(coordinator.startDaily(restart = true))
        reveal(coordinator)
        assertFalse(coordinator.reviewActions.tryGrade(second, HifzGrade.Again))
        coordinator.reviewActions.listen(second)
        settle()
        assertFalse(coordinator.savingAnswer)
        assertTrue(HifzRepository.points.value.all { it.checks.isEmpty() })
        assertTrue(played.isEmpty())
        coordinator.assess(HifzGrade.Held)
        await { !coordinator.savingAnswer && HifzRepository.points.value.first().checks.isNotEmpty() }
        assertEquals(1, coordinator.view().tally.held)
    }

    @Test fun hearingAnAnswerBeforeRevealCannotBecomeAnUnaidedRecall() {
        install(point())
        val coordinator = coordinator()
        coordinator.startDaily()
        coordinator.reviewState.noteExposed(setOf(point().verse), coordinator.reviewActions)
        reveal(coordinator)
        assertTrue(coordinator.view().assisted)
        coordinator.assess(HifzGrade.Held)
        await { !coordinator.savingAnswer && HifzRepository.points.value.single().checks.isNotEmpty() }
        assertEquals(HifzGrade.Hesitated, HifzRepository.points.value.single().checks.single().grade)
        assertEquals(0, coordinator.view().tally.held)
        assertEquals(1, coordinator.view().tally.hesitated)
    }

    @Test fun aListReviewCountsADueCard_andSavesANonDueRightAnswerWithoutMovingItsDates() {
        val due = point()
        val early = point(2, 5, due = epochDay(clock) + 5)
        install(due, early)
        val coordinator = coordinator()
        assertTrue(coordinator.startList(listOf(due.id, early.id)))
        assertEquals(HifzReviewOrigin.List, coordinator.view().origin)
        reveal(coordinator)
        coordinator.assess(HifzGrade.Held)
        await { !coordinator.savingAnswer && coordinator.view().point?.id == early.id }
        assertTrue(HifzRepository.points.value.first { it.id == due.id }.checks.single().counted)
        assertTrue(HifzRepository.points.value.first { it.id == due.id }.dueDay > due.dueDay)
        reveal(coordinator)
        coordinator.assess(HifzGrade.Held)
        await { !coordinator.savingAnswer && coordinator.reviewState.answer(early) != null }
        val saved = HifzRepository.points.value.first { it.id == early.id }
        assertFalse(saved.checks.single().counted)
        assertEquals(early.step, saved.step)
        assertEquals(early.dueDay, saved.dueDay)
        assertEquals(2, coordinator.view().tally.held)
    }

    @Test fun aListReviewGoesOnPastTheChangeOfDay_andResumesWhereItStood() {
        clock = midMorning()
        install(point(due = epochDay(clock) + 5), point(2, 5, due = epochDay(clock) + 5))
        val original = coordinator()
        assertTrue(original.startList())
        reveal(original)
        original.assess(HifzGrade.Held)
        await { !original.savingAnswer && original.view().point?.id == 2L }
        original.pause()
        runBlocking { original.persist() }
        original.dispose()
        clock += 86_400_000L
        val next = coordinator()
        assertTrue(next.hasSession)
        assertTrue(next.listCanContinue())
        assertEquals(1, next.listLeft())
        // The car's «مراجعة الدفتر», or the phone's «تابع المراجعة»: the same list, on from its card.
        assertTrue(next.startList())
        assertEquals(2L, next.view().point!!.id)
        assertEquals(HifzSessionPhase.Question, next.view().phase)
        assertEquals(1, next.view().tally.held)
    }

    @Test fun aCardComeBackToIsAnsweredInTheCar_noGradesOffered() {
        install(point(), point(2, 5))
        val coordinator = coordinator()
        assertTrue(coordinator.startList())
        reveal(coordinator)
        coordinator.assess(HifzGrade.Held)
        await { !coordinator.savingAnswer && coordinator.view().point?.id == 2L }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        try {
            val adapter = adapter(coordinator, scope)
            assertTrue(adapter.playbackState().actions and android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L)
            adapter.previous()
            assertEquals(1L, coordinator.view().point!!.id)
            assertEquals(HifzSessionPhase.Answered, coordinator.view().phase)
            val actions = adapter.playbackState().customActions.map { it.action.substringAfterLast('/') }
            assertTrue(actions.none { it in setOf("held", "hesitated", "again", "reveal") })
            assertTrue(adapter.playbackState().actions and android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT != 0L)
            coordinator.assess(HifzGrade.Again)
            settle()
            assertEquals(1, HifzRepository.points.value.first { it.id == 1L }.checks.size)
        } finally { scope.cancel() }
    }

    @Test fun aForgottenNonDuePointInAListReviewIsASlip() {
        install(point(due = epochDay(clock) + 5))
        val coordinator = coordinator()
        coordinator.startList()
        reveal(coordinator)
        coordinator.assess(HifzGrade.Again)
        await { !coordinator.savingAnswer && HifzRepository.points.value.single().checks.isNotEmpty() }
        val actual = HifzRepository.points.value.single()
        assertEquals(HifzGrade.Again, actual.checks.single().grade)
        assertTrue(actual.fresh > 0)
    }

    @Test fun simultaneousAssessmentCallbacksCannotWriteTwoGrades() {
        install(point())
        val coordinator = coordinator()
        coordinator.startDaily()
        reveal(coordinator)
        coordinator.assess(HifzGrade.Held)
        coordinator.assess(HifzGrade.Again)
        await { !coordinator.savingAnswer && HifzRepository.points.value.single().checks.isNotEmpty() }
        assertEquals(listOf(HifzGrade.Held), HifzRepository.points.value.single().checks.map { it.grade })
        assertEquals(1, coordinator.view().tally.graded)
    }

    @Test fun journalRecoveryBeforeTheNotebookWriteAppliesTheExplicitAnswerOnce() = recoverJournal(false)
    @Test fun journalRecoveryAfterTheNotebookWriteDoesNotApplyTheAnswerAgain() = recoverJournal(true)

    private fun recoverJournal(alreadyWritten: Boolean) {
        val first = point()
        install(first)
        val pausedScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher())
        val coordinator = coordinator(pausedScope)
        coordinator.startDaily()
        reveal(coordinator)
        coordinator.assess(HifzGrade.Held)
        runBlocking { coordinator.persist() }
        val pending = JSONObject(context.getSharedPreferences("hifz_shared_session", Context.MODE_PRIVATE).getString("session", null)!!)
            .getJSONObject("pending")
        if (alreadyWritten) assertTrue(HifzRepository.gradeReview(context, first, HifzGrade.Held, pending.getLong("day"), pending.getLong("at")))
        coordinator.dispose()
        val recovered = coordinator()
        assertEquals(1, HifzRepository.points.value.single().checks.size)
        assertEquals(1, recovered.view().tally.held)
        assertFalse(recovered.savingAnswer)
        assertTrue(recovered.paused)
    }

    @Test fun aDeletedPointIsNeverResurrectedByARecoveredAnswer() {
        val first = point()
        install(first)
        val original = coordinator(CoroutineScope(SupervisorJob() + StandardTestDispatcher()))
        original.startDaily()
        reveal(original)
        original.assess(HifzGrade.Held)
        runBlocking { original.persist() }
        original.dispose()
        HifzRepository.delete(context, first.id)
        val recovered = coordinator()
        assertTrue(HifzRepository.points.value.isEmpty())
        assertEquals(0, recovered.view().tally.graded)
        assertEquals(HifzSessionProblemKind.PointChanged, recovered.problem!!.kind)
        assertFalse(recovered.problem!!.retrySave)
    }

    @Test fun aSessionSurvivesRecreationWithoutAutoplayAndKeepsTheOrdinaryListeningPlace() {
        install(point())
        val coordinator = coordinator()
        QuranAudioController.publish(QuranPlaybackState(surah = 1, positionMs = 20_000L))
        coordinator.startDaily()
        coordinator.cue()
        val list = played.single()
        coordinator.notePlayback(QuranPlaybackState(surah = 67, playlist = list, positionMs = 12_345L, playlistRound = 1), force = true)
        coordinator.pause()
        runBlocking { coordinator.persist() }
        coordinator.dispose()
        played.clear()
        val recovered = coordinator()
        assertEquals(12_345L, recovered.savedClipPosition())
        assertEquals(list.requestId, recovered.resumableClip()!!.first.requestId)
        assertTrue(recovered.reviewReturn.value!!.contains("|1|20000|"))
        assertTrue(played.isEmpty())
        assertFalse(recovered.active)
    }

    @Test fun aWriteFailureLeavesTheQuestionUnansweredAndRetryIsIdempotent() {
        install(point())
        val coordinator = coordinator()
        coordinator.startDaily()
        reveal(coordinator)
        val collision = File(notebook.parentFile, "hifz.json.new").apply { mkdirs() }
        File(collision, "occupied").writeText("blocked")
        try {
            coordinator.assess(HifzGrade.Held)
            await { !coordinator.busy && coordinator.error != null }
            assertEquals(HifzSessionProblemKind.AnswerSave, coordinator.problem!!.kind)
            assertTrue(coordinator.problem!!.retrySave)
            coordinator.audioError("تعذّر تشغيل التلاوة.")
            assertEquals(HifzSessionProblemKind.AnswerSave, coordinator.problem!!.kind)
            coordinator.dismissError()
            assertNotNull("Closing the warning must not hide an answer still waiting to be saved", coordinator.problem)
            assertEquals(0, coordinator.view().tally.graded)
            assertTrue(HifzRepository.points.value.single().checks.isEmpty())
            assertTrue(coordinator.savingAnswer)
        } finally { collision.deleteRecursively() }
        coordinator.retry()
        await { !coordinator.savingAnswer && HifzRepository.points.value.single().checks.isNotEmpty() }
        assertEquals(1, coordinator.view().tally.held)
        assertEquals(1, HifzRepository.points.value.single().checks.size)
    }

    @Test fun midnightDoesNotReplaceAnUnsavedAnswerWarningAndRetryKeepsItsOriginalDay() {
        clock = midMorning()
        val yesterday = epochDay(clock)
        install(point(), point(2, 5))
        val coordinator = coordinator()
        coordinator.startDaily()
        reveal(coordinator)
        val collision = File(notebook.parentFile, "hifz.json.new").apply { mkdirs() }
        File(collision, "occupied").writeText("blocked")
        try {
            coordinator.assess(HifzGrade.Held)
            await { !coordinator.busy && coordinator.error != null }
            clock += 86_400_000L
            coordinator.refresh()
            assertEquals(HifzSessionProblemKind.AnswerSave, coordinator.problem!!.kind)
            assertTrue(coordinator.hasSession)
            assertTrue(coordinator.savingAnswer)
        } finally { collision.deleteRecursively() }
        coordinator.retry()
        await { !coordinator.savingAnswer && !coordinator.hasSession }
        assertNull(coordinator.error)
        assertEquals(yesterday, HifzRepository.points.value.first().checks.single().day)
        assertEquals(0, coordinator.dayTally().graded)
        assertTrue(coordinator.startDaily())
        assertEquals(listOf(2L), coordinator.reviewIds.value)
    }

    @Test fun aPositionSaveFailureCanBeRetriedWithoutChangingAnswers() {
        install(point())
        val stored = context.getSharedPreferences("hifz_shared_session", Context.MODE_PRIVATE)
        var failWrites = false
        val preferences = object : SharedPreferences by stored {
            override fun edit(): SharedPreferences.Editor {
                val editor = stored.edit()
                return object : SharedPreferences.Editor by editor {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        editor.putString(key, value)
                        return this
                    }
                    override fun commit(): Boolean = if (failWrites) false else editor.commit()
                }
            }
        }
        val sessionContext = object : ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                if (name == "hifz_shared_session") preferences else super.getSharedPreferences(name, mode)
        }
        val coordinator = coordinator(sessionContext = sessionContext)
        coordinator.startDaily()
        runBlocking { coordinator.persist() }
        failWrites = true
        coordinator.persistAsync()
        await { coordinator.problem?.kind == HifzSessionProblemKind.PositionSave }
        assertTrue(coordinator.problem!!.retrySave)
        assertFalse(coordinator.savingAnswer)
        assertTrue(HifzRepository.points.value.single().checks.isEmpty())
        failWrites = false
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        try {
            val adapter = adapter(coordinator, scope)
            assertTrue(adapter.customAction(adapter.playbackState().customActions.single { it.action.endsWith("/retry") }.action))
            await { coordinator.problem == null }
            assertEquals(HifzSessionMode.Review.name, JSONObject(stored.getString("session", null)!!).getString("mode"))
            assertEquals(HifzReviewOrigin.Daily.name, JSONObject(stored.getString("session", null)!!).getString("origin"))
            assertTrue(HifzRepository.points.value.single().checks.isEmpty())
        } finally { scope.cancel() }
    }
}
