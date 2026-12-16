package com.geodar.zuluwx.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.tasks.Tasks
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DualAppUpdateCoordinatorTest {

    private lateinit var context: Context
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun detectsNewerGitHubReleaseWhenNotInstalledFromPlayStore(): Unit = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "tag_name": "v1.2.0",
                      "html_url": "https://github.com/TeraHz/zuluwx/releases/tag/v1.2.0",
                      "body": "Added new offline Winds Aloft drills.",
                      "assets": [
                        {
                          "name": "zuluwx-v1.2.0-android.apk",
                          "browser_download_url": "https://github.com/TeraHz/zuluwx/releases/download/v1.2.0/zuluwx-v1.2.0-android.apk"
                        }
                      ]
                    }
                    """.trimIndent()
                )
        )

        val coordinator = DualAppUpdateCoordinator(
            context = context,
            currentVersionName = "1.0.0",
            okHttpClient = OkHttpClient(),
            githubLatestReleaseUrl = server.url("/repos/TeraHz/zuluwx/releases/latest"),
            installerPackageProvider = { null },
        )

        val result = coordinator.checkForUpdates(manualCheck = true)
        assertThat(result).isInstanceOf(UpdateBannerState.GitHubUpdateAvailable::class.java)
        val gh = result as UpdateBannerState.GitHubUpdateAvailable
        assertThat(gh.versionName).isEqualTo("1.2.0")
        assertThat(gh.downloadUrl).endsWith("zuluwx-v1.2.0-android.apk")
    }

    @Test
    fun usesPlayStoreInAppUpdatesWhenInstalledViaVending(): Unit = runBlocking {
        val mockInfo = mockk<AppUpdateInfo>()
        every { mockInfo.updateAvailability() } returns UpdateAvailability.UPDATE_AVAILABLE
        every { mockInfo.installStatus() } returns InstallStatus.UNKNOWN
        every { mockInfo.availableVersionCode() } returns 10100
        every { mockInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) } returns true
        every { mockInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) } returns true

        val mockManager = mockk<AppUpdateManager>(relaxed = true)
        every { mockManager.appUpdateInfo } returns Tasks.forResult(mockInfo)

        val coordinator = DualAppUpdateCoordinator(
            context = context,
            currentVersionName = "1.0.0",
            okHttpClient = OkHttpClient(),
            githubLatestReleaseUrl = server.url("/repos/TeraHz/zuluwx/releases/latest"),
            installerPackageProvider = { "com.android.vending" },
            playManagerProvider = { mockManager },
        )

        val result = coordinator.checkForUpdates(manualCheck = false)
        assertThat(result).isEqualTo(
            UpdateBannerState.PlayUpdateAvailable(
                availableVersionCode = 10100,
                isFlexibleAllowed = true,
            )
        )

        coordinator.completeFlexiblePlayUpdate()
        verify { mockManager.completeUpdate() }
    }

    @Test
    fun comparesSemanticVersionsAccurately() {
        assertThat(DualAppUpdateCoordinator.isNewerSemver("v1.0.1", "1.0.0")).isTrue()
        assertThat(DualAppUpdateCoordinator.isNewerSemver("v2.0.0", "1.9.9")).isTrue()
        assertThat(DualAppUpdateCoordinator.isNewerSemver("v1.0.0", "1.0.0")).isFalse()
        assertThat(DualAppUpdateCoordinator.isNewerSemver("0.9.5", "1.0.0")).isFalse()
    }
}
