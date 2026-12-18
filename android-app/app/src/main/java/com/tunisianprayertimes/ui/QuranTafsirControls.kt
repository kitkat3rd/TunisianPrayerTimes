package com.tunisianprayertimes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.quranVerseLabel
import com.tunisianprayertimes.quran.tafsir.TafsirBook

/** Keep the same short reference as the verse card. A commentary can cover a whole group. */
internal fun tafsirPassageLabel(surah: String, from: Int, to: Int): String = when {
    from == 0 && to == 0 -> "$surah · البسملة"
    from == to -> quranVerseLabel(surah, from)
    to == from + 1 -> "$surah · الآيتان $from و$to"
    else -> "$surah · الآيات من $from إلى $to"
}

private fun TafsirBook.label(short: Boolean): String = when (id) {
    "muyassar" -> if (short) "الميسّر" else title
    "mukhtasar" -> "المختصر"
    "juzayy" -> if (short) "ابن جزي" else "تفسير ابن جزي"
    "ashur" -> if (short) "ابن عاشور" else "تفسير ابن عاشور"
    else -> title
}

@Composable
internal fun TafsirHeader(
    book: TafsirBook?,
    choices: List<TafsirBook>,
    downloadSize: (TafsirBook) -> String?,
    onSelect: (TafsirBook) -> Unit,
    onSize: (() -> Unit)?,
    onShare: (() -> Unit)?,
    onExpand: (() -> Unit)?,
    expanded: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f)) {
            if (book != null) {
                if (choices.size > 1) {
                    val style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    val text = rememberTextMeasurer().measure(book.label(false), style, maxLines = 1, softWrap = false)
                    val short = with(LocalDensity.current) { text.size.width.toDp() } + 46.dp > maxWidth
                    TafsirBookPicker(book, book.label(short), choices, downloadSize, onSelect)
                } else {
                    Text(book.label(false), color = colors.onSecondaryContainer,
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        CompositionLocalProvider(LocalContentColor provides colors.primary) {
            if (onSize != null) IconButton(onClick = onSize, modifier = Modifier.size(48.dp).testTag("quran_tafsir_font")) {
                Icon(painterResource(R.drawable.ic_quran_zoom), "حجم خط التفسير", Modifier.size(22.dp))
            }
            if (onShare != null) IconButton(onClick = onShare, modifier = Modifier.size(48.dp).testTag("quran_tafsir_share")) {
                Icon(painterResource(R.drawable.ic_quran_share), "مشاركة الآية وتفسيرها", Modifier.size(21.dp))
            }
            if (onExpand != null) IconButton(onClick = onExpand, modifier = Modifier.size(48.dp).testTag("quran_tafsir_expand")) {
                if (expanded) Icon(painterResource(R.drawable.ic_expand_more), "تصغير لوحة التفسير", Modifier.size(24.dp))
                else Icon(painterResource(R.drawable.ic_quran_focus), "عرض التفسير بملء الشاشة", Modifier.size(22.dp))
            }
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp).testTag("quran_tafsir_close")) {
                Icon(painterResource(R.drawable.ic_adhkar_close), "إغلاق التفسير", Modifier.size(22.dp), tint = colors.onSurface)
            }
        }
    }
}

@Composable
private fun TafsirBookPicker(
    selected: TafsirBook,
    label: String,
    books: List<TafsirBook>,
    downloadSize: (TafsirBook) -> String?,
    onSelect: (TafsirBook) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box {
        Surface(onClick = { open = true }, shape = RoundedCornerShape(14.dp),
            color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer,
            modifier = Modifier.heightIn(min = 48.dp).testTag("quran_tafsir_books").semantics {
                contentDescription = "اختيار كتاب التفسير"
                stateDescription = selected.title
            }) {
            Row(Modifier.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.size(20.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false },
            shape = RoundedCornerShape(18.dp), containerColor = colors.surfaceContainerHigh,
            modifier = Modifier.width(292.dp).selectableGroup()) {
            books.forEach { book ->
                val active = book.id == selected.id
                val size = downloadSize(book)
                val author = when (book.id) {
                    "juzayy" -> "ابن جزي"
                    "ashur" -> "ابن عاشور"
                    else -> null
                }
                Row(
                    Modifier.padding(horizontal = 8.dp).fillMaxWidth().heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) colors.secondaryContainer else colors.surfaceContainerHigh)
                        .selectable(selected = active, role = Role.RadioButton, onClick = {
                            open = false
                            if (!active || size != null) onSelect(book)
                        })
                        .testTag("quran_tafsir_book_${book.id}").padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(book.title, style = MaterialTheme.typography.titleSmall,
                            color = if (active) colors.onSecondaryContainer else colors.onSurface,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                        if (author != null || size != null) {
                            Text(listOfNotNull(author, size?.let { "تنزيل · $it" }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                    }
                    if (active) Icon(painterResource(R.drawable.ic_adhkar_check), null, Modifier.size(22.dp), tint = colors.primary)
                    else if (size != null) Icon(painterResource(R.drawable.ic_quran_download), null, Modifier.size(20.dp), tint = colors.primary)
                }
            }
        }
    }
}

@Composable
internal fun TafsirStepper(
    heading: String,
    previous: QuranVerseReference?, previousEnd: Int?,
    next: QuranVerseReference?, nextEnd: Int?,
    surahName: (Int) -> String, onStep: (Boolean) -> Unit,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        // Measure the actual Arabic labels. Android scales large sp values differently from small text.
        val measurer = rememberTextMeasurer()
        val actionStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
        val headingStyle = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, lineBreak = LineBreak.Heading)
        val longest = maxOf(measurer.measure("السابق", actionStyle).size.width, measurer.measure("التالي", actionStyle).size.width)
        val title = measurer.measure(heading, headingStyle, maxLines = 1, softWrap = false)
        val labels = with(LocalDensity.current) {
            longest.toDp() + 40.dp <= 86.dp && title.size.width.toDp() + 86.dp * 2 + 8.dp <= maxWidth
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TafsirStep(false, previous, previousEnd, labels, surahName, onStep)
            Text(heading, Modifier.weight(1f).semantics { heading() }.testTag("quran_tafsir_reference"),
                textAlign = TextAlign.Center, style = headingStyle, color = MaterialTheme.colorScheme.onSurface)
            TafsirStep(true, next, nextEnd, labels, surahName, onStep)
        }
    }
}

@Composable
private fun TafsirStep(
    forward: Boolean, target: QuranVerseReference?, end: Int?, labels: Boolean,
    surahName: (Int) -> String, onStep: (Boolean) -> Unit,
) {
    val label = if (forward) "التالي" else "السابق"
    val spoken = target?.let { "$label، ${tafsirPassageLabel(surahName(it.surah), it.ayah, end ?: it.ayah)}" } ?: label
    TextButton(onClick = { onStep(forward) }, enabled = target != null, contentPadding = PaddingValues(horizontal = 6.dp),
        modifier = Modifier.width(if (labels) 86.dp else 48.dp).heightIn(min = 48.dp)
            .testTag(if (forward) "quran_tafsir_next" else "quran_tafsir_previous").semantics { contentDescription = spoken }) {
        if (!forward) Icon(painterResource(R.drawable.ic_adhkar_back), null, Modifier.size(20.dp))
        if (labels) Text(label, Modifier.padding(horizontal = 4.dp), fontWeight = FontWeight.SemiBold)
        if (forward) Icon(painterResource(R.drawable.ic_adhkar_next), null, Modifier.size(20.dp))
    }
}
