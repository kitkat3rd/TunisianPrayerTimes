package com.tunisianprayertimes.ui

import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.MainTabRequests

@Composable
internal fun BoxScope.MainTabLayout(
    activity: AppCompatActivity,
    request: MainTabRequests.Request,
    destination: MainDestination,
    onSelect: (MainDestination) -> Unit,
    showAddAlarm: Boolean,
    onAddAlarm: () -> Unit,
    today: @Composable ColumnScope.() -> Unit,
    alarms: @Composable ColumnScope.() -> Unit,
    worship: @Composable ColumnScope.() -> Unit,
) {
    val todayScroll = rememberScrollState()
    val alarmsScroll = rememberScrollState()
    val worshipScroll = rememberScrollState()
    val tabState = rememberSaveableStateHolder()

    val density = LocalDensity.current
    val insetPx = WindowInsets.navigationBars.getBottom(density)
    // The measured bar already includes the system inset. Only the scrolling tabs need an extra gap.
    var barHeightPx by remember { mutableIntStateOf(with(density) { BottomNavigationMinHeight.roundToPx() } + insetPx) }
    val contentPadding = with(density) { (barHeightPx + 12.dp.roundToPx()).toDp() }
    var quranHidesNavigation by remember { mutableStateOf(false) }
    val navigationHidden = quranHidesNavigation && destination == MainDestination.Quran
    val quranBottomPadding by animateDpAsState(
        targetValue = with(density) { (if (navigationHidden) insetPx else barHeightPx).toDp() },
        label = "quranBottomPadding",
    )
    val contentModifier = Modifier.fillMaxSize().padding(bottom = contentPadding)
    when (destination) {
        MainDestination.Adhkar -> tabState.SaveableStateProvider("adhkar") {
            AdhkarScreen(
                activity = activity,
                requestedReminderId = request.dhikrReminderId,
                requestedReminderSequence = request.sequence,
                requestedOccurrenceId = request.dhikrOccurrenceId,
                modifier = contentModifier,
            )
        }
        MainDestination.Quran -> tabState.SaveableStateProvider("quran") {
            // The page stays in place. Only the dock and cards follow the sliding bar.
            val gestureBar = with(density) { insetPx.toDp() }
            val barRoom = mainBarHeight()
            QuranScreen(
                modifier = Modifier.fillMaxSize().padding(bottom = gestureBar),
                bottomBar = { (quranBottomPadding - gestureBar).coerceAtLeast(0.dp) },
                bottomBarRoom = { barRoom },
                onHideNavigation = { quranHidesNavigation = it },
                hifzRequest = request.quranAction?.let { it to request.sequence },
            )
        }
        MainDestination.Today -> ScrollingTab(todayScroll, contentPadding, content = today)
        MainDestination.Alarms -> ScrollingTab(alarmsScroll, contentPadding, topGap = 12.dp, content = alarms)
        MainDestination.Worship -> ScrollingTab(worshipScroll, contentPadding, topGap = 12.dp, content = worship)
    }

    AnimatedVisibility(
        visible = !navigationHidden,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically { it },
        exit = slideOutVertically { it },
    ) {
        MainBottomBar(destination, onSelect, Modifier.onSizeChanged { barHeightPx = it.height })
    }
    if (destination == MainDestination.Alarms && showAddAlarm) {
        WakeAlarmAddButton(alarmsScroll, contentPadding, onAddAlarm)
    }
}

@Composable
private fun ScrollingTab(
    scrollState: ScrollState,
    bottomPadding: Dp,
    topGap: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize()
            .background(LocalAppAppearance.current.background)
            .padding(bottom = bottomPadding)
            .statusBarsPadding()
            .verticalScroll(scrollState),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            if (topGap > 0.dp) Spacer(Modifier.height(topGap))
            content()
        }
    }
}
