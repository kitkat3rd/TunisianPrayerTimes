package com.tunisianprayertimes.ui

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.assets.QuranPack
import com.tunisianprayertimes.quran.assets.QuranDownloadProblem
import com.tunisianprayertimes.quran.assets.QuranPackStatus
import com.tunisianprayertimes.quran.audio.QuranAudioController
import com.tunisianprayertimes.ui.theme.*

/** «محمّلة كاملة · 1.1 غيغابايت», «محمّلة جزئيًا: 3 من 9 حزم», «غير محمّلة · 0.9 غيغابايت للكل». */
internal fun QuranMedia.reciterStatus(reciterId: String): String? {
    val packs = layout?.audioPacks(reciterId).orEmpty()
    if (packs.isEmpty()) return null
    val ready = packs.count { state(it).available }
    val total = packs.sumOf { it.archive.bytes }
    val waiting = packs.filterNot { state(it).available }.map { state(it).status }
    val active = packs.filterNot { state(it).available }.any { state(it).active }
    return when {
        ready == packs.size -> "محمّلة بالكامل · ${quranSize(total)}"
        // Asked for but held back: not a download under way.
        waiting.any { it == QuranPackStatus.NeedsConfirmation } -> "بانتظار تأكيد التنزيل · $ready من ${packs.size}${com.tunisianprayertimes.quran.hifz.HifzReminder.NB}حزم"
        waiting.any { it == QuranPackStatus.WaitingForWifi } -> "بانتظار شبكة ${ltr("Wi-Fi")} · $ready من ${packs.size}${com.tunisianprayertimes.quran.hifz.HifzReminder.NB}حزم"
        active -> "جارٍ التنزيل · ${quranPercent(progress(packs) ?: 0f)}"
        ready == 0 -> "غير محمّلة · ${quranSize(total)} للكل"
        else -> "محمّلة جزئيًا: $ready من ${packs.size}${com.tunisianprayertimes.quran.hifz.HifzReminder.NB}حزم"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuranReciterSheet(
    selected: String,
    media: QuranMedia?,
    onSelect: (String) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
    /** The surah listened to now, if any: each voice says whether its recording of it is on the device. */
    surah: Int? = null,
    surahName: (Int) -> String = { "" },
    /** The voice chosen while listening, downloading before it replaces the one heard. */
    switchingTo: String? = null,
) {
    AppModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AppBackground) {
        // Large text makes it taller than the screen: it scrolls then.
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp).testTag("quran_reciter_sheet")) {
            QuranPanelHeader("القارئ", onDismiss)
            QuranAudioController.reciters.forEach { reciter ->
                val status = media?.reciterStatus(reciter.id)
                val missing = media?.layout?.audioPacks(reciter.id).orEmpty().filterNot { media?.state(it)?.let { s -> s.available || s.active } ?: true }
                // Chosen now, a voice without the surah downloads it first, the voice heard going on meanwhile.
                val forSurah = surah?.takeIf { reciter.id != selected && media != null }?.let { s ->
                    val packs = media!!.recitationPacks(reciter.id, s..s)
                    val absent = media.missing(packs)
                    if (absent.isEmpty()) "سورة ${surahName(s)} محمّلة"
                    else if (reciter.id == switchingTo) "يتغيّر القارئ بعد تنزيل سورة ${surahName(s)}"
                    else "يتطلّب تنزيل سورة ${surahName(s)}${quranPackCompanions(absent.first(), s, surahName)} · " +
                        quranSize(absent.sumOf { it.archive.bytes })
                }
                Row(
                    Modifier.fillMaxWidth().selectable(selected = reciter.id == selected, role = Role.RadioButton) { onSelect(reciter.id) }
                        .heightIn(min = 48.dp).padding(vertical = 10.dp).testTag("quran_reciter_${reciter.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = reciter.id == selected, onClick = null, modifier = Modifier.padding(horizontal = 10.dp),
                        colors = RadioButtonDefaults.colors(selectedColor = AppAccent))
                    // With large text the button goes under the name, which would otherwise be a word wide.
                    BesideOrBelow(Modifier.weight(1f), minLeadingEms = 8f, leading = {
                        Column {
                            Text(reciter.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
                            if (forSurah != null) Text(forSurah, fontSize = 12.sp, color = AppAccent)
                            if (status != null) Text(status, fontSize = 12.sp, color = TextMuted)
                        }
                    }) {
                        if (missing.isNotEmpty() && media != null) TextButton(onClick = { media.fetch(missing, allowMetered = false) }) {
                            Text("نزّل الكل", fontSize = 13.sp)
                        }
                    }
                }
                HorizontalDivider(color = AppBorder)
            }
            BesideOrBelow(Modifier.fillMaxWidth().padding(top = 8.dp), leading = {
                Text("رواية قالون عن نافع", fontSize = 12.sp, color = TextMuted)
            }) {
                if (media?.layout != null) TextButton(onClick = onManage, modifier = Modifier.testTag("quran_manage_downloads")) { Text("إدارة التنزيلات") }
            }
        }
    }
}

