package com.geodar.zuluwx

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class ScaffoldBuildConfigTest {
    @Test
    fun `build config carries single-source version and descriptive NOAA user agent`() {
        assertThat(BuildConfig.APPLICATION_ID).isEqualTo("com.geodar.zuluwx")
        assertThat(BuildConfig.VERSION_NAME).isEqualTo("1.0.0")
        assertThat(BuildConfig.VERSION_CODE).isEqualTo(10000)
        assertThat(BuildConfig.USER_AGENT)
            .isEqualTo("ZuluWx/1.0.0 (+https://github.com/TeraHz/zuluwx)")
    }
}
