package com.tunisianprayertimes.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.quranAyah
import com.tunisianprayertimes.quran.tafsir.TafsirBook
import com.tunisianprayertimes.quran.tafsir.TafsirCorrections
import com.tunisianprayertimes.quran.tafsir.TafsirNote
import com.tunisianprayertimes.quran.tafsir.TafsirUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer

internal const val TafsirLineHeight = 1.78f

private val creditMarks = Regex("[\\p{M}ـ]")
private fun creditKey(text: String) = creditMarks.replace(Normalizer.normalize(text.trim(), Normalizer.Form.NFD), "")

/** A catalog credit may already contain the full title; a passage can repeat it before its print citation. */
internal fun TafsirBook.attribution(citations: List<String> = emptyList(), withEdition: Boolean = false): String {
    val sourceParts = source.split('·').map(String::trim).filter(String::isNotEmpty)
    val titleKey = creditKey(title)
    val credit = buildList {
        if (sourceParts.none { creditKey(it) == titleKey } && title.isNotBlank()) add(title)
        addAll(sourceParts)
    }
    val baseNames = credit.map(::creditKey)
    val labels = credit.toMutableList()
    val seen = baseNames.toMutableSet()
    for (citation in citations) for (part in citation.split('·')) {
        val label = part.trim()
        val key = creditKey(label)
        if (key.isEmpty() || baseNames.any { it.endsWith(" $key") } || !seen.add(key)) continue
        labels.add(label)
    }
    if (withEdition && edition.isNotBlank() && seen.add(creditKey(edition))) labels.add(edition)
    return labels.joinToString(" · ")
}

private data class TafsirQuote(val ayah: Int, val text: String)

