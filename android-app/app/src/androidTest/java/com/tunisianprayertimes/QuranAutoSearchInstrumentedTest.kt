@file:Suppress("DEPRECATION") // Exercise the same media browser protocol used by Android Auto.

package com.tunisianprayertimes

import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat
import androidx.media.utils.MediaConstants
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tunisianprayertimes.quran.audio.QuranAutoBrowse
import com.tunisianprayertimes.quran.audio.QuranAutoSource
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuranAutoSearchInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun mediaBrowserReturnsPlayableSurahsByArabicNameLatinNameTypoAndChapterNumber() {
        val context = instrumentation.targetContext
        val connected = CountDownLatch(1)
        lateinit var browser: MediaBrowserCompat
        instrumentation.runOnMainSync {
            browser = MediaBrowserCompat(context, findQuranAutoBrowser(context),
                object : MediaBrowserCompat.ConnectionCallback() {
                    override fun onConnected() = connected.countDown()
                    override fun onConnectionFailed() = connected.countDown()
                }, null)
            browser.connect()
        }
        try {
            assertTrue("Media browser did not connect", connected.await(15, TimeUnit.SECONDS) && browser.isConnected)
            assertTrue(browser.extras?.getBoolean(MediaConstants.BROWSER_SERVICE_EXTRAS_KEY_SEARCH_SUPPORTED) == true)
            val queries = listOf(
                "رحمن" to 55, "سورة الرَّحْمَٰن" to 55, "٥٥" to 55, "114" to 114,
                "Surah Ar-Raḥmān" to 55, "Sourate Yassine" to 36, "Moulk" to 67, "an-nas" to 114,
                "rhman" to 55, "rahmna" to 55, "al baqarah" to 2, "al baqrah" to 2, "الرمحن" to 55,
            )
            for ((query, chapter) in queries) {
                val item = checkNotNull(search(browser, query).firstOrNull()) { "No result for $query" }
                val request = requireNotNull(QuranAutoBrowse.request(requireNotNull(item.mediaId)))
                assertEquals(query, chapter, request.selection.surah)
                assertEquals(QuranAutoSource.Catalogue, request.source)
                assertTrue(item.isPlayable)
                assertTrue(item.description.extras?.containsKey(QuranAutoBrowse.DOWNLOAD_STATUS) == true)
            }
            assertTrue(search(browser, "115").isEmpty())
            assertTrue(search(browser, "طلب غير معروف").isEmpty())
            assertTrue(search(browser, "xyzzyq").isEmpty())
        } finally {
            instrumentation.runOnMainSync { browser.disconnect() }
        }
    }

    private fun search(browser: MediaBrowserCompat, query: String): List<MediaBrowserCompat.MediaItem> {
        val loaded = CountDownLatch(1)
        val items = AtomicReference<List<MediaBrowserCompat.MediaItem>>()
        instrumentation.runOnMainSync {
            browser.search(query, null, object : MediaBrowserCompat.SearchCallback() {
                override fun onSearchResult(query: String, extras: Bundle?, results: List<MediaBrowserCompat.MediaItem>) {
                    items.set(results)
                    loaded.countDown()
                }

                override fun onError(query: String, extras: Bundle?) = loaded.countDown()
            })
        }
        assertTrue("Media browser did not return results for $query", loaded.await(15, TimeUnit.SECONDS) && items.get() != null)
        return items.get()
    }
}
