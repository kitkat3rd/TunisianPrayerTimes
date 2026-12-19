package com.tunisianprayertimes.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.adhkar.DhikrCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The reading cards share their decoded artwork across tab visits. Large scenes are sampled
 * off the main thread at the largest halving that still covers the card.
 */
internal object AdhkarScenes {
    private val sceneWidths = HashMap<Int, Int>()
    private val decoded = HashMap<Pair<Int, Int>, ImageBitmap>()

    /** The largest power of two that leaves a scene [sceneWidth] wide at least [widthPx] wide. */
    private fun sampleSize(sceneWidth: Int, widthPx: Int): Int {
        var sample = 1
        while (widthPx > 0 && sceneWidth / (sample * 2) >= widthPx) sample *= 2
        return sample
    }

    /** The scene already decoded for a card [widthPx] wide, from memory only: what the card's first frame shows. */
    fun cached(@DrawableRes res: Int, widthPx: Int): ImageBitmap? = synchronized(decoded) {
        sceneWidths[res]?.let { decoded[res to sampleSize(it, widthPx)] }
    }

    /** Call off the main thread. */
    fun load(context: Context, @DrawableRes res: Int, widthPx: Int): ImageBitmap? {
        cached(res, widthPx)?.let { return it }
        val sceneWidth = synchronized(decoded) { sceneWidths[res] }
            ?: BitmapFactory.Options().apply { inJustDecodeBounds = true }
                .also { BitmapFactory.decodeResource(context.resources, res, it) }.outWidth
                .also { width -> synchronized(decoded) { sceneWidths[res] = width } }
        val sample = sampleSize(sceneWidth, widthPx)
        val bitmap = BitmapFactory.decodeResource(context.resources, res, BitmapFactory.Options().apply { inSampleSize = sample })
            ?.asImageBitmap() ?: return null
        synchronized(decoded) { decoded[res to sample] = bitmap }
        // Let go of when the phone asks for memory, the app out of sight (QuranMemorySignal).
        QuranMemorySignal.watch(context)
        return bitmap
    }

    /** The phone asks for memory (QuranMemorySignal): the decoded scenes go; a card on screen keeps its own. */
    fun clear() = synchronized(decoded) { decoded.clear() }

    /** Both scenes for cards of [widthPx], before the Adhkar tab first opens. Call off the main thread. */
    fun warm(context: Context, widthPx: Int) {
        load(context, R.drawable.adhkar_morning_scene, widthPx)
        load(context, R.drawable.adhkar_evening_scene, widthPx)
    }

    /** About half the screen: the two cards share its width. */
    fun cardWidthPx(context: Context): Int = context.resources.displayMetrics.widthPixels / 2
}

@Composable
private fun AdhkarScene(@DrawableRes scene: Int, width: Dp, fallback: Color, modifier: Modifier,
                        alignment: Alignment = Alignment.Center, overlay: (@Composable BoxScope.() -> Unit)? = null) {
    val context = LocalContext.current
    val widthPx = with(LocalDensity.current) { width.roundToPx() }
    val bitmap by produceState(AdhkarScenes.cached(scene, widthPx), scene, widthPx) {
        value = AdhkarScenes.cached(scene, widthPx)
            ?: withContext(Dispatchers.IO) { AdhkarScenes.load(context, scene, widthPx) }
    }
    bitmap?.let {
        Box(modifier) {
            Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop,
                alignment = alignment, modifier = Modifier.matchParentSize())
            overlay?.invoke(this)
        }
    } ?: Box(modifier.background(fallback))
}

@Composable
internal fun AfterPrayerAdhkarCard(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ink = appearanceColor(Color(0xFF123F35), AppStrongAccent)
    val rugTint = appearanceColor(Color.Transparent, AppAccent.copy(alpha = .72f))
    val sceneAlignment = BiasAbsoluteAlignment(horizontalBias = -.4f, verticalBias = 0f)
    val shape = RoundedCornerShape(24.dp)
    BoxWithConstraints(modifier.fillMaxWidth().clip(shape).clickable(
        role = Role.Button, onClickLabel = "قراءة أذكار بعد الصلاة", onClick = onClick,
    ), contentAlignment = Alignment.CenterStart) {
        AdhkarScene(R.drawable.adhkar_after_prayer_scene, maxWidth, Color(0xFFD9D8B7),
            Modifier.matchParentSize(), alignment = sceneAlignment) {
            if (rugTint != Color.Transparent) {
                Image(
                    painter = painterResource(R.drawable.adhkar_after_prayer_rug_field),
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    alignment = sceneAlignment,
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.tint(rugTint),
                )
            }
        }
        Column(
            Modifier.fillMaxWidth(.65f).heightIn(min = (maxWidth / 3).coerceIn(100.dp, 150.dp))
                .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            Text("أذكار الصلاة", color = ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.background(ink, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("اقرأ الآن", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                DhikrIcon(R.drawable.ic_adhkar_next, tint = Color.White, modifier = Modifier.size(15.dp))
            }
        }
    }
}

/** Reading entry point: its completion badge describes reading, never reminder activation. */
@Composable
internal fun AdhkarHeroCard(
    category: DhikrCategory,
    completed: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val morning = category == DhikrCategory.MORNING
    val title = collectionTitle(category)
    val ink = if (morning) Color(0xFF06433D) else Color.White
    val shape = RoundedCornerShape(24.dp)

    BoxWithConstraints(modifier = modifier) {
        // Match the scene artwork's proportions, with room for the live text on narrow screens.
        val cardHeight = (maxWidth * (1165f / 1350f)).coerceAtLeast(134.dp)
        val cardWidth = maxWidth
        val compact = cardWidth < 150.dp && LocalDensity.current.fontScale > 1.3f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .clickable(
                    onClickLabel = if (completed) "افتح $title، اكتملت القراءة لهذه الفترة" else "ابدأ قراءة $title",
                    role = Role.Button,
                    onClick = onClick,
                ),
        ) {
            val scene = if (morning) R.drawable.adhkar_morning_scene else R.drawable.adhkar_evening_scene
            AdhkarScene(scene, cardWidth, if (morning) Color(0xFFDCC889) else Color(0xFF0A4259), Modifier.matchParentSize())

            Column(
                Modifier.fillMaxWidth().heightIn(min = cardHeight).padding(horizontal = if (compact) 4.dp else 8.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Spacer(Modifier.height(if (compact) 64.dp else 52.dp))
                Text(
                    title,
                    color = ink,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(5.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (morning) Color(0xFF936800).copy(alpha = .91f) else Color(0xFF07433F).copy(alpha = .82f))
                        .border(1.dp, Color.White.copy(alpha = if (morning) .7f else .65f), RoundedCornerShape(50))
                        .padding(horizontal = if (compact) 6.dp else 11.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        if (completed) "عرض الورد" else "ابدأ القراءة",
                        modifier = Modifier.weight(1f, fill = false),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.width(4.dp))
                    DhikrIcon(R.drawable.ic_adhkar_next, tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }

            if (completed) {
                Row(
                    Modifier.align(Alignment.TopEnd)
                        .padding(9.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = if (morning) .85f else .2f))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    DhikrIcon(R.drawable.ic_adhkar_check, tint = ink, modifier = Modifier.size(11.dp))
                    Text("تمّت القراءة", color = ink, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