@Composable
internal fun TafsirBody(
    modifier: Modifier, scroll: LazyListState, book: TafsirBook, units: List<TafsirUnit>, notes: List<TafsirNote>,
    glossary: List<TafsirUnit>, glossaryBook: TafsirBook?, verse: QuranVerseReference,
    glossaryMissing: Boolean, noteDownloadSize: (String) -> String?,
    verseText: (QuranVerseReference) -> String?, offPageText: (QuranVerseReference) -> String?, showVerse: Boolean, fontSize: Int, intro: Boolean,
    unavailable: Boolean, downloadAction: (@Composable (TafsirBook) -> Unit)?,
    onAbout: (String) -> Unit, onNote: (TafsirNote) -> Unit,
) {
    val from = units.minOfOrNull { it.from } ?: verse.ayah
    val to = units.maxOfOrNull { it.to } ?: verse.ayah
    val selectionColor = MaterialTheme.colorScheme.secondaryContainer
    val commentary = book.id == "juzayy" || book.id == "ashur"
    val entries = remember(units, verse, selectionColor, commentary) { annotatedTafsirParagraphs(units, verse.ayah, selectionColor, commentary) }
    val boundary = units.singleOrNull()
    val startsMidVerse = !intro && (boundary?.fromWord ?: 1) > 1
    val endWord = boundary?.toWord
    val endsMidVerse = !intro && endWord != null &&
        (verseText(QuranVerseReference(verse.surah, to))?.split(' ')?.count { it.isNotBlank() } ?: 0) > endWord
    val clipped = startsMidVerse || endsMidVerse
    val repeats = if (intro || unavailable) emptyList() else (from..to).mapNotNull { ayah ->
        val ref = QuranVerseReference(verse.surah, ayah)
        val words = if (clipped || showVerse) verseText(ref) else offPageText(ref)
        if (words.isNullOrBlank()) return@mapNotNull null
        val text = if (!clipped) words else {
            val list = words.split(' ').filter(String::isNotBlank)
            val start = if (ayah == from) (boundary?.fromWord ?: 1) - 1 else 0
            val end = if (ayah == to) boundary?.toWord ?: list.size else list.size
            if (start !in list.indices || end !in start + 1..list.size) words
            else (if (start > 0) "… " else "") + list.subList(start, end).joinToString(" ") + (if (end < list.size) " …" else "")
        }
        TafsirQuote(ayah, text)
    }
    val contextLine = if (notes.isNotEmpty() || intro) null else when {
        startsMidVerse && endsMidVerse -> "يبدأ هذا المقطع من وسط ${quranAyah(from)} وينتهي في وسط ${quranAyah(to)}."
        startsMidVerse -> "يبدأ هذا المقطع من وسط ${quranAyah(from)}."
        endsMidVerse -> "ينتهي هذا المقطع في وسط ${quranAyah(to)}."
        else -> null
    }
    val firstAnchor = entries.indexOfFirst { text -> text.spanStyles.any { it.item.background != Color.Unspecified } }
    val paragraphsStart = 1 + notes.size + (if (contextLine != null) 1 else 0)
    var positioned by rememberSaveable(book.id, verse.surah, verse.ayah, units.firstOrNull()?.id) { mutableStateOf(false) }
    LaunchedEffect(entries, positioned) {
        if (!positioned && entries.isNotEmpty()) {
            if (firstAnchor > 0 && scroll.firstVisibleItemIndex == 0 && scroll.firstVisibleItemScrollOffset == 0) {
                scroll.scrollToItem(paragraphsStart + firstAnchor)
            }
            positioned = true
        }
    }
    LazyColumn(modifier.testTag("quran_tafsir_text"), state = scroll,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (unavailable) {
            item(key = "download-${book.id}") { TafsirBookDownload(book, downloadAction) }
        } else {
            // Give the top inset and the expanded verse the same list key. Otherwise the list
            // anchors to the first paragraph and scrolls the newly inserted verse off screen.
            item(key = "verses") {
                Spacer(Modifier.height(if (repeats.isEmpty()) 1.dp else 6.dp))
                if (repeats.isNotEmpty()) TafsirVerseContext(repeats, verse.ayah, fontSize, scroll)
            }
            if (contextLine != null) item { Text(contextLine, style = MaterialTheme.typography.bodySmall) }
            items(notes.size) { index ->
                val note = notes[index]
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(remember(note.text) { buildAnnotatedString {
                            append(note.text)
                            styleQalounQuotes(note.text)
                        } }, fontFamily = AdhkarReadingFont, modifier = if (note.spoken.isNullOrBlank()) Modifier else Modifier.clearAndSetSemantics {
                            contentDescription = note.spoken.orEmpty()
                        }, style = MaterialTheme.typography.bodyMedium)
                        val label = when (note.targetBook) {
                            "juzayy" -> "اقرأ شرح ابن جزي"
                            "ashur" -> "اقرأ شرح ابن عاشور"
                            else -> null
                        }
                        if (label != null) TextButton(onClick = { onNote(note) },
                            contentPadding = PaddingValues(vertical = 4.dp)) {
                            Column(Modifier.weight(1f, fill = false)) {
                                Text(label)
                                note.targetBook?.let(noteDownloadSize)?.let { size ->
                                    Text("تنزيل · $size", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            Icon(painterResource(R.drawable.ic_adhkar_next), null, Modifier.size(18.dp))
                        }
                    }
                }
            }
            if (entries.isEmpty()) item {
                Text(if (intro) "لا تتوفر مقدمة هذه السورة في هذه النسخة."
                    else "لا يتوفر في ${book.title} نصّ لهذه الآية في هذه النسخة.")
            } else {
                items(entries.size, key = { "paragraph-$it" }) { index ->
                    val paragraph = entries[index]
                    Text(paragraph, modifier = if (paragraph.spanStyles.none { it.item.background != Color.Unspecified }) Modifier else Modifier.semantics {
                        stateDescription = "شرح الآية المحدّدة"
                    }, fontFamily = AdhkarReadingFont, fontSize = fontSize.sp, lineHeight = (fontSize * TafsirLineHeight).sp)
                }
                item { TafsirSource(book, units.mapNotNull { it.citation }.distinct(), onAbout) }
            }
        }
        if (glossaryBook != null && (glossaryMissing || glossary.isNotEmpty())) {
            if (glossaryMissing) {
                item(key = "download-gharib") { TafsirBookDownload(glossaryBook, downloadAction) }
            } else {
                item(key = "glossary-heading") {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("معاني الكلمات", Modifier.padding(top = 14.dp).semantics { heading() },
                        color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium)
                }
                items(glossary.size, key = { "glossary-${glossary[it].id}" }) { index ->
                    val entry = glossary[index]
                    val accent = MaterialTheme.colorScheme.primary
                    Text(buildAnnotatedString {
                        entry.headword?.let {
                            withStyle(SpanStyle(fontFamily = QuranMushafFont, color = accent, fontSize = 1.1.em)) { append(it) }
                            append("  ")
                        }
                        append(entry.text)
                    }, fontFamily = AdhkarReadingFont, fontSize = fontSize.sp, lineHeight = (fontSize * TafsirLineHeight).sp)
                }
                item { TafsirSource(glossaryBook, emptyList(), onAbout) }
            }
        }
    }
}

/** A commentary can span dozens of verses. Lead with the one the reader tapped. */
@Composable
private fun TafsirVerseContext(quotes: List<TafsirQuote>, ayah: Int, size: Int, scroll: LazyListState) {
    val focus = quotes.find { it.ayah == ayah }
    val grouped = quotes.size > 1 || focus == null
    var expanded by rememberSaveable(quotes, ayah) { mutableStateOf(false) }
    var longVerse by remember(quotes, ayah, size) { mutableStateOf(false) }
    // On a short screen a repeated verse can take up the entire reading area. Give the
    // explanation at least two lines before opening a three-line preview.
    val previewHeight = with(LocalDensity.current) {
        val controls = 40.dp + if (grouped || longVerse) 48.dp else 0.dp
        ((size + 4) * 1.8f).sp.toPx() * 3 + (size * TafsirLineHeight).sp.toPx() * 2 + controls.toPx()
    }
    val compact by remember(scroll, previewHeight) {
        derivedStateOf { scroll.layoutInfo.viewportSize.height < previewHeight }
    }
    val visible = when {
        expanded -> quotes
        compact -> emptyList()
        else -> listOfNotNull(focus)
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Keep the way back above a long passage, within reach as soon as it opens.
        if (expanded) VerseContextButton(if (grouped) "طيّ الآيات" else "طيّ الآية", true) { expanded = false }
        for (quote in visible) {
            Text(quote.text, Modifier.fillMaxWidth().padding(vertical = 6.dp), fontFamily = QuranMushafFont,
                color = MaterialTheme.colorScheme.onSecondaryContainer, textAlign = TextAlign.Center,
                fontSize = (size + 4).sp, lineHeight = ((size + 4) * 1.8f).sp,
                maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) longVerse = it.hasVisualOverflow })
        }
        if (!expanded && (grouped || compact || longVerse)) {
            val label = when {
                grouped -> "عرض آيات المقطع"
                compact -> "عرض الآية"
                else -> "عرض الآية كاملة"
            }
            VerseContextButton(label, false) { expanded = true }
        }
        HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun VerseContextButton(label: String, expanded: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.testTag("quran_tafsir_verses")) {
        Text(label)
        Icon(painterResource(if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more), null)
    }
}

