import com.android.build.api.variant.HostTestBuilder
import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

val versionPropsFile = rootProject.file("version.properties")
if (!versionPropsFile.isFile) {
    throw GradleException("Missing single-source version.properties at ${versionPropsFile.absolutePath}")
}
val versionProps = Properties().apply {
    versionPropsFile.inputStream().use { load(it) }
}
val appVersionName = versionProps.getProperty("VERSION_NAME")?.trim()
    ?.takeIf { it.isNotBlank() }
    ?: throw GradleException("VERSION_NAME missing in version.properties")
val appVersionCode = versionProps.getProperty("VERSION_CODE")?.trim()?.toIntOrNull()
    ?: throw GradleException("VERSION_CODE missing or non-integer in version.properties")

val localKeystorePropsFile = rootProject.file("keystore.properties")
val userConfigKeystorePropsFile = File(System.getProperty("user.home"), ".config/zuluwx/keystore.properties")
val keystoreProperties = Properties().apply {
    val source = when {
        localKeystorePropsFile.isFile -> localKeystorePropsFile
        userConfigKeystorePropsFile.isFile -> userConfigKeystorePropsFile
        else -> null
    }
    source?.inputStream()?.use { load(it) }
}

fun resolveKeystoreFile(rawPath: String?): File? {
    val cleaned = rawPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val direct = File(cleaned)
    return if (direct.isAbsolute) direct else rootProject.file(cleaned)
}

val releaseStoreFile = resolveKeystoreFile(
    System.getenv("ZULUWX_KEYSTORE_FILE") ?: keystoreProperties.getProperty("storeFile")
)
val releaseStorePassword = (System.getenv("ZULUWX_KEYSTORE_PASSWORD")
    ?: keystoreProperties.getProperty("storePassword"))?.trim()
val releaseKeyAlias = (System.getenv("ZULUWX_KEY_ALIAS")
    ?: keystoreProperties.getProperty("keyAlias"))?.trim()
val releaseKeyPassword = (System.getenv("ZULUWX_KEY_PASSWORD")
    ?: keystoreProperties.getProperty("keyPassword"))?.trim()

val hasValidReleaseSigning = releaseStoreFile?.isFile == true &&
    !releaseStorePassword.isNullOrEmpty() &&
    !releaseKeyAlias.isNullOrEmpty() &&
    !releaseKeyPassword.isNullOrEmpty()

val requestedTasks = gradle.startParameter.taskNames.map { it.lowercase() }
val requestsReleaseBinary = requestedTasks.any { task ->
    (task.contains("assemblerelease") ||
        task.contains("bundlerelease") ||
        task.contains("packagerelease") ||
        task.contains("signrelease") ||
        task.contains("publishrelease")) &&
        !task.contains("lint")
}
if (requestsReleaseBinary && !hasValidReleaseSigning) {
    throw GradleException(
        "Fail-closed release signing error: Refusing to build unsigned/debug-signed release binary. " +
            "Provide ZULUWX_KEYSTORE_FILE, ZULUWX_KEYSTORE_PASSWORD, ZULUWX_KEY_ALIAS, and ZULUWX_KEY_PASSWORD " +
            "(or untracked keystore.properties / ~/.config/zuluwx/keystore.properties)."
    )
}

gradle.taskGraph.whenReady {
    val packagingRelease = allTasks.any { task ->
        task.project == project && (
            task.name == "packageRelease" ||
                task.name == "packageReleaseBundle" ||
                task.name == "signReleaseBundle"
            )
    }
    if (packagingRelease && !hasValidReleaseSigning) {
        throw GradleException(
            "Fail-closed release signing error: Release packaging task scheduled without valid ZULUWX_KEYSTORE_* credentials."
        )
    }
}

android {
    namespace = "com.geodar.zuluwx"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "com.geodar.zuluwx"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "GITHUB_REPO", "\"TeraHz/zuluwx\"")
        buildConfigField(
            "String",
            "USER_AGENT",
            "\"ZuluWx/$appVersionName (+https://github.com/TeraHz/zuluwx)\""
        )
    }

    signingConfigs {
        if (hasValidReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasValidReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = false
        disable += "OldTargetApi"
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            excludes += "META-INF/versions/9/OSGI-INF/**"
        }
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("release")) { variantBuilder ->
        variantBuilder.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = false
    }
}

dependencies {
    implementation(project(":core:parser"))
    implementation(project(":core:data"))
    implementation(project(":feature:reader"))
    implementation(project(":feature:decoder"))
    implementation(project(":feature:trainer"))
    implementation(project(":feature:widget"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.google.play.app.update)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material3.adaptive)
    implementation(libs.androidx.material3.adaptive.layout)
    implementation(libs.androidx.material3.adaptive.navigation)
    implementation(libs.androidx.material3.adaptive.navigation.suite)
    implementation(libs.androidx.material.icons.extended)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.junit.jupiter.api)
    testImplementation(libs.junit.jupiter.params)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.vintage.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.mockk)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    systemProperty("zuluwx.recordAssets", System.getProperty("zuluwx.recordAssets") ?: "false")
    systemProperty("zuluwx.rootDir", rootProject.projectDir.absolutePath)
}
