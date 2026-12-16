package com.geodar.zuluwx.feature.decoder

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.geodar.zuluwx.core.data.model.NotableWeatherSpot
import com.geodar.zuluwx.core.parser.study.CorpusEntry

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
    Text("DecoderScreen unimplemented", modifier = modifier)
}