@Composable
private fun TafsirBookDownload(book: TafsirBook, download: (@Composable (TafsirBook) -> Unit)?) {
    Column(Modifier.fillMaxWidth().testTag("quran_tafsir_download_${book.id}")) {
        if (book.pack != null && download != null) download(book)
        else Text("تعذّر فتح ${book.title} على هذا الهاتف.")
    }
}

/** Offsets belong to the published string; line breaks and whitespace count toward them. */
private val tafsirMushafQuotes = Regex("﴿[^﴿﴾]+﴾")

private fun AnnotatedString.Builder.styleQalounQuotes(text: String) {
    for (quote in tafsirMushafQuotes.findAll(text)) {
        addStyle(SpanStyle(fontFamily = QuranMushafFont, fontSize = 1.2.em), quote.range.first, quote.range.last + 1)
    }
}

private fun annotatedTafsirParagraphs(units: List<TafsirUnit>, ayah: Int, tint: Color, commentary: Boolean): List<AnnotatedString> = buildList {
    for (unit in units) {
        // A full single-verse explanation needs no highlight. Keep the published offsets for
        // individual words and the focused passage inside a longer commentary.
        val selected = unit.highlights.filter {
            it.ayah == ayah && (unit.from != unit.to || it.start != 0 || it.end != unit.text.length)
        }
        var offset = 0
        for (line in unit.text.split('\n')) {
            val text = line.removeSuffix("\r")
            if (text.isNotBlank()) add(buildAnnotatedString {
                append(text)
                if (commentary) styleQalounQuotes(text)
                for (highlight in selected) {
                    val start = (highlight.start - offset).coerceIn(0, text.length)
                    val end = (highlight.end - offset).coerceIn(0, text.length)
                    if (start < end) addStyle(SpanStyle(background = tint), start, end)
                }
            })
            offset += line.length + 1
        }
    }
}


