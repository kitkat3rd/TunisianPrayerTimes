package com.tunisianprayertimes.mosque

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import com.tunisianprayertimes.ui.AndroidAppTheme
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "ar-rTN-w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MosqueCatalogueChooserTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())

    @Test fun arabicChooserSelectsTheReviewedMosque() = checkChooser(1f)

    @Test @Config(qualifiers = "ar-rTN-w320dp-h740dp-xhdpi")
    fun narrowLargeTextChooserSelectsTheReviewedMosque() = checkChooser(1.6f)

    private fun checkChooser(scale: Float) {
        RuntimeEnvironment.setFontScale(scale)
        // The names come from the catalogue itself, so a rename there cannot break this test.
        val mosques = MosqueRepository.load(RuntimeEnvironment.getApplication()).mosques.associateBy { it.id }
        val nearest = mosques.getValue("TN00074")
        val typed = mosques.getValue("TN00173")
        // No other mosque has the typed name; several have the nearest one's name.
        assertEquals(1, mosques.values.count { it.displayName() == typed.displayName() })
        var chosen: String? = null
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AndroidAppTheme {
                    CatalogueChooser(nearest.point, onClose = {}) { mosque ->
                        assertTrue(mosque.polygons.isNotEmpty())
                        chosen = mosque.id
                    }
                }
            }
        }
        fun row(mosque: Mosque) = hasText(mosque.displayName()) and !hasSetTextAction()
        fun await(mosque: Mosque) {
            compose.waitUntil(30_000) { compose.onAllNodes(row(mosque)).fetchSemanticsNodes().isNotEmpty() }
            compose.onAllNodes(row(mosque)).onFirst().assertIsDisplayed()
        }
        await(nearest)
        preview("nearby-$scale")
        compose.onNode(hasSetTextAction()).performTextInput(typed.displayName())
        await(typed)
        preview("typed-$scale")
        compose.onNode(row(typed)).performClick()
        compose.runOnIdle { assertEquals(typed.id, chosen) }
    }

    private fun preview(name: String) {
        val bitmap = compose.runOnIdle {
            val root = WindowInspector.getGlobalWindowViews().last { it.isShown && it.width > 0 && it.height > 0 }
            Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
        }
        val destination = File("build/outputs/mosque-catalogue-preview/$name.png")
        destination.parentFile?.mkdirs()
        destination.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
    }
}
