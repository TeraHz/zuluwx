package com.geodar.zuluwx.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.geodar.zuluwx.core.data.ZuluWxRepository
import com.geodar.zuluwx.update.UpdateBannerState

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
    Text("ZuluWxAppShell unimplemented")
}
