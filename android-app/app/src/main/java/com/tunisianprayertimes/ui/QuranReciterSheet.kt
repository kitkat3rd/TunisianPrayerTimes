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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.assets.QuranPack
import com.tunisianprayertimes.quran.assets.QuranDownloadProblem
import com.tunisianprayertimes.quran.assets.QuranPackStatus
import com.tunisianprayertimes.quran.audio.QuranAudioController
import com.tunisianprayertimes.ui.theme.*

private fun QuranMedia.reciterAvailability(reciterId: String): Int? {
    val packs = layout?.audioPacks(reciterId).orEmpty()
    if (packs.isEmpty()) return null
    val ready = packs.count { state(it).available }
    return when {
        ready == packs.size -> R.string.quran_offline_audio_complete
        ready == 0 -> R.string.quran_offline_audio_unavailable
        else -> R.string.quran_offline_audio_partly_available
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
                    Column(Modifier.weight(1f)) {
                        Text(reciter.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
                        if (forSurah != null) {
                            Text(forSurah, fontSize = 12.sp, color = AppAccent)
                        } else {
                            media?.reciterAvailability(reciter.id)?.let {
                                Text(stringResource(it), fontSize = 12.sp, color = TextMuted)
                            }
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
    onCancelled: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var scopeReciterId by rememberSaveable { mutableStateOf<String?>(null) }
    val reciters = remember(media.layout) {
        QuranAudioController.reciters.filter { media.layout?.audioPacks(it.id)?.isNotEmpty() == true }
    }
    AppModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AppBackground) {
        Column(Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 16.dp).testTag("quran_downloads_sheet")) {
            QuranPanelHeader("التنزيلات", onDismiss)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                media.pages?.let { pages ->
                    QuranDownloadGroup {
                        QuranPagesDownloadRow(
                            media = media,
                            onDownload = { allowMetered -> media.fetch(listOf(pages), allowMetered) },
                            onUseMobileData = { media.source?.confirmMobileData(listOf(pages), mobileData) },
                            onCancel = onCancelPages,
                        )
                    }
                }
                if (reciters.isNotEmpty()) QuranDownloadGroup("التلاوات") {
                    reciters.forEachIndexed { index, reciter ->
                        if (index > 0) QuranDownloadDivider()
                        key(reciter.id) {
                            QuranRecitationDownloadRow(
                                media = media,
                                reciterId = reciter.id,
                                title = reciter.name,
                                onChooseScope = { scopeReciterId = reciter.id },
                                onUseMobileData = { packs -> media.source?.confirmMobileData(packs, mobileData) },
                                onCancel = { packs ->
                                    media.source?.cancel(packs)
                                    onCancelled(reciter.id)
                                },
                                onDelete = { packs ->
                                    if (QuranAudioController.state.value.reciterId == reciter.id) QuranAudioController.stop(context)
                                    media.source?.remove(packs)
                                    onDeleted(reciter.id)
                                },
                            )
                        }
                    }
                }
                if (media.tafsirPacks.isNotEmpty()) QuranDownloadGroup("كتب التفسير") {
                    media.tafsirPacks.forEachIndexed { index, pack ->
                        if (index > 0) QuranDownloadDivider()
                        key(pack.name) {
                            QuranTafsirDownloadCard(media, pack, {
                                media.source?.confirmMobileData(listOf(pack), mobileData)
                            }, allowRemoval = true, compact = true)
                        }
                    }
                }
            }
        }
    }
    reciters.firstOrNull { it.id == scopeReciterId }?.let { reciter ->
        key(reciter.id) {
            QuranRecitationDownloadPicker(media, reciter, onDismiss = { scopeReciterId = null })
        }
    }
}

@Composable
private fun QuranDownloadGroup(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column {
        if (title != null) {
            Text(title, Modifier.padding(start = 12.dp, bottom = 4.dp).semantics { heading() },
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
        }
        Surface(shape = RoundedCornerShape(16.dp), color = Color.White, border = BorderStroke(1.dp, AppBorder)) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun QuranDownloadDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = AppBorder)
}

@Composable
internal fun QuranDownloadRow(
    title: String,
    summary: String?,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
    details: @Composable ColumnScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        BesideOrBelow(Modifier.fillMaxWidth().heightIn(min = 48.dp), gap = 8.dp, minLeadingEms = 7f, leading = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
                if (summary != null) Text(summary, fontSize = 13.sp, color = TextMuted)
            }
        }, trailing = action)
        details()
    }
}

