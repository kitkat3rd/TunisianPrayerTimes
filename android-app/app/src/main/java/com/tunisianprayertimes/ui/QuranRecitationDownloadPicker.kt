package com.tunisianprayertimes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranRepository
import com.tunisianprayertimes.quran.QuranSurah
import com.tunisianprayertimes.quran.assets.QuranPack
import com.tunisianprayertimes.quran.assets.QuranPackStatus
import com.tunisianprayertimes.quran.audio.QuranReciter
import com.tunisianprayertimes.quran.quranNameKey
import com.tunisianprayertimes.ui.theme.CardBg
import com.tunisianprayertimes.ui.theme.TextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun QuranRecitationDownloadPicker(media: QuranMedia, reciter: QuranReciter, onDismiss: () -> Unit) {
    val packs = remember(media.layout, reciter.id) { media.layout?.audioPacks(reciter.id).orEmpty() }
    if (packs.isEmpty()) return
    // Zero represents the complete recitation. Null shows the list of scopes.
    var selectedSurah by rememberSaveable { mutableStateOf<Int?>(null) }
    val scopeListState = rememberSaveableStateHolder()
    val context = LocalContext.current.applicationContext
    val chapters by produceState<List<QuranSurah>?>(QuranRepository.loaded()?.surahs, context) {
        if (value == null) value = withContext(Dispatchers.IO) {
            runCatching { QuranRepository.load(context).surahs }.getOrDefault(emptyList())
        }
    }
    val selection = selectedSurah
    Dialog(onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler(enabled = selection != null) { selectedSurah = null }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier.safeDrawingPadding().padding(horizontal = 12.dp, vertical = 10.dp)
                    .widthIn(max = 452.dp).fillMaxWidth().heightIn(max = 584.dp).semantics { paneTitle = reciter.name },
                shape = RoundedCornerShape(24.dp), color = AppBackground,
            ) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().background(AppStrongAccent).padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selection != null) {
                            IconButton(onClick = { selectedSurah = null },
                                modifier = Modifier.size(48.dp).testTag("quran_offline_audio_picker_back")) {
                                Icon(painterResource(R.drawable.ic_adhkar_back), stringResource(R.string.quran_offline_audio_back),
                                    Modifier.size(24.dp), tint = Color.White)
                            }
                        }
                        Text(reciter.name, Modifier.weight(1f).padding(start = if (selection == null) 12.dp else 0.dp)
                            .semantics { heading() }, color = Color.White,
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp).testTag("quran_offline_audio_picker_close")) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.quran_offline_audio_close),
                                Modifier.size(20.dp), tint = Color.White)
                        }
                    }
                    if (selection == null) {
                        scopeListState.SaveableStateProvider("scopes") {
                            RecitationScopes(media, packs, chapters,
                                Modifier.fillMaxWidth().weight(1f).testTag("quran_offline_audio_picker_list"),
                                onChoose = { selectedSurah = it })
                        }
                    } else {
                        RecitationDownloadConfirmation(
                            media, packs, selection, chapters, onDismiss,
                            Modifier.fillMaxWidth().weight(1f, fill = false),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecitationScopes(
    media: QuranMedia,
    packs: List<QuranPack>,
    chapters: List<QuranSurah>?,
    modifier: Modifier,
    onChoose: (Int) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val listState = rememberLazyListState()
    val updateQuery: (String) -> Unit = { value ->
        if (query.isNotBlank() && value.isBlank()) listState.requestScrollToItem(0)
        query = value
    }
    val bySurah = remember(packs) {
        (1..114).associateWith { number -> packs.filter { it.surahs?.contains(number) == true } }
            .filterValues { it.isNotEmpty() }
    }
    val nameOf = { number: Int -> chapters?.getOrNull(number - 1)?.name ?: number.toString() }
    val matches = remember(bySurah, chapters, query) {
        val needle = quranNameKey(query)
        val number = needle.toIntOrNull() // Recognizes both Western and Arabic-Indic digits.
        bySurah.keys.filter { it == number || (number == null && quranNameKey(nameOf(it)).contains(needle)) }
    }
    LazyColumn(modifier, state = listState, contentPadding = PaddingValues(12.dp)) {
        if (query.isBlank()) {
            item(key = "full") {
                val missing = media.missing(packs)
                RecitationChoice(stringResource(R.string.quran_offline_audio_full), "quran_offline_audio_full",
                    enabled = missing.any { !media.state(it).active }, downloaded = missing.isEmpty(),
                    onClick = { onChoose(0) }, container = AppAccent.copy(alpha = 0.09f),
                    leading = { Icon(painterResource(R.drawable.ic_tab_quran), null, Modifier.size(26.dp), tint = AppStrongAccent) })
            }
        }
        item(key = "search") {
            Column(Modifier.fillMaxWidth().padding(top = if (query.isBlank()) 16.dp else 0.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (query.isBlank()) {
                    Text(stringResource(R.string.quran_offline_audio_single), Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AppStrongAccent)
                }
                OutlinedTextField(
                    value = query, onValueChange = updateQuery, singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("quran_offline_audio_search"),
                    label = { Text(stringResource(R.string.quran_offline_audio_search)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_adhkar_search), null, Modifier.size(20.dp), tint = AppStrongAccent) },
                    trailingIcon = if (query.isEmpty()) null else ({
                        IconButton(onClick = { updateQuery("") }) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.quran_offline_audio_clear),
                                Modifier.size(18.dp), tint = AppStrongAccent)
                        }
                    }),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppAccent, unfocusedBorderColor = TextMuted,
                        focusedLabelColor = AppStrongAccent, unfocusedLabelColor = TextMuted,
                        cursorColor = AppAccent, focusedContainerColor = CardBg, unfocusedContainerColor = CardBg,
                    ),
                )
            }
        }
        when {
            chapters == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = AppAccent) }
            matches.isEmpty() -> item {
                Text(stringResource(R.string.quran_offline_audio_empty), Modifier.padding(12.dp),
                    color = TextMuted, style = MaterialTheme.typography.bodyMedium)
            }
            else -> items(matches, key = { it }) { number ->
                val missing = media.missing(bySurah.getValue(number))
                RecitationChoice(stringResource(R.string.quran_offline_audio_surah, nameOf(number)), "quran_offline_audio_surah_$number",
                    enabled = missing.any { !media.state(it).active }, downloaded = missing.isEmpty(),
                    onClick = {
                        focus.clearFocus()
                        onChoose(number)
                    }, container = Color.Transparent, leading = {
                        Box(Modifier.widthIn(min = 34.dp).background(CardBg, RoundedCornerShape(8.dp)).padding(4.dp),
                            contentAlignment = Alignment.Center) {
                            Text(number.toString(), style = MaterialTheme.typography.labelMedium,
                                color = AppStrongAccent, fontWeight = FontWeight.Bold)
                        }
                    })
                HorizontalDivider(color = AppBorder)
            }
        }
    }
}

