import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.kotlinx.coroutines.swing)
}

compose.desktop {
    application {
        mainClass = "com.matteogelsomini.biosecurityguide.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb, TargetFormat.Rpm)
            packageName = "BiosecurityGuide"
            packageVersion = providers.gradleProperty("app.version").get()
            description = "Offline Australian biosecurity and customs reference"
            vendor = "MatteoGelsomini"
            copyright = "Copyright 2026 MatteoGelsomini"
            licenseFile.set(rootProject.file("LICENSE.txt"))
            modules("java.desktop", "java.logging", "jdk.unsupported")
            linux {
                packageName = "biosecurity-guide"
                iconFile.set(rootProject.file("packaging/linux/icon.png"))
                menuGroup = "Education"
                appCategory = "Education"
            }
            windows {
                iconFile.set(rootProject.file("packaging/windows/icon.ico"))
                // Stable across all releases: newer installers upgrade this application.
                upgradeUuid = "a0fc714e-98d7-49ea-b0d5-bef6d53f214c"
                perUserInstall = true
                dirChooser = true
                menuGroup = "Biosecurity Guide"
                shortcut = true
            }
        }
    }
}
