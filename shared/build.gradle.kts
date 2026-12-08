plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(21)

    android {
        namespace = "com.matteogelsomini.biosecurityguide.shared"
        compileSdk {
            version = release(libs.versions.androidCompileSdk.get().toInt()) {
                minorApiLevel = libs.versions.androidCompileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.androidMinSdk.get().toInt()
        androidResources { enable = true }
    }

    jvm("desktop")

    compilerOptions {
        optIn.addAll(
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.ui.ExperimentalComposeUiApi",
            "org.jetbrains.compose.resources.ExperimentalResourceApi",
        )
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.compose.material3)
            implementation(libs.compose.resources)
            implementation(libs.compose.backhandler)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        named("desktopTest").dependencies {
            implementation(libs.compose.ui)
            implementation(libs.compose.foundation)
        }
    }
}

val compileContent = tasks.register<CompileContentTask>("compileContent") {
    group = "build"
    description = "Validates content/ and compiles it into the bundle shipped with the app."
    contentDir.set(rootProject.layout.projectDirectory.dir("content"))
    appVersion.set(providers.gradleProperty("app.version"))
    releaseCommit.set(providers.gradleProperty("release.commit").orElse("development"))
    snapshotDate.set(providers.gradleProperty("content.snapshotDate"))
    codeLicence.set(rootProject.layout.projectDirectory.file("LICENSE.txt"))
    contentLicence.set(rootProject.layout.projectDirectory.file("content/LICENSE.txt"))
    thirdPartyNotices.set(rootProject.layout.projectDirectory.file("THIRD_PARTY_NOTICES.txt"))
    strictLinks.set(providers.gradleProperty("content.strictLinks").map { it.toBoolean() }.orElse(true))
    outputDir.set(layout.buildDirectory.dir("generated/content/composeResources"))
}

compose.resources {
    publicResClass = false
    packageOfResClass = "com.matteogelsomini.biosecurityguide.resources"
    customDirectory(
        sourceSetName = "commonMain",
        directoryProvider = compileContent.flatMap { it.outputDir },
    )
}

tasks.withType<Test>().configureEach {
    // Keep test runs away from the real user settings and give screenshots a home.
    environment("XDG_DATA_HOME", layout.buildDirectory.dir("test-data").get().asFile.path)
    systemProperty("screenshots.dir", layout.buildDirectory.dir("screenshots").get().asFile.path)
    systemProperty("java.awt.headless", "true")
    systemProperty("user.home", layout.buildDirectory.dir("test-home").get().asFile.path)
}
