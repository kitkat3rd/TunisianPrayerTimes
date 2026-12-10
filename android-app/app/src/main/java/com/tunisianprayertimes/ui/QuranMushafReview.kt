package com.tunisianprayertimes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.hifz.HifzPoint
import com.tunisianprayertimes.quran.hifz.answerVerses
import com.tunisianprayertimes.quran.quranAyah
import kotlin.math.roundToInt

internal val QuranMushafReadingMask = Color(0xFFEAE3EB)

/** The reader can leave a printed page zoomed or stop partway through a row of larger text. */
internal data class QuranMushafPosition(
    val zoom: Float = 1f,
    val pan: Offset = Offset.Zero,
    val rowUnit: Int = -1,
    val rowOffset: Int = 0,
) {
    fun encode(): String = "$zoom,${pan.x},${pan.y},$rowUnit,$rowOffset"

    companion object {
        fun decode(saved: String?): QuranMushafPosition? {
            val parts = saved?.split(',')?.takeIf { it.size == 5 } ?: return null
            val zoom = parts[0].toFloatOrNull()?.takeIf { it in 1f..4f } ?: return null
            val x = parts[1].toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
            val y = parts[2].toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
            val unit = parts[3].toIntOrNull()?.takeIf { it >= -1 } ?: return null
            val offset = parts[4].toIntOrNull()?.takeIf { it >= 0 } ?: return null
            return QuranMushafPosition(zoom, Offset(x, y), unit, offset)
        }
    }
}

internal data class QuranMushafReviewOffer(val id: Long, val anchor: QuranVerseReference) {
    val label get() = "مراجعة ${quranAyah(anchor.ayah)}"
}

/** Keep a cover in place during this visit even if seeing part of its answer postpones the question. */
internal data class QuranMushafReadingCovers(
    val held: Set<QuranVerseReference> = emptySet(),
    val opened: Set<QuranVerseReference> = emptySet(),
) {
    fun covered(points: List<HifzPoint>, pageVerses: Set<QuranVerseReference>): Set<QuranVerseReference> =
        ((points.flatMap { it.answerVerses() }.toSet() + held) - opened) intersect pageVerses

    fun keepAfterExposure(points: List<HifzPoint>, verses: Set<QuranVerseReference>): QuranMushafReadingCovers =
        copy(held = held + points.filter { point -> point.span.any { it in verses } }.flatMap { it.answerVerses() })
}

/** Put an offer on its own covered verse when possible. A related verse can also lead to the question. */
internal fun quranMushafReviewOffers(points: List<HifzPoint>, covered: Set<QuranVerseReference>): List<QuranMushafReviewOffer> =
    points.mapNotNull { point ->
        val own = point.span.firstOrNull { it in covered }
        val anchor = own ?: point.answerVerses().filter { it in covered }.minOrNull() ?: return@mapNotNull null
        QuranMushafReviewOffer(point.id, anchor) to (own != null)
    }.sortedByDescending { it.second }.distinctBy { it.first.anchor }.map { it.first }

internal data class QuranMushafReviewControls(
    val covered: Set<QuranVerseReference> = emptySet(),
    val offers: List<QuranMushafReviewOffer> = emptyList(),
    val reviewing: Boolean = false,
    val restore: QuranMushafPosition? = null,
    val onRestore: () -> Unit = {},
    val onReview: (Long, QuranMushafPosition) -> Unit = { _, _ -> },
) {
    fun accessibilityActions(position: () -> QuranMushafPosition, onRead: (QuranVerseReference) -> Unit) =
        offers.map { offer -> CustomAccessibilityAction(offer.label) { onReview(offer.id, position()); true } } +
            covered.sorted().map { verse -> CustomAccessibilityAction("أظهر ${quranAyah(verse.ayah)}") { onRead(verse); true } }
}

/** Keep the labelled chip beside its cover at a constant touch size as the page scrolls or zooms. */
@Composable
internal fun QuranMushafReviewButtons(
    offers: List<QuranMushafReviewOffer>,
    modifier: Modifier = Modifier,
    topInset: () -> Int,
    bottomInset: () -> Int,
    coversFor: (QuranVerseReference) -> List<Rect>,
    onReview: (Long) -> Unit,
) {
    if (offers.isEmpty()) return
    SubcomposeLayout(modifier) { constraints ->
        val top = topInset().coerceIn(0, constraints.maxHeight)
        val bottom = (constraints.maxHeight - bottomInset()).coerceIn(top, constraints.maxHeight)
        val visible = Rect(0f, top.toFloat(), constraints.maxWidth.toFloat(), bottom.toFloat())
        val occupied = mutableListOf<Rect>()
        val touchSize = 48.dp.roundToPx()
        val inset = 3.dp.roundToPx()
        val buttons = offers.mapNotNull { offer ->
            val covers = coversFor(offer.anchor).map { it.intersect(visible) }.filter { it.width > 0 && it.height >= 20.dp.toPx() }
            if (covers.isEmpty() || visible.height < touchSize || constraints.maxWidth < touchSize) return@mapNotNull null
            for (showLabel in listOf(true, false)) {
                val button = subcompose(offer.id to showLabel) {
                    QuranMushafReviewButton(offer, showLabel) { onReview(offer.id) }
                }.single().measure(Constraints(minWidth = touchSize, minHeight = touchSize, maxWidth = constraints.maxWidth))
                if (button.height > visible.height) continue
                for (cover in covers) {
                    // The icon fits on a short covered line; its touch target is still at least 48dp.
                    if (showLabel && cover.width < button.width + inset) continue
                    val x = (cover.left + inset).roundToInt().coerceIn(0, constraints.maxWidth - button.width)
                    val y = (cover.center.y - button.height / 2f).roundToInt().coerceIn(top, bottom - button.height)
                    val bounds = Rect(x.toFloat(), y.toFloat(), (x + button.width).toFloat(), (y + button.height).toFloat())
                    if (occupied.any { it.overlaps(bounds) }) continue
                    occupied += bounds
                    return@mapNotNull button to IntOffset(x, y)
                }
            }
            null
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            buttons.forEach { (button, at) -> button.place(at.x, at.y) }
        }
    }
}

@Composable
private fun QuranMushafReviewButton(offer: QuranMushafReviewOffer, showLabel: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.testTag("quran_mushaf_review_${offer.id}").semantics { contentDescription = offer.label }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = if (showLabel) Alignment.Center else AbsoluteAlignment.CenterLeft,
    ) {
        val shape = RoundedCornerShape(6.dp)
        Row(
            Modifier.background(AppBackground, shape).border(BorderStroke(1.dp, QuranHifzViolet.copy(alpha = 0.18f)), shape)
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(painterResource(R.drawable.ic_tab_quran), null, Modifier.size(15.dp), tint = QuranHifzViolet)
            if (showLabel) Text("مراجعة", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = QuranHifzViolet)
        }
    }
}
