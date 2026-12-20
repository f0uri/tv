plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Release signing materials come from the environment only (GitHub Actions secrets).
// No fallback to the debug key: if they are missing the release APK stays unsigned
// and the workflow's "test -f app-release.apk" fails loudly.
val releaseStoreFile: String? = System.getenv("TV_KEYSTORE_PATH")
val releaseStorePassword: String? = System.getenv("TV_STORE_PASSWORD")
val releaseKeyAlias: String? = System.getenv("TV_KEY_ALIAS")
val releaseKeyPassword: String? = System.getenv("TV_KEY_PASSWORD")

android {
    namespace = "com.youssef.tv"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.youssef.tv"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        // The update check talks to the GitHub release API. The property exists so a
        // test build can point at a local endpoint when the machine has no network.
        val updateUrl = (project.findProperty("updateUrl") as String?)
            ?: "https://api.github.com/repos/f0uri/tv/releases/latest"
        buildConfigField("String", "UPDATE_URL", "\"$updateUrl\"")
        // A default playlist address, if one is ever baked in, comes from a repository
        // secret at build time and never from the source. Empty when it is absent.
        val playlistUrl = (System.getenv("PLAYLIST_URL") ?: "").trim()
        buildConfigField("String", "PLAYLIST_URL", "\"" + playlistUrl.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
        resourceConfigurations += listOf("ar", "en")
    }

    signingConfigs {
        create("release") {
            if (releaseStoreFile != null) {
                storeFile = file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            // -Ptv.skipMinify=true is for low-RAM machines that cannot run R8.
            // CI never passes it, so the shipped artifact is always minified.
            val skipMinify = providers.gradleProperty("tv.skipMinify").isPresent
            isMinifyEnabled = !skipMinify
            isShrinkResources = !skipMinify
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons.extended)

    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.coroutines.android)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.okhttp)
    implementation(libs.exoplayer)
    implementation(libs.media3ui)
    implementation(libs.exoplayer.hls)

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(libs.junit)

    debugImplementation(libs.compose.ui.tooling)
}
