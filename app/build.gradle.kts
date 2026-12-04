plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.everaldo.tikcontrol"
    compileSdk = 35
    defaultConfig { applicationId = "com.everaldo.tikcontrol"; minSdk = 29; targetSdk = 35; versionCode = 6; versionName = "0.6" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
}
