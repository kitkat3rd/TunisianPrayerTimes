package com.tunisianprayertimes.mosque

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import com.tunisianprayertimes.mosque.presence.firstBoundaryCrossing
import com.tunisianprayertimes.ui.AppModalBottomSheet
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

@Composable
internal fun AreaEditor(initial: AreaDraft, saved: List<SavedSilenceArea>, onClose: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var draft by remember(initial.key) { mutableStateOf(initial.forEditing()) }
    var undo by remember(initial.key) { mutableStateOf(emptyList<Pair<String, BoundaryEditMode>>()) }
    var menu by remember { mutableStateOf(false) }
    var manual by rememberSaveable(initial.key) { mutableStateOf(false) }
    var returnToOutline by rememberSaveable(initial.key) { mutableStateOf(false) }
    var rectangle by remember { mutableStateOf(false) }
    var chooser by remember { mutableStateOf(false) }
    var testArrival by rememberSaveable(initial.key) { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    val nameFocus = remember { FocusRequester() }
    var nameRequired by remember { mutableStateOf(false) }
    var locationFailed by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var mapReady by remember { mutableStateOf<Boolean?>(null) }
    var finishAttempted by remember { mutableStateOf(false) }
    var userLocation by remember { mutableStateOf<GeoPoint?>(null) }
    val points = remember(draft.coordinates) { parseCoordinateLines(draft.coordinates)?.openOutline() }
    val editablePolygon = remember(points) {
        if (points != null && points.size in 3..PrivateSilenceAreaStore.MAX_VERTICES) {
            runCatching { SilencePolygon(points) }.getOrNull()
        } else null
    }
    val fixed = draft.fixedPolygons
    val polygons = fixed.ifEmpty { listOfNotNull(editablePolygon) }
    val mode = draft.mode
    val naming = mode != BoundaryEditMode.DRAW
    val mapMode = if (naming && fixed.isEmpty()) BoundaryEditMode.ADJUST else mode
    val crossing = remember(points, mode, finishAttempted) {
        points?.let { firstBoundaryCrossing(it, closed = mode != BoundaryEditMode.DRAW || finishAttempted) }
    }
    var focus by remember { mutableStateOf(BoundaryFocus(draft.cataloguePin, points.orEmpty() + fixed.flatMap { it.exterior })) }

    fun update(value: AreaDraft) {
        draft = value
        error = null
        runCatching { PrivateSilenceAreaStore.saveDraft(context, value) }
            .onFailure { error = R.string.mosque_save_failed }
    }
    fun replaceCoordinates(text: String, nextMode: BoundaryEditMode = mode) {
        if (text == draft.coordinates && nextMode == mode) return
        if (text != draft.coordinates) undo = (undo + (draft.coordinates to mode)).takeLast(30)
        finishAttempted = false
        update(draft.copy(coordinates = text.take(32_000), mode = nextMode))
    }
    fun undoCoordinates() {
        finishAttempted = false
        val previous = undo.lastOrNull()
        if (previous != null) {
            undo = undo.dropLast(1)
            update(draft.copy(coordinates = previous.first, mode = previous.second))
        } else if (mode == BoundaryEditMode.DRAW && !points.isNullOrEmpty()) {
            // A recovered trace can still undo its last corner after the editor has been closed.
            update(draft.copy(coordinates = coordinateText(points.dropLast(1))))
        }
    }
    fun finishDrawing() {
        if (editablePolygon == null) {
            finishAttempted = true
        } else {
            finishAttempted = false
            undo = emptyList()
            if (manual) mapReady = null
            manual = false
            returnToOutline = true
            focus = BoundaryFocus(draft.cataloguePin, editablePolygon.exterior)
            update(draft.copy(mode = BoundaryEditMode.ADJUST))
        }
    }
    fun back() {
        if (naming && returnToOutline && fixed.isEmpty()) {
            returnToOutline = false
            undo = emptyList()
            nameRequired = false
            update(draft.copy(mode = BoundaryEditMode.DRAW))
        } else {
            if (draft.id == null && draft.name.isBlank() && draft.coordinates.isBlank() &&
                draft.cataloguePin == null && fixed.isEmpty() && draft.enabled) {
                PrivateSilenceAreaStore.clearDraft(context, draft.key)
            }
            onClose()
        }
    }
    BackHandler(onBack = ::back)
    fun locate() {
        if (locating) return
        locationFailed = false
        locating = true
        val requestedFocus = focus
        val requestedCoordinates = draft.coordinates
        scope.launch {
            val point = currentMapLocation(context)
            if (point != null) {
                userLocation = point
                if (focus === requestedFocus && draft.coordinates == requestedCoordinates) {
                    focus = BoundaryFocus(point = point)
                }
            } else {
                userLocation = null
                locationFailed = true
            }
            locating = false
        }
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) locate() else {
            userLocation = null
            locationFailed = true
        }
    }

    val canUndo = undo.isNotEmpty() || (mode == BoundaryEditMode.DRAW && !points.isNullOrEmpty())
    val validationError = error ?: when {
        crossing != null -> R.string.mosque_map_crossing
        finishAttempted || (draft.coordinates.isNotBlank() && (points == null ||
            mode != BoundaryEditMode.DRAW && editablePolygon == null)) -> R.string.mosque_geometry_error
        else -> null
    }

    fun switchInput() {
        menu = false
        if (manual) {
            focus = BoundaryFocus(draft.cataloguePin, points.orEmpty() + fixed.flatMap { it.exterior })
            mapReady = null
        }
        manual = !manual
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = ::back) {
                Icon(painterResource(R.drawable.ic_adhkar_back), stringResource(R.string.mosque_back))
            }
            Text(
                stringResource(if (naming) R.string.mosque_area_details_title else R.string.mosque_draw_area_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
            )
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(painterResource(R.drawable.ic_quran_more_vert), stringResource(R.string.mosque_area_more))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (!manual && !naming && initial.id == null && points.isNullOrEmpty() && fixed.isEmpty()) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.mosque_choose_catalogue)) },
                            onClick = { menu = false; chooser = true })
                    }
                    DropdownMenuItem(text = { Text(stringResource(when {
                        manual -> R.string.mosque_editor_map
                        fixed.isNotEmpty() -> R.string.mosque_editor_preview
                        else -> R.string.mosque_editor_coordinates
                    })) }, onClick = ::switchInput)
                    if (fixed.isEmpty() && draft.coordinates.isNotBlank()) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.mosque_map_clear)) },
                            onClick = { menu = false; replaceCoordinates("", BoundaryEditMode.DRAW) })
                    }
                    if (naming) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.mosque_area_use_for_silencing)) },
                            trailingIcon = { Switch(checked = draft.enabled, onCheckedChange = null) },
                            modifier = Modifier.semantics {
                                role = Role.Switch
                                toggleableState = ToggleableState(draft.enabled)
                            },
                            onClick = { menu = false; update(draft.copy(enabled = !draft.enabled)) })
                    }
                    if (naming && polygons.isNotEmpty()) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.mosque_test_arrival)) },
                            onClick = { menu = false; testArrival = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.mr_boundary)) }, onClick = {
                            menu = false
                            context.startActivity(MosqueFeedbackActivity.mapIntent(context, draft.id, polygons))
                        })
                    }
                    DropdownMenuItem(text = { Text(stringResource(R.string.mosque_discard_area_draft)) }, onClick = {
                        menu = false
                        PrivateSilenceAreaStore.clearDraft(context, draft.key)
                        onClose()
                    })
                }
            }
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val maxPanelHeight = maxHeight * if (naming) 0.62f else 0.44f
            // MapLibre projects relative to the center of its viewport. Keep that viewport
            // fixed while corners are placed, including when help wraps or actions appear.
            val density = LocalDensity.current
            val helpLine = with(density) { MaterialTheme.typography.bodyMedium.lineHeight.toDp() }
            val actionLine = with(density) { MaterialTheme.typography.labelLarge.lineHeight.toDp() }
            val drawingPanelHeight = (helpLine * 2 + maxOf(48.dp, actionLine * 2 + 16.dp) + 20.dp)
                .coerceAtMost(maxPanelHeight)
            Column(Modifier.fillMaxSize()) {
                if (manual) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (fixed.isEmpty()) {
                            OutlinedTextField(draft.coordinates, onValueChange = { replaceCoordinates(it) },
                                label = { Text(stringResource(R.string.mosque_coordinates)) },
                                modifier = Modifier.fillMaxWidth(), minLines = 5, maxLines = 8,
                                textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr))
                            TextButton(onClick = { rectangle = true }) { Text(stringResource(R.string.mosque_rectangle)) }
                            if (editablePolygon != null) PolygonPreview(listOf(editablePolygon))
                        } else {
                            PolygonPreview(fixed)
                        }
                    }
                } else {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        MosqueBoundaryMap(points.orEmpty(), fixed, crossing, draft.cataloguePin, userLocation, mapMode, focus,
                            Modifier.fillMaxSize(), { mapReady = it },
                            onChange = { replaceCoordinates(coordinateText(it)) })
                        if (mapReady == null) CircularProgressIndicator(Modifier.align(Alignment.Center))
                        if (mapReady == false) Surface(Modifier.align(Alignment.Center).padding(12.dp),
                            shape = MaterialTheme.shapes.medium) {
                            TextButton(onClick = ::switchInput) { Text(stringResource(R.string.mosque_map_unavailable)) }
                        }
                        if (!naming) Surface(Modifier.align(Alignment.TopEnd).padding(8.dp),
                            shape = MaterialTheme.shapes.large, tonalElevation = 2.dp) {
                            IconButton(enabled = !locating, onClick = {
                                if (hasMapLocation(context)) locate() else locationPermission.launch(
                                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                                )
                            }) {
                                if (locating) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                else Icon(painterResource(R.drawable.ic_my_location), stringResource(R.string.mosque_map_locate))
                            }
                        }
                        if (mapReady == true) Surface(
                            Modifier.align(Alignment.BottomStart).padding(4.dp)
                                .clickable { uriHandler.openUri("https://www.openstreetmap.org/copyright") },
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(stringResource(R.string.mosque_map_attribution), Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                val panelSize = if (!manual && !naming) Modifier.height(drawingPanelHeight)
                    else Modifier.heightIn(max = maxPanelHeight)
                Column(Modifier.fillMaxWidth().then(panelSize).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp)) {
                    if (naming) {
                        if (!manual && validationError == null) {
                            Text(stringResource(if (fixed.isEmpty()) R.string.mosque_map_adjust_help else R.string.mosque_complex_read_only),
                                style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedTextField(draft.name, onValueChange = {
                            nameRequired = false
                            update(draft.copy(name = it.take(100)))
                        },
                            label = { Text(stringResource(R.string.mosque_area_mosque_name)) },
                            isError = nameRequired,
                            supportingText = if (nameRequired) {
                                { Text(stringResource(R.string.mosque_area_name_required)) }
                            } else null,
                            modifier = Modifier.fillMaxWidth().focusRequester(nameFocus), singleLine = true)
                        if (!draft.enabled) Text(stringResource(R.string.mosque_area_silencing_disabled),
                            style = MaterialTheme.typography.bodySmall)
                    } else if (!manual) {
                        if (locationFailed) Text(stringResource(R.string.mosque_map_location_failed),
                            style = MaterialTheme.typography.bodySmall)
                        if (validationError == null) {
                            val count = points.orEmpty().size
                            val instruction = when (count) {
                                0 -> stringResource(R.string.mosque_draw_first_corner)
                                1 -> stringResource(R.string.mosque_draw_second_corner)
                                2 -> stringResource(R.string.mosque_draw_third_corner)
                                else -> stringResource(R.string.mosque_draw_more_corners, count)
                            }
                            Text(instruction, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    validationError?.let {
                        Text(stringResource(it), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (!naming && (canUndo || points.orEmpty().size >= 3)) {
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (canUndo) TextButton(onClick = ::undoCoordinates, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.mosque_undo))
                            }
                            if (points.orEmpty().size >= 3) {
                                Button(modifier = Modifier.weight(1f).heightIn(min = 48.dp), onClick = ::finishDrawing) {
                                    Text(stringResource(if (draft.name.isBlank()) R.string.mosque_area_name_next
                                        else R.string.mosque_area_review_change))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (naming) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (canUndo) TextButton(onClick = ::undoCoordinates, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.mosque_undo))
            }
            Button(modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                enabled = polygons.isNotEmpty(), onClick = {
                    if (draft.name.isBlank()) {
                        nameRequired = true
                        nameFocus.requestFocus()
                    } else runCatching { PrivateSilenceAreaStore.save(context, draft, polygons) }
                        .onSuccess { onClose() }.onFailure { error = R.string.mosque_save_failed }
                }) { Text(stringResource(R.string.mosque_area_save_mosque)) }
        }
    }
    if (testArrival) MosqueArrivalTestDialog(polygons,
        stricter = saved.firstOrNull { it.geometry.id == draft.id }?.geometry?.requireStrongerEvidence == true,
        onDismiss = { testArrival = false })
    if (chooser) CatalogueChooser(userLocation, onClose = { chooser = false }, onDrawMissing = { name ->
        chooser = false
        update(draft.copy(id = null, name = name.take(100), cataloguePin = null, catalogueBase = null,
            mode = BoundaryEditMode.DRAW))
    }) { mosque, approved ->
        chooser = false
        val id = "catalogue:${mosque.id}"
        val existing = saved.firstOrNull { it.geometry.id == id }
        val selected = existing?.geometry?.polygons ?: approved
        val pin = mosque.coordinate?.let { GeoPoint(it.latitude, it.longitude) }
        focus = BoundaryFocus(pin, selected.flatMap { it.exterior })
        finishAttempted = false
        undo = emptyList()
        update(draft.copy(id = id, name = (existing?.name ?: mosque.displayName()).take(100),
            enabled = existing?.geometry?.enabled ?: draft.enabled, cataloguePin = pin,
            catalogueBase = existing?.catalogueBase ?: com.tunisianprayertimes.BuildConfig.MOSQUE_CATALOG_VERSION).withPolygons(selected))
    }
    if (rectangle) RectangleDialog(onClose = { rectangle = false }) {
        replaceCoordinates(coordinateText(it), BoundaryEditMode.ADJUST)
    }
}

private data class CatalogueMosque(val mosque: Mosque, val polygons: List<SilencePolygon>)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CatalogueChooser(
    nearby: GeoPoint?,
    onClose: () -> Unit,
    onDrawMissing: ((String) -> Unit)? = null,
    onChoose: (Mosque, List<SilencePolygon>) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val catalog by produceState<Result<List<CatalogueMosque>>?>(null, context) {
        value = withContext(Dispatchers.IO) {
            runCatching { MosqueRepository.load(context).mosques
                .filter { it.displayName().isNotBlank() }
                .map { CatalogueMosque(it, it.approvedPolygons()) }
            }
        }
    }
    val options = remember(catalog, nearby) {
        val mosques = catalog?.getOrNull().orEmpty()
        if (nearby == null) mosques.sortedWith(compareByDescending<CatalogueMosque> { it.polygons.isNotEmpty() }
            .thenBy { it.mosque.displayName() })
        else mosques.sortedBy { choice ->
            choice.mosque.coordinate?.let { coordinate ->
                val lat = coordinate.latitude - nearby.latitude
                val lon = coordinate.longitude - nearby.longitude
                lat * lat + lon * lon
            } ?: Double.POSITIVE_INFINITY
        }
    }
    val matches = remember(options, query) {
        val words = normalizeMosqueText(query).split(' ').filter { it.isNotEmpty() }
        options.asSequence().filter { choice ->
            val mosque = choice.mosque
            val names = normalizeMosqueText(listOfNotNull(mosque.nameAr, mosque.nameFr, mosque.name).joinToString(" "))
            words.all { names.contains(it) }
        }.take(120).toList()
    }
    AppModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.76f).padding(horizontal = 16.dp, vertical = 6.dp)) {
            OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.mosque_search_catalogue)) })
            if (query.isNotBlank() && catalog?.isSuccess == true && matches.isEmpty()) {
                TextButton(onClick = {
                    if (onDrawMissing != null) onDrawMissing(query.trim()) else {
                        onClose()
                        context.startActivity(android.content.Intent(context, MosqueFeedbackActivity::class.java).putExtra("page","missing"))
                    }
                }) { Text(stringResource(if (onDrawMissing == null) R.string.mr_missing else R.string.mosque_outline_unlisted)) }
            }
            when {
                catalog == null -> CircularProgressIndicator(Modifier.padding(16.dp))
                catalog?.isFailure == true -> Text(stringResource(R.string.mosque_catalogue_unavailable), Modifier.padding(12.dp))
                matches.isEmpty() -> Text(stringResource(R.string.mosque_catalogue_no_results), Modifier.padding(12.dp))
                else -> LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(matches, key = { it.mosque.id }) { choice ->
                        ListItem(
                            headlineContent = { Text(choice.mosque.displayName()) },
                            supportingContent = { Text(stringResource(if (choice.polygons.isNotEmpty())
                                R.string.mosque_catalogue_approved else R.string.mosque_catalogue_draw_needed)) },
                            modifier = Modifier.clickable { onChoose(choice.mosque, choice.polygons) },
                        )
                    }
                }
            }
        }
    }
}

