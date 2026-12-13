plugins {
    alias(libs.plugins.kotlin.jvm)
}

// Deliberately a plain JVM module: everything here is arithmetic and rules, so it is unit tested
// in milliseconds without an emulator, a phone or ARCore.
kotlin {
    jvmToolchain(17)
}

dependencies {
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
}
