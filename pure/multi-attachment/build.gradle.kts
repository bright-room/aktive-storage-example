plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

dependencies {
    implementation(platform(libs.aktive.bom))
    implementation(libs.aktive.core)
    implementation(libs.aktive.fs)
    implementation(libs.aktive.exposed)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.io.core)
    runtimeOnly(libs.h2)
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass = "net.brightroom.aktivestorage.example.multiattachment.MainKt"
}