internal fun Mosque.displayName() = nameAr ?: name ?: nameFr.orEmpty()

private val searchMarks = Regex("[\\u0640\\u064B-\\u065F\\u0670]")
private val alefForms = Regex("[أإآٱ]")
private val coordinateSeparators = Regex("[,;\\s]+")

private fun normalizeMosqueText(value: String) =
    value.lowercase(Locale.ROOT).replace(searchMarks, "").replace(alefForms, "ا").trim()

private fun parseCoordinateLines(value: String): List<GeoPoint>? = runCatching {
    val points = value.lineSequence().filter { it.isNotBlank() }.map { line ->
        val parts = line.trim().split(coordinateSeparators)
        require(parts.size == 2)
        GeoPoint(parts[0].toDouble(), parts[1].toDouble()).also { require(it.isValid()) }
    }.take(PrivateSilenceAreaStore.MAX_VERTICES + 2).toList()
    require(points.size <= PrivateSilenceAreaStore.MAX_VERTICES + 1)
    points
}.getOrNull()

@Composable
private fun RectangleDialog(onClose: () -> Unit, onConfirm: (List<GeoPoint>) -> Unit) {
    var text by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onClose, title = { Text(stringResource(R.string.mosque_rectangle)) },
        text = {
            Column {
                Text(stringResource(R.string.mosque_rectangle_help))
                OutlinedTextField(text, { text = it; invalid = false }, minLines = 2, isError = invalid,
                    placeholder = { Text(stringResource(R.string.mosque_rectangle_example), style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr)) },
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr))
            }
        }, confirmButton = {
            TextButton(onClick = {
                val corners = parseCoordinateLines(text)
                if (corners?.size != 2) {
                    invalid = true
                    return@TextButton
                }
                val west = corners.minOf { it.longitude }
                val east = corners.maxOf { it.longitude }
                val south = corners.minOf { it.latitude }
                val north = corners.maxOf { it.latitude }
                val points = listOf(GeoPoint(south, west), GeoPoint(south, east), GeoPoint(north, east), GeoPoint(north, west))
                if (runCatching { SilencePolygon(points) }.isSuccess) {
                    onConfirm(points)
                    onClose()
                } else invalid = true
            }) { Text(stringResource(R.string.mosque_continue)) }
        }, dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.mosque_cancel)) } },
    )
}

