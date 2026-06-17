plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

dependencies {
    implementation(platform(libs.aktive.bom))
    implementation(libs.aktive.core)
    implementation(libs.aktive.s3)
    implementation(libs.aktive.exposed)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.aws.s3)
    runtimeOnly(libs.postgresql)
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass = "net.brightroom.aktivestorage.example.s3postgres.MainKt"
}
