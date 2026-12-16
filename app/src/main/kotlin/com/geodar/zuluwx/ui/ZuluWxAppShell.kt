package com.geodar.zuluwx.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.window.core.layout.WindowSizeClass
import com.geodar.zuluwx.core.data.ZuluWxRepository
import com.geodar.zuluwx.core.data.model.NotableWeatherSpot
import com.geodar.zuluwx.core.data.model.UserSettings
import com.geodar.zuluwx.core.parser.study.GoldenWeatherCorpus
import com.geodar.zuluwx.feature.decoder.DecoderScreen
import com.geodar.zuluwx.feature.reader.ReaderScreen
import com.geodar.zuluwx.feature.trainer.TrainerScreen
import com.geodar.zuluwx.ui.theme.ZuluWxTheme
import com.geodar.zuluwx.update.UpdateBannerState
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object WeatherRoute

@Serializable
data object DecodeRoute

@Serializable
data object LearnRoute

@Serializable
data object SettingsRoute

private data class TopLevelDestination<T : Any>(
    val route: T,
    val label: String,
    val icon: ImageVector,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZuluWxAppShell(
    repository: ZuluWxRepository,
    versionName: String = "1.0.0",
    updateState: UpdateBannerState = UpdateBannerState.Idle,
    onCheckForUpdates: () -> Unit = {},
    onTriggerUpdateAction: () -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val settings by repository.settings.collectAsStateWithLifecycle(initialValue = UserSettings())
    val briefings by repository.observeFavoriteBriefings().collectAsStateWithLifecycle(initialValue = emptyList())
    val masteryMap by repository.masteryMap.collectAsStateWithLifecycle(initialValue = emptyMap())

    var selectedStation by rememberSaveable { mutableStateOf(settings.homeStationIcao) }
    var decoderInput by rememberSaveable {
        mutableStateOf(GoldenWeatherCorpus.ALL.first().rawText)
    }
    var isRefreshing by remember { mutableStateOf(false) }
    var livePireps by remember { mutableStateOf<List<String>>(emptyList()) }
    var liveAdvisories by remember { mutableStateOf<List<String>>(emptyList()) }
    var notableSpots by remember { mutableStateOf<List<NotableWeatherSpot>>(emptyList()) }

    LaunchedEffect(settings.homeStationIcao, settings.favoriteStations) {
        if (selectedStation !in settings.favoriteStations) {
            selectedStation = settings.homeStationIcao
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isInSettings = currentDestination?.hasRoute<SettingsRoute>() == true

    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val isExpandedWidth = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)

    val destinations = remember {
        listOf(
            TopLevelDestination(WeatherRoute, "Weather", Icons.Outlined.Cloud),
            TopLevelDestination(DecodeRoute, "Decode", Icons.Outlined.Code),
            TopLevelDestination(LearnRoute, "Learn", Icons.Outlined.School),
        )
    }

    val activeStationBriefing = briefings.firstOrNull { it.stationIcao == selectedStation }
        ?: briefings.firstOrNull()

    ZuluWxTheme(
        themeMode = settings.themeMode,
        textScale = settings.textScale,
        dynamicColorEnabled = settings.dynamicColorEnabled,
    ) {
        NavigationSuiteScaffold(
            navigationSuiteItems = {
                destinations.forEach { dest ->
                    val selected = currentDestination?.hasRoute(dest.route::class) == true
                    item(
                        selected = selected,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                    )
                }
            },
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = if (isInSettings) "Settings" else "ZuluWx",
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        navigationIcon = {
                            if (isInSettings) {
                                IconButton(onClick = { navController.popBackStack() }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = "Back",
                                    )
                                }
                            }
                        },
                        actions = {
                            if (!isInSettings) {
                                IconButton(onClick = { navController.navigate(SettingsRoute) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = "Settings",
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    UpdateNoticeStrip(
                        state = updateState,
                        onPrimaryAction = onTriggerUpdateAction,
                        onDismiss = onDismissUpdate,
                    )

                    NavHost(
                        navController = navController,
                        startDestination = WeatherRoute,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        composable<WeatherRoute> {
                            ReaderScreen(
                                briefings = briefings,
                                selectedStationIcao = selectedStation,
                                homeStationIcao = settings.homeStationIcao,
                                useZuluTime = settings.useZuluTime,
                                isRefreshing = isRefreshing,
                                isExpandedWidth = isExpandedWidth,
                                advisories = liveAdvisories,
                                pireps = livePireps,
                                onSelectStation = { stn -> selectedStation = stn },
                                onSetHomeStation = { stn ->
                                    scope.launch { repository.preferencesRepository.setHomeStation(stn) }
                                },
                                onAddStation = { stn ->
                                    scope.launch {
                                        repository.preferencesRepository.addFavorite(stn)
                                        repository.refreshStations(listOf(stn), force = false)
                                    }
                                },
                                onRemoveStation = { stn ->
                                    scope.launch { repository.preferencesRepository.toggleFavorite(stn) }
                                },
                                onToggleZuluTime = { zulu ->
                                    scope.launch { repository.preferencesRepository.setUseZuluTime(zulu) }
                                },
                                onRefresh = {
                                    scope.launch {
                                        isRefreshing = true
                                        repository.refreshStations(settings.favoriteStations, force = true)
                                        livePireps = repository.fetchLivePireps(selectedStation)
                                        liveAdvisories = repository.fetchLiveAdvisories()
                                        isRefreshing = false
                                    }
                                },
                                onOpenInDecoder = { raw ->
                                    decoderInput = raw
                                    navController.navigate(DecodeRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }

                        composable<DecodeRoute> {
                            DecoderScreen(
                                rawInput = decoderInput,
                                onRawInputChange = { decoderInput = it },
                                currentStationReport = activeStationBriefing?.rawMetar,
                                notableSpots = notableSpots,
                                sampleCorpus = GoldenWeatherCorpus.ALL,
                                onLoadNotableWeather = {
                                    scope.launch {
                                        notableSpots = repository.scanNotableWeather()
                                    }
                                },
                                onBookmarkToken = { tokenId ->
                                    scope.launch { repository.bookmarkTokenForStudy(tokenId) }
                                },
                            )
                        }

                        composable<LearnRoute> {
                            TrainerScreen(
                                masteryMap = masteryMap,
                                onReviewFlashcard = { tokenId, grade ->
                                    scope.launch { repository.recordFlashcardReview(tokenId, grade) }
                                },
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                settings = settings,
                                versionName = versionName,
                                onSetThemeMode = { mode ->
                                    scope.launch { repository.preferencesRepository.setThemeMode(mode) }
                                },
                                onSetDynamicColor = { enabled ->
                                    scope.launch { repository.preferencesRepository.setDynamicColorEnabled(enabled) }
                                },
                                onSetTextScale = { scale ->
                                    scope.launch { repository.preferencesRepository.setTextScale(scale) }
                                },
                                onSetHomeStation = { icao ->
                                    scope.launch {
                                        repository.preferencesRepository.setHomeStation(icao)
                                        selectedStation = icao
                                        repository.refreshStations(listOf(icao), force = false)
                                    }
                                },
                                onSetUseZuluTime = { zulu ->
                                    scope.launch { repository.preferencesRepository.setUseZuluTime(zulu) }
                                },
                                onSetWidgetRefreshMinutes = { mins ->
                                    scope.launch { repository.preferencesRepository.setWidgetRefreshMinutes(mins) }
                                },
                                onExportBackup = onExportBackup,
                                onImportBackup = onImportBackup,
                                onCheckForUpdates = onCheckForUpdates,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateNoticeStrip(
    state: UpdateBannerState,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit,
) {
    val (message, actionLabel) = when (state) {
        UpdateBannerState.Idle -> return
        is UpdateBannerState.PlayUpdateAvailable -> "A newer ZuluWx release is available on Google Play." to "Update"
        UpdateBannerState.PlayUpdateDownloaded -> "Update downloaded and ready to install." to "Restart"
        is UpdateBannerState.GitHubUpdateAvailable -> "ZuluWx v${state.versionName} is available." to "Download APK"
        UpdateBannerState.UpToDate -> "ZuluWx is up to date." to null
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null) {
                TextButton(onClick = onPrimaryAction) {
                    Text(actionLabel)
                }
            }
            TextButton(onClick = onDismiss) {
                Text("Dismiss")
            }
        }
    }
}
