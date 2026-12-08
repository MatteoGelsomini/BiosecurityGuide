plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val appVersion = providers.gradleProperty("app.version").get()
val appVersionCode = providers.gradleProperty("app.versionCode").get().toInt()
val releaseKeystore = providers.environmentVariable("BIOSECURITY_KEYSTORE")

android {
    namespace = "com.matteogelsomini.biosecurityguide.android"
    buildFeatures { resValues = true }
    compileSdk {
        version = release(libs.versions.androidCompileSdk.get().toInt()) {
            minorApiLevel = libs.versions.androidCompileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.matteogelsomini.biosecurityguide"
        minSdk = libs.versions.androidMinSdk.get().toInt()
        targetSdk = libs.versions.androidTargetSdk.get().toInt()
        versionCode = appVersionCode
        versionName = appVersion
    }

    signingConfigs {
        if (releaseKeystore.isPresent) {
            create("production") {
                storeFile = file(releaseKeystore.get())
                storePassword = providers.environmentVariable("BIOSECURITY_STORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("BIOSECURITY_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("BIOSECURITY_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            resValue("string", "app_name", "Biosecurity Guide (Debug)")
        }
        release {
            isMinifyEnabled = false
            if (releaseKeystore.isPresent) signingConfig = signingConfigs.getByName("production")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
}
