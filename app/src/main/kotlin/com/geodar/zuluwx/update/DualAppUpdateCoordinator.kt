package com.geodar.zuluwx.update

import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

sealed interface UpdateBannerState {
    data object Idle : UpdateBannerState
    data class PlayUpdateAvailable(val availableVersionCode: Int, val isFlexibleAllowed: Boolean) : UpdateBannerState
    data object PlayUpdateDownloaded : UpdateBannerState
    data class GitHubUpdateAvailable(
        val versionName: String,
        val downloadUrl: String,
        val releaseNotes: String,
    ) : UpdateBannerState
    data object UpToDate : UpdateBannerState
}

class DualAppUpdateCoordinator(
    private val context: Context,
    private val currentVersionName: String,
    private val okHttpClient: OkHttpClient,
    private val githubLatestReleaseUrl: HttpUrl =
        "https://api.github.com/repos/TeraHz/zuluwx/releases/latest".toHttpUrl(),
    private val installerPackageProvider: () -> String? = { null },
    private val playManagerProvider: () -> AppUpdateManager = {
        throw UnsupportedOperationException("playManagerProvider not yet wired")
    },
) {
    val state: StateFlow<UpdateBannerState> = MutableStateFlow(UpdateBannerState.Idle)

    suspend fun checkForUpdates(manualCheck: Boolean = false): UpdateBannerState {
        throw UnsupportedOperationException("checkForUpdates not yet implemented")
    }

    fun completeFlexiblePlayUpdate() {
        throw UnsupportedOperationException("completeFlexiblePlayUpdate not yet implemented")
    }

    fun dismissBanner() {
        throw UnsupportedOperationException("dismissBanner not yet implemented")
    }

    companion object {
        fun isNewerSemver(candidateTag: String, currentVersion: String): Boolean {
            throw UnsupportedOperationException("isNewerSemver not yet implemented")
        }
    }
}
