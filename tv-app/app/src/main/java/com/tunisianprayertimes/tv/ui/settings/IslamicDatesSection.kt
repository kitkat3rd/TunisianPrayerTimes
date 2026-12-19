package com.tunisianprayertimes.tv.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.DateSource
import com.tunisianprayertimes.EventDate
import com.tunisianprayertimes.IslamicDays
import com.tunisianprayertimes.ManualIslamicDateOverrides
import com.tunisianprayertimes.ManualIslamicDates
import com.tunisianprayertimes.OfficialIslamicDates
import com.tunisianprayertimes.YearDates
import com.tunisianprayertimes.mosque.MosqueSettingsFile
import com.tunisianprayertimes.mosque.MosqueSettingsFile.DateEvent
import com.tunisianprayertimes.tv.data.PrefsManager
import com.tunisianprayertimes.tv.ui.TvStrings
import com.tunisianprayertimes.tv.ui.common.AdminPage
import com.tunisianprayertimes.tv.ui.common.FocusableButton
import com.tunisianprayertimes.tv.ui.common.FocusableSurface
import com.tunisianprayertimes.tv.ui.common.initialFocus
import com.tunisianprayertimes.tv.ui.common.onSurfaceText
import com.tunisianprayertimes.tv.ui.kiosk.HealthLevel
import com.tunisianprayertimes.tv.ui.kiosk.HealthRow
import com.tunisianprayertimes.tv.ui.theme.Midad
import com.tunisianprayertimes.tv.ui.theme.midadStyle
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** The coming Hijri year's dates as the calendar resolves them now, and what the admin set by hand. */
internal class UpcomingDates(val year: Int, val dates: YearDates, val manual: ManualIslamicDates)

/**
 * Where [event] of Hijri [year] goes once its manual date is cleared: the admin's other dates stay,
 * and a manual Ramadan start may have moved the Eid al-Fitr with it. The TV's page and the phone's
 * «تلقائي» both say this date.
 */
internal fun automaticDate(year: Int, manual: ManualIslamicDates, event: DateEvent): EventDate {
    val cleared = when (event) {
        DateEvent.RAMADAN_START -> manual.copy(ramadanStart = null)
        DateEvent.EID_FITR -> manual.copy(eidFitr = null)
        DateEvent.EID_ADHA -> manual.copy(eidAdha = null)
    }
    return IslamicDays.yearDates(year, cleared).valueOf(event)
}

/**
 * The coming year's dates, following the admin's changes and any announcement that arrives. Which
 * year follows the announcements only: the admin's own change never turns the page to another year.
 */
@Composable
internal fun rememberUpcomingDates(today: LocalDate): UpcomingDates {
    val manualAll by ManualIslamicDateOverrides.updates.collectAsState()
    val official by OfficialIslamicDates.updates.collectAsState()
    val year = remember(today, official) { IslamicDays.upcomingYear(today) }
    val dates = remember(year, manualAll, official) { IslamicDays.yearDates(year) }
    return UpcomingDates(year, dates, manualAll[year] ?: ManualIslamicDates())
}

internal val DateEvent.label: String get() = when (this) {
    DateEvent.RAMADAN_START -> TvStrings.RAMADAN_START
    DateEvent.EID_FITR -> TvStrings.EID_FITR
    DateEvent.EID_ADHA -> TvStrings.EID_ADHA
}

private fun YearDates.valueOf(event: DateEvent): EventDate = when (event) {
    DateEvent.RAMADAN_START -> ramadanStart
    DateEvent.EID_FITR -> eidFitr
    DateEvent.EID_ADHA -> eidAdha
}

