plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.alimuzaffar.sample.fanmenu"
    compileSdk = property("compileSdk").toString().toInt()

    defaultConfig {
        applicationId = "com.alimuzaffar.sample.fanmenu"
        minSdk = property("minSdk").toString().toInt()
        targetSdk = 36
        versionCode = 2
        versionName = property("VERSION_NAME").toString()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation(project(":fanmenu"))
    implementation(project(":fanmenu-compose"))
    implementation(libs.androidx.activity.compose)

    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
