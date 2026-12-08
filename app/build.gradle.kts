plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.AntiSplitN.vip"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.AntiSplitN.vip"
        minSdk = 24
        targetSdk = 35
        versionCode = 234
        versionName = "2.3.4"
        ndk { abiFilters += listOf("arm64-v8a") }
    }
    signingConfigs {
        create("distribution") {
            storeFile = file(System.getenv("RELEASE_KEYSTORE") ?: "${System.getProperty("user.home")}/.antisplit/release.p12")
            storePassword = System.getenv("RELEASE_PASSWORD")
            keyAlias = "release"
            keyPassword = storePassword
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("distribution")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures { compose = true }
    packaging { dex { useLegacyPackaging = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.android.tools.build:apksig:8.7.3")
    implementation(project(":arsc"))
}
