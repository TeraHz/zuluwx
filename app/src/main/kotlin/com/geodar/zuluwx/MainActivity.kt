package com.geodar.zuluwx

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.geodar.zuluwx.core.data.ZuluWxDataGraph
import com.geodar.zuluwx.core.data.ZuluWxRepository
import com.geodar.zuluwx.feature.widget.WidgetRefreshScheduler
import com.geodar.zuluwx.ui.ZuluWxAppShell
import com.geodar.zuluwx.update.DualAppUpdateCoordinator
import com.geodar.zuluwx.update.UpdateBannerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private lateinit var repository: ZuluWxRepository
    private lateinit var updateCoordinator: DualAppUpdateCoordinator

    private val playUpdateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { /* Flexible/Immediate update status tracked by InstallStateUpdatedListener */ }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            runCatching {
                val json = repository.exportBackupJson()
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                        it.write(json)
                    }
                }
            }.onSuccess {
                Toast.makeText(this@MainActivity, "Backup exported", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(this@MainActivity, "Export failed: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            runCatching {
                val json = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    }.orEmpty()
                }
                repository.importBackupJson(json)
            }.onSuccess {
                Toast.makeText(this@MainActivity, "Backup restored", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(this@MainActivity, "Restore failed: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repository = ZuluWxDataGraph.repository(this, BuildConfig.USER_AGENT)
        updateCoordinator = DualAppUpdateCoordinator(
            context = this,
            currentVersionName = BuildConfig.VERSION_NAME,
            okHttpClient = ZuluWxDataGraph.okHttpClient(),
        )

        // Initial background refresh of pinned stations + polite non-blocking Play Store update check
        lifecycleScope.launch {
            val initialSettings = repository.settings.first()
            launch { repository.refreshStations(initialSettings.favoriteStations, force = false) }
            launch { updateCoordinator.checkForUpdates(manualCheck = false) }
            repository.settings
                .map { it.widgetRefreshMinutes }
                .distinctUntilChanged()
                .collect { mins ->
                    WidgetRefreshScheduler.syncSchedule(this@MainActivity, mins)
                }
        }

        setContent {
            val updateState by updateCoordinator.state.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) { /* Compose root ready */ }

            ZuluWxAppShell(
                repository = repository,
                versionName = BuildConfig.VERSION_NAME,
                updateState = updateState,
                onCheckForUpdates = {
                    lifecycleScope.launch { updateCoordinator.checkForUpdates(manualCheck = true) }
                },
                onTriggerUpdateAction = {
                    when (val current = updateState) {
                        is UpdateBannerState.PlayUpdateAvailable ->
                            updateCoordinator.startPlayUpdateFlow(this, playUpdateLauncher)
                        UpdateBannerState.PlayUpdateDownloaded ->
                            updateCoordinator.completeFlexiblePlayUpdate()
                        is UpdateBannerState.GitHubUpdateAvailable ->
                            updateCoordinator.openDownloadUrl(current.downloadUrl)
                        else -> Unit
                    }
                },
                onDismissUpdate = { updateCoordinator.dismissBanner() },
                onExportBackup = { exportBackupLauncher.launch("zuluwx-backup.json") },
                onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
            )
        }
    }

    override fun onDestroy() {
        updateCoordinator.unregister()
        super.onDestroy()
    }
}
