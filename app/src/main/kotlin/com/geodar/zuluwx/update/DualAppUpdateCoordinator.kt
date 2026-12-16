package com.geodar.zuluwx.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.net.toUri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.geodar.zuluwx.BuildConfig
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.ktx.requestAppUpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface UpdateBannerState {
    data object Idle : UpdateBannerState
    data class PlayUpdateAvailable(
        val availableVersionCode: Int,
        val isFlexibleAllowed: Boolean,
    ) : UpdateBannerState
    data object PlayUpdateDownloaded : UpdateBannerState
    data class GitHubUpdateAvailable(
        val versionName: String,
        val downloadUrl: String,
        val releaseNotes: String,
    ) : UpdateBannerState
    data object UpToDate : UpdateBannerState
}

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val body: String = "",
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
)

class DualAppUpdateCoordinator(
    private val context: Context,
    private val currentVersionName: String,
    private val okHttpClient: OkHttpClient,
    private val githubLatestReleaseUrl: HttpUrl =
        "https://api.github.com/repos/TeraHz/zuluwx/releases/latest".toHttpUrl(),
    private val installerPackageProvider: () -> String? = { resolveInstallerPackage(context) },
    private val playManagerProvider: () -> AppUpdateManager = {
        AppUpdateManagerFactory.create(context.applicationContext ?: context)
    },
    private val playUpdateInfoFetcher: suspend (AppUpdateManager) -> AppUpdateInfo = {
        it.requestAppUpdateInfo()
    },
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow<UpdateBannerState>(UpdateBannerState.Idle)
    val state: StateFlow<UpdateBannerState> = _state.asStateFlow()

    private var cachedPlayManager: AppUpdateManager? = null
    private var cachedPlayInfo: AppUpdateInfo? = null

    private val installListener = InstallStateUpdatedListener { installState ->
        if (installState.installStatus() == InstallStatus.DOWNLOADED) {
            _state.value = UpdateBannerState.PlayUpdateDownloaded
        }
    }

    private fun obtainPlayManager(): AppUpdateManager {
        return cachedPlayManager ?: playManagerProvider().also { mgr ->
            mgr.registerListener(installListener)
            cachedPlayManager = mgr
        }
    }

    suspend fun checkForUpdates(manualCheck: Boolean = false): UpdateBannerState {
        val installer = runCatching { installerPackageProvider() }.getOrNull()
        if (installer == PLAY_STORE_PACKAGE) {
            val playResult = runCatching { checkPlayStore(manualCheck) }.getOrNull()
            if (playResult != null) {
                _state.value = playResult
                return playResult
            }
        }

        val ghResult = runCatching { checkGitHubReleases(manualCheck) }
            .getOrDefault(if (manualCheck) UpdateBannerState.UpToDate else UpdateBannerState.Idle)
        _state.value = ghResult
        return ghResult
    }

    private suspend fun checkPlayStore(manualCheck: Boolean): UpdateBannerState {
        val manager = obtainPlayManager()
        val info = playUpdateInfoFetcher(manager)
        cachedPlayInfo = info

        if (info.installStatus() == InstallStatus.DOWNLOADED) {
            return UpdateBannerState.PlayUpdateDownloaded
        }

        val availability = info.updateAvailability()
        val available = availability == UpdateAvailability.UPDATE_AVAILABLE ||
            availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS

        return if (available) {
            UpdateBannerState.PlayUpdateAvailable(
                availableVersionCode = info.availableVersionCode(),
                isFlexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
            )
        } else if (manualCheck) {
            UpdateBannerState.UpToDate
        } else {
            UpdateBannerState.Idle
        }
    }

    private suspend fun checkGitHubReleases(manualCheck: Boolean): UpdateBannerState = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(githubLatestReleaseUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", BuildConfig.USER_AGENT)
            .get()
            .build()

        okHttpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                return@withContext if (manualCheck) UpdateBannerState.UpToDate else UpdateBannerState.Idle
            }
            val raw = resp.body?.string().orEmpty()
            val dto = json.decodeFromString<GitHubReleaseDto>(raw)
            if (isNewerSemver(dto.tagName, currentVersionName)) {
                val apkUrl = dto.assets
                    .firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                    ?.browserDownloadUrl
                    ?.takeIf { it.isNotBlank() }
                    ?: dto.htmlUrl
                UpdateBannerState.GitHubUpdateAvailable(
                    versionName = dto.tagName.removePrefix("v").removePrefix("V"),
                    downloadUrl = apkUrl,
                    releaseNotes = dto.body.trim(),
                )
            } else if (manualCheck) {
                UpdateBannerState.UpToDate
            } else {
                UpdateBannerState.Idle
            }
        }
    }

    fun startPlayUpdateFlow(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
    ) {
        val manager = cachedPlayManager ?: return
        val info = cachedPlayInfo ?: return
        val type = when {
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            else -> return
        }
        runCatching {
            manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.defaultOptions(type))
        }.onFailure {
            openExternalUrl(activity, "https://play.google.com/store/apps/details?id=${context.packageName}")
        }
    }

    fun completeFlexiblePlayUpdate() {
        obtainPlayManager().completeUpdate()
    }

    fun openDownloadUrl(url: String) {
        openExternalUrl(context, url)
    }

    fun dismissBanner() {
        _state.value = UpdateBannerState.Idle
    }

    fun unregister() {
        cachedPlayManager?.unregisterListener(installListener)
    }

    companion object {
        const val PLAY_STORE_PACKAGE = "com.android.vending"

        fun isNewerSemver(candidateTag: String, currentVersion: String): Boolean {
            val cand = parseSemverTriplet(candidateTag) ?: return false
            val curr = parseSemverTriplet(currentVersion) ?: return false
            for (i in 0..2) {
                if (cand[i] > curr[i]) return true
                if (cand[i] < curr[i]) return false
            }
            return false
        }

        private fun parseSemverTriplet(raw: String): IntArray? {
            val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
            val parts = clean.split(".")
            if (parts.size != 3) return null
            val nums = parts.map { it.toIntOrNull() ?: return null }
            return nums.toIntArray()
        }

        private fun resolveInstallerPackage(context: Context): String? {
            return runCatching {
                val pm = context.packageManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    pm.getInstallSourceInfo(context.packageName).installingPackageName
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstallerPackageName(context.packageName)
                }
            }.getOrNull()
        }

        private fun openExternalUrl(context: Context, url: String) {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                    if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }
}
