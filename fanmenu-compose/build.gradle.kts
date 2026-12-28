plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.maven.publish)
}

description = "A Compose menu whose buttons open like a fan."

android {
    namespace = "com.alimuzaffar.lib.widgets.fanmenu.compose"
}

dependencies {
    // api: Compose types show up in the signature of FanMenu.
    api(libs.compose.foundation)

    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