@Composable
private fun RecitationChoice(
    title: String,
    tag: String,
    enabled: Boolean,
    downloaded: Boolean,
    onClick: () -> Unit,
    container: Color = CardBg,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(container)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp).testTag(tag).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = AppStrongAccent, fontWeight = FontWeight.SemiBold)
            if (!enabled) {
                Text(stringResource(if (downloaded) R.string.quran_offline_audio_available else R.string.quran_offline_audio_queued),
                    style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
        }
        if (enabled || downloaded) {
            Icon(painterResource(if (downloaded) R.drawable.ic_check else R.drawable.ic_qibla_chevron), null,
                Modifier.size(18.dp), tint = AppAccent)
        }
    }
}

@Composable
private fun RecitationDownloadConfirmation(
    media: QuranMedia,
    packs: List<QuranPack>,
    surah: Int,
    chapters: List<QuranSurah>?,
    onRequested: () -> Unit,
    modifier: Modifier,
) {
    val complete = surah == 0
    val nameOf = { number: Int -> chapters?.getOrNull(number - 1)?.name ?: number.toString() }
    val scopePacks = if (complete) packs else packs.filter { it.surahs?.contains(surah) == true }
    val missing = media.missing(scopePacks)
    val fetchable = missing.filterNot { media.state(it).active }
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val scope = if (complete) stringResource(R.string.quran_offline_audio_full)
            else stringResource(R.string.quran_offline_audio_surah, nameOf(surah))
        Text(scope, Modifier.semantics { heading() }, color = AppStrongAccent, style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold)
        if (fetchable.isEmpty()) {
            Text(stringResource(if (missing.isEmpty()) R.string.quran_offline_audio_available else R.string.quran_offline_audio_queued),
                color = TextMuted, style = MaterialTheme.typography.bodyMedium)
        } else {
            val companions = if (complete) "" else quranPackCompanions(fetchable.first(), surah, nameOf)
            if (companions.isNotEmpty()) {
                Text(stringResource(R.string.quran_offline_audio_companions, companions),
                    color = TextMuted, style = MaterialTheme.typography.bodyMedium)
            }
            val failure = fetchable.map(media::state).firstOrNull { it.status == QuranPackStatus.Failed }
            if (failure != null) {
                Text(quranDownloadProblemText(failure.problem), color = MaterialTheme.colorScheme.error)
            }
            if (media.isMetered()) {
                Text(stringResource(if (complete) R.string.quran_offline_audio_full_metered else R.string.quran_offline_audio_metered),
                    color = TextMuted, style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = {
                    val stillFetchable = media.missing(scopePacks).filterNot { media.state(it).active }
                    media.fetch(stillFetchable, allowMetered = !complete)
                    onRequested()
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("quran_offline_audio_download"),
            ) {
                Text(stringResource(
                    if (failure != null) R.string.quran_offline_audio_retry else R.string.quran_offline_audio_download,
                    quranSize(fetchable.sumOf { it.archive.bytes }),
                ))
            }
        }
    }
}
