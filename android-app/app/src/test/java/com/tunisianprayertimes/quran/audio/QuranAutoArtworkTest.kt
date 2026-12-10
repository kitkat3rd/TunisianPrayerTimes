package com.tunisianprayertimes.quran.audio

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.R
import java.io.FileNotFoundException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "ar-rTN-w360dp-h800dp-xhdpi")
class QuranAutoArtworkTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun providerIsPrivateAndRejectsWritesAndInvalidChapters() {
        val base = QuranAutoArtwork.baseUri(context)
        val info = requireNotNull(context.packageManager.resolveContentProvider(base.authority!!, 0))
        assertFalse(info.exported)
        assertTrue(info.grantUriPermissions)
        val provider = Robolectric.setupContentProvider(QuranAutoArtwork::class.java, base.authority!!)
        assertThrows(FileNotFoundException::class.java) {
            provider.openFile(QuranAutoArtwork.uri(context, 1, 52_000), "w")
        }
        for (number in listOf(-1, 0, 115)) {
            assertThrows(FileNotFoundException::class.java) {
                provider.openFile(QuranAutoArtwork.uri(context, number, 52_000), "r")
            }
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun changingRecordingOrAvailabilityOnlyRedrawsTheCorrespondingLine() {
        RuntimeEnvironment.setFontScale(1.8f)
        val hosary = QuranAutoArtwork.render(context, 2, 10_524, null)
        val ayoub = QuranAutoArtwork.render(context, 2, 5_851, null)
        val waiting = QuranAutoArtwork.render(context, 2, 10_524, context.getString(R.string.quran_auto_waiting_wifi))
        fun band(cover: Bitmap, from: Int, to: Int) =
            Bitmap.createBitmap(cover, 0, from * cover.height / 100, cover.width, (to - from) * cover.height / 100)
        assertFalse(band(hosary, 64, 85).sameAs(band(ayoub, 64, 85)))
        assertTrue(band(hosary, 0, 64).sameAs(band(ayoub, 0, 64)))
        assertFalse(band(hosary, 0, 25).sameAs(band(waiting, 0, 25)))
        assertTrue(band(hosary, 25, 100).sameAs(band(waiting, 25, 100)))
        assertEquals(Color.TRANSPARENT, hosary.getPixel(hosary.width - 1, hosary.height / 2))
    }
}
