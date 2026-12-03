package com.tunisianprayertimes.mosque

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.BuildConfig
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.PrayerSettingsGroup
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import com.tunisianprayertimes.mosque.presence.firstBoundaryCrossing
import kotlin.math.cos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private fun pair(point: GeoPoint) = JSONArray().put(point.longitude).put(point.latitude)

private fun geo(pair: JSONArray) = GeoPoint(pair.getDouble(1), pair.getDouble(0))

private fun proposalCorners(text: String) = text.lineSequence().mapNotNull { line ->
    val coordinates = line.split(',')
    if (coordinates.size != 2) return@mapNotNull null
    val latitude = coordinates[0].toDoubleOrNull() ?: return@mapNotNull null
    val longitude = coordinates[1].toDoubleOrNull() ?: return@mapNotNull null
    GeoPoint(latitude, longitude)
}.toList()

internal fun reportGeometry(polygons: List<SilencePolygon>): JSONObject {
    val parts = JSONArray()
    for (polygon in polygons) {
        val rings = JSONArray()
        for (ring in listOf(polygon.exterior) + polygon.holes) {
            val open = ring.openOutline()
            rings.put(JSONArray().apply { (open + open.first()).forEach { put(pair(it)) } })
        }
        parts.put(rings)
    }
    return if (parts.length() == 1)
        JSONObject().put("type", "Polygon").put("coordinates", parts.getJSONArray(0))
    else JSONObject().put("type", "MultiPolygon").put("coordinates", parts)
}

private fun shapes(g: JSONObject?): List<SilencePolygon> {
    if (g == null || g.optString("type") == "Point") return emptyList()
    val coords = g.getJSONArray("coordinates")
    val parts = if (g.getString("type") == "Polygon") JSONArray().put(coords) else coords
    return List(parts.length()) { i ->
        val p = parts.getJSONArray(i)
        val rings =
            List(p.length()) { j ->
                val r = p.getJSONArray(j)
                List(r.length()) { geo(r.getJSONArray(it)) }.openOutline()
            }
        SilencePolygon(rings.first(), rings.drop(1))
    }
}