internal data class DateNotice(val year: Int, val event: DateEvent, val value: EventDate) {
    val wallMark: String get() = if (value.conflictsWithAnnouncement) TvStrings.conflictingDateMark(event.label)
        else TvStrings.estimatedDateMark(event.label)
    val healthRow: HealthRow get() {
        val text = if (value.conflictsWithAnnouncement) {
            "${event.label} · ${TvStrings.mosqueDate(value.date)} · ${TvStrings.ANNOUNCED_DATE} ${TvStrings.gregorianDate(value.withoutManual)}"
        } else TvStrings.estimatedDateRow(event.label, dateLabel(value))
        return HealthRow(HealthLevel.WARNING, text, fix = TvStrings.DATE_SETTINGS_PATH)
    }
}

/** A missing national decision can affect an online TV too. Dismissing its reminder never sets a date. */
internal object EstimatedDates {
    fun pending(today: LocalDate, prefs: PrefsManager): List<DateNotice> =
        notices(today, IslamicDays.yearDates(IslamicDays.upcomingYear(today)), prefs::dismissedDateReminder)

    fun notices(
        today: LocalDate,
        dates: YearDates,
        isDismissed: (Int, DateEvent, LocalDate) -> Boolean,
    ): List<DateNotice> = DateEvent.entries.mapNotNull { event ->
        val value = dates.valueOf(event)
        if (today !in value.watchWindow) return@mapNotNull null
        val pending = value.source == DateSource.ESTIMATE && !isDismissed(dates.hijriYear, event, value.date)
        if (pending || value.conflictsWithAnnouncement) DateNotice(dates.hijriYear, event, value) else null
    }
}

/** A date imported from another TV can exceed this page's range; allow steps back toward the reference. */
internal fun stepDate(current: LocalDate, reference: LocalDate, days: Long): LocalDate {
    val next = current.plusDays(days)
    val distance = abs(ChronoUnit.DAYS.between(reference, next))
    return if (distance <= IslamicDays.MAX_MANUAL_SHIFT_DAYS ||
        distance < abs(ChronoUnit.DAYS.between(reference, current))) next else current
}

/** Give both feasible dates compactly on the wall's admin screens. */
internal fun dateLabel(value: EventDate): String {
    val (first, last) = value.candidateDates.let { it.start to it.endInclusive }
    if (value.source != DateSource.ESTIMATE || first == last) return TvStrings.gregorianDate(value.date)
    val firstLabel = if (first.year == last.year && first.month == last.month) first.dayOfMonth.toString()
        else TvStrings.gregorianDate(first, withWeekday = false)
    return "$firstLabel أو ${TvStrings.gregorianDate(last, withWeekday = false)}"
}

/** Where a date comes from, in a word. */
internal fun sourceLabel(source: DateSource): String = when (source) {
    DateSource.MANUAL -> TvStrings.SOURCE_MANUAL
    DateSource.OFFICIAL -> TvStrings.SOURCE_OFFICIAL
    DateSource.ESTIMATE -> TvStrings.SOURCE_ESTIMATE
}

