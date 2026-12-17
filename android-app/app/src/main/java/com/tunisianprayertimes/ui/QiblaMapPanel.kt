package com.tunisianprayertimes.ui

import android.os.SystemClock
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.QiblaMapPoint
import com.tunisianprayertimes.R
import com.tunisianprayertimes.normalizeDegrees
import com.tunisianprayertimes.shortestSignedAngleDegrees
import com.tunisianprayertimes.trueMapAngle
import com.tunisianprayertimes.ui.theme.GoldLight
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun QiblaViewSelector(map: Boolean, onSelect: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .16f))
            .padding(3.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (isMap in listOf(false, true)) {
            val selected = map == isMap
            val ink = if (selected) AppStrongAccent else Color.White
            Row(
                modifier = Modifier.weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) Color.White else Color.Transparent)
                    .selectable(selected, role = Role.Tab) { onSelect(isMap) }
                    .heightIn(min = 48.dp).padding(horizontal = 5.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(if (isMap) R.drawable.ic_qibla_map else R.drawable.ic_qibla_compass),
                    contentDescription = null, modifier = Modifier.size(19.dp), tint = ink,
                )
                Text(
                    stringResource(if (isMap) R.string.qibla_view_map else R.string.qibla_view_compass),
                    color = ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp,
                    autoSize = WholeWords(15.sp, maxLines = 1), textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}

@Composable
internal fun QiblaMapPanel(
    session: QiblaMapSession,
    point: QiblaMapPoint?,
    initialZoom: Double,
    accuracyMeters: Float?,
    bearing: Double?,
    heading: Double?,
    approximate: Boolean,
    onTarget: Boolean,
    directionText: String,
    onLocate: () -> Unit,
    nearKaaba: Boolean = false,
    baseMap: @Composable (QiblaViewport, Double, Modifier) -> Unit = { viewport, rotation, modifier ->
        QiblaBaseMap(session, point, initialZoom, bearing != null, accuracyMeters, rotation, viewport, modifier)
    },
) {
    val tool = session.tool
    val editing = tool == QiblaMapTool.Position
    val picking = tool == QiblaMapTool.Walls
    val wallPreview = session.previewingWall
    val aligning = tool == QiblaMapTool.Align
    val view = LocalView.current
    var retry by remember { mutableIntStateOf(0) }
    val viewport = remember(retry) { QiblaViewport() }
    val ready = viewport.load == QiblaMapLoad.Ready
    // Interpolate the short arc only for discrete choices. Dragging follows the
    // finger immediately. The streets, the north indicator and both rays share it.
    val angle = remember(viewport) { Animatable(session.rotation.toFloat()) }
    val direct = session.sight == QiblaSight.Manual || editing || !ready
    LaunchedEffect(session.rotation, direct) {
        val delta = shortestSignedAngleDegrees(angle.value.toDouble(), session.rotation)
        if (direct || abs(delta) < .1) angle.snapTo(session.rotation.toFloat())
        else angle.animateTo(angle.value + delta.toFloat(), tween(220))
    }
    val rotation = if (direct) session.rotation else normalizeDegrees(angle.value.toDouble())
    val rotating = abs(shortestSignedAngleDegrees(rotation, session.rotation)) > .1
    val canChoose = session.canChoosePin
    val outside = point?.canDisplay == false
    val wallResult = if (picking && !session.drawingWall) viewport.wallsAt(point) else null
    val walls = wallResult.orEmpty()
    val noWalls = wallResult?.isEmpty() == true
    val wallActions = if (point == null) emptyList() else walls.map { wall ->
        val degrees = wall.trueFacing(point.latitude).roundToInt().mod(360)
        val label = stringResource(R.string.qibla_map_wall_bearing, degrees)
        CustomAccessibilityAction(label) { session.faceWall(wall, point.latitude); true }
    }
    val help = stringResource(if (picking || wallPreview) R.string.qibla_map_wall_help else R.string.qibla_map_help)
    val pinHelp = stringResource(R.string.qibla_map_pin_help)
    val privacy = stringResource(R.string.qibla_map_privacy)
    val clockwise = stringResource(R.string.qibla_map_turn_clockwise)
    val counterClockwise = stringResource(R.string.qibla_map_turn_anticlockwise)
    val mapLabel = stringResource(R.string.qibla_title)
    val spokenDirection = when {
        aligning && point != null -> {
            val north = trueMapAngle(session.rotation, point.latitude).roundToInt().mod(360)
            stringResource(R.string.qibla_map_selected_direction, north)
        }
        !editing && !session.staticDirection && !approximate && heading != null ->
            stringResource(R.string.qibla_heading, heading.roundToInt().mod(360).toDouble())
        else -> null
    }
    BackHandler {
        if (session.tool != QiblaMapTool.View && point != null) session.stepBack()
        else session.showMap(false)
    }

    val large = LocalDensity.current.fontScale > 1.4f
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val availableHeight = windowHeight * (if (large) .34f else .42f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val height = minOf(maxWidth * .95f, availableHeight).coerceIn(224.dp, 376.dp)
        Box(
            modifier = Modifier.fillMaxWidth().height(height)
                .clipToBounds().background(AppBackground).testTag("qibla_map_surface")
                .semantics {
                    contentDescription = mapLabel
                    if (spokenDirection != null) stateDescription = spokenDirection
                    if (picking) customActions = wallActions
                    if (aligning && !wallPreview) customActions = listOf(
                        CustomAccessibilityAction(clockwise) { session.rotateTo(session.rotation - 1); true },
                        CustomAccessibilityAction(counterClockwise) { session.rotateTo(session.rotation + 1); true },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (!outside && viewport.load != QiblaMapLoad.Failed) {
                key(retry) { baseMap(viewport, rotation, Modifier.matchParentSize()) }
            }
            when {
                outside -> MapMessage(stringResource(R.string.qibla_map_outside))
                viewport.load == QiblaMapLoad.Failed -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    MapMessage(stringResource(R.string.qibla_map_failed))
                    Text(
                        stringResource(R.string.qibla_map_retry),
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(AppAccent)
                            .clickable(role = Role.Button) { retry++ }
                            .padding(vertical = 12.dp, horizontal = 20.dp),
                    )
                }
                !ready -> {
                    val loading = stringResource(R.string.qibla_map_loading)
                    CircularProgressIndicator(Modifier.semantics { contentDescription = loading }, color = AppAccent)
                }
                else -> {
                    if (editing) QiblaMapCrosshair(viewport.landmarkOffset)
                    else if (picking || wallPreview) QiblaWallOverlay(
                        candidates = walls,
                        selected = session.selectedWall.takeIf { wallPreview },
                        firstEnd = session.wallStart,
                        drag = viewport.wallDrag,
                        rotation = rotation,
                        metersPerPixel = viewport.metersPerPixel,
                    )
                    else if (point != null) QiblaMapOverlay(
                        latitude = point.latitude,
                        bearing = bearing,
                        heading = heading,
                        headingApproximate = approximate,
                        rotation = rotation,
                        reference = aligning || session.staticDirection,
                        staticReference = session.staticDirection && !aligning,
                        landmarkDistance = session.landmarkDistance.takeIf { !rotating && (aligning || session.staticDirection) },
                        kaabaOffset = viewport.kaabaOffset.takeIf { nearKaaba },
                        metersPerPixel = viewport.metersPerPixel,
                        accuracyMeters = accuracyMeters,
                        onTarget = onTarget && !aligning && !session.staticDirection,
                    )
                    if (!wallPreview) {
                        MapIcon(
                            label = R.string.qibla_map_north, modifier = Modifier.align(Alignment.TopEnd),
                            onClick = { if (aligning) session.rotateTo(0.0) else session.resetNorth() },
                        ) { QiblaMapNorthMark(rotation) }
                        MapIcon(
                            label = R.string.qibla_use_current_location, modifier = Modifier.align(Alignment.TopStart),
                            onClick = onLocate,
                        ) { MapGlyph(R.drawable.ic_my_location) }
                    }
                    Column(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(Modifier.align(Alignment.End)) {
                            MapIcon(R.string.qibla_map_zoom_in, onClick = { viewport.zoomBy(1.0) }) {
                                MapGlyph(R.drawable.ic_adhkar_plus)
                            }
                            MapIcon(R.string.qibla_map_zoom_out, onClick = { viewport.zoomBy(-1.0) }) {
                                MapGlyph(R.drawable.ic_remove)
                            }
                        }
                        MapCredits()
                    }
                }
            }
        }
    }
    if (!ready || outside) return
    val actions = remember { BringIntoViewRequester() }
    val staticOnly = session.gyroStatus == QiblaGyroStatus.Unavailable
    LaunchedEffect(tool, session.sight, staticOnly, viewport.turningByHand, session.drawingWall, session.wallHint) {
        // A two-line instruction must not push the confirmation below the
        // navigation bar. Never scroll in response to ordinary heading updates.
        if (!viewport.turningByHand && (editing || aligning || picking || session.tracking)) {
            withFrameNanos { }
            actions.bringIntoView()
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(actions)
            .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val message = when {
            editing && !canChoose -> stringResource(R.string.qibla_map_zoom_to_pin)
            editing && session.pendingLandmark != null -> stringResource(R.string.qibla_map_verify_pin)
            editing -> stringResource(R.string.qibla_map_choose_pin)
            bearing == null || point == null -> directionText
            picking -> stringResource(
                when {
                    session.wallHint == QiblaWallHint.Miss && walls.isNotEmpty() -> R.string.qibla_map_wall_miss
                    session.wallHint == QiblaWallHint.ThroughPin -> R.string.qibla_map_wall_through_pin
                    session.wallHint == QiblaWallHint.TooShort -> R.string.qibla_map_wall_longer
                    session.wallStart != null -> R.string.qibla_map_wall_end
                    session.drawingWall -> R.string.qibla_map_wall_start
                    noWalls -> R.string.qibla_map_wall_none
                    else -> R.string.qibla_map_wall_pick
                },
            )
            aligning && session.gyroStatus == QiblaGyroStatus.Tilted -> stringResource(R.string.qibla_hold_phone_flat)
            aligning -> stringResource(
                when (session.sight) {
                    QiblaSight.Landmark -> R.string.qibla_map_aim_landmark
                    QiblaSight.Manual -> R.string.qibla_map_aim_manual
                    QiblaSight.Wall -> R.string.qibla_map_aim_wall
                    null -> R.string.qibla_map_pick_ahead
                },
            )
            session.tracking -> directionText
            session.staticDirection -> referenceTurn(bearing, trueMapAngle(session.rotation, point.latitude))
            else -> stringResource(R.string.qibla_bearing, bearing.roundToInt().mod(360).toDouble())
        }
        Text(
            message, color = if (onTarget && session.tracking) GoldLight else Color.White,
            fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
            autoSize = WholeWords(16.sp, maxLines = 2),
        )
        if ((session.staticDirection && tool == QiblaMapTool.View) ||
            (aligning && session.gyroStatus == QiblaGyroStatus.Unavailable)
        ) {
            Text(
                stringResource(if (session.expired) R.string.qibla_map_expired else R.string.qibla_map_fixed),
                fontSize = 13.sp, lineHeight = 19.sp, color = GoldLight, textAlign = TextAlign.Center,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            when {
                editing -> {
                    MapAction(R.string.qibla_map_apply_pin, primary = true, enabled = canChoose) { session.applyPin() }
                    MapAction(R.string.qibla_map_cancel) {
                        if (point == null) session.showMap(false) else session.stepBack()
                    }
                }
                picking -> {
                    if (session.drawingWall) {
                        if (session.wallStart != null) {
                            MapAction(R.string.qibla_map_wall_undo, primary = true) { session.stepBack() }
                        }
                        MapAction(R.string.qibla_map_cancel_drawing) { session.clearWallDraft() }
                    } else {
                        MapAction(R.string.qibla_map_draw_wall, primary = noWalls) {
                            session.drawWall()
                        }
                        MapAction(R.string.qibla_map_cancel) { session.cancelEdit() }
                    }
                }
                aligning -> {
                    val gyro = session.gyroStatus
                    MapAction(
                        if (gyro == QiblaGyroStatus.Unavailable) R.string.qibla_map_static else R.string.qibla_map_lock,
                        primary = true,
                        enabled = !rotating && bearing != null && point != null && session.canConfirm,
                    ) {
                        if (point != null && bearing != null) {
                            session.confirmDirection(
                                point.latitude, bearing, SystemClock.elapsedRealtime(),
                                view.display?.rotation ?: Surface.ROTATION_0,
                            )
                        }
                    }
                    if (wallPreview) {
                        MapAction(R.string.qibla_map_wall_change) { session.chooseWall() }
                    } else {
                        MapAction(R.string.qibla_map_cancel) { session.cancelEdit() }
                    }
                }
                session.tracking -> {
                    MapAction(R.string.qibla_map_stop_tracking, primary = true) { session.resetNorth() }
                    if (session.sight == QiblaSight.Wall) {
                        MapAction(R.string.qibla_map_wall_change) { session.chooseWall() }
                    } else {
                        MapAction(R.string.qibla_map_realign) { session.startAlignment() }
                    }
                }
                bearing != null && point != null -> {
                    MapAction(R.string.qibla_map_choose_wall, primary = true, icon = R.drawable.ic_qibla_wall) {
                        session.chooseWall()
                    }
                    MapAction(R.string.qibla_map_align, icon = R.drawable.ic_qibla_align) { session.startAlignment() }
                }
                else -> MapAction(R.string.qibla_map_edit_pin, primary = true) { session.editPosition() }
            }
            AppInfoButton(
                title = stringResource(R.string.qibla_map_help_title),
                text = (if (editing) pinHelp else help) + "\n\n" + privacy,
                modifier = Modifier.drawBehind { drawCircle(Color.White, radius = 15.dp.toPx()) },
            )
        }
    }
}

@Composable
private fun MapCredits() {
    val ink = Color(0xFF344759)
    val credits = remember {
        val links = TextLinkStyles(style = SpanStyle(color = ink, textDecoration = TextDecoration.None))
        buildAnnotatedString {
            withLink(LinkAnnotation.Url("https://openfreemap.org/", links)) { append("OpenFreeMap") }
            append(" · ")
            withLink(LinkAnnotation.Url("https://openmaptiles.org/", links)) { append("© OpenMapTiles") }
            append(" · ")
            withLink(LinkAnnotation.Url("https://www.openstreetmap.org/copyright", links)) { append("© OpenStreetMap") }
        }
    }
    Text(
        text = credits, style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
        color = ink, textAlign = TextAlign.Center, fontFamily = FontFamily.SansSerif,
        fontSize = 10.5.sp, letterSpacing = 0.sp, lineHeight = 1.25.em,
        autoSize = WholeWords(10.5.sp, maxLines = 1),
        modifier = Modifier.background(Color.White.copy(alpha = .92f)).padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

@Composable
private fun referenceTurn(target: Double, forward: Double): String {
    val difference = shortestSignedAngleDegrees(forward, target)
    val degrees = abs(difference).roundToInt()
    return when (degrees) {
        0 -> stringResource(R.string.qibla_map_reference_ahead)
        180 -> stringResource(R.string.qibla_map_reference_behind)
        else -> stringResource(
            if (difference > 0) R.string.qibla_map_reference_right else R.string.qibla_map_reference_left, degrees,
        )
    }
}

@Composable
private fun MapMessage(message: String) {
    Text(message, textAlign = TextAlign.Center, fontSize = 15.sp, color = AppStrongAccent, lineHeight = 22.sp)
}

@Composable
private fun MapGlyph(drawable: Int) {
    Icon(painterResource(drawable), null, modifier = Modifier.size(22.dp), tint = AppStrongAccent)
}

@Composable
private fun MapIcon(label: Int, modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    val description = stringResource(label)
    IconButton(
        modifier = modifier.size(48.dp).semantics { contentDescription = description },
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier.size(37.dp).background(Color.White, CircleShape)
                .border(1.dp, AppBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

@Composable
private fun RowScope.MapAction(
    label: Int,
    primary: Boolean = false,
    enabled: Boolean = true,
    icon: Int? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val size = with(LocalDensity.current) { minOf(14.sp.toPx(), 19.dp.toPx()).toSp() }
    val minimum = with(LocalDensity.current) { 14.dp.toSp() }
    val ink = when {
        !enabled -> Color.White.copy(alpha = .6f)
        primary -> AppStrongAccent
        else -> Color.White
    }
    Row(
        modifier = Modifier.weight(1f).clip(shape)
            .background(if (primary && enabled) Color.White else Color.White.copy(alpha = .11f))
            .border(1.dp, Color.White.copy(alpha = .36f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(18.dp), tint = ink)
        Text(
            text = stringResource(label), textAlign = TextAlign.Center,
            color = ink, modifier = Modifier.weight(1f, fill = false),
            fontWeight = FontWeight.Bold, fontSize = size, lineHeight = 1.35.em,
            autoSize = WholeWords(size, maxLines = 1, floor = minimum),
        )
    }
}
