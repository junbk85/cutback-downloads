plugins {
    id("com.android.library")
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}
android {
    namespace = "studio.cutback.ui"
    compileSdk = 36
    androidResources { noCompress += listOf("mp4") }
    defaultConfig { minSdk = 24 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_11; targetCompatibility = JavaVersion.VERSION_11 }
    buildFeatures { compose = true }
    testOptions { unitTests.isReturnDefaultValues = true }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) } }
dependencies {
    api(platform(libs.androidx.compose.bom))
    api("androidx.compose.ui:ui")
    api("androidx.compose.foundation:foundation")
    implementation(libs.androidx.activity.compose)
    implementation(libs.coroutines.android)
    // The app that uses this library brings the player: Media3 in the demo, Nuvio's Media3 build in the full app.
    compileOnly(libs.media3.exoplayer)
    testImplementation("junit:junit:4.13.2")
}
