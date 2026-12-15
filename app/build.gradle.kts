import java.util.Base64
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Release signing inputs. The release workflow provides these from GitHub
// Actions secrets; local release builds can set the same variables in the
// shell. The legacy RELEASE_STORE_* variables remain supported for a keystore
// file that already exists on disk. No signing material is committed.
val androidKeystoreBase64 = providers.environmentVariable("ANDROID_KEYSTORE_BASE64").orNull
val androidKeystorePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull
val androidKeyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull
val androidKeyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull
val legacyStoreFile = providers.environmentVariable("RELEASE_STORE_FILE").orNull
val legacyStorePassword = providers.environmentVariable("RELEASE_STORE_PASSWORD").orNull
val legacyKeyAlias = providers.environmentVariable("RELEASE_KEY_ALIAS").orNull
val legacyKeyPassword = providers.environmentVariable("RELEASE_KEY_PASSWORD").orNull
val useBase64Keystore = !androidKeystoreBase64.isNullOrBlank()
val useLegacyKeystore = !useBase64Keystore && !legacyStoreFile.isNullOrBlank()

// Versioning has one source of truth at the repository root. The main-branch
// release workflow reads the same file, so local builds, CI and GitHub
// Releases cannot disagree about the version.
val versionProperties = Properties()
rootProject.file("version.properties").inputStream().use(versionProperties::load)
val appVersionName = versionProperties.getProperty("VERSION_NAME")?.trim()
    ?: error("version.properties is missing VERSION_NAME")
val appVersionCode = versionProperties.getProperty("VERSION_CODE")?.trim()?.toIntOrNull()
    ?: error("version.properties is missing a numeric VERSION_CODE")
require(appVersionName.matches(Regex("^[0-9]+\\.[0-9]+\\.[0-9]+(-[0-9A-Za-z.-]+)?$"))) {
    "VERSION_NAME must be a semver such as 2.1.0 or 2.1.0-rc.1"
}
require(appVersionCode > 0) { "VERSION_CODE must be positive" }

android {
    namespace = "com.tuxy.airo"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.tuxy.airo"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        buildConfigField(
            "String",
            "DEFAULT_API_BASE_URL",
            "\"https://airoapi.tuxy.stream/\"",
        )
        buildConfigField(
            "String",
            "USER_AGENT",
            "\"Airo/$appVersionName (FOSS; +https://github.com/tuxy/airo-next)\"",
        )


    }

    signingConfigs {
        create("release") {
            if (useBase64Keystore) {
                // Materialize the secret keystore inside the ignored build
                // directory. The configuration cache must be disabled for this
                // path so the file is recreated after `clean` (the release
                // workflow and docs/RELEASING.md pass --no-configuration-cache).
                val keystoreFile = rootProject.layout.buildDirectory
                    .file("signing/airo-release.keystore")
                    .get()
                    .asFile
                keystoreFile.parentFile.mkdirs()
                val keystoreBytes = try {
                    // Tolerate wrapped base64 but reject other garbage.
                    Base64.getDecoder().decode(
                        androidKeystoreBase64!!.filterNot { it.isWhitespace() },
                    )
                } catch (error: IllegalArgumentException) {
                    throw GradleException(
                        "ANDROID_KEYSTORE_BASE64 is not valid base64: ${error.message}",
                        error,
                    )
                }
                keystoreFile.writeBytes(keystoreBytes)
                // The decoded keystore is a secret; make it owner-only.
                keystoreFile.setReadable(false, false)
                keystoreFile.setReadable(true, true)
                keystoreFile.setWritable(false, false)
                keystoreFile.setWritable(true, true)
                storeFile = keystoreFile
                storePassword = androidKeystorePassword
                keyAlias = androidKeyAlias
                keyPassword = androidKeyPassword
            } else if (useLegacyKeystore) {
                storeFile = rootProject.file(requireNotNull(legacyStoreFile))
                storePassword = legacyStorePassword
                keyAlias = legacyKeyAlias
                keyPassword = legacyKeyPassword
            }
        }
    }

    // Without this flag a local release build falls back to the debug key.
    // The release workflow passes the flag so an unsigned/partially configured
    // build fails instead of publishing a debug-signed artifact.
    val requireReleaseSigning = providers.gradleProperty("requireReleaseSigning")
        .map(String::toBoolean)
        .getOrElse(false)
    if (requireReleaseSigning) {
        val releaseSigning = signingConfigs.getByName("release")
        val missing = buildList {
            when {
                useBase64Keystore -> {
                    if (androidKeystorePassword.isNullOrBlank()) add("ANDROID_KEYSTORE_PASSWORD")
                    if (androidKeyAlias.isNullOrBlank()) add("ANDROID_KEY_ALIAS")
                    if (androidKeyPassword.isNullOrBlank()) add("ANDROID_KEY_PASSWORD")
                }
                useLegacyKeystore -> {
                    if (legacyStorePassword.isNullOrBlank()) add("RELEASE_STORE_PASSWORD")
                    if (legacyKeyAlias.isNullOrBlank()) add("RELEASE_KEY_ALIAS")
                    if (legacyKeyPassword.isNullOrBlank()) add("RELEASE_KEY_PASSWORD")
                }
                else -> addAll(
                    listOf(
                        "ANDROID_KEYSTORE_BASE64",
                        "ANDROID_KEYSTORE_PASSWORD",
                        "ANDROID_KEY_ALIAS",
                        "ANDROID_KEY_PASSWORD",
                    ),
                )
            }
        }
        if (releaseSigning.storeFile == null || missing.isNotEmpty()) {
            val detail = if (missing.isEmpty()) "" else " Missing: ${missing.joinToString()}. "
            throw GradleException(
                "Release signing was required (-PrequireReleaseSigning=true) but is not " +
                    "fully configured.$detail See docs/RELEASING.md.",
            )
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.findByName("release")
                ?.takeIf { it.storeFile != null }
                ?: signingConfigs.getByName("debug")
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

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            it.jvmArgs("-XX:+EnableDynamicAgentLoading")
        }
    }

    ksp {
        arg("room.schemaLocation", "$projectDir/schemas")
        arg("room.generateKotlin", "true")
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
            )
        }
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
        )
    }
}

dependencies {
    implementation("androidx.browser:browser:1.8.0")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.foundation)
    implementation(libs.androidx.animation)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.adaptive)
    implementation(libs.androidx.adaptive.layout)
    implementation(libs.androidx.adaptive.navigation)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.maplibre.android.sdk)
    implementation(libs.zxing.android.embedded)
    implementation(libs.zxing.core)

    implementation(libs.moshi)
    implementation(libs.moshi.kotlin)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.androidx.espresso.core)

    debugImplementation(libs.androidx.ui.tooling)
}
