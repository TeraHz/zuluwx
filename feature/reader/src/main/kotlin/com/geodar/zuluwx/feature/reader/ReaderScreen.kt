package com.geodar.zuluwx.feature.reader

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.geodar.zuluwx.core.data.model.StationBriefing
import java.time.Instant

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
    Text("ReaderScreen unimplemented", modifier = modifier)
}
