package com.tunisianprayertimes.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.MosqueReadiness
import com.tunisianprayertimes.mosque.MosqueSettingsActivity
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.mosque.SilenceMethodRow
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Declining setup is a first-run decision, separate from the two saved silencing methods. */
private enum class SilenceChoice(
    val mode: AutomaticSilenceMode?,
    @get:StringRes val label: Int,
    val tag: String,
) {
    Mosque(AutomaticSilenceMode.TIME_AND_MOSQUE, R.string.first_silence_by_mosque, "silence_method_mosque"),
    Time(AutomaticSilenceMode.TIME_ONLY, R.string.first_silence_by_time, "silence_method_time"),
    Off(null, R.string.first_silence_off, "silence_method_none"),
}

@Composable
internal fun FirstRunSilenceScreen(onContinue: () -> Unit) {
    val context = LocalContext.current
    val finish by rememberUpdatedState(onContinue)
    val supportsMosques = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    var selected by rememberSaveable {
        mutableStateOf(if (supportsMosques) SilenceChoice.Mosque else SilenceChoice.Time)
    }
    var previewRequest by rememberSaveable { mutableIntStateOf(0) }
    var awaitingSetup by rememberSaveable { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        revision++
        onPauseOrDispose { }
    }
    val savedMode = remember(revision) { MosqueSilenceSettings.mode(context) }
    val requested = remember(revision) { PrefsManager.isAutomaticSilenceRequested(context) }
    val resumeMode = savedMode?.takeIf { requested }
    var issues by remember(revision) { mutableStateOf<List<Int>?>(null) }
    var checkFailed by remember(revision) { mutableStateOf(false) }
    LaunchedEffect(revision) {
        if (!requested || savedMode == null) return@LaunchedEffect
        try {
            issues = withContext(Dispatchers.IO) { MosqueReadiness.forMode(context, savedMode) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            checkFailed = true
        }
    }
    val setup = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        awaitingSetup = false
        revision++
        if (!PrefsManager.isFirstRunSilencePending(context)) finish()
    }
    fun continueWithoutSilence() {
        PrefsManager.declineFirstRunSilence(context)
        finish()
    }
    fun continueWithSelection() {
        if (awaitingSetup) return
        val mode = resumeMode ?: selected.mode
        if (mode == null && PrefsManager.hasConfirmedPlace(context)) return continueWithoutSilence()
        awaitingSetup = true
        setup.launch(MosqueSettingsActivity.onboardingIntent(context, mode))
    }

    val savedLabel = stringResource(
        if (savedMode == AutomaticSilenceMode.TIME_AND_MOSQUE) R.string.mosque_mode_combined else R.string.mosque_mode_time,
    )
    val firstIssue = issues?.firstOrNull()
    val status = when {
        requested && (savedMode == null || checkFailed) -> stringResource(R.string.first_silence_check_failed)
        requested && !PrefsManager.hasConfirmedPlace(context) -> stringResource(R.string.mosque_waiting_for_place)
        requested && firstIssue != null -> stringResource(R.string.first_silence_pending, savedLabel, stringResource(firstIssue))
        requested -> stringResource(R.string.first_silence_incomplete, savedLabel)
        else -> null
    }
    val title = stringResource(R.string.first_silence_title)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(AppBackground).safeDrawingPadding()
            .testTag("onboarding_silence").semantics { paneTitle = title },
        contentAlignment = Alignment.Center,
    ) {
        val fontScale = LocalDensity.current.fontScale
        val largeText = fontScale >= 1.4f
        val shortScreen = maxHeight <= 700.dp
        val wideScreen = maxWidth >= 600.dp
        val compactActions = largeText && (shortScreen || maxWidth < 360.dp)
        // Keep the choices and Continue in the same scroll at enlarged text sizes.
        val pinActions = !wideScreen && !largeText && maxHeight >= 510.dp
        val sidePadding = if (maxWidth < 400.dp) 16.dp else 20.dp
        val spacing = when {
            shortScreen -> 6.dp
            largeText -> 10.dp
            else -> 16.dp
        }
        val scroll = rememberScrollState()
        val frame = Modifier.widthIn(max = 504.dp)
            .then(if (wideScreen) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
            .firstRunEntrance()
            .padding(horizontal = sidePadding)
        val offer: @Composable () -> Unit = {
            FirstRunHeader(
                title = title,
                art = if (resumeMode == null) null else FirstRunArt.Silence,
                titleModifier = Modifier.testTag("onboarding_silence_title"),
            )
            if (status != null) {
                Text(
                    text = status,
                    modifier = Modifier.fillMaxWidth()
                        .background(PrayerSilencePalette.TintedStrip, RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("onboarding_silence_status")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                    color = PrayerSilencePalette.PrimaryText,
                )
            }
            if (resumeMode == null) {
                // A change of selection immediately releases the old replay action
                // and its clock. A short entrance never covers the next selection.
                val slot = Modifier.layoutId(PreviewSlot).fillMaxWidth()
                    .previewEntrance(selected, previewRequest)
                val mode = selected.mode
                if (mode == null) {
                    FirstRunManualSilencePreview(previewRequest, onReplay = { previewRequest++ }, modifier = slot)
                } else {
                    FirstRunSilencePreview(mode, previewRequest, slot)
                }
                val choices = if (supportsMosques) {
                    SilenceChoice.entries
                } else {
                    listOf(SilenceChoice.Time, SilenceChoice.Off, SilenceChoice.Mosque)
                }
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (choice in choices) {
                        if (requested && choice == SilenceChoice.Off) continue
                        val enabled = choice != SilenceChoice.Mosque || supportsMosques
                        SilenceMethodRow(
                            title = stringResource(choice.label),
                            selected = selected == choice,
                            enabled = enabled,
                            tag = choice.tag,
                            summary = if (enabled) null else stringResource(R.string.mosque_needs_android),
                            compact = true,
                        ) {
                            if (selected == choice) previewRequest++ else selected = choice
                        }
                    }
                }
            }
        }
        val actions: @Composable () -> Unit = {
            Column(
                Modifier.fillMaxWidth().padding(vertical = if (shortScreen) 4.dp else 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Button(
                    onClick = ::continueWithSelection,
                    enabled = !awaitingSetup,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("onboarding_silence_setup"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppAccent),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = if (compactActions) 4.dp else 8.dp),
                ) {
                    Text(
                        stringResource(if (requested) R.string.first_silence_resume else R.string.mosque_continue),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (compactActions) 16.sp else 17.sp, lineHeight = 24.sp,
                        textAlign = TextAlign.Center,
                    )
                }
                if (requested) {
                    TextButton(
                        onClick = ::continueWithoutSilence,
                        enabled = !awaitingSetup,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_silence_continue"),
                        colors = ButtonDefaults.textButtonColors(contentColor = AppStrongAccent),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = if (compactActions) 2.dp else 8.dp),
                    ) {
                        Text(
                            stringResource(R.string.first_silence_turn_off),
                            fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center,
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(top = if (requested) 0.dp else 8.dp), color = AppBorder)
                AppReportingSwitch(Modifier.testTag("onboarding_contribution"), showInvitation = false)
            }
        }
        if (pinActions) {
            Column(frame) {
                SilenceOfferContent(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(vertical = spacing),
                    spacing, largeText, content = offer,
                )
                actions()
            }
        } else {
            // Measure the footer in the same viewport as the choices. At large font sizes
            // this gives the illustration all remaining height, even after text wraps.
            SilenceOfferContent(frame.verticalScroll(scroll).padding(vertical = spacing), spacing, largeText) {
                offer()
                actions()
            }
        }
    }
}

private const val PreviewSlot = "silence_preview"

/** Measure the text and choices first. Only the illustration yields space before the page scrolls. */
@Composable
private fun SilenceOfferContent(
    modifier: Modifier,
    spacing: Dp,
    largeText: Boolean,
    content: @Composable () -> Unit,
) {
    Layout(modifier = modifier, content = content) { children, constraints ->
        // verticalScroll preserves the viewport's minimum height and unbounds its maximum.
        val loose = constraints.copy(minHeight = 0)
        val gap = spacing.roundToPx()
        val previewIndex = children.indexOfFirst { it.layoutId == PreviewSlot }
        val rows = children.filterIndexed { index, _ -> index != previewIndex }
            .map { it.measure(loose) }.toMutableList()
        var height = rows.sumOf { it.height } + gap * (rows.size - 1)
        if (previewIndex >= 0) {
            // Reserve the same space for all three previews. On a short phone, keep every
            // choice visible above Continue. In landscape the whole page scrolls together.
            // The period, full-width street and phone each occupy their own row.
            val ideal = (constraints.maxWidth / 1.55f).roundToInt() + 156.dp.roundToPx()
            val available = if (constraints.minHeight == 0) ideal else constraints.minHeight - height - gap
            // A small viewport can scroll. Keep a usable illustration in every mode.
            val minimum = if (largeText) 282.dp else 260.dp
            val previewHeight = minOf(available, ideal).coerceAtLeast(minimum.roundToPx())
            val preview = children[previewIndex].measure(loose.copy(minHeight = previewHeight, maxHeight = previewHeight))
            rows.add(previewIndex, preview)
            height += preview.height + gap
        }
        val viewport = constraints.constrainHeight(height)
        layout(constraints.maxWidth, viewport) {
            var y = (viewport - height) / 2
            rows.forEach { row ->
                row.placeRelative(0, y)
                y += row.height + gap
            }
        }
    }
}