@Composable
private fun TafsirSource(book: TafsirBook, citations: List<String>, onAbout: (String) -> Unit) {
    val label = if (book.id == "gharib") "عن معجم الكلمات" else "عن هذا التفسير"
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
        .clickable(role = Role.Button, onClickLabel = label) { onAbout(book.id) }
        .testTag("quran_tafsir_source_${book.id}").padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(painterResource(R.drawable.ic_adhkar_info), null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Text(book.attribution(citations), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun TafsirFontDialog(size: Int, onSize: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("حجم خط التفسير", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("معاني الآيات", fontFamily = AdhkarReadingFont, fontSize = size.sp,
                    lineHeight = (size * TafsirLineHeight).sp, color = MaterialTheme.colorScheme.onSurface)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onSize(size - 1) }, enabled = size > 14) {
                        Icon(painterResource(R.drawable.ic_remove), "تصغير الخط")
                    }
                    Slider(value = size.toFloat(), onValueChange = { onSize(it.roundToInt()) }, valueRange = 14f..32f, steps = 17,
                        modifier = Modifier.weight(1f).testTag("quran_tafsir_font_slider"))
                    IconButton(onClick = { onSize(size + 1) }, enabled = size < 32) {
                        Icon(painterResource(R.drawable.ic_adhkar_plus), "تكبير الخط")
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = onDismiss) { Text("تم") } })
}

@Composable
internal fun TafsirAboutDialog(book: TafsirBook, verse: QuranVerseReference, surahName: String,
                              units: List<TafsirUnit>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var linkFailed by remember { mutableStateOf(false) }
    fun openLink(uri: Uri) {
        try { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        catch (_: ActivityNotFoundException) { linkFailed = true }
    }
    val corrections by produceState(emptyList<String>(), book.id, book.baseId, units) {
        val embedded = units.mapNotNull { unit -> unit.correctionReason?.let { reason ->
            listOfNotNull(unit.correctionDate, reason).joinToString(" · ")
        } }
        val current = book.baseId?.takeUnless { book.preview }?.let { base ->
            withContext(Dispatchers.IO) {
                TafsirCorrections.forBase(context, book.id, base).values.map { "${it.date} · ${it.reason}" }
            }
        }.orEmpty()
        value = (embedded + current).distinct()
    }
    AlertDialog(onDismissRequest = onDismiss, title = {
        Text(if (book.id == "gharib") "عن معجم الكلمات" else "عن هذا التفسير", style = MaterialTheme.typography.titleLarge)
    },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(book.attribution(), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                // The concise editions already carry this attribution. Show it once as the source link.
                val tanzil = "ألفاظ رواية حفص في تنبيهات القراءة من مشروع تنزيل"
                val edition = book.edition.removeSuffix("$tanzil (https://tanzil.net).").trimEnd()
                if (edition.isNotBlank()) Text(edition)
                when (book.id) {
                    "muyassar", "mukhtasar" -> {
                        Text("أُلّف هذا التفسير على رواية حفص. نبيّن موضع اختلاف المعنى عن رواية قالون حيث يقتضي نصّ الكتاب ذلك.")
                        TextButton(onClick = { openLink(Uri.parse("https://tanzil.net")) }) { Text(tanzil) }
                    }
                    "gharib" -> Text("نعرض الكلمة بلفظ مصحف قالون ومعناها كما ورد في الكتاب. ونترك ما يشرح لفظًا لا يرد في مصحفك.")
                }
                if (corrections.isNotEmpty()) Text("التصحيحات المعتمدة", fontWeight = FontWeight.SemiBold)
                corrections.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (book.preview) Text("نسخة محلية للمعاينة.", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = {
                    val reference = tafsirPassageLabel(surahName, verse.ayah, verse.ayah)
                    val uri = Uri.parse("https://github.com/bsafwen/TunisianPrayerTimes/issues/new").buildUpon()
                        .appendQueryParameter("title", "تصحيح في ${book.title} · $reference")
                        .appendQueryParameter("body", listOf(book.title, book.edition, reference, book.baseId.orEmpty(),
                            "وصف الخطأ:").filter(String::isNotBlank).joinToString("\n")).build()
                    openLink(uri)
                }) { Text("أبلغ عن خطأ") }
                if (linkFailed) Text("تعذّر فتح الرابط على هذا الهاتف.", color = MaterialTheme.colorScheme.error)
            }
        }, confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } })
}
