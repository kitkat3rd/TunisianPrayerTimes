package com.tunisianprayertimes.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.MainTabNavigation
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.audio.QuranAudioController
import com.tunisianprayertimes.ui.theme.TextMuted

// The tab order starts at the right edge in Arabic. The selected tab uses the filled icon.
internal enum class MainDestination(val labelRes: Int, val iconRes: Int, val selectedIconRes: Int) {
    Today(R.string.main_tab_today, R.drawable.ic_tab_prayer, R.drawable.ic_tab_prayer_filled),
    Alarms(R.string.main_tab_alarms, R.drawable.ic_tab_alarms_outline, R.drawable.ic_tab_alarms_filled),
    Quran(R.string.main_tab_quran, R.drawable.ic_tab_quran, R.drawable.ic_tab_quran_filled),
    Adhkar(R.string.adhkar_title, R.drawable.ic_tab_adhkar, R.drawable.ic_tab_adhkar),
    /** «عباداتي»: the Qibla on top, then worship beyond the five prayers (fasting first). */
    Worship(R.string.main_tab_worship, R.drawable.ic_tab_qibla, R.drawable.ic_tab_qibla_filled),
}

internal fun requestedMainTab(destination: String?) = when (destination) {
    MainTabNavigation.DESTINATION_PRAYERS -> MainDestination.Today
    MainTabNavigation.DESTINATION_ALARMS -> MainDestination.Alarms
    MainTabNavigation.DESTINATION_QIBLA, MainTabNavigation.DESTINATION_WORSHIP -> MainDestination.Worship
    MainTabNavigation.DESTINATION_ADHKAR -> MainDestination.Adhkar
    MainTabNavigation.DESTINATION_QURAN -> MainDestination.Quran
    else -> null
}

private fun MainDestination.testTag(): String = when (this) {
    MainDestination.Today -> TestTags.MAIN_TAB_TODAY
    MainDestination.Alarms -> TestTags.MAIN_TAB_ALARMS
    MainDestination.Worship -> TestTags.MAIN_TAB_QIBLA
    MainDestination.Adhkar -> TestTags.MAIN_TAB_ADHKAR
    MainDestination.Quran -> TestTags.MAIN_TAB_QURAN
}

internal val BottomNavigationMinHeight = 64.dp
private val BottomNavigationVerticalPadding = 6.dp
private val BottomNavigationPillWidth = 56.dp
private val BottomNavigationPillHeight = 30.dp
private val BottomNavigationLabelGap = 3.dp
private val BottomNavigationItemFixedHeight = BottomNavigationPillHeight + BottomNavigationLabelGap
private val BottomNavigationLabelSize = 12.sp

/**
 * The bottom bar's labels and its row's height above the system's bar. Each label is one word, so it stays on one line,
 * whole: all labels share one size, as large as the phone's text asks while the longest still fits its tab, and never
 * smaller than without large text. The row grows with that line rather than be cut by a fixed 64dp row.
 */
private class BottomNavigationLabels(val size: TextUnit, val rowHeight: Dp)