@Composable
private fun PolygonPreview(polygons: List<SilencePolygon>) {
    val rings = polygons.flatMap { listOf(it.exterior) + it.holes }
    val points = rings.flatten()
    val description = stringResource(R.string.mosque_preview_description, points.size.toString())
    Canvas(Modifier.fillMaxWidth().height(160.dp).semantics { contentDescription = description }) {
        val minX = points.minOf { it.longitude }
        val maxX = points.maxOf { it.longitude }
        val minY = points.minOf { it.latitude }
        val maxY = points.maxOf { it.latitude }
        val scale = minOf((size.width - 32) / (maxX - minX).toFloat(), (size.height - 32) / (maxY - minY).toFloat())
        val path = Path().apply { fillType = PathFillType.EvenOdd }
        rings.forEach { ring ->
            ring.forEachIndexed { index, point ->
                val x = 16 + ((point.longitude - minX) * scale).toFloat()
                val y = size.height - 16 - ((point.latitude - minY) * scale).toFloat()
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        drawPath(path, Color(0x33427A55))
        drawPath(path, Color(0xFF427A55), style = Stroke(3f))
    }
}

internal fun hasMapLocation(context: Context) = listOf(
    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
).any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

@SuppressLint("MissingPermission")
internal suspend fun currentMapLocation(context: Context): GeoPoint? {
    if (!hasMapLocation(context)) return null
    val token = CancellationTokenSource()
    return withTimeoutOrNull(10_000L) {
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { token.cancel() }
            try {
                LocationServices.getFusedLocationProviderClient(context)
                    .getCurrentLocation(CurrentLocationRequest.Builder().setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                        .setMaxUpdateAgeMillis(0).setDurationMillis(10_000L).build(), token.token)
                    .addOnCompleteListener { task ->
                        val point = if (task.isSuccessful) task.result?.let { GeoPoint(it.latitude, it.longitude) } else null
                        if (continuation.isActive) continuation.resume(point?.takeIf { it.isValid() })
                    }
            } catch (_: SecurityException) {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }
}