/** Every downloadable part of the Quran, with its size, its state and what can be done with it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuranDownloadsSheet(
    media: QuranMedia,
    mobileData: ActivityResultLauncher<IntentSenderRequest>,
    onCancelPages: () -> Unit,
    onDeleted: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    AppModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AppBackground) {
        Column(Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 16.dp).testTag("quran_downloads_sheet")) {
            QuranPanelHeader("التنزيلات", onDismiss)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                media.pages?.let { pages ->
                    DownloadCard("صفحات المصحف") {
                        val state = media.state(pages)
                        if (state.available) Text("${quranSize(pages.archive.bytes)} · محمّلة", fontSize = 12.sp, color = TextMuted)
                        else QuranPagesDownloadBanner(
                            media = media,
                            onDownload = { allowMetered -> media.fetch(listOf(pages), allowMetered) },
                            onUseMobileData = { media.source?.confirmMobileData(listOf(pages), mobileData) },
                            onCancel = onCancelPages,
                        )
                    }
                }
                media.tafsirPacks.forEach { pack ->
                    key(pack.name) {
                        QuranTafsirDownloadCard(media, pack, {
                            media.source?.confirmMobileData(listOf(pack), mobileData)
                        }, allowRemoval = true)
                    }
                }
                QuranRecitationDownloadPicker(media)
                QuranAudioController.reciters.forEach { reciter ->
                    DownloadCard(reciter.name) {
                        QuranRecitationDownloadsSection(
                            media = media,
                            reciterId = reciter.id,
                            onDownloadAll = { media.fetch(media.layout?.audioPacks(reciter.id).orEmpty(), allowMetered = false) },
                            onUseMobileData = { packs: List<QuranPack> -> media.source?.confirmMobileData(packs, mobileData) },
                            onDelete = { packs ->
                                if (QuranAudioController.state.value.reciterId == reciter.id) QuranAudioController.stop(context)
                                media.source?.remove(packs)
                                onDeleted(reciter.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DownloadCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = Color.White, border = BorderStroke(1.dp, AppBorder)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
            content()
        }
    }
}

@Composable
internal fun QuranTafsirDownloadCard(
    media: QuranMedia,
    pack: QuranPack,
    onUseMobileData: () -> Unit,
    allowRemoval: Boolean = false,
    onDownloadStarted: () -> Unit = {},
    onDownloadCancelled: () -> Unit = {},
) {
    val title = media.tafsirTitle(pack) ?: return
    val state = media.state(pack)
    val size = quranSize(pack.archive.bytes)
    val packs = listOf(pack)
    val source = media.source
    var confirmDelete by remember(pack.name) { mutableStateOf(false) }
    DownloadCard(title, Modifier.testTag("quran_tafsir_card_${pack.tafsirBookId}")) {
        if (state.previousVersion) Text("يمكنك قراءة النسخة المحفوظة حتى يكتمل التحديث.", color = TextMuted)
        when (state.status) {
            QuranPackStatus.Available -> Text("محمّل على هذا الجهاز · $size", color = TextMuted)
            QuranPackStatus.Missing, QuranPackStatus.Failed -> {
                if (state.status == QuranPackStatus.Failed) Text(quranDownloadProblemText(state.problem), color = MaterialTheme.colorScheme.error)
                if (state.problem != QuranDownloadProblem.Unpublished) Button(
                    onClick = {
                        if (source != null) {
                            // A single book explicitly requested, like a requested recitation.
                            source.fetch(packs, allowMetered = true)
                            onDownloadStarted()
                        }
                    },
                    modifier = Modifier.testTag("quran_tafsir_download"),
                ) {
                    Text(when {
                        state.status == QuranPackStatus.Failed -> "أعد المحاولة ($size)"
                        state.previousVersion -> "حدّث الكتاب ($size)"
                        else -> "نزّل الكتاب ($size)"
                    })
                }
            }
            QuranPackStatus.WaitingForWifi, QuranPackStatus.NeedsConfirmation -> {
                val needsConfirmation = state.status == QuranPackStatus.NeedsConfirmation
                Text(if (needsConfirmation) "بانتظار تأكيد التنزيل" else "بانتظار شبكة ${ltr("Wi-Fi")}", color = TextMuted)
                TextButton(onClick = onUseMobileData, modifier = Modifier.testTag("quran_tafsir_mobile_data")) {
                    Text(if (needsConfirmation) "تأكيد التنزيل ($size)" else "استخدم بيانات الهاتف ($size)")
                }
            }
            QuranPackStatus.Pending -> Text("بانتظار بدء التنزيل · $size", color = TextMuted)
            QuranPackStatus.Downloading, QuranPackStatus.Transferring -> {
                val total = state.totalBytes.takeIf { it > 0 } ?: pack.archive.bytes.coerceAtLeast(1L)
                val progress = if (state.status == QuranPackStatus.Transferring) 1f else (state.downloadedBytes.toFloat() / total).coerceIn(0f, 1f)
                Text(if (state.status == QuranPackStatus.Transferring) "جارٍ تجهيز الكتاب…" else "جارٍ التنزيل · ${quranPercent(progress)} من $size")
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().testTag("quran_tafsir_progress"),
                    color = AppAccent, trackColor = AppBorder)
            }
        }
        if (state.active) TextButton(onClick = {
            source?.cancel(packs)
            onDownloadCancelled()
        }, modifier = Modifier.testTag("quran_tafsir_cancel")) { Text("أوقف التنزيل") }
        if (allowRemoval && (media.downloaded(pack) || state.downloadedBytes > 0)) {
            TextButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag("quran_tafsir_delete")) {
                Text(if (media.downloaded(pack)) "احذف الكتاب" else "احذف ما حُمّل")
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("حذف «$title» من الجهاز؟") },
        text = { Text("يمكنك تنزيل الكتاب مرة أخرى متى شئت.") },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                source?.remove(packs)
            }, modifier = Modifier.testTag("quran_tafsir_delete_confirm")) { Text("احذف") }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } },
    )
}

/** The download prompt and progress in the place of the missing pages. */
@Composable
internal fun QuranPagesEmptyState(
    media: QuranMedia,
    onDownload: () -> Unit,
    onUseMobileData: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!media.pagesStateKnown || media.pagesReady) return
    val pages = media.pages ?: return
    val state = media.state(pages)
    val progress = media.progress(listOf(pages))
    Surface(modifier.widthIn(max = 320.dp).padding(24.dp).testTag("quran_pages_empty"), shape = RoundedCornerShape(20.dp), color = AppBackground, border = BorderStroke(1.dp, AppBorder)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(painterResource(R.drawable.ic_tab_quran), null, Modifier.size(40.dp), tint = AppAccent)
            when (state.status) {
                QuranPackStatus.Pending, QuranPackStatus.Downloading, QuranPackStatus.Transferring -> {
                    val status = when (state.status) {
                        QuranPackStatus.Pending -> "بانتظار بدء تنزيل الصفحات…"
                        QuranPackStatus.Transferring -> "جارٍ تجهيز الصفحات…"
                        else -> "جارٍ تنزيل الصفحات · ${quranPercent(progress ?: 0f)}"
                    }
                    Text(status, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
                    Text(quranSize(pages.archive.bytes), fontSize = 13.sp, color = TextMuted)
                    LinearProgressIndicator(progress = { progress ?: 0f }, Modifier.fillMaxWidth(), color = AppAccent, trackColor = AppBorder)
                }
                QuranPackStatus.WaitingForWifi, QuranPackStatus.NeedsConfirmation -> {
                    val needsConfirmation = state.status == QuranPackStatus.NeedsConfirmation
                    Text(if (needsConfirmation) "بانتظار تأكيد تنزيل الصفحات" else "الصفحات بانتظار شبكة Wi-Fi",
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
                    Button(onClick = onUseMobileData, colors = ButtonDefaults.buttonColors(containerColor = AppAccent)) {
                        Text(if (needsConfirmation) "تأكيد التنزيل" else "نزّل ${quranSize(pages.archive.bytes)} عبر بيانات الهاتف")
                    }
                }
                QuranPackStatus.Failed -> {
                    Text(quranDownloadProblemText(state.problem), fontSize = 14.sp, color = AppStrongAccent)
                    Button(onClick = onDownload, colors = ButtonDefaults.buttonColors(containerColor = AppAccent)) { Text("أعد المحاولة") }
                }
                else -> {
                    Text("صفحات المصحف غير محمّلة", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
                    Text("${quranSize(pages.archive.bytes)} · تنزيل لمرة واحدة", fontSize = 13.sp, color = TextMuted)
                    Button(onClick = onDownload, colors = ButtonDefaults.buttonColors(containerColor = AppAccent), modifier = Modifier.testTag("quran_pages_download_button")) {
                        Text("نزّل الصفحات")
                    }
                }
            }
            if (state.active) {
                TextButton(onClick = onCancel, modifier = Modifier.testTag("quran_pages_cancel")) {
                    Text("إلغاء التنزيل")
                }
            }
        }
    }
}
