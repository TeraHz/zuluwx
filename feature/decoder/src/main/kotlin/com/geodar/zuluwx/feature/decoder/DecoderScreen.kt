package com.geodar.zuluwx.feature.decoder

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geodar.zuluwx.core.data.model.NotableWeatherSpot
import com.geodar.zuluwx.core.parser.UniversalWeatherDecoder
import com.geodar.zuluwx.core.parser.study.CorpusEntry

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DecoderScreen(
    rawInput: String,
    onRawInputChange: (String) -> Unit,
    currentStationReport: String? = null,
    notableSpots: List<NotableWeatherSpot> = emptyList(),
    sampleCorpus: List<CorpusEntry> = emptyList(),
    onLoadNotableWeather: () -> Unit = {},
    onBookmarkToken: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val decoded = remember(rawInput) { UniversalWeatherDecoder.decode(rawInput) }
    var selectedTokenIndex by rememberSaveable(rawInput) { mutableIntStateOf(-1) }
    var showStructureSlots by rememberSaveable { mutableStateOf(false) }
    var selectedSlotOrder by rememberSaveable(rawInput) { mutableIntStateOf(-1) }
    var showNotableDialog by rememberSaveable { mutableStateOf(false) }
    var showLibraryDialog by rememberSaveable { mutableStateOf(false) }

    if (showNotableDialog) {
        NotableWeatherPickerDialog(
            spots = notableSpots,
            onDismiss = { showNotableDialog = false },
            onSelectReport = { raw ->
                onRawInputChange(raw)
                showNotableDialog = false
            },
        )
    }

    if (showLibraryDialog) {
        SampleLibraryDialog(
            entries = sampleCorpus,
            onDismiss = { showLibraryDialog = false },
            onSelectReport = { raw ->
                onRawInputChange(raw)
                showLibraryDialog = false
            },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = rawInput,
                onValueChange = onRawInputChange,
                label = { Text("Paste any METAR, TAF, PIREP, Winds Aloft, or NOTAM") },
                textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!currentStationReport.isNullOrBlank()) {
                    OutlinedButton(onClick = { onRawInputChange(currentStationReport) }) {
                        Text("Station")
                    }
                }
                OutlinedButton(
                    onClick = {
                        onLoadNotableWeather()
                        showNotableDialog = true
                    }
                ) {
                    Text("Live Notable")
                }
                if (sampleCorpus.isNotEmpty()) {
                    OutlinedButton(onClick = { showLibraryDialog = true }) {
                        Text("Examples")
                    }
                }
                if (rawInput.isNotBlank()) {
                    TextButton(onClick = { onRawInputChange("") }) {
                        Text("Clear")
                    }
                }
            }
        }

        if (decoded.tokens.isNotEmpty()) {
            item {
                DecoderCard {
                    Text(
                        text = decoded.headline,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = decoded.subheadline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        decoded.tokens.forEachIndexed { idx, token ->
                            val selected = idx == selectedTokenIndex
                            Surface(
                                modifier = Modifier.clickable {
                                    selectedTokenIndex = if (selected) -1 else idx
                                },
                                shape = RoundedCornerShape(6.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = when {
                                        selected -> MaterialTheme.colorScheme.primary
                                        token.isAlert -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                            ) {
                                Text(
                                    text = token.rawText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Focused single-token explanation card
            val activeToken = decoded.tokens.getOrNull(selectedTokenIndex) ?: decoded.tokens.first()
            item {
                DecoderCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${activeToken.label} · ${activeToken.rawText}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onBookmarkToken(activeToken.id) }) {
                            Text("Save to Study")
                        }
                    }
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
                        Spacer(Modifier.height(8.dp))
                        activeToken.mathSteps.forEach { step ->
                            Text(
                                text = "• $step",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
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

            // Collapsible 13-Slot METAR Grammar Strip (keeps UI uncluttered until requested)
            val metar = decoded.metar
            if (metar != null) {
                item {
                    DecoderCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showStructureSlots = !showStructureSlots },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Report Structure (13 Slots)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (showStructureSlots) "Hide" else "Show",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (showStructureSlots) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Tap any dimmed omitted slot to see why it is absent.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                metar.slotStrip.forEach { status ->
                                    val isSelected = selectedSlotOrder == status.slot.order
                                    val alpha = if (status.isPresent) 1f else 0.55f
                                    Surface(
                                        modifier = Modifier.clickable {
                                            selectedSlotOrder = if (isSelected) -1 else status.slot.order
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    ) {
                                        Text(
                                            text = "${status.slot.order}. ${status.slot.title}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }

                            val activeSlot = metar.slotStrip.firstOrNull { it.slot.order == selectedSlotOrder }
                            if (activeSlot != null) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "${activeSlot.slot.order}. ${activeSlot.slot.title} (${if (activeSlot.isPresent) "Present" else "Omitted"})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = activeSlot.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun DecoderCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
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
private fun NotableWeatherPickerDialog(
    spots: List<NotableWeatherSpot>,
    onDismiss: () -> Unit,
    onSelectReport: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notable Active Weather") },
        text = {
            LazyColumn(
                modifier = Modifier.height(300.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(spots) { spot ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectReport(spot.rawReport) },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "${spot.stationIcao} · ${spot.category.title} (${spot.highlightBadge})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = spot.rawReport,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun SampleLibraryDialog(
    entries: List<CorpusEntry>,
    onDismiss: () -> Unit,
    onSelectReport: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Offline Weather Examples") },
        text = {
            LazyColumn(
                modifier = Modifier.height(320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(entries, key = { it.id }) { entry ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectReport(entry.rawText) },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "${entry.productType.name} · ${entry.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = entry.rawText,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