@Composable
internal fun MapProposalForm(
    initialKind: String,
    seedId: String?,
    initialGeometry: String?,
    review: (String, JSONObject) -> Unit,
) {
    val c = LocalContext.current
    var catalogueAttempt by remember { mutableIntStateOf(0) }
    val catalogueResult by produceState<Result<List<Mosque>>?>(null, c, catalogueAttempt) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { MosqueRepository.load(c).mosques } }
    }
    val catalogue = catalogueResult?.getOrNull().orEmpty()
    var id by rememberSaveable { mutableStateOf(seedId) }
    val linked = remember(catalogue, id) { catalogue.firstOrNull { it.id == id } }
    val reference = remember(linked) { linked?.approvedPolygons().orEmpty() }
    val seed = remember(initialGeometry) { shapes(initialGeometry?.let(::JSONObject)) }
    val seedOutline = seed.singleOrNull()?.takeIf { it.holes.isEmpty() }?.exterior
    var useSeed by rememberSaveable { mutableStateOf(seedOutline == null && seed.isNotEmpty()) }
    val fixed = if (useSeed) seed else emptyList()
    var text by rememberSaveable { mutableStateOf(seedOutline?.let(::coordinateText).orEmpty()) }
    var closed by rememberSaveable { mutableStateOf(seed.isNotEmpty()) }
    var triedClosing by rememberSaveable { mutableStateOf(false) }
    var previousEdit by rememberSaveable { mutableStateOf<String?>(null) }
    var beforeRedraw by rememberSaveable { mutableStateOf<String?>(null) }
    var beforeRedrawMode by rememberSaveable { mutableStateOf(BoundaryEditMode.DRAW) }
    var pinText by rememberSaveable { mutableStateOf("") }
    var full by rememberSaveable { mutableStateOf(initialGeometry != null) }
    var publicName by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable {
        mutableStateOf(if (initialKind == "missing") "missing" else "other")
    }
    var chooser by rememberSaveable { mutableStateOf(false) }
    var asCorrection by rememberSaveable { mutableStateOf(initialKind == "boundary") }
    var acceptedNew by rememberSaveable { mutableStateOf(false) }
    var checkingNearby by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var details by rememberSaveable { mutableStateOf(false) }
    val points = remember(text) { proposalCorners(text) }
    val pin = remember(pinText) { pinText.takeIf { it.isNotEmpty() }?.let { geo(JSONArray(it)) } }
    val mode = when {
        !full -> BoundaryEditMode.DRAW
        useSeed -> BoundaryEditMode.VIEW
        closed -> BoundaryEditMode.ADJUST
        else -> BoundaryEditMode.DRAW
    }
    val proposed = remember(full, fixed, points, pin) {
        if (full) {
            val polygons = fixed.ifEmpty {
                if (points.size < 3) emptyList()
                else runCatching { listOf(SilencePolygon(points)) }.getOrDefault(emptyList())
            }
            polygons.takeIf { parts ->
                parts.isNotEmpty() &&
                    parts.sumOf { p -> (listOf(p.exterior) + p.holes).sumOf { it.size + 1 } } <= 1500 &&
                    parts.all { p -> (listOf(p.exterior) + p.holes).all { it.all(::inTunisiaEnvelope) } }
            }?.let(::reportGeometry)
        } else pin?.takeIf(::inTunisiaEnvelope)?.let {
            JSONObject().put("type", "Point").put("coordinates", pair(it))
        }
    }
    val crossing = remember(full, points, closed, proposed) {
        if (full && proposed == null) firstBoundaryCrossing(points, closed = closed || points.size >= 3)
        else null
    }
    var userLocation by remember { mutableStateOf<GeoPoint?>(null) }
    var focus by remember {
        val outline = if (full) fixed.flatMap { it.exterior }.ifEmpty { points } else emptyList()
        mutableStateOf(BoundaryFocus(point = pin, outline = outline))
    }
    LaunchedEffect(linked) {
        if (linked != null && focus.point == null && focus.outline.isEmpty()) {
            focus = BoundaryFocus(
                point = linked.coordinate?.let { GeoPoint(it.latitude, it.longitude) },
                outline = reference.flatMap { it.exterior },
            )
        }
    }
    val nearbyPoint = remember(full, points, fixed, pin) {
        if (!full) pin else {
            val outline = fixed.flatMap { it.exterior }.ifEmpty { points }
            if (outline.isEmpty()) null else GeoPoint(
                (outline.minOf { it.latitude } + outline.maxOf { it.latitude }) / 2,
                (outline.minOf { it.longitude } + outline.maxOf { it.longitude }) / 2,
            )
        }
    }
    val nearby =
        remember(catalogue, nearbyPoint, asCorrection, checkingNearby) {
            if (nearbyPoint == null || asCorrection || !checkingNearby) emptyList()
            else
                catalogue
                    .mapNotNull { mosque ->
                        val pos = mosque.coordinate ?: return@mapNotNull null
                        val dx = (pos.longitude - nearbyPoint.longitude) * cos(Math.toRadians(nearbyPoint.latitude))
                        val dy = pos.latitude - nearbyPoint.latitude
                        val distance = dx * dx + dy * dy
                        if (distance < 0.0000032) mosque to distance else null
                    }
                    .sortedBy { it.second }
                    .take(4)
                    .map { it.first }
        }
    fun chooseOutline(useOutline: Boolean) {
        if (full == useOutline) return
        full = useOutline
        acceptedNew = false
        val outline = if (full) fixed.flatMap { it.exterior }.ifEmpty { points } else emptyList()
        if (outline.isNotEmpty() || pin != null) focus = BoundaryFocus(point = pin, outline = outline)
    }
    fun preview(catalogueId: String? = id) {
        val geometry = proposed ?: return
        checkingNearby = false
        if (full) beforeRedraw = null
        review(
            if (asCorrection) "boundary" else "missing",
            JSONObject()
                .put("geometry", geometry)
                .put("reason", reason)
                .put("shape", if (full) "full" else if (asCorrection) "part" else "pin")
                .apply {
                    if (publicName.isNotBlank()) put("public_name", publicName.trim())
                    if (catalogueId != null) {
                        put("catalogue_id", catalogueId)
                        put("base", BuildConfig.MOSQUE_CATALOG_VERSION)
                    }
                },
        )
    }
    fun reviewSelection() {
        if (proposed == null) {
            triedClosing = true
            return
        }
        if (full) {
            triedClosing = false
            closed = true
            focus = BoundaryFocus(outline = fixed.flatMap { it.exterior }.ifEmpty { points })
        }
        if (asCorrection || acceptedNew) preview() else checkingNearby = true
    }
    LaunchedEffect(checkingNearby, catalogueResult, nearby) {
        if (checkingNearby && catalogueResult?.isSuccess == true && nearby.isEmpty()) preview()
    }
    fun redraw() {
        beforeRedraw = text
        beforeRedrawMode = mode
        useSeed = false
        text = ""
        closed = false
        triedClosing = false
        previousEdit = null
        acceptedNew = false
    }
    fun restoreOutline() {
        val original = beforeRedraw ?: return
        useSeed = beforeRedrawMode == BoundaryEditMode.VIEW
        closed = beforeRedrawMode != BoundaryEditMode.DRAW
        text = original
        focus = BoundaryFocus(outline = if (useSeed) seed.flatMap { it.exterior } else proposalCorners(original))
        beforeRedraw = null
        triedClosing = false
        previousEdit = null
        acceptedNew = false
    }
    // Keep a slow location fix from moving the map after an edit or catalogue selection.
    val requestedFocus = focus
    val requestedOutline = text
    val requestedPin = pinText
    val requestedMode = full
    val requestedId = id
    var mapReady by remember { mutableStateOf<Boolean?>(null) }
    var mapAttempt by remember { mutableIntStateOf(0) }
    val invalid = if (full) (closed || triedClosing || points.size >= 3) && proposed == null
        else pin != null && proposed == null
    val guidance = when {
        full && crossing != null -> stringResource(R.string.mosque_map_crossing)
        invalid -> stringResource(R.string.mr_invalid_shape)
        !full && pin == null -> stringResource(if (asCorrection) R.string.mr_proposal_mark_part else R.string.mr_proposal_place_pin)
        !full -> stringResource(R.string.mr_proposal_pin_ready)
        useSeed -> stringResource(R.string.mosque_complex_read_only)
        closed -> stringResource(R.string.mosque_map_adjust_help)
        points.isEmpty() -> stringResource(R.string.mosque_draw_first_corner)
        points.size == 1 -> stringResource(R.string.mosque_draw_second_corner)
        points.size == 2 -> stringResource(R.string.mosque_draw_third_corner)
        else -> stringResource(R.string.mr_proposal_outline_ready)
    }
    val mapInstruction = if (full && !closed && points.isNotEmpty())
        stringResource(R.string.mr_proposal_corner_count, points.size, guidance) else guidance
    val canUndo = full && if (closed) previousEdit != null else points.isNotEmpty()
    val density = LocalDensity.current
    val bodyLine = with(density) { MaterialTheme.typography.bodyMedium.lineHeight.toDp() }
    val buttonLine = with(density) { MaterialTheme.typography.labelLarge.lineHeight.toDp() }
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val maxHeaderHeight = maxHeight / 2
            // Text wraps differently as corners arrive. Keep the map's origin stable during drawing.
            val drawingHeader = (bodyLine * 3).coerceAtLeast(48.dp) +
                if (asCorrection) (buttonLine + 16.dp).coerceAtLeast(48.dp) + bodyLine + 8.dp else 0.dp
            val headerSize = if (full) Modifier.height(drawingHeader.coerceAtMost(maxHeaderHeight))
                else Modifier.heightIn(max = maxHeaderHeight)
            Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp)) {
                Column(Modifier.fillMaxWidth().then(headerSize).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (asCorrection) {
                        OutlinedButton(onClick = { chooser = true }) {
                            Text(linked?.displayName() ?: stringResource(R.string.mr_pick_mosque))
                        }
                        if (reference.isNotEmpty()) Text(stringResource(R.string.mr_compare), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(mapInstruction, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                            color = if (invalid || (full && crossing != null)) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface)
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(painterResource(R.drawable.ic_quran_more_vert), stringResource(R.string.mr_proposal_options))
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                if (full) {
                                    DropdownMenuItem(text = { Text(stringResource(if (asCorrection) R.string.mr_part else R.string.mr_pin)) },
                                        onClick = { menu = false; chooseOutline(false) })
                                    if (closed && !useSeed) DropdownMenuItem(text = { Text(stringResource(R.string.mr_outline_continue)) },
                                        onClick = {
                                            menu = false
                                            closed = false
                                            triedClosing = false
                                            previousEdit = null
                                            acceptedNew = false
                                        })
                                    if (beforeRedraw != null) DropdownMenuItem(text = { Text(stringResource(R.string.mr_outline_restore)) },
                                        onClick = { menu = false; restoreOutline() })
                                    else if (closed || points.size >= 4) DropdownMenuItem(text = { Text(stringResource(R.string.mr_outline_redraw)) },
                                        onClick = { menu = false; redraw() })
                                }
                                DropdownMenuItem(text = { Text(stringResource(R.string.mr_proposal_details)) },
                                    onClick = { menu = false; details = true })
                            }
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    key(mapAttempt) {
                        MosqueBoundaryMap(
                            points = if (full) points else emptyList(),
                            fixedPolygons = if (full) fixed else emptyList(),
                            crossing = if (full) crossing else null,
                            pin = if (full) null else pin,
                            userLocation = userLocation,
                            mode = mode,
                            focus = focus,
                            modifier = Modifier.fillMaxSize(),
                            onStatus = { mapReady = it },
                            onChange = { latest ->
                                acceptedNew = false
                                if (full) {
                                    if (closed) previousEdit = text
                                    text = coordinateText(latest)
                                    triedClosing = false
                                } else latest.lastOrNull()?.let { pinText = pair(it).toString() }
                            },
                            reference = reference,
                            tunisiaOnly = true,
                        )
                    }
                    when (mapReady) {
                        null -> CircularProgressIndicator()
                        false -> Surface(shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(R.string.mr_map_load_failed))
                                TextButton(onClick = { mapReady = null; mapAttempt++ }) {
                                    Text(stringResource(R.string.mr_map_retry))
                                }
                            }
                        }
                        true -> Unit
                    }
                    if (mapReady == true) {
                        Surface(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp), shape = MaterialTheme.shapes.medium) {
                            ProposalLocationButton { location ->
                                userLocation = location
                                if (focus === requestedFocus && text == requestedOutline && pinText == requestedPin &&
                                    full == requestedMode && id == requestedId) {
                                    focus = BoundaryFocus(point = location)
                                }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider()
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Button(onClick = ::reviewSelection, enabled = proposed != null, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.mr_proposal_review))
            }
            if (!full) TextButton(onClick = { chooseOutline(true) }) {
                Text(stringResource(R.string.mr_proposal_draw))
            }
            if (full && !useSeed) {
                Box(Modifier.fillMaxWidth().height((buttonLine + 16.dp).coerceAtLeast(48.dp)),
                    contentAlignment = Alignment.Center) {
                    if (canUndo) TextButton(onClick = {
                        text = if (closed) previousEdit.orEmpty() else coordinateText(points.dropLast(1))
                        previousEdit = null
                        triedClosing = false
                        acceptedNew = false
                    }) { Text(stringResource(R.string.mosque_undo)) }
                }
            }
        }
    }
    if (checkingNearby && (catalogueResult?.isSuccess != true || nearby.isNotEmpty())) {
        AlertDialog(
            onDismissRequest = { checkingNearby = false },
            title = { Text(stringResource(R.string.mr_nearby_question)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (catalogueResult?.isFailure == true) {
                        Text(stringResource(R.string.mr_nearby_failed))
                    } else if (catalogueResult == null) {
                        CircularProgressIndicator()
                    } else nearby.forEach { mosque ->
                        TextButton(onClick = {
                            id = mosque.id
                            asCorrection = true
                            reason = "other"
                            preview(mosque.id)
                        }) { Text(mosque.displayName()) }
                    }
                }
            },
            confirmButton = {
                if (catalogueResult?.isFailure == true) TextButton(onClick = { catalogueAttempt++ }) {
                    Text(stringResource(R.string.mr_map_retry))
                } else if (nearby.isNotEmpty()) TextButton(onClick = { acceptedNew = true; preview() }) {
                    Text(stringResource(R.string.mr_nearby_another_mosque))
                }
            },
            dismissButton = { TextButton(onClick = { checkingNearby = false }) { Text(stringResource(R.string.mosque_back)) } },
        )
    }
    if (details) {
        AlertDialog(
            onDismissRequest = { details = false },
            title = { Text(stringResource(R.string.mr_proposal_details)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(publicName, { publicName = it.take(100) },
                        label = { Text(stringResource(R.string.mr_public_name)) }, singleLine = true)
                    if (asCorrection) {
                        Text(stringResource(R.string.mr_reason))
                        PickReportOption(reasons, stringArrayResource(R.array.mr_map_reasons).toList(), reason) { reason = it }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { details = false }) { Text(stringResource(R.string.mr_proposal_done)) }
            },
        )
    }
    if (chooser)
        CatalogueChooser(nearbyPoint ?: userLocation, { chooser = false }) { mosque, outlines ->
            id = mosque.id
            focus = BoundaryFocus(mosque.coordinate?.let { GeoPoint(it.latitude, it.longitude) },
                outlines.flatMap { it.exterior })
            chooser = false
        }
}