/** Selecting a mosque date, returning to automatic, and dismissing a reminder are independent actions. */
@Composable
internal fun IslamicDatesSection(today: LocalDate, notices: List<DateNotice>, onDismiss: (DateNotice) -> Unit) {
    val upcoming = rememberUpcomingDates(today)
    val manual = upcoming.manual
    fun change(event: DateEvent, date: LocalDate?): String? {
        val proposed = when (event) {
            DateEvent.RAMADAN_START -> manual.copy(ramadanStart = date)
            DateEvent.EID_FITR -> manual.copy(eidFitr = date)
            DateEvent.EID_ADHA -> manual.copy(eidAdha = date)
        }
        if (date != null) MosqueSettingsFile.datesConflict(upcoming.dates, proposed, setOf(event))?.let { return it }
        ManualIslamicDateOverrides.set(upcoming.year, proposed)
        return null
    }

    AdminPage(title = "${TvStrings.ISLAMIC_DATES_TITLE} ${TvStrings.hijriYear(upcoming.year)}", scroll = true) {
        Column(Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (event in DateEvent.entries) key(upcoming.year, event) {
                val override = when (event) {
                    DateEvent.RAMADAN_START -> manual.ramadanStart
                    DateEvent.EID_FITR -> manual.eidFitr
                    DateEvent.EID_ADHA -> manual.eidAdha
                }
                EventRow(event, upcoming.dates.valueOf(event), override,
                    notices.firstOrNull { it.event == event && it.year == upcoming.year }, onDismiss,
                    automatic = { automaticDate(upcoming.year, manual, event).date },
                    onChange = { change(event, it) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventRow(
    id: DateEvent,
    event: EventDate,
    manual: LocalDate?,
    notice: DateNotice?,
    onDismiss: (DateNotice) -> Unit,
    automatic: () -> LocalDate,
    onChange: (LocalDate?) -> String?,
) {
    val editButton = remember { FocusRequester() }
    // A fresh national decision cancels a half-edited estimate instead of saving it as a mosque date.
    var draft by remember(event, manual) { mutableStateOf<LocalDate?>(null) }
    var problem by remember(event, manual) { mutableStateOf<String?>(null) }
    val selected = draft
    fun finish() {
        draft = null
        problem = null
        editButton.requestFocus()
    }

    Column(
        Modifier.fillMaxWidth().background(Midad.SurfaceRaised, RoundedCornerShape(8.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("${id.label} · ${dateLabel(event)} · ${sourceLabel(event.source)}",
            style = midadStyle(17.sp, FontWeight.Medium))
        if (event.conflictsWithAnnouncement) {
            Text("${TvStrings.ANNOUNCED_DATE} ${TvStrings.gregorianDate(event.withoutManual)}",
                style = midadStyle(14.sp, color = Midad.Alert))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DateAction(
                if (selected == null) TvStrings.SET_MOSQUE_DATE else TvStrings.CANCEL,
                Modifier.focusRequester(editButton).initialFocus(id == DateEvent.RAMADAN_START),
            ) {
                if (selected == null) draft = manual ?: event.date else finish()
            }
            if (manual != null && selected == null) {
                DateAction("${TvStrings.AUTOMATIC} · ${TvStrings.gregorianDate(automatic())}") {
                    problem = onChange(null)
                    editButton.requestFocus()
                }
            }
            if (notice != null && event.source == DateSource.ESTIMATE && selected == null) {
                DateAction(TvStrings.DISMISS_DATE_REMINDER) {
                    editButton.requestFocus()
                    onDismiss(notice)
                }
            }
        }
        if (selected != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                val previous = { draft = stepDate(selected, event.withoutManual, -1); problem = null }
                FocusableButton("−", previous, Modifier.dateControl("اليوم السابق", previous), repeats = true)
                Text(TvStrings.gregorianDate(selected), modifier = Modifier.weight(1f), style = midadStyle(17.sp))
                val next = { draft = stepDate(selected, event.withoutManual, 1); problem = null }
                FocusableButton("+", next, Modifier.dateControl("اليوم التالي", next), repeats = true)
            }
            Text(TvStrings.MOSQUE_DATE_PRIORITY, style = midadStyle(14.sp, color = Midad.Muted))
            DateAction(TvStrings.USE_MOSQUE_DATE) {
                val error = onChange(selected)
                if (error != null) problem = error else finish()
            }
        }
        problem?.let { Text(it, style = midadStyle(14.sp, color = Midad.Alert)) }
    }
}

private fun Modifier.dateControl(label: String, action: () -> Unit): Modifier = semantics(mergeDescendants = true) {
    contentDescription = label
    role = Role.Button
    onClick { action(); true }
}

@Composable
private fun DateAction(label: String, modifier: Modifier = Modifier, click: () -> Unit) {
    FocusableSurface(onClick = click, modifier = modifier.heightIn(min = 38.dp).dateControl(label, click),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)) { focused ->
        Text(label, style = midadStyle(15.sp, color = onSurfaceText(focused)))
    }
}
