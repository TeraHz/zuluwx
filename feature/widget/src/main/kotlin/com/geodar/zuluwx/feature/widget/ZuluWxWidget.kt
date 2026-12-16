package com.geodar.zuluwx.feature.widget

import android.content.Context
import com.geodar.zuluwx.core.data.model.StationBriefing
import com.geodar.zuluwx.core.parser.model.FlightCategory

data class WidgetSnapshotUiModel(
    val stationIcao: String,
    val stationCity: String,
    val category: FlightCategory,
    val windSummary: String,
    val runwaySummary: String,
    val tempAltimeterSummary: String,
    val rawMetar: String,
)

object WidgetStateFormatter {
    fun format(briefing: StationBriefing): WidgetSnapshotUiModel {
        throw UnsupportedOperationException("WidgetStateFormatter.format not yet implemented")
    }
}

object WidgetRefreshScheduler {
    const val UNIQUE_WORK_NAME = "zuluwx_widget_periodic_refresh"

    fun syncSchedule(context: Context, refreshMinutes: Int) {
        throw UnsupportedOperationException("WidgetRefreshScheduler.syncSchedule not yet implemented")
    }
}
