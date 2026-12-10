package com.tunisianprayertimes.remembrance

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.OfficialDateTestStore
import com.tunisianprayertimes.RamadanOverrideChecker
import com.tunisianprayertimes.adhkar.DeathRemembranceTexts
import com.tunisianprayertimes.quran.QuranRepository
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h640dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeathRemembranceNotificationTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun scheduledNotificationsShowHadithsAndKeepTheirExactDestination() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val preferences = context.getSharedPreferences("death_remembrance", Context.MODE_PRIVATE)
        preferences.edit().putBoolean("enabled", true).putString("frequency", "daily").apply()
        val manager = context.getSystemService(NotificationManager::class.java)
        val rotation = AdviceCatalogue.get(context).rotation
        val repentance = "إِنَّ اللَّهَ عَزَّ وَجَلَّ يَبْسُطُ يَدَهُ بِاللَّيْلِ لِيَتُوبَ مُسِيءُ النَّهَارِ"
        val cases = listOf(
            Triple("tirmidhi_2307", "أَكْثِرُوا ذِكْرَ هَاذِمِ اللَّذَّاتِ", true),
            Triple("yasin_11", "إحداهما تحطُّ خطيئةً، والأخرى ترفعُ درجةً", true),
            Triple("muslim_2759", repentance, true),
            Triple("C315", "وَمَنْ سَتَرَ مُسْلِمًا سَتَرَهُ اللَّهُ فِي الدُّنْيَا وَالآخِرَةِ", false),
            Triple("ahmad_3712", "أن تجعل القرآن ربيع قلبي، ونور صدري، وجلاء حزني، وذهاب همّي", false),
            Triple("muslim_2759", repentance, false),
        )
        cases.forEachIndexed { index, (id, excerpt, showFullHadith) ->
            if (index == cases.lastIndex) RuntimeEnvironment.setFontScale(2f)
            val rotationIndex = rotation.indexOfFirst { it.id == id }
            val item = rotation[rotationIndex]
            preferences.edit().putLong("editorial_advice_index", rotationIndex.toLong()).apply()
            val day = LocalDate.of(2026, 12, 1).plusDays(index.toLong())
            val midnight = day.atStartOfDay(ZoneId.of("Africa/Tunis")).toInstant()
            val moment = requireNotNull(DeathReminder.next(context, midnight))
            assertEquals(day, moment.day)
            DeathReminder.refresh(context, moment.at)
            val notification = manager.activeNotifications.single { it.notification.channelId == DeathReminder.CHANNEL_ID }.notification
            assertEquals("انصحني", manager.getNotificationChannel(DeathReminder.CHANNEL_ID).name)
            assertEquals(item.title, notification.extras.getCharSequence(Notification.EXTRA_TITLE))
            assertEquals(excerpt, notification.extras.getCharSequence(Notification.EXTRA_TEXT))
            val expanded = if (showFullHadith) AdviceEvidenceIndex.forCard(context, item).first { !it.quran }.text else excerpt
            assertEquals(expanded, notification.extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
            val tap = shadowOf(notification.contentIntent).savedIntent
            assertEquals(DeathRemembranceActivity::class.java.name, tap.component?.className)
            assertEquals(item.id, tap.getStringExtra(DeathRemembranceActivity.EXTRA_READING_ID))
            assertEquals("remembrance://reading/$id", tap.dataString)
            assertReadingOnCard(tap, item)
        }
    }

    @Test
    fun scheduledQuranAdviceShowsCompleteVersesOrTitleRelatedExcerpts() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val preferences = context.getSharedPreferences("death_remembrance", Context.MODE_PRIVATE)
        preferences.edit().putBoolean("enabled", true).putString("frequency", "daily").apply()
        val manager = context.getSystemService(NotificationManager::class.java)
        val rotation = AdviceCatalogue.get(context).rotation
        val quran = QuranRepository.load(context)
        val isra = requireNotNull(quran.verse(17, 53)).mushafText
        val israExcerpt = "يَقُولُواْ ٱُ۬لَّتِى هِىَ أَحْسَنُۚ"
        val ikhlas = requireNotNull(quran.verse(112, 1)).mushafText
        val altruism = "وَيُؤْثِرُونَ عَلَىٰ أَنفُسِهِمْ وَلَوْ كَانَ بِهِمْ خَصَاصَةࣱۚ"
        val cases = listOf(
            Triple("al_isra_53", israExcerpt, isra),
            Triple("C200", altruism, altruism),
            Triple("C313", ikhlas, ikhlas),
        )
        cases.forEachIndexed { index, (id, collapsed, expanded) ->
            RuntimeEnvironment.setFontScale(if (index == 0) 1f else 2f)
            val rotationIndex = rotation.indexOfFirst { it.id == id }
            val item = rotation[rotationIndex]
            preferences.edit().putLong("editorial_advice_index", rotationIndex.toLong()).apply()
            val midnight = LocalDate.of(2026, 12, 1).plusDays(index.toLong())
                .atStartOfDay(ZoneId.of("Africa/Tunis")).toInstant()
            DeathReminder.refresh(context, requireNotNull(DeathReminder.next(context, midnight)).at)

            val notification = manager.activeNotifications.single { it.notification.channelId == DeathReminder.CHANNEL_ID }.notification
            assertEquals(collapsed, notification.extras.getCharSequence(Notification.EXTRA_TEXT))
            assertEquals(expanded, notification.extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
            val tap = shadowOf(notification.contentIntent).savedIntent
            assertEquals("remembrance://reading/$id", tap.dataString)
            assertReadingOnCard(tap, item)
        }
    }

    @Test
    fun anExistingMutedChannelGetsTheNewNameEvenWhenRemindersAreOff() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(DeathReminder.CHANNEL_ID, "ذكر الموت", NotificationManager.IMPORTANCE_NONE))
        DeathReminder.refresh(context)
        val channel = manager.getNotificationChannel(DeathReminder.CHANNEL_ID)
        assertEquals("انصحني", channel.name)
        assertEquals(NotificationManager.IMPORTANCE_NONE, channel.importance)
    }

    @Test
    fun aDateOnlyNotificationFromThe28DayRotationStillOpensItsOriginalReading() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val firstDate = LocalDate.of(2026, 11, 25)
        val samples = mapOf(
            firstDate to AdviceCard("ibnmajah_4171", "صلِّ صلاة مودّع",
                "سنن ابن ماجه ٤١٧١؛ حسّنه الألباني؛ وانظر السلسلة الصحيحة ٤٠١"),
            firstDate.plusDays(1) to AdviceCard("surah_asr", "استثمر وقتك", "العصر 1–3"),
            firstDate.plusDays(19) to AdviceCard("az_zumar_29_30", "إصلاح ما بيننا", "الزمر 29–30"),
        )
        samples.forEach { (date, card) ->
            val oldTap = Intent(context, DeathRemembranceActivity::class.java)
                .putExtra(DeathRemembranceActivity.EXTRA_EPOCH_DAY, date.toEpochDay())
            assertReadingOnCard(oldTap, card)
        }
    }

    @Test
    fun oldExactIdsOpenTheirOwnTitleAndSource() {
        listOf(
            AdviceCard("yasin_11", "امشِ إلى المسجد، فخُطاك ترفع درجاتك", "صحيح مسلم 666"),
            AdviceCard("A022", "صِلْ أقاربك وإن قطعوك", "صحيح البخاري 5991"),
            AdviceCard("A030", "لا تغضب", "صحيح البخاري، ٦١١٦"),
            AdviceCard("C141", "إذا اشتدَّ همُّك، فالجأ إلى الصلاة", "سورة البقرة، الآية ١٥٢"),
            AdviceCard("C288", "أعطِ العامل أجره كاملًا", "صحيح البخاري ٢٢٢٧"),
            AdviceCard("C304", "رُدَّ الحقوق إلى أصحابها قبل يوم الحساب", "صحيح البخاري، ٢٤٤٩"),
            AdviceCard("C315", "استر عيبَ أخيك، يسترك الله", "صحيح مسلم 2699"),
            AdviceCard("muslim_2621", "لا تقل: لن يغفر الله لفلان", "صحيح مسلم 2621"),
            AdviceCard("bukhari_4686", "الله يُمهل الظالم، ولا يغفل عن ظلمه", "صحيح البخاري 4686"),
            AdviceCard("C413", "الصبر لا يعني كتمان الألم", "صحيح البخاري، ٥٦٦٦"),
            AdviceCard("C144", "خُذ بما يهديك إليه القرآن", "سورة الزمر، الآية 17 · رواية قالون"),
            AdviceCard("C200", "آثِر غيرك، ولو كنتَ محتاجًا", "سورة الحشر، الآية ٩"),
            AdviceCard("C242", "اجعل لغيرك نصيبًا ممّا تعلّمتَ من دينك", "صحيح البخاري ٣٤٦١"),
            AdviceCard("C364", "كُن سببًا في وحدة المسلمين، لا في تفرّقهم", "سورة آل عمران، الآية ١٠٣"),
            AdviceCard("C212", "أحسِن إلى من أساء إليك", "سورة فصلت، الآية 33 · رواية قالون"),
            AdviceCard("tabarani_5941", "تذكّر الموت", "الطبراني 5941"),
            AdviceCard("C208", "تذكّر الموت", "جامع الترمذي، 2307"),
            AdviceCard("tirmidhi_2307", "تذكّر الموت، واستعدّ للقاء الله", "جامع الترمذي، ٢٣٠٧ · سورة الحشر، الآية ١٨"),
            AdviceCard("surah_asr", "استثمر وقتك", "العصر 1–3"),
        ).forEach { assertReadingOnCard(exactTap(it.id), it) }
    }

    @Test
    fun deletedNotificationIdsOpenTheBrowsableAdviceCard() {
        val deleted = mapOf("C430" to "أطفئ النار قبل أن تنام", "C436" to "ارفع من الركوع بعد إمامك")
        deleted.forEach { (id, title) ->
            val activity = Robolectric.buildActivity(DeathRemembranceActivity::class.java, exactTap(id)).setup()
            try {
                compose.onNodeWithText("انصحني").assertIsDisplayed()
                compose.onNodeWithText("نصيحة أخرى").performClick()
                compose.onNodeWithText(title).assertDoesNotExist()
            } finally {
                activity.pause().stop().destroy()
            }
        }
    }

    @Test
    fun aCorrectionThatMakesTodayEidRemovesTodaysVisibleReminder() = OfficialDateTestStore().use { store ->
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        context.getSharedPreferences("death_remembrance", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", true).putString("frequency", "daily").apply()
        fun setEid(date: LocalDate) {
            store.publish(RamadanOverrideChecker.RamadanOverride(1447, null, date, null))
        }
        val day = LocalDate.of(2026, 3, 21)
        setEid(day.minusDays(1))
        val moment = requireNotNull(DeathReminder.next(context, day.atStartOfDay(ZoneId.of("Africa/Tunis")).toInstant()))
        assertEquals(day, moment.day)
        DeathReminder.refresh(context, moment.at)
        val manager = context.getSystemService(NotificationManager::class.java)
        fun shown() = manager.activeNotifications.any { it.notification.channelId == DeathReminder.CHANNEL_ID }
        assertTrue(shown())
        setEid(day)
        DeathReminder.refresh(context, moment.at.plusSeconds(2))
        assertFalse(shown())
    }

    @Test
    fun titleFullEvidenceAndCitationRemainReachableAtLargeTextSize() {
        RuntimeEnvironment.setFontScale(2f)
        val catalogue = AdviceCatalogue.get(ApplicationProvider.getApplicationContext<Context>())
        for (id in listOf("C273", "T013", "T018", "T009", "T011")) {
            assertReadingOnCard(exactTap(id), requireNotNull(catalogue.forNotification(id)))
        }
    }

    private fun exactTap(id: String) =
        Intent(ApplicationProvider.getApplicationContext<Context>(), DeathRemembranceActivity::class.java)
            .putExtra(DeathRemembranceActivity.EXTRA_READING_ID, id)

    private fun assertReadingOnCard(intent: Intent, item: AdviceCard) {
        val activity = Robolectric.buildActivity(DeathRemembranceActivity::class.java, intent).setup()
        try {
            compose.onNodeWithText(item.title).assertIsDisplayed()
            val evidence = AdviceEvidenceIndex.forCard(activity.get(), item)
            assertTrue(evidence.isNotEmpty())
            evidence.forEach {
                compose.onNodeWithText(it.text).performScrollTo().assertIsDisplayed()
                compose.onNodeWithText(it.citation.adviceCitation()).performScrollTo().assertIsDisplayed()
            }
            compose.onNodeWithText("إغلاق").assertIsDisplayed()
            if (item.id == "C141") compose.onNodeWithText("سورة البقرة، الآية 152").assertIsDisplayed()
            if (item.id == "C288") compose.onNodeWithText("صحيح البخاري 2227").assertIsDisplayed()
            DeathRemembranceTexts.forId(item.id)?.let { original ->
                compose.onNodeWithText(original.deed).assertDoesNotExist()
                original.reflection?.let { compose.onNodeWithText(it).assertDoesNotExist() }
            }
            compose.onNodeWithText("المصدر").assertDoesNotExist()
        } finally {
            activity.pause().stop().destroy()
        }
    }
}
