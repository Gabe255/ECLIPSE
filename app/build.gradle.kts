plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.eclipse.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.eclipse.launcher"
        minSdk = 29
        targetSdk = 35
        // CI numbers each build so every nightly installs as an update over the last one.
        versionCode = 1200 + (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0)
        versionName = "12.0.0-alpha1"
        // ScreenScraper's developer login comes from the build machine (a GitHub secret), never from the code.
        // Empty when the secret isn't set: ScreenScraper then shows as unavailable in Settings.
        fun q(v: String?) = "\"" + (v ?: "").replace("\\", "").replace("\"", "") + "\""
        buildConfigField("String", "SS_DEVID", q(System.getenv("SCREENSCRAPER_DEVID")))
        buildConfigField("String", "SS_DEVPASSWORD", q(System.getenv("SCREENSCRAPER_DEVPASSWORD")))
    }

    signingConfigs {
        // Development key, committed on purpose so preview builds from any machine can update each other.
        // It is NOT a release key: real releases must be signed with a private key kept outside the repo.
        getByName("debug") {
            storeFile = file("eclipse-dev.keystore")
            storePassword = "eclipse-dev"
            keyAlias = "eclipse-dev"
            keyPassword = "eclipse-dev"
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".preview"   // installs next to the older ECLIPSE app, so its data is left alone
            versionNameSuffix = "-preview"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests { isIncludeAndroidResources = true } }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation.compose)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.documentfile)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.room.testing)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.rule)
}