@Composable
private fun bottomNavigationLabels(labels: List<String>, widthPx: Float): BottomNavigationLabels {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = LocalTextStyle.current.merge(TextStyle(fontSize = BottomNavigationLabelSize, fontWeight = FontWeight.Bold))
    return remember(labels, widthPx, density, labelStyle) {
        val itemWidthPx = (widthPx - with(density) { 16.dp.toPx() }) / labels.size
        // The item's padding and the label's own.
        val labelWidthPx = (itemWidthPx - with(density) { 12.dp.toPx() }).coerceAtLeast(1f)
        fun widest(px: Float): Int = labels.maxOf { label ->
            textMeasurer.measure(label, labelStyle.copy(fontSize = with(density) { px.toSp() }), maxLines = 1, softWrap = false).size.width
        }
        val largest = with(density) { BottomNavigationLabelSize.toPx() }
        val smallest = minOf(largest, BottomNavigationLabelSize.value * density.density)
        var px = largest
        if (widest(largest) > labelWidthPx) {
            var low = smallest
            var high = largest
            while (high - low > 0.5f) {
                val mid = (low + high) / 2f
                if (widest(mid) <= labelWidthPx) low = mid else high = mid
            }
            px = low
        }
        val size = with(density) { px.toSp() }
        val labelHeightPx = labels.maxOf { label -> textMeasurer.measure(label, labelStyle.copy(fontSize = size), maxLines = 1).size.height }
        val minContentHeightPx = with(density) { (BottomNavigationMinHeight - BottomNavigationVerticalPadding * 2).toPx() }
        val itemContentHeightPx = with(density) { BottomNavigationItemFixedHeight.toPx() } + labelHeightPx
        BottomNavigationLabels(
            size,
            with(density) { (maxOf(minContentHeightPx, itemContentHeightPx) + BottomNavigationVerticalPadding.toPx() * 2f).toDp() },
        )
    }
}

@Composable
internal fun mainBarHeight(): Dp {
    val width = LocalConfiguration.current.screenWidthDp.dp
    return bottomNavigationLabels(
        MainDestination.entries.map { stringResource(it.labelRes) },
        with(LocalDensity.current) { width.toPx() },
    ).rowHeight
}

@Composable
internal fun MainBottomBar(
    selected: MainDestination,
    onSelect: (MainDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val border = LocalAppAppearance.current.border
    val playback by QuranAudioController.state.collectAsState()
    Surface(
        modifier = modifier.fillMaxWidth().drawWithContent {
            drawContent()
            drawLine(border, Offset.Zero, Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
        },
        color = Color.White,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding()) {
            val labels = bottomNavigationLabels(
                MainDestination.entries.map { stringResource(it.labelRes) },
                constraints.maxWidth.toFloat(),
            )
            Row(
                modifier = Modifier.fillMaxWidth().height(labels.rowHeight)
                    .selectableGroup()
                    .padding(horizontal = 8.dp, vertical = BottomNavigationVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MainDestination.entries.forEach { destination ->
                    MainTabItem(destination, destination == selected, labels.size, playback.playing) {
                        if (destination == MainDestination.Quran && destination != selected) {
                            QuranOpenTrace.request("tab")
                            QuranOpening.prefetch(context)
                        }
                        onSelect(destination)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.MainTabItem(
    destination: MainDestination,
    selected: Boolean,
    labelSize: TextUnit,
    playing: Boolean,
    onSelect: (MainDestination) -> Unit,
) {
    val appearancePalette = LocalAppAppearance.current
    val label = stringResource(destination.labelRes)
    val tabPillColor by animateColorAsState(
        targetValue = if (selected) appearancePalette.selectedFill else Color.Transparent,
        label = "bottomTabPill"
    )
    val tabContentColor by animateColorAsState(
        targetValue = if (selected) appearancePalette.strongAccent else TextMuted,
        label = "bottomTabContent"
    )

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxSize()
            .padding(horizontal = 4.dp)
            .testTag(destination.testTag())
            .clip(RoundedCornerShape(12.dp))
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = { onSelect(destination) },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(BottomNavigationPillWidth, BottomNavigationPillHeight)
                .clip(CircleShape)
                .background(tabPillColor),
            contentAlignment = Alignment.Center,
        ) {
            Box {
                Icon(
                    painter = painterResource(
                        if (selected) destination.selectedIconRes else destination.iconRes
                    ),
                    contentDescription = null,
                    tint = tabContentColor,
                    modifier = Modifier.size(24.dp)
                )
                // A recitation plays on while another tab is open.
                if (destination == MainDestination.Quran && !selected && playing) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 3.dp, y = (-2).dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(AppAccent)
                            .testTag("quran_tab_playing")
                    )
                }
            }
        }

        Spacer(Modifier.height(BottomNavigationLabelGap))

        Text(
            text = label,
            fontSize = labelSize,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = tabContentColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        )
    }
}
