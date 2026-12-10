package com.tunisianprayertimes.quran.audio

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tunisianprayertimes.R
import java.io.FileNotFoundException
import java.io.IOException

/** Serve small covers on demand, without sending the whole catalogue of bitmaps through Binder. */
class QuranAutoArtwork : ContentProvider() {
    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val context = requireNotNull(context)
        val path = uri.pathSegments
        val number = path.getOrNull(1)?.toIntOrNull()
        val seconds = path.getOrNull(2)?.toLongOrNull()
        val detail = uri.getQueryParameter("detail")
        if (mode != "r" || path.size != 3 || path[0] != VERSION || number == null || number !in 1..114 ||
            seconds == null || seconds !in 0L..86_400L || detail.orEmpty().length > 40) {
            throw FileNotFoundException("Invalid surah artwork")
        }

        return openPipeHelper(uri, PNG, null, Unit) { pipe, _, _, _, _ ->
            val image = render(context, number, seconds, detail)
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(pipe).use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } catch (_: IOException) {
                // Auto can stop reading a cover as soon as it scrolls out of view.
            } finally {
                image.recycle()
            }
        }
    }

    override fun getType(uri: Uri) = PNG
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

    companion object {
        private const val VERSION = "v2"
        private const val PNG = "image/png"
        private const val SIZE = 360
        private const val CENTER = 94f

        internal fun baseUri(context: Context): Uri = Uri.Builder()
            .scheme(ContentResolver.SCHEME_CONTENT).authority("${context.packageName}.quran.auto.art")
            .appendPath(VERSION).build()

        // Auto caches by URI. The same surah can have a different length or download state next time.
        internal fun uri(context: Context, number: Int, durationMs: Long, detail: String? = null): Uri =
            baseUri(context).buildUpon().appendPath(number.toString()).appendPath((durationMs / 1000).toString())
                .apply { if (detail != null) appendQueryParameter("detail", detail) }.build()

        internal fun render(context: Context, number: Int, seconds: Long, detail: String?): Bitmap {
            val image = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(image)
            // The panel and lettering share a 240-unit viewport. Keep the original Ruqaa outlines
            // intact and scale them together, including the optically positioned dots and marks.
            canvas.scale(SIZE / 240f, SIZE / 240f)
            requireNotNull(context.getDrawable(R.drawable.quran_auto_panel)).mutate().apply {
                setBounds(0, 0, 240, 240)
                draw(canvas)
            }
            requireNotNull(context.getDrawable(quranAutoSurahTile(number))).mutate().apply {
                setBounds(10, 29, 178, 197)
                draw(canvas)
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = context.resources.getFont(R.font.ibm_plex_sans_arabic_medium)
                color = context.getColor(R.color.quran_auto_accent)
                textAlign = Paint.Align.CENTER
            }
            if (detail == null) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.8f
                paint.alpha = 148
                canvas.drawPath(Path().apply {
                    moveTo(30f, 38f)
                    quadTo(48f, 36f, 64f, 44f)
                    moveTo(124f, 44f)
                    quadTo(140f, 36f, 158f, 38f)
                }, paint)
                paint.alpha = 255
                paint.style = Paint.Style.FILL
            }
            val heading = if (detail == null) number.toString() else "\u2067$number · $detail\u2069"
            paint.textSize = if (detail == null) 26f else 22f
            val width = paint.measureText(heading)
            if (width > 164f) paint.textSize *= 164f / width
            // Arabic descenders need room above the tallest stacked Ruqaa titles.
            canvas.drawText(heading, CENTER, if (detail == null) 50f else 45f, paint)
            paint.textSize = 29f
            canvas.drawText(QuranAutoBrowse.duration(seconds * 1000), CENTER, 181f, paint)
            return image
        }
    }
}