@Composable
internal fun QuranDownloadRemovalMenu(
    title: String,
    removalLabel: String,
    menuTag: String,
    removalTag: String,
    onRemove: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(48.dp).testTag(menuTag)) {
            Icon(painterResource(R.drawable.ic_quran_more_vert), "خيارات $title", tint = AppStrongAccent)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(removalLabel) },
                onClick = {
                    expanded = false
                    onRemove()
                },
                modifier = Modifier.testTag(removalTag),
            )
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
    compact: Boolean = false,
) {
    val title = media.tafsirTitle(pack) ?: return
    val state = media.state(pack)
    val size = quranSize(pack.archive.bytes)
    val packs = listOf(pack)
    val source = media.source
    var confirmDelete by remember(pack.name) { mutableStateOf(false) }
    val canDelete = allowRemoval && (media.downloaded(pack) || state.downloadedBytes > 0)
    val failed = state.status == QuranPackStatus.Failed
    val downloadLabel = when {
        state.problem == QuranDownloadProblem.Unpublished -> null
        failed -> "أعد المحاولة"
        state.status != QuranPackStatus.Missing -> null
        state.previousVersion -> if (compact) "حدّث" else "حدّث الكتاب"
        compact -> "نزّل"
        pack.tafsirBookId == "gharib" -> "نزّل معاني الكلمات"
        else -> "نزّل التفسير"
    }
    val mobileLabel = when (state.status) {
        QuranPackStatus.NeedsConfirmation -> "تأكيد التنزيل"
        QuranPackStatus.WaitingForWifi -> "استخدم بيانات الهاتف"
        else -> null
    }
    val total = state.totalBytes.takeIf { it > 0 } ?: pack.archive.bytes.coerceAtLeast(1L)
    val progress = when (state.status) {
        QuranPackStatus.Transferring -> 1f
        QuranPackStatus.Downloading -> (state.downloadedBytes.toFloat() / total).coerceIn(0f, 1f)
        else -> null
    }
    val statusText = when (state.status) {
        QuranPackStatus.Available -> if (compact) "محمّل · $size" else "محمّل على هذا الجهاز · $size"
        QuranPackStatus.WaitingForWifi -> "بانتظار شبكة ${ltr("Wi-Fi")}" + if (compact) " · $size" else ""
        QuranPackStatus.NeedsConfirmation -> if (compact) size else "بانتظار تأكيد التنزيل"
        QuranPackStatus.Pending -> "بانتظار بدء التنزيل · $size"
        QuranPackStatus.Downloading -> "جارٍ التنزيل · ${quranPercent(requireNotNull(progress))} من $size"
        QuranPackStatus.Transferring -> "جارٍ تجهيز الكتاب…"
        QuranPackStatus.Missing, QuranPackStatus.Failed -> size.takeIf { compact }
    }
    val startDownload = {
        if (source != null) {
            // A single book explicitly requested, like a requested recitation.
            source.fetch(packs, allowMetered = true)
            onDownloadStarted()
        }
    }
    val actionsBelow: @Composable () -> Unit = {
        if (mobileLabel != null) {
            TextButton(onClick = onUseMobileData, modifier = Modifier.testTag("quran_tafsir_mobile_data")) {
                Text(if (compact) mobileLabel else "$mobileLabel ($size)")
            }
        }
        if (state.active) TextButton(onClick = {
            source?.cancel(packs)
            onDownloadCancelled()
        }, modifier = Modifier.testTag("quran_tafsir_cancel")) { Text("أوقف التنزيل") }
    }
    val notes: @Composable () -> Unit = {
        if (state.previousVersion) Text("يمكنك قراءة النسخة المحفوظة حتى يكتمل التحديث.", color = TextMuted)
        if (failed) Text(quranDownloadProblemText(state.problem), color = MaterialTheme.colorScheme.error)
    }
    val progressBar: @Composable () -> Unit = {
        if (progress != null) LinearProgressIndicator(
            progress = { progress }, modifier = Modifier.fillMaxWidth().testTag("quran_tafsir_progress"),
            color = AppAccent, trackColor = AppBorder,
        )
    }
    val modifier = Modifier.testTag("quran_tafsir_card_${pack.tafsirBookId}")
    if (compact) {
        QuranDownloadRow(title, statusText, modifier, action = {
            if ((downloadLabel != null && !failed) || canDelete) Row(verticalAlignment = Alignment.CenterVertically) {
                if (downloadLabel != null && !failed) {
                    OutlinedButton(onClick = startDownload, modifier = Modifier.testTag("quran_tafsir_download")) {
                        Text(downloadLabel)
                    }
                }
                if (canDelete) QuranDownloadRemovalMenu(
                    title = title,
                    removalLabel = if (media.downloaded(pack)) "حذف التنزيل" else "حذف ما حُمّل",
                    menuTag = "quran_tafsir_download_options",
                    removalTag = "quran_tafsir_delete",
                    onRemove = { confirmDelete = true },
                )
            }
        }) {
            notes()
            progressBar()
            if (failed && downloadLabel != null) {
                TextButton(onClick = startDownload, modifier = Modifier.testTag("quran_tafsir_download")) { Text(downloadLabel) }
            }
            actionsBelow()
        }
    } else {
        // The reader already shows the selected book. Keep each download to one direct action
        // until there is progress or a problem to identify.
        Column(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (state.status != QuranPackStatus.Missing || state.previousVersion) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = AppStrongAccent)
            }
            notes()
            if (statusText != null) {
                Text(statusText, color = if (progress != null) LocalContentColor.current else TextMuted)
            }
            progressBar()
            if (downloadLabel != null) {
                Button(
                    onClick = startDownload,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("quran_tafsir_download")
                        .semantics { contentDescription = "$downloadLabel، $title، $size" },
                    shape = RoundedCornerShape(14.dp),
                    colors = if (pack.tafsirBookId == "gharib") ButtonDefaults.filledTonalButtonColors()
                        else ButtonDefaults.buttonColors(),
                ) {
                    Icon(painterResource(R.drawable.ic_quran_download), null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("$downloadLabel ($size)", textAlign = TextAlign.Center)
                }
            }
            actionsBelow()
            if (canDelete) {
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag("quran_tafsir_delete")) {
                    Text(if (media.downloaded(pack)) "احذف الكتاب" else "احذف ما حُمّل")
                }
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
