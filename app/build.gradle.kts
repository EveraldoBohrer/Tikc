plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.everaldo.tikcontrol"
    compileSdk = 35
    defaultConfig { applicationId = "com.everaldo.tikcontrol"; minSdk = 29; targetSdk = 35; versionCode = 18; versionName = "0.18" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.media:media:1.7.0")
}

// Rebuild Scroll Auto 0.15
