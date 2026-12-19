package com.tunisianprayertimes.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

private val SheetDismissVelocity = 1600.dp // Density-independent pixels per second.

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val onDismiss by rememberUpdatedState(onDismissRequest)
    var dismissedByFlick by remember(sheetState) { mutableStateOf(false) }
    val dismissVelocityPx = with(LocalDensity.current) { SheetDismissVelocity.toPx() }
    val scrollGuard = remember(sheetState, dismissVelocityPx) {
        SheetScrollGuard(dismissVelocityPx) {
            if (sheetState.isVisible && sheetState.targetValue != SheetValue.Hidden) {
                sheetState.hide()
                if (!sheetState.isVisible) {
                    dismissedByFlick = true
                    onDismiss()
                }
            }
        }
    }
    // Reserve the safe area outside the draggable surface. Material's default top padding
    // depends on the current drag offset, so it can resize the sheet during its own settling
    // animation and keep changing the target. Read the insets in the sheet's dialog window.
    val safeTop = Modifier.composed {
        Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
    }
    ModalBottomSheet(
        // Material can also report the hidden state when the nested fling finishes.
        onDismissRequest = { if (!dismissedByFlick) onDismiss() },
        modifier = safeTop.padding(top = 8.dp).then(modifier),
        sheetState = sheetState,
        shape = shape,
        containerColor = containerColor,
        contentWindowInsets = { BottomSheetDefaults.windowInsets.only(WindowInsetsSides.Bottom) },
        properties = properties,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().nestedScroll(scrollGuard).pointerInput(scrollGuard) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (sheetState.isVisible) dismissedByFlick = false
                    scrollGuard.startGesture()
                }
            },
            content = content,
        )
    }
}
