package com.tunisianprayertimes

import kotlinx.coroutines.test.StandardTestDispatcher
import android.Manifest
import android.content.Context
import android.location.Location
import android.graphics.Bitmap
import android.os.SystemClock
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.ui.TestTags
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

/** Device UI tests inject public test coordinates; they never access real GPS. */
@RunWith(AndroidJUnit4::class)
class NeighborhoodPickerInstrumentedTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private var coordinate = 36.8428 to 10.1465
    @Volatile private var hasRecentFix = false
    private val prepare = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE).edit()
                    .clear().putBoolean("first_launch_done", true).putBoolean("silence_enabled", false)
                    .commit()
                DelegationLocator.locationProvider = object : DelegationLocationProvider {
                    private fun point() = Location("test").apply {
                        latitude = coordinate.first
                        longitude = coordinate.second
                        time = System.currentTimeMillis()
                        accuracy = 5f
                    }
                    override suspend fun findCurrentLocation(context: Context, permissionState: LocationPermissionState) = point()
                    override suspend fun findRecentLocation(context: Context, permissionState: LocationPermissionState) =
                        if (hasRecentFix) point() else null
                    override suspend fun findFreshLocation(context: Context, permissionState: LocationPermissionState) = point()
                }
                try { base.evaluate() } finally { DelegationLocator.resetLocationProviderForTests() }
            }
        }
    }
    private val compose = createAndroidComposeRule<MainActivity>(StandardTestDispatcher())
    @get:Rule val rules: RuleChain = RuleChain.outerRule(prepare)
        .around(GrantPermissionRule.grant(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        .around(compose)

    private fun pressGpsAndExpect(name: String) {
        compose.onNodeWithTag(TestTags.LOCATION_PICKER).performScrollTo()
        compose.onNodeWithContentDescription(context.getString(R.string.gps_auto_detect)).performClick()
        compose.waitUntil(15_000) { PrefsManager.getLocationSelection(context).name == name }
        compose.onNode(hasText(name) and hasAnyAncestor(hasTestTag(TestTags.LOCATION_PICKER))).assertIsDisplayed()
    }

    private fun saveScreenshot(name: String) {
        val screenshot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        File(context.getExternalFilesDir(null), name).outputStream().use {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        screenshot.recycle()
    }

    @Test fun pickerOpensGroupedBeforeAnyGpsLookup() {
        val selectedSource = PrefsManager.getDelegationId(context)
        val governor = GouvernoratRepository.loadAll(context).first { gov -> gov.delegations.any { it.id == selectedSource } }
        compose.onNodeWithTag(TestTags.LOCATION_PICKER).performScrollTo()
        val openButton = hasClickAction() and hasAnyAncestor(hasTestTag(TestTags.LOCATION_PICKER)) and
            !hasContentDescription(context.getString(R.string.gps_auto_detect))
        val start = SystemClock.elapsedRealtime()
        compose.onNode(openButton).performClick()
        compose.onNodeWithTag("locality_list").assertIsDisplayed()
        compose.onNodeWithTag("locality_governorate_${governor.id}").assertIsDisplayed().assertTextEquals(governor.nomAr)
        val firstOpenMs = SystemClock.elapsedRealtime() - start
        compose.onNodeWithText("OpenStreetMap", substring = true).assertDoesNotExist()
        compose.onNodeWithText("CC BY", substring = true).assertDoesNotExist()
        saveScreenshot("neighborhood-grouped-picker.png")

        compose.onNodeWithTag("locality_search").performTextInput("بوعرادة")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("locality_row_osm:relation:7125031").fetchSemanticsNodes().isNotEmpty()
        }
        val bouaradaGovernor = LocalityRepository.loadAll(context).first { it.id == "osm:relation:7125031" }.governorateId
        compose.onNodeWithTag("locality_governorate_$bouaradaGovernor").assertIsDisplayed()
        hasRecentFix = true
        compose.onNodeWithTag("locality_row_osm:relation:7125031").performClick()
        compose.onNode(hasText("بوعرادة") and hasAnyAncestor(hasTestTag(TestTags.LOCATION_PICKER))).assertIsDisplayed()

        val reopenStart = SystemClock.elapsedRealtime()
        compose.onNode(hasText("بوعرادة") and hasAnyAncestor(hasTestTag(TestTags.LOCATION_PICKER))).performClick()
        compose.onNodeWithTag("locality_list").assertIsDisplayed()
        val reopenMs = SystemClock.elapsedRealtime() - reopenStart
        val timing = "{\"firstOpenMs\":$firstOpenMs,\"reopenMs\":$reopenMs}"
        File(context.getExternalFilesDir(null), "neighborhood-picker-timings.json").writeText(timing)
        println("PICKER_TIMING $timing")
    }

    @Test fun gpsButtonShowsNeighborhoodAndKeepsTimetableInBackground() {
        pressGpsAndExpect("المنار")
        assertEquals(GouvernoratRepository.findNearestDelegation(context, coordinate.first, coordinate.second)?.id,
            PrefsManager.getDelegationId(context))
        val timetable = GouvernoratRepository.findDelegationById(context, PrefsManager.getDelegationId(context))!!
        compose.onNode(hasText(timetable.nomAr) and hasAnyAncestor(hasTestTag(TestTags.LOCATION_PICKER))).assertDoesNotExist()
        saveScreenshot("neighborhood-gps.png")
    }

    @Test fun megrineSearchMergesDuplicateAreasAndKeepsGpsSelectionHighlighted() {
        coordinate = 36.767638 to 10.223168
        pressGpsAndExpect("مقرين الرياض")
        assertEquals("osm:relation:7174626", PrefsManager.getLocationSelection(context).localityId)
        compose.onNode(hasText("مقرين الرياض") and hasAnyAncestor(hasTestTag(TestTags.LOCATION_PICKER))).performClick()
        compose.onNodeWithTag("locality_search").performTextInput("megrine")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("locality_list").fetchSemanticsNodes().isNotEmpty() }
        val riadh = "locality_row_osm:relation:7174626"
        compose.onNodeWithTag("locality_list").performScrollToNode(hasTestTag(riadh))
        compose.onNodeWithTag(riadh).assertIsDisplayed().assertIsSelected()
        compose.onNode(hasText("معتمدية مقرين") and hasAnyAncestor(hasTestTag(riadh)), useUnmergedTree = true).assertIsDisplayed()
        compose.onAllNodes(hasText("مقرين الرياض") and hasAnyAncestor(hasTestTag("locality_list"))).assertCountEquals(1)
        compose.onNodeWithTag("locality_row_osm:way:124689902").assertDoesNotExist()
        saveScreenshot("megrine-picker-fixed.png")

        val sidiRezig = "locality_row_osm:relation:7174613"
        compose.onNodeWithTag("locality_list").performScrollToNode(hasTestTag(sidiRezig))
        compose.onNodeWithTag(sidiRezig).assertIsDisplayed()
        compose.onNode(hasText("معتمدية مقرين") and hasAnyAncestor(hasTestTag(sidiRezig)), useUnmergedTree = true).assertIsDisplayed()
        compose.onAllNodes(hasText("سيدي رزيق") and hasAnyAncestor(hasTestTag("locality_list"))).assertCountEquals(1)
        compose.onNodeWithTag("locality_row_osm:way:103565487").assertDoesNotExist()
        compose.onNodeWithTag(sidiRezig).performClick()
        compose.waitUntil(5_000) { PrefsManager.getLocationSelection(context).name == "سيدي رزيق" }
        assertEquals(448, PrefsManager.getDelegationId(context))
    }

    @Test fun labelRefreshesForBackgroundMoveWithUnchangedTimetable() {
        coordinate = 36.810562 to 10.146875
        pressGpsAndExpect("بوشوشة")
        coordinate = 36.81232 to 10.126314
        hasRecentFix = true
        assertFalse(runBlocking { DelegationLocator.updateDelegationFromLastLocation(context) })
        compose.waitUntil(5_000) { PrefsManager.getLocationSelection(context).name == "قصر السعيد" }
        compose.onNode(hasText("قصر السعيد") and hasAnyAncestor(hasTestTag(TestTags.LOCATION_PICKER))).assertIsDisplayed()
        assertEquals(394, PrefsManager.getDelegationId(context))
        saveScreenshot("neighborhood-background-update.png")
    }

    @Test fun backgroundMoveRefreshesDisplayedPrayerTimesAndNeighborhood() {
        pressGpsAndExpect("المنار")
        val initialSource = PrefsManager.getDelegationId(context)
        val destination = 36.3426978 to 9.6190025
        val destinationSource = GouvernoratRepository.findNearestDelegation(context, destination.first, destination.second)!!.id
        assertNotEquals(initialSource, destinationSource)
        val today = LocalDate.now(PrayerPlace.Inm(initialSource).zone)
        val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.US).withZone(ZoneId.systemDefault())
        fun prayerTimes(source: Int): Map<Prayer, String> {
            return PrayerTimesRepository.prayerOccurrences(context, today, PrayerPlace.Inm(source))
                .associate { it.prayer to clock.format(it.at) }
        }
        val before = prayerTimes(initialSource)
        val after = prayerTimes(destinationSource)
        val prayer = before.keys.first { before.getValue(it) != after.getValue(it) }
        val rowTag = "today_time_${prayer.name}"
        val initialTime = hasText(before.getValue(prayer), substring = true)
        val destinationTime = hasText(after.getValue(prayer), substring = true)
        compose.onNodeWithTag(rowTag).performScrollTo().assertIsDisplayed().assert(initialTime)

        coordinate = destination
        hasRecentFix = true
        assertTrue(runBlocking { DelegationLocator.updateDelegationFromLastLocation(context) })
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag(rowTag) and destinationTime)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(rowTag).assertIsDisplayed().assert(destinationTime)
        assertEquals(destinationSource, PrefsManager.getDelegationId(context))
        compose.onNodeWithTag(TestTags.LOCATION_PICKER).performScrollTo()
        compose.onNode(hasText("بوعرادة") and hasAnyAncestor(hasTestTag(TestTags.LOCATION_PICKER))).assertIsDisplayed()
    }

    @Test fun gpsUsesReviewedBouaradaSectorOffline() {
        coordinate = 36.3426978 to 9.6190025
        pressGpsAndExpect("بوعرادة")
        assertEquals("osm:relation:7125031", PrefsManager.getLocationSelection(context).localityId)
        assertEquals(GouvernoratRepository.findNearestDelegation(context, coordinate.first, coordinate.second)?.id,
            PrefsManager.getDelegationId(context))
        saveScreenshot("neighborhood-bouarada-gps.png")
    }

    @Test fun conflictingImadasNeverShowAnArbitraryNameOrKeepPreviousNeighborhood() {
        pressGpsAndExpect("المنار")
        coordinate = 36.7729145 to 10.22312332076763
        compose.onNodeWithContentDescription(context.getString(R.string.gps_auto_detect)).performClick()
        compose.waitUntil(15_000) {
            val saved = PrefsManager.getLocationSelection(context)
            saved.fromGps && saved.name == null && saved.localityId == null
        }
        assertNull(PrefsManager.getLocationSelection(context).name)
        val source = requireNotNull(GouvernoratRepository.findNearestDelegation(context, coordinate.first, coordinate.second))
        compose.onNode(hasText(source.nomAr) and
            hasAnyAncestor(hasTestTag(TestTags.LOCATION_PICKER))).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.location_neighborhood_unavailable)).assertIsDisplayed()
        assertEquals(source.id, PrefsManager.getDelegationId(context))
        saveScreenshot("neighborhood-conflict-fallback.png")
    }

    @Test fun manuallySelectingAPolygonNamePreservesItsName() {
        pressGpsAndExpect("المنار")
        compose.onNode(hasText("المنار") and hasAnyAncestor(hasTestTag(TestTags.LOCATION_PICKER))).performClick()
        compose.onNodeWithTag("locality_search").performTextInput("خزندار")
        val result = hasText("خزندار") and !hasSetTextAction()
        compose.waitUntil(15_000) { compose.onAllNodes(result).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(result).assertIsDisplayed()
        val governorId = LocalityRepository.loadAll(context).first { it.name == "خزندار" }.governorateId
        compose.onNodeWithTag("locality_governorate_$governorId").assertIsDisplayed()
        compose.onNodeWithText("OpenStreetMap", substring = true).assertDoesNotExist()
        compose.onNodeWithText("CC BY", substring = true).assertDoesNotExist()
        saveScreenshot("neighborhood-search.png")
        compose.onNode(result).performClick()
        compose.waitUntil(5_000) { PrefsManager.getLocationSelection(context).name == "خزندار" }
        assertFalse(PrefsManager.getLocationSelection(context).fromGps)
        assertEquals(396, PrefsManager.getDelegationId(context))
        compose.onNode(hasText("خزندار") and hasAnyAncestor(hasTestTag(TestTags.LOCATION_PICKER))).assertIsDisplayed()
    }
}
