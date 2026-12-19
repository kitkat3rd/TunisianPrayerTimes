package com.tunisianprayertimes.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

internal val WakeAlarmAddButtonSpace = 16.dp
internal val WakeAlarmAddButtonSize = 64.dp
private val WakeAlarmAddButtonShadowElevation = 8.dp
private const val RevealDelayMillis = 3_000L

@Composable
internal fun BoxScope.WakeAlarmAddButton(
    scroll: ScrollState,
    bottomPadding: Dp,
    onClick: () -> Unit,
) {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(scroll) {
        var previous = scroll.value
        snapshotFlow { scroll.value to scroll.isScrollInProgress }.collectLatest { (value, scrolling) ->
            val direction = value.compareTo(previous)
            previous = value
            when {
                !scrolling -> {
                    delay(RevealDelayMillis)
                    visible = true
                }
                direction < 0 -> visible = true
                // Include a pull against the bottom edge even when the scroll position cannot change.
                direction > 0 || value >= scroll.maxValue -> visible = false
            }
        }
    }
    if (!visible) return
    val modifier = Modifier.align(Alignment.BottomEnd)
        .padding(end = 24.dp, bottom = bottomPadding + WakeAlarmAddButtonSpace)
    val shape = RoundedCornerShape(22.dp)

    Button(
        onClick = onClick,
        modifier = modifier
            .graphicsLayer {
                shadowElevation = WakeAlarmAddButtonShadowElevation.toPx()
                this.shape = shape
                clip = false
            }
            .testTag(TestTags.WAKE_ALARM_ADD_BUTTON)
            .size(WakeAlarmAddButtonSize),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = AppAccent,
            disabledContainerColor = AppAccent,
            disabledContentColor = Color.White,
        ),
        contentPadding = PaddingValues(0.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_add),
            contentDescription = stringResource(R.string.wake_quick_add_title),
            tint = Color.White,
            modifier = Modifier.size(30.dp),
        )
    }
}
