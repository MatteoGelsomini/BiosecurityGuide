plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
}

// Isolate generated output when several workspace users build the same checkout.
allprojects {
    providers.environmentVariable("BIOSECURITY_BUILD_ROOT").orNull?.let { output ->
        layout.buildDirectory.set(file("$output/${project.name}"))
    }
}
