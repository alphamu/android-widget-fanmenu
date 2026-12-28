plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

description = "A menu whose buttons open like a fan."

android {
    namespace = "com.alimuzaffar.lib.widgets.fanmenu"
}

dependencies {
    // api: FanMenuButtons extends AppCompatTextView, so apps need it on their classpath.
    api(libs.androidx.appcompat)
    implementation(libs.androidx.customview)
}
