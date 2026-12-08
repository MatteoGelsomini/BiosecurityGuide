plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
}

providers.environmentVariable("BIOSECURITY_BUILD_ROOT").orNull?.let { output ->
    layout.buildDirectory.set(file("$output/buildSrc"))
}