@Composable
private fun ProposalLocationButton(onLocate: (GeoPoint) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    fun locate() {
        if (locating) return
        locating = true
        message = null
        scope.launch {
            val point = currentMapLocation(context)
            when {
                point == null -> message = R.string.mr_map_location_failed
                !inTunisiaEnvelope(point) -> message = R.string.mr_map_location_outside_tunisia
                else -> onLocate(point)
            }
            locating = false
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it.values.any { granted -> granted }) locate() else message = R.string.mr_map_location_failed
    }
    Column {
        IconButton(
            enabled = !locating,
            onClick = {
                if (hasMapLocation(context)) locate()
                else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            },
        ) {
            if (locating) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else Icon(painterResource(R.drawable.ic_my_location), stringResource(R.string.mosque_map_locate))
        }
        message?.let {
            AlertDialog(onDismissRequest = { message = null }, text = { Text(stringResource(it)) },
                confirmButton = {
                    TextButton(onClick = { message = null }) { Text(stringResource(R.string.mr_proposal_done)) }
                })
        }
    }
}

@Composable
internal fun CatalogueUpdateAction(area: SavedSilenceArea) {
    val id =
        area.geometry.id.takeIf { it.startsWith("catalogue:") }?.removePrefix("catalogue:")
            ?: return
    if (area.catalogueBase == BuildConfig.MOSQUE_CATALOG_VERSION) return
    val c = LocalContext.current
    val record by
        produceState<Mosque?>(null, id) {
            value =
                withContext(Dispatchers.IO) {
                    runCatching { MosqueRepository.load(c).mosques.firstOrNull { it.id == id } }
                        .getOrNull()
                }
        }
    val candidate = record ?: return
    val outline = remember(candidate) { candidate.approvedPolygons() }
    if (outline.isEmpty() || outline == area.geometry.polygons) return
    var show by rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    TextButton(onClick = { show = true }) { Text(stringResource(R.string.mr_apply_update)) }
    if (show)
        AlertDialog(
            onDismissRequest = { show = false },
            title = { Text(stringResource(R.string.mr_apply_update)) },
            text = {
                Column {
                    Text(stringResource(R.string.mr_compare))
                    val focus =
                        remember(area, outline) {
                            BoundaryFocus(
                                outline =
                                    outline.flatMap { it.exterior } +
                                        area.geometry.polygons.flatMap { it.exterior }
                            )
                        }
                    MosqueBoundaryMap(
                        emptyList(),
                        outline,
                        null,
                        null,
                        null,
                        BoundaryEditMode.VIEW,
                        focus,
                        Modifier.fillMaxWidth().height(210.dp),
                        {},
                        {},
                        area.geometry.polygons,
                    )
                    if (failed)
                        Text(
                            stringResource(R.string.mr_error),
                            color = MaterialTheme.colorScheme.error,
                        )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        runCatching {
                                PrivateSilenceAreaStore.applyCatalogueUpdate(c, area, candidate)
                            }
                            .onSuccess { show = false }
                            .onFailure { failed = true }
                    }
                ) {
                    Text(stringResource(R.string.mr_use_update))
                }
            },
            dismissButton = {
                TextButton(onClick = { show = false }) {
                    Text(stringResource(R.string.mosque_cancel))
                }
            },
        )
}

