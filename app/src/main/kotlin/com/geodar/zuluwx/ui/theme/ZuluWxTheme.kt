package com.geodar.zuluwx.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.geodar.zuluwx.core.data.model.TextScalePreset
import com.geodar.zuluwx.core.data.model.ThemeMode

@Composable
fun ZuluWxTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    textScale: TextScalePreset = TextScalePreset.DEFAULT,
    dynamicColorEnabled: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(content = content)
}
