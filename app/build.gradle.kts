plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.android")
 id("org.jetbrains.kotlin.plugin.compose")
}
android {
 namespace = "com.efg.studio"
 compileSdk = 35
 ndkVersion = "27.2.12479018"
 defaultConfig {
  applicationId = "com.efg.studio.lab"
  minSdk = 26
  targetSdk = 35
  externalNativeBuild { cmake { arguments += listOf("-DANDROID_STL=c++_shared","-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON") } }
  versionCode = 121
  versionName = "0.5.106-dev"
 }
 buildFeatures { compose = true; prefab = true }
 externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.22.1" } }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies {
 implementation("com.google.oboe:oboe:1.9.3")
 implementation(platform("androidx.compose:compose-bom:2024.12.01"))
 implementation("androidx.activity:activity-compose:1.9.3")
 implementation("androidx.core:core:1.15.0")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.foundation:foundation")
 implementation("androidx.compose.animation:animation")
 implementation("androidx.compose.ui:ui")
 testImplementation("junit:junit:4.13.2")
 testImplementation("org.json:json:20240303")
}

// Host tests load the exact native DSP implementation, not a Kotlin substitute.
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
 systemProperty("java.library.path", rootProject.file("build/native-host").absolutePath)
}
