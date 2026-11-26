// Top-level build file. Plugins are declared here (not applied) so every module shares one version.
plugins {
    alias(libs.plugins.android.application) apply false
    // AGP 9 ships built-in Kotlin support; declaring KGP here pins the Kotlin version it uses.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
}
