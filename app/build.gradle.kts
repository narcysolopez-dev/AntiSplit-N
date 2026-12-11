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
        versionCode = 245
        versionName = "2.3.9"
        ndk { abiFilters += "arm64-v8a" }
    }
    signingConfigs {
        create("release") {
            storeFile = System.getenv("KEYSTORE_PATH")?.let { file(it) }
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/mergeSigner/assets"))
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

// This distributable key signs merged APKs. The application release has its own key.
val mergeKey = layout.buildDirectory.file("generated/mergeSigner/assets/antisplit.p12")
val generateMergeSigner by tasks.registering(Exec::class) {
    outputs.file(mergeKey)
    val output = mergeKey.get().asFile
    doFirst {
        output.parentFile.mkdirs()
        output.delete()
    }
    executable = "${System.getProperty("java.home")}/bin/keytool"
    args("-J-Dkeystore.pkcs12.legacy", "-genkeypair", "-noprompt", "-storetype", "PKCS12",
        "-keystore", output.absolutePath, "-alias", "antisplit", "-storepass", "antisplit",
        "-keypass", "antisplit", "-keyalg", "RSA", "-keysize", "2048", "-sigalg", "SHA256withRSA",
        "-validity", "10000", "-dname", "CN=AntiSplit N APK Merger")
}
tasks.named("preBuild") { dependsOn(generateMergeSigner) }
