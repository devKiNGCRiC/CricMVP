// Top-level build file. It only *declares* plugins (apply false) so every module
// uses the same versions from gradle/libs.versions.toml. The app module applies them.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.navigation.safeargs) apply false
}
