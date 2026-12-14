plugins {
    alias(libs.plugins.kotlin.jvm)
}

// Deliberately a plain JVM module: everything here is arithmetic and rules, so it is unit tested
// in milliseconds without an emulator, a phone or ARCore.
// Target Java 17 bytecode like the Android modules, but compile with whatever JDK runs Gradle
// (17 or newer) instead of demanding an exact JDK 17 toolchain.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
}
