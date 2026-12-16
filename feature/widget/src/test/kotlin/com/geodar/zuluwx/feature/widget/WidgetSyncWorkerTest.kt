package com.geodar.zuluwx.feature.widget

import android.content.Context
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.geodar.zuluwx.core.data.AirportCatalog
import com.geodar.zuluwx.core.data.model.StationBriefing
import com.geodar.zuluwx.core.parser.model.FlightCategory
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WidgetSyncWorkerTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
    }

    @Test
    fun formatsStationBriefingForWidget_andSchedulesOrCancelsConstrainedWork() {
        val briefing = StationBriefing(
            stationIcao = "KJFK",
            airport = AirportCatalog.lookup("KJFK"),
            rawMetar = "METAR KJFK 161851Z 18013KT 10SM FEW055 22/11 A3014 RMK AO2",
            rawTaf = null,
            metarFetchedAtEpochMs = 1_765_000_000_000L,
            tafFetchedAtEpochMs = null,
            isOfflineFallback = false,
        )

        val snapshot = WidgetStateFormatter.format(briefing)
        assertThat(snapshot.stationIcao).isEqualTo("KJFK")
        assertThat(snapshot.category).isEqualTo(FlightCategory.VFR)
        assertThat(snapshot.windSummary).contains("180")
        assertThat(snapshot.runwaySummary).contains("RWY")

        // Schedule 30-min periodic sync -> enqueued with network constraints
        WidgetRefreshScheduler.syncSchedule(context, refreshMinutes = 30)
        val wm = WorkManager.getInstance(context)
        val scheduled = wm.getWorkInfosForUniqueWork(WidgetRefreshScheduler.UNIQUE_WORK_NAME).get()
        assertThat(scheduled).isNotEmpty()
        assertThat(scheduled.first().state).isEqualTo(WorkInfo.State.ENQUEUED)

        // Setting manual-only (0 minutes) cancels background work immediately
        WidgetRefreshScheduler.syncSchedule(context, refreshMinutes = 0)
        val cancelled = wm.getWorkInfosForUniqueWork(WidgetRefreshScheduler.UNIQUE_WORK_NAME).get()
        assertThat(cancelled.all { it.state == WorkInfo.State.CANCELLED }).isTrue()
    }
}
