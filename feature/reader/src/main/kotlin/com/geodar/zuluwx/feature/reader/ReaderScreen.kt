package com.geodar.zuluwx.feature.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geodar.zuluwx.core.data.AirportCatalog
import com.geodar.zuluwx.core.data.model.StationBriefing
import com.geodar.zuluwx.core.parser.AdvisoryParser
import com.geodar.zuluwx.core.parser.MetarParser
import com.geodar.zuluwx.core.parser.PirepParser
import com.geodar.zuluwx.core.parser.TafParser
import com.geodar.zuluwx.core.parser.math.CockpitMath
import com.geodar.zuluwx.core.parser.math.RunwayWindComponent
import com.geodar.zuluwx.core.parser.model.DecodedToken
import com.geodar.zuluwx.core.parser.model.FlightCategory
import com.geodar.zuluwx.core.parser.model.ParsedMetar
import com.geodar.zuluwx.core.parser.model.ParsedTaf
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ReaderSection(val label: String) {
    METAR("METAR"),
    TAF("TAF"),
    ADVISORIES("Advisories"),
}

@Composable
fun flightCategoryAccent(category: FlightCategory): Color {
    val dark = isSystemInDarkTheme()
    return when (category) {
        FlightCategory.VFR -> if (dark) Color(0xFF4ADE80) else Color(0xFF15803D)
        FlightCategory.MVFR -> if (dark) Color(0xFF60A5FA) else Color(0xFF1D4ED8)
        FlightCategory.IFR -> if (dark) Color(0xFFF87171) else Color(0xFFB91C1C)
        FlightCategory.LIFR -> if (dark) Color(0xFFE879F9) else Color(0xFFA21CAF)
        FlightCategory.UNKNOWN -> MaterialTheme.colorScheme.outline
    }
}

