package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.content.Intent
import android.telephony.TelephonyManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.QiblaMethod
import com.tunisianprayertimes.R
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.place.ZoneSource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
class QiblaCardTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>(StandardTestDispatcher())

    private val context: Application
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun inTunisia_withoutLocationPermission_showsBearingFromSelectedDelegation() {
        setNetworkCountry("tn")
        val delegationLabel = context.getString(R.string.qibla_location_selected, "مدينة تونس")
        showCardForTunis()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(delegationLabel).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText(delegationLabel).assertExists()
        compose.onNodeWithTag(TestTags.QIBLA_BEARING_VALUE)
            .assertTextEquals(context.getString(R.string.qibla_degrees_value, 113.0))
        compose.onNodeWithText(context.getString(R.string.qibla_location_permission_required)).assertExists()
        // While the delegation loads, the status line must not claim the location is missing.
        compose.onNodeWithText(context.getString(R.string.qibla_location_required)).assertDoesNotExist()
    }

    @Test
    fun abroad_withoutLocationPermission_doesNotFallBackToTheTunisianDelegation() {
        setNetworkCountry("fr")
        val permissionHint = context.getString(R.string.qibla_location_permission_required)
        showCardForTunis()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(permissionHint).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText(context.getString(R.string.qibla_location_selected, "مدينة تونس")).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.qibla_degrees_value, 113.0)).assertDoesNotExist()
        val locationRequired = context.getString(R.string.qibla_location_required)
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(locationRequired).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(locationRequired).assertExists()
    }

    @Test
    fun changingToAnIneligibleSavedPlace_clearsThePreviousBearing() {
        setNetworkCountry("tn")
        val revision = mutableIntStateOf(TUNIS_DELEGATION_ID)
        showCardForTunis { revision.intValue }
        waitForBearing(113.0)

        compose.runOnIdle {
            PrefsManager.setPlace(context, paris, "Paris", fromGps = false)
            revision.intValue = -1
        }

        assertNoBearing()
    }

    @Test
    fun resumingInAnotherCountry_clearsTheSavedCityBearing() {
        setNetworkCountry("tn")
        showCardForTunis()
        waitForBearing(113.0)

        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        setNetworkCountry("fr")
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)

        assertNoBearing()
    }

    @Test
    fun networkCountryChanges_updateTheOpenCard() {
        setNetworkCountry("tn")
        showCardForTunis()
        waitForBearing(113.0)

        setNetworkCountry("fr")
        context.sendBroadcast(Intent(TelephonyManager.ACTION_NETWORK_COUNTRY_CHANGED))
        assertNoBearing()

        setNetworkCountry("tn")
        context.sendBroadcast(Intent(TelephonyManager.ACTION_NETWORK_COUNTRY_CHANGED))
        waitForBearing(113.0)
    }

    @Test
    fun timeZoneChanges_updateTheOpenCardWithoutAMobileNetwork() {
        val originalZone = TimeZone.getDefault()
        try {
            setNetworkCountry("")
            TimeZone.setDefault(TimeZone.getTimeZone("Africa/Tunis"))
            showCardForTunis()
            waitForBearing(113.0)

            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"))
            context.sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))

            assertNoBearing()
        } finally {
            TimeZone.setDefault(originalZone)
        }
    }

    @Test
    fun methodChoice_staysOutOfTheWayUntilOpened() {
        setNetworkCountry("tn")
        showCardForTunis()
        waitForBearing(113.0)

        compose.onNodeWithTag(TestTags.QIBLA_SETTINGS_BUTTON).assertHasClickAction()
        compose.onNodeWithText(context.getString(R.string.qibla_method_standard)).assertDoesNotExist()
        // The choice itself, and the chip for the less common method, only appear on demand.
        compose.onNodeWithTag(TestTags.QIBLA_METHOD_RHUMB_LINE).assertDoesNotExist()
        compose.onNodeWithTag(TestTags.QIBLA_METHOD_CHIP).assertDoesNotExist()
    }

    @Test
    fun switchingToTheRhumbLine_explainsTheDifferenceAndRemembersTheChoice() {
        setNetworkCountry("tn")
        showCardForTunis()
        waitForBearing(113.0)

        compose.onNodeWithTag(TestTags.QIBLA_SETTINGS_BUTTON).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(TestTags.QIBLA_METHOD_GREAT_CIRCLE).assertIsSelected()
        // In Tunis the two methods part by about 8°, and the sheet says so before the switch.
        compose.onNodeWithText(context.getString(R.string.qibla_method_difference, 8)).assertExists()
        val details = context.getString(R.string.qibla_method_info_text)
        val infoLabel = context.getString(R.string.info_about_topic, context.getString(R.string.qibla_method_info_title))
        compose.onNodeWithText(details).assertDoesNotExist()
        compose.onNodeWithContentDescription(infoLabel).performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText(details).assertExists()
        compose.onNodeWithText(context.getString(R.string.prayer_control_close)).performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag(TestTags.QIBLA_METHOD_GREAT_CIRCLE).assertIsSelected()
        // The sheet has a window of its own, which Robolectric's injected touches do not reach: the choice is made
        // through its click action, as TalkBack makes it.
        compose.onNodeWithTag(TestTags.QIBLA_METHOD_RHUMB_LINE).performSemanticsAction(SemanticsActions.OnClick)

        waitForBearing(121.0)
        compose.onNodeWithTag(TestTags.QIBLA_METHOD_RHUMB_LINE).assertIsSelected()
        compose.onNodeWithTag(TestTags.QIBLA_METHOD_CHIP).assertExists()
        assertEquals(QiblaMethod.RhumbLine, PrefsManager.getQiblaMethod(context))
    }

    @Test
    fun savedRhumbLineChoice_isUsedAndFlaggedWhenTheCardOpens() {
        setNetworkCountry("tn")
        PrefsManager.setQiblaMethod(context, QiblaMethod.RhumbLine)
        showCardForTunis()
        waitForBearing(121.0)

        compose.onNodeWithTag(TestTags.QIBLA_METHOD_CHIP).assertExists()
    }

    /** The card reads the saved place (6.8): Tunis's delegation here. */
    private fun showCardForTunis(placeRevision: () -> Int = { TUNIS_DELEGATION_ID }) {
        PrefsManager.setDelegationId(context, TUNIS_DELEGATION_ID)
        compose.setContent { QiblaCard(placeRevision = placeRevision()) }
    }

    @Test
    fun abroad_withoutLocationPermission_usesTheSelectedPlaceWhereThePhoneIs() {
        // Plan 6.8: the saved place stands in wherever the network country matches it, not only in Tunisia.
        setNetworkCountry("fr")
        PrefsManager.setPlace(context, paris, "باريس", fromGps = false)
        val label = context.getString(R.string.qibla_location_selected, "باريس")
        compose.setContent { QiblaCard(placeRevision = -1) }
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(label).assertExists()
    }

    private fun waitForBearing(degrees: Double) {
        val expected = context.getString(R.string.qibla_degrees_value, degrees)
        compose.waitUntil(timeoutMillis = 10_000) {
            runCatching { compose.onNodeWithTag(TestTags.QIBLA_BEARING_VALUE).assertTextEquals(expected) }.isSuccess
        }
    }

    private fun assertNoBearing() {
        compose.onNodeWithTag(TestTags.QIBLA_BEARING_VALUE).assertTextEquals("\u200E--°")
        compose.onNodeWithText(context.getString(R.string.qibla_location_required)).assertExists()
    }

    private fun setNetworkCountry(countryIso: String) {
        val telephonyManager = context.getSystemService(TelephonyManager::class.java)
        Shadows.shadowOf(telephonyManager).setNetworkCountryIso(countryIso)
    }

    private companion object {
        const val TUNIS_DELEGATION_ID = 615
        val paris = PrayerPlace.Coordinates(
            latE5 = 4885660, lngE5 = 235220, zoneId = "Europe/Paris",
            zoneSource = ZoneSource.CATALOGUE, countryCode = "FR",
        )
    }
}