internal fun inTunisiaEnvelope(p: GeoPoint) = p.longitude in 7.0..12.0 && p.latitude in 30.0..38.0

@Composable
internal fun ReportPreview(data: JSONObject) {
    val f = data.getJSONObject("fields")
    if (data.getString("kind") == "feedback") {
        val question = f.optString("question")
        val labels =
            stringArrayResource(
                if (question == "window_v1") R.array.mr_survey_answers else R.array.mr_answers
            )
        val codes = if (question == "window_v1") surveyAnswers else outcomes
        PrayerSettingsGroup {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    labels.getOrNull(codes.indexOf(f.optString("answer")))
                        ?: stringResource(R.string.mr_field),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (f.has("detail")) {
                    val detail = f.getString("detail")
                    val display =
                        when {
                            detail in places ->
                                stringArrayResource(R.array.mr_places)[places.indexOf(detail)]
                            detail in durations ->
                                stringArrayResource(R.array.mr_durations)[durations.indexOf(detail)]
                            detail == "yes" -> "نعم"
                            else -> "لا"
                        }
                    Text(display)
                }
                prayerLabels[f.optString("prayer")]?.let { Text(it) }
                f.optJSONObject("technical")?.let { technical ->
                    Text(stringResource(R.string.mr_technical))
                    if (technical.has("started")) Text("بدأ رصد الموقع")
                    if (technical.has("activation_ok")) Text("قَبِل أندرويد طلب الكتم")
                    if (technical.has("activation_failed")) Text("تعذّر تفعيل الكتم")
                    if (technical.has("release_overdue")) Text("تأخّرت استعادة الصوت")
                    var expanded by rememberSaveable { mutableStateOf(false) }
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(stringResource(R.string.mr_values))
                    }
                    if (expanded)
                        for (k in technical.keys().asSequence().sorted()) Text(
                            k + " · " + technical.getInt(k),
                            style = MaterialTheme.typography.bodySmall,
                        )
                }
            }
        }
    } else {
        val c = LocalContext.current
        val g = f.getJSONObject("geometry")
        val poly = remember(g.toString()) { shapes(g) }
        val pin =
            remember(g.toString()) {
                if (g.getString("type") == "Point") geo(g.getJSONArray("coordinates")) else null
            }
        val publicId = f.optString("catalogue_id")
        val reference by
            produceState<List<SilencePolygon>>(emptyList(), publicId) {
                if (publicId.isNotEmpty())
                    value =
                        withContext(Dispatchers.IO) {
                            MosqueRepository.load(c)
                                .mosques
                                .firstOrNull { it.id == publicId }
                                ?.approvedPolygons()
                                .orEmpty()
                        }
            }
        val focus = remember(g.toString()) { BoundaryFocus(pin, poly.flatMap { it.exterior }) }
        MosqueBoundaryMap(
            emptyList(),
            poly,
            null,
            pin,
            null,
            BoundaryEditMode.VIEW,
            focus,
            Modifier.fillMaxWidth().height(230.dp),
            {},
            {},
            reference,
        )
        if (pin != null) Text(pair(pin).toString(), style = MaterialTheme.typography.bodySmall)
        if (f.has("public_name")) Text(f.getString("public_name"))
        if (publicId.isNotEmpty())
            Text(publicId + " · " + f.getString("base"), style = MaterialTheme.typography.bodySmall)
        val reason = f.optString("reason")
        Text(
            if (reason == "missing") stringResource(R.string.mr_missing)
            else stringArrayResource(R.array.mr_map_reasons)[reasons.indexOf(reason)]
        )
        Text(stringResource(R.string.mr_public))
    }
}