@Composable
fun FlightCategoryBadge(
    category: FlightCategory,
    modifier: Modifier = Modifier,
) {
    val accent = flightCategoryAccent(category)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
    ) {
        Text(
            text = category.name,
            color = accent,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun ReaderScreen(
    briefings: List<StationBriefing>,
    selectedStationIcao: String,
    homeStationIcao: String,
    useZuluTime: Boolean,
    isRefreshing: Boolean,
    isExpandedWidth: Boolean = false,
    referenceInstant: Instant = Instant.now(),
    advisories: List<String> = emptyList(),
    pireps: List<String> = emptyList(),
    onSelectStation: (String) -> Unit = {},
    onSetHomeStation: (String) -> Unit = {},
    onAddStation: (String) -> Unit = {},
    onRemoveStation: (String) -> Unit = {},
    onToggleZuluTime: (Boolean) -> Unit = {},
    onRefresh: () -> Unit = {},
    onOpenInDecoder: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    val activeBriefing = briefings.firstOrNull { it.stationIcao == selectedStationIcao }
        ?: briefings.firstOrNull()

    if (showAddDialog) {
        StationSearchDialog(
            onDismiss = { showAddDialog = false },
            onSelectIcao = { icao ->
                onAddStation(icao)
                onSelectStation(icao)
                showAddDialog = false
            },
        )
    }

    if (isExpandedWidth) {
        Row(modifier = modifier.fillMaxSize()) {
            StationSidebarList(
                briefings = briefings,
                selectedIcao = activeBriefing?.stationIcao.orEmpty(),
                homeIcao = homeStationIcao,
                onSelectStation = onSelectStation,
                onOpenAdd = { showAddDialog = true },
                modifier = Modifier
                    .width(272.dp)
                    .fillMaxHeight(),
            )
            HorizontalDivider(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(1.dp),
            )
            if (activeBriefing != null) {
                StationBriefingPane(
                    briefing = activeBriefing,
                    isHome = activeBriefing.stationIcao == homeStationIcao,
                    useZuluTime = useZuluTime,
                    isRefreshing = isRefreshing,
                    referenceInstant = referenceInstant,
                    advisories = advisories,
                    pireps = pireps,
                    onSetHomeStation = { onSetHomeStation(activeBriefing.stationIcao) },
                    onRemoveStation = { onRemoveStation(activeBriefing.stationIcao) },
                    onToggleZuluTime = onToggleZuluTime,
                    onRefresh = onRefresh,
                    onOpenInDecoder = onOpenInDecoder,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(briefings, key = { it.stationIcao }) { item ->
                    val label = if (item.stationIcao == homeStationIcao) {
                        "${item.stationIcao} · Home"
                    } else {
                        item.stationIcao
                    }
                    FilterChip(
                        selected = item.stationIcao == activeBriefing?.stationIcao,
                        onClick = { onSelectStation(item.stationIcao) },
                        label = { Text(label) },
                    )
                }
                item {
                    OutlinedButton(onClick = { showAddDialog = true }) {
                        Text("+ Station")
                    }
                }
            }

            if (activeBriefing != null) {
                StationBriefingPane(
                    briefing = activeBriefing,
                    isHome = activeBriefing.stationIcao == homeStationIcao,
                    useZuluTime = useZuluTime,
                    isRefreshing = isRefreshing,
                    referenceInstant = referenceInstant,
                    advisories = advisories,
                    pireps = pireps,
                    onSetHomeStation = { onSetHomeStation(activeBriefing.stationIcao) },
                    onRemoveStation = { onRemoveStation(activeBriefing.stationIcao) },
                    onToggleZuluTime = onToggleZuluTime,
                    onRefresh = onRefresh,
                    onOpenInDecoder = onOpenInDecoder,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun StationSidebarList(
    briefings: List<StationBriefing>,
    selectedIcao: String,
    homeIcao: String,
    onSelectStation: (String) -> Unit,
    onOpenAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(briefings, key = { it.stationIcao }) { item ->
            val metar = remember(item.rawMetar) { item.rawMetar?.let(MetarParser::parse) }
            val cat = metar?.flightCategory?.category ?: FlightCategory.UNKNOWN
            val selected = item.stationIcao == selectedIcao
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectStation(item.stationIcao) },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (item.stationIcao == homeIcao) "${item.stationIcao} · Home" else item.stationIcao,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = item.airport.city,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FlightCategoryBadge(category = cat)
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onOpenAdd,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("+ Add Station")
            }
        }
    }
}

@Composable
private fun StationBriefingPane(
    briefing: StationBriefing,
    isHome: Boolean,
    useZuluTime: Boolean,
    isRefreshing: Boolean,
    referenceInstant: Instant,
    advisories: List<String>,
    pireps: List<String>,
    onSetHomeStation: () -> Unit,
    onRemoveStation: () -> Unit,
    onToggleZuluTime: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onOpenInDecoder: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var sectionIndex by rememberSaveable(briefing.stationIcao) { mutableIntStateOf(0) }
    var selectedTokenIndex by rememberSaveable(briefing.rawMetar) { mutableIntStateOf(-1) }
    var showCompass by rememberSaveable(briefing.stationIcao) { mutableStateOf(false) }
    var showCalculator by rememberSaveable(briefing.stationIcao) { mutableStateOf(false) }

    val parsedMetar = remember(briefing.rawMetar) {
        briefing.rawMetar?.let(MetarParser::parse)
    }
    val parsedTaf = remember(briefing.rawTaf) {
        briefing.rawTaf?.let(TafParser::parse)
    }
    val section = ReaderSection.entries[sectionIndex]

    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${briefing.stationIcao} · ${briefing.airport.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val subtitle = buildString {
                        append(briefing.airport.city)
                        if (briefing.airport.region.isNotBlank()) append(", ${briefing.airport.region}")
                        append(" · Elev ${briefing.airport.elevationFt} ft")
                        if (briefing.isOfflineFallback) append(" · Offline sample")
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (parsedMetar != null) {
                    FlightCategoryBadge(category = parsedMetar.flightCategory.category)
                }
            }

            if (parsedMetar != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = parsedMetar.flightCategory.triggerSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(onClick = onRefresh) {
                    Text(if (isRefreshing) "Refreshing…" else "Refresh")
                }
                if (!isHome) {
                    TextButton(onClick = onSetHomeStation) {
                        Text("Set as Home")
                    }
                    TextButton(onClick = onRemoveStation) {
                        Text("Unpin")
                    }
                }
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ReaderSection.entries.forEachIndexed { idx, tab ->
                    SegmentedButton(
                        selected = sectionIndex == idx,
                        onClick = { sectionIndex = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = ReaderSection.entries.size),
                    ) {
                        Text(tab.label)
                    }
                }
            }
        }

        when (section) {
            ReaderSection.METAR -> {
                if (parsedMetar == null) {
                    item {
                        CalmCard {
                            Text(
                                text = "No METAR available for ${briefing.stationIcao}. Tap Refresh when online.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                } else {
                    item {
                        MetarInteractiveSection(
                            briefing = briefing,
                            metar = parsedMetar,
                            selectedTokenIndex = selectedTokenIndex,
                            onSelectTokenIndex = { idx ->
                                selectedTokenIndex = if (selectedTokenIndex == idx) -1 else idx
                            },
                            showCompass = showCompass,
                            onToggleCompass = { showCompass = !showCompass },
                            showCalculator = showCalculator,
                            onToggleCalculator = { showCalculator = !showCalculator },
                            onOpenInDecoder = { onOpenInDecoder(parsedMetar.rawText) },
                        )
                    }
                }
            }

            ReaderSection.TAF -> {
                item {
                    TafFocusedSection(
                        taf = parsedTaf,
                        airportZoneId = runCatching { ZoneId.of(briefing.airport.timeZoneId) }.getOrDefault(ZoneId.of("UTC")),
                        useZuluTime = useZuluTime,
                        referenceInstant = referenceInstant,
                        onToggleZuluTime = onToggleZuluTime,
                        onOpenInDecoder = { parsedTaf?.rawText?.let(onOpenInDecoder) },
                    )
                }
            }

            ReaderSection.ADVISORIES -> {
                item {
                    AdvisoriesFocusedSection(
                        pireps = pireps,
                        advisories = advisories,
                        onOpenInDecoder = onOpenInDecoder,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetarInteractiveSection(
    briefing: StationBriefing,
    metar: ParsedMetar,
    selectedTokenIndex: Int,
    onSelectTokenIndex: (Int) -> Unit,
    showCompass: Boolean,
    onToggleCompass: () -> Unit,
    showCalculator: Boolean,
    onToggleCalculator: () -> Unit,
    onOpenInDecoder: () -> Unit,
) {
    val runwayComponents = remember(briefing.airport.runways, metar.wind) {
        CockpitMath.resolveRunwayWinds(
            runways = briefing.airport.runways,
            windDirectionDeg = metar.wind?.directionTrueDeg,
            windSpeedKt = metar.wind?.speedKt ?: 0,
            windGustKt = metar.wind?.gustKt,
        )
    }
    val bestRunway = runwayComponents.firstOrNull()

    val oat = metar.exactTemperatureC ?: metar.temperatureC?.toDouble()
    val dew = metar.exactDewpointC ?: metar.dewpointC?.toDouble()
    val altInHg = metar.altimeterInHg ?: 29.92
    val densityAlt = remember(briefing.airport.elevationFt, altInHg, oat) {
        oat?.let { CockpitMath.densityAltitudeFt(briefing.airport.elevationFt, altInHg, it) }
    }
    val cloudBaseAgl = remember(oat, dew) {
        if (oat != null && dew != null) CockpitMath.estimatedCloudBaseAglFt(oat, dew) else null
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Clean raw METAR token card
        CalmCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Raw Observation (tap any group)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onOpenInDecoder) {
                    Text("Full X-Ray")
                }
            }
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                metar.tokens.forEachIndexed { index, token ->
                    val selected = index == selectedTokenIndex
                    MonospaceTokenPill(
                        token = token,
                        selected = selected,
                        onClick = { onSelectTokenIndex(index) },
                    )
                }
            }
        }

        // Progressive disclosure: only show token explanation card when user taps a token
        val activeToken = metar.tokens.getOrNull(selectedTokenIndex)
        if (activeToken != null) {
            CalmCard {
                Text(
                    text = "${activeToken.label} · ${activeToken.rawText}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = activeToken.plainMeaning,
                    style = MaterialTheme.typography.bodyMedium,
                )
                activeToken.mnemonic?.let { mnem ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = mnem,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (activeToken.mathSteps.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    activeToken.mathSteps.forEach { step ->
                        Text(
                            text = "• $step",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                activeToken.pilotNote?.let { note ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 2. Three essential cockpit metrics in one quiet row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val windValue = when {
                metar.wind == null -> "—"
                metar.wind!!.isCalm -> "Calm"
                metar.wind!!.isVariable -> "VRB ${metar.wind!!.speedKt} kt"
                else -> "${String.format(Locale.US, "%03d", metar.wind!!.directionTrueDeg)}° ${metar.wind!!.speedKt}${metar.wind!!.gustKt?.let { "G$it" }.orEmpty()} kt"
            }
            val rwySub = bestRunway?.let {
                "RWY ${it.runwayIdent} · ${it.crosswindKt.roundToInt()}kt"
            } ?: "Tap for compass"

            MetricTile(
                label = "Wind",
                primary = windValue,
                secondary = rwySub,
                onClick = onToggleCompass,
                modifier = Modifier.weight(1f),
            )

            val tempPrimary = if (metar.temperatureC != null) {
                "${metar.temperatureC}° / ${metar.dewpointC?.let { "$it°C" } ?: "—"}"
            } else {
                "—"
            }
            val baseSub = cloudBaseAgl?.let { "Base ~${String.format(Locale.US, "%,d", it)} ft" } ?: "Cloud base —"
            MetricTile(
                label = "Temp / Base",
                primary = tempPrimary,
                secondary = baseSub,
                onClick = onToggleCalculator,
                modifier = Modifier.weight(1f),
            )

            val altPrimary = metar.altimeterInHg?.let { String.format(Locale.US, "%.2f\"", it) } ?: "—"
            val daSub = densityAlt?.let { "DA ${String.format(Locale.US, "%,d", it)} ft" } ?: "Elev ${briefing.airport.elevationFt} ft"
            MetricTile(
                label = "Altimeter",
                primary = altPrimary,
                secondary = daSub,
                onClick = onToggleCalculator,
                modifier = Modifier.weight(1f),
            )
        }

        // On-demand Vector Runway Wind Compass
        if (showCompass && bestRunway != null) {
            RunwayWindCompassCard(
                windDirectionDeg = metar.wind?.directionTrueDeg,
                windSpeedKt = metar.wind?.speedKt ?: 0,
                windGustKt = metar.wind?.gustKt,
                components = runwayComponents,
            )
        }

        // On-demand Cockpit Math Summary
        if (showCalculator) {
            val pa = CockpitMath.pressureAltitudeFt(briefing.airport.elevationFt, altInHg)
            CalmCard {
                Text(
                    text = "Station Performance Math",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Pressure Altitude: ${String.format(Locale.US, "%,d", pa)} ft MSL",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (densityAlt != null) {
                    Text(
                        text = "Density Altitude: ${String.format(Locale.US, "%,d", densityAlt)} ft (ISA ${CockpitMath.isaTemperatureC(pa)}°C)",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (cloudBaseAgl != null) {
                    Text(
                        text = "Estimated Cumulus Base: ~${String.format(Locale.US, "%,d", cloudBaseAgl)} ft AGL ((T − DP) ÷ 2.5 × 1,000)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        metar.flightCategory.examNote?.let { note ->
            CalmCard {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RunwayWindCompassCard(
    windDirectionDeg: Int?,
    windSpeedKt: Int,
    windGustKt: Int?,
    components: List<RunwayWindComponent>,
) {
    val favored = components.first()
    val ringColor = MaterialTheme.colorScheme.outline
    val runwayColor = MaterialTheme.colorScheme.onSurface
    val arrowColor = MaterialTheme.colorScheme.primary

    CalmCard {
        Text(
            text = "Favored Runway: RWY ${favored.runwayIdent}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        val side = if (favored.crosswindKt < 0.5) "" else if (favored.crosswindFromRight) " from right" else " from left"
        Text(
            text = "Headwind ${favored.headwindKt} kt · Crosswind ${favored.crosswindKt} kt$side" +
                (favored.gustCrosswindKt?.let { " (gust XW $it kt)" }.orEmpty()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .size(112.dp)
                    .semantics { contentDescription = "Runway wind compass" },
            ) {
                val radius = size.minDimension / 2f - 8f
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    color = ringColor.copy(alpha = 0.45f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )

                // Draw favored runway strip aligned with magnetic heading
                rotate(degrees = favored.runwayHeadingDeg.toFloat(), pivot = center) {
                    drawLine(
                        color = runwayColor,
                        start = Offset(center.x, center.y + radius * 0.65f),
                        end = Offset(center.x, center.y - radius * 0.65f),
                        strokeWidth = 8.dp.toPx(),
                        cap = StrokeCap.Butt,
                    )
                }

                // Draw wind vector arrow pointing FROM windDirectionDeg toward center
                if (windDirectionDeg != null && windSpeedKt > 0) {
                    val rad = (windDirectionDeg - 90) * PI / 180.0
                    val outer = Offset(
                        x = center.x + (radius * 0.92f * cos(rad)).toFloat(),
                        y = center.y + (radius * 0.92f * sin(rad)).toFloat(),
                    )
                    val inner = Offset(
                        x = center.x + (radius * 0.25f * cos(rad)).toFloat(),
                        y = center.y + (radius * 0.25f * sin(rad)).toFloat(),
                    )
                    drawLine(
                        color = arrowColor,
                        start = outer,
                        end = inner,
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawCircle(color = arrowColor, radius = 3.5.dp.toPx(), center = inner)
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                components.take(4).forEach { comp ->
                    val hwLabel = if (comp.headwindKt >= 0) "+${comp.headwindKt} HW" else "${comp.headwindKt} TW"
                    Text(
                        text = "RWY ${comp.runwayIdent}: $hwLabel · ${comp.crosswindKt} XW",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
    }
}

@Composable
private fun TafFocusedSection(
    taf: ParsedTaf?,
    airportZoneId: ZoneId,
    useZuluTime: Boolean,
    referenceInstant: Instant,
    onToggleZuluTime: (Boolean) -> Unit,
    onOpenInDecoder: () -> Unit,
) {
    if (taf == null || taf.periods.isEmpty()) {
        CalmCard {
            Text(
                text = "No Terminal Aerodrome Forecast (TAF) published for this station.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = useZuluTime,
                onClick = { onToggleZuluTime(!useZuluTime) },
                label = { Text(if (useZuluTime) "Time: UTC (Z)" else "Time: Station Local") },
            )
            TextButton(onClick = onOpenInDecoder) {
                Text("Decode TAF")
            }
        }

        // Minimal visual category timeline bar
        val colors = taf.periods.map { flightCategoryAccent(it.effectiveFlightCategory) }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .semantics { contentDescription = "TAF flight category timeline" },
        ) {
            val count = colors.size.coerceAtLeast(1)
            val segWidth = size.width / count
            colors.forEachIndexed { idx, col ->
                drawLine(
                    color = col,
                    start = Offset(idx * segWidth + 2f, size.height / 2f),
                    end = Offset((idx + 1) * segWidth - 2f, size.height / 2f),
                    strokeWidth = size.height,
                    cap = StrokeCap.Round,
                )
            }
        }

        taf.periods.forEach { period ->
            CalmCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${period.changeType.label} (${period.rawHeader})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (period.startDay != null && period.startHourUtc != null) {
                            val win = TafParser.formatWindowLabel(
                                referenceInstant = referenceInstant,
                                fromDay = period.startDay!!,
                                fromHourUtc = period.startHourUtc!!,
                                fromMinuteUtc = period.startMinuteUtc,
                                toDay = period.endDay,
                                toHourUtc = period.endHourUtc,
                                zoneId = airportZoneId,
                                useZulu = useZuluTime,
                            )
                            Text(
                                text = win,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    FlightCategoryBadge(category = period.effectiveFlightCategory)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = period.rawText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = period.changeType.ruleSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AdvisoriesFocusedSection(
    pireps: List<String>,
    advisories: List<String>,
    onOpenInDecoder: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (pireps.isEmpty() && advisories.isEmpty()) {
            CalmCard {
                Text(
                    text = "No active PIREPs or AIRMET/SIGMET advisories loaded. Tap Refresh when online or paste any report in Decode.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        pireps.take(5).forEach { raw ->
            val parsed = remember(raw) { PirepParser.parse(raw) }
            CalmCard(onClick = { onOpenInDecoder(raw) }) {
                Text(
                    text = if (parsed.isUrgent) "Urgent PIREP (UUA)" else "Pilot Report (UA)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = raw,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        advisories.take(5).forEach { raw ->
            val parsed = remember(raw) { AdvisoryParser.parse(raw) }
            CalmCard(onClick = { onOpenInDecoder(raw) }) {
                Text(
                    text = parsed.subtypeLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = raw,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MonospaceTokenPill(
    token: DecodedToken,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val border = when {
        selected -> MaterialTheme.colorScheme.primary
        token.isAlert -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Text(
            text = token.rawText,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    primary: String,
    secondary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick).fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = primary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = secondary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CalmCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val clickableModifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    Surface(
        modifier = clickableModifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
private fun StationSearchDialog(
    onDismiss: () -> Unit,
    onSelectIcao: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query) { AirportCatalog.search(query, limit = 12) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Weather Station") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("ICAO, airport, or city (e.g. KJFK)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier.height(240.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(results, key = { it.icao }) { airport ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectIcao(airport.icao) },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${airport.icao} · ${airport.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "${airport.city}${if (airport.region.isNotBlank()) ", ${airport.region}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (query.trim().length in 3..4) {
                TextButton(onClick = { onSelectIcao(AirportCatalog.normalizeIcao(query)) }) {
                    Text("Add ${AirportCatalog.normalizeIcao(query)}")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
