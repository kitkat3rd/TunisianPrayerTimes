package com.tunisianprayertimes.quran

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The chapters read from the head of index.json match the catalog.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class QuranChaptersTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun theChaptersReadFromTheHeadOfTheIndexAreTheCatalogs() {
        assertEquals(QuranRepository.load(context).surahs, QuranRepository.readChapters(context))
    }
}
