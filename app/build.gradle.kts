plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val envServer = System.getenv("XTREAM_SERVER")?.takeIf { it.isNotBlank() } ?: "http://superxlatino.com:8880"
val envUser = System.getenv("XTREAM_USER") ?: ""
val envPass = System.getenv("XTREAM_PASS") ?: ""
val envTmdbCode = System.getenv("TMDB_CODE")?.trim() ?: ""

android {
    namespace = "com.fortv.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.fortv.player"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.6.0"

        buildConfigField("String", "DEFAULT_SERVER", "\"$envServer\"")
        buildConfigField("String", "DEFAULT_USER", "\"$envUser\"")
        buildConfigField("String", "DEFAULT_PASS", "\"$envPass\"")
        buildConfigField("String", "TMDB_API_KEY", "\"$envTmdbCode\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")

    val media3Version = "1.5.0"
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-exoplayer-hls:$media3Version")
    implementation("androidx.media3:media3-exoplayer-dash:$media3Version")
    implementation("androidx.media3:media3-datasource-okhttp:$media3Version")
    implementation("androidx.media3:media3-ui:$media3Version")
    implementation("org.jellyfin.media3:media3-ffmpeg-decoder:1.5.0+1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
}
