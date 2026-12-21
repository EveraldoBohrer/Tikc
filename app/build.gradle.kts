plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.everaldo.tikcontrol"
    compileSdk = 35
    defaultConfig { applicationId = "com.everaldo.tikcontrol.direct"; minSdk = 29; targetSdk = 35; versionCode = 33; versionName = "0.33" }
    flavorDimensions += "edition"
    productFlavors {
        create("full") { dimension = "edition"; manifestPlaceholders["appLabel"] = "Scroll Auto Direct"; buildConfigField("boolean","DEMO","false") }
        create("demo") { dimension = "edition"; applicationIdSuffix = ".demo"; manifestPlaceholders["appLabel"] = "Scroll Auto Direct Demo"; buildConfigField("boolean","DEMO","true") }
    }
    buildFeatures { buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.media:media:1.7.0")
    implementation("androidx.car.app:app:1.4.0")
}

// Rebuild Scroll Auto 0.15

// Retry build 0.27
