import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Keys and signing passwords stay in local.properties, which git ignores.
val local = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "app.bandrelay"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.bandrelay"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
    // Without store.file the release build is unsigned.
    signingConfigs {
        local.getProperty("store.file")?.let { path ->
            create("release") {
                storeFile = rootProject.file(path)
                storePassword = local.getProperty("store.password")
                keyAlias = local.getProperty("key.alias")
                keyPassword = local.getProperty("key.password")
            }
        }
    }
    buildTypes {
        debug {
            buildConfigField("String", "LTA_KEY", "\"${local.getProperty("lta.key", "")}\"")
        }
        release {
            // A key in a published APK can be extracted, so the store build has none.
            buildConfigField("String", "LTA_KEY", "\"\"")
            signingConfig = signingConfigs.findByName("release")
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
