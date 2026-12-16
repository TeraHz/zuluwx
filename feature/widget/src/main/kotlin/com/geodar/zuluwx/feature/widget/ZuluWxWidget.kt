package com.geodar.zuluwx.feature.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.geodar.zuluwx.core.data.ZuluWxDataGraph
import com.geodar.zuluwx.core.data.model.StationBriefing
import com.geodar.zuluwx.core.parser.MetarParser
import com.geodar.zuluwx.core.parser.math.CockpitMath
import com.geodar.zuluwx.core.parser.model.FlightCategory
import kotlinx.coroutines.flow.first
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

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
        val metar = briefing.rawMetar?.let(MetarParser::parse)
        val cat = metar?.flightCategory?.category ?: FlightCategory.UNKNOWN

        val windSummary = when {
            metar?.wind == null -> "Wind —"
            metar.wind!!.isCalm -> "Calm"
            metar.wind!!.isVariable -> "VRB ${metar.wind!!.speedKt} kt"
            else -> {
                val d = String.format(Locale.US, "%03d", metar.wind!!.directionTrueDeg)
                val g = metar.wind!!.gustKt?.let { "G$it" }.orEmpty()
                "${d}° ${metar.wind!!.speedKt}$g kt"
            }
        }

        val favored = CockpitMath.resolveRunwayWinds(
            runways = briefing.airport.runways,
            windDirectionDeg = metar?.wind?.directionTrueDeg,
            windSpeedKt = metar?.wind?.speedKt ?: 0,
            windGustKt = metar?.wind?.gustKt,
        ).firstOrNull()

        val runwaySummary = favored?.let {
            "RWY ${it.runwayIdent} · ${it.crosswindKt.roundToInt()} kt XW"
        } ?: briefing.airport.city

        val tempStr = metar?.temperatureC?.let { "$it°C" } ?: "—"
        val altStr = metar?.altimeterInHg?.let { String.format(Locale.US, "%.2f\"", it) } ?: "—"

        return WidgetSnapshotUiModel(
            stationIcao = briefing.stationIcao,
            stationCity = briefing.airport.city,
            category = cat,
            windSummary = windSummary,
            runwaySummary = runwaySummary,
            tempAltimeterSummary = "$tempStr · $altStr",
            rawMetar = briefing.rawMetar ?: "Tap to load ${briefing.stationIcao}",
        )
    }
}

class ZuluWxGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = ZuluWxDataGraph.repository(context)
        val settings = repo.settings.first()
        val briefing = repo.getSnapshotBriefing(settings.homeStationIcao)
        val ui = WidgetStateFormatter.format(briefing)

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent().setPackage(context.packageName)

        provideContent {
            GlanceTheme {
                WidgetCardContent(
                    ui = ui,
                    launchIntent = launchIntent,
                )
            }
        }
    }

    @Composable
    private fun WidgetCardContent(
        ui: WidgetSnapshotUiModel,
        launchIntent: Intent,
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.widgetBackground)
                .clickable(actionStartActivity(launchIntent))
                .padding(12.dp),
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${ui.stationIcao} · ${ui.category.name}",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    ),
                    modifier = GlanceModifier.defaultWeight(),
                )
                Text(
                    text = "↻",
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    ),
                    modifier = GlanceModifier
                        .clickable(actionRunCallback<RefreshWidgetAction>())
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }

            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = "${ui.windSummary} · ${ui.runwaySummary} · ${ui.tempAltimeterSummary}",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                ),
            )
            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = ui.rawMetar,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                ),
                maxLines = 2,
            )
        }
    }
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val repo = ZuluWxDataGraph.repository(context)
        val home = repo.settings.first().homeStationIcao
        repo.refreshStations(listOf(home), force = true)
        ZuluWxGlanceWidget().updateAll(context)
    }
}

class ZuluWxWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ZuluWxGlanceWidget()
}

class WidgetSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = ZuluWxDataGraph.repository(applicationContext)
        val home = repo.settings.first().homeStationIcao
        val result = repo.refreshStations(listOf(home), force = false)
        ZuluWxGlanceWidget().updateAll(applicationContext)
        return if (result.isSuccess) Result.success() else Result.retry()
    }
}

object WidgetRefreshScheduler {
    const val UNIQUE_WORK_NAME = "zuluwx_widget_periodic_refresh"

    fun syncSchedule(context: Context, refreshMinutes: Int) {
        val wm = WorkManager.getInstance(context)
        if (refreshMinutes <= 0) {
            wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val intervalMinutes = refreshMinutes.coerceAtLeast(15).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<WidgetSyncWorker>(
            intervalMinutes,
            TimeUnit.MINUTES,
        )
            .setConstraints(constraints)
            .build()

        wm.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }
}
