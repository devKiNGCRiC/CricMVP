plugins {
    alias(libs.plugins.android.application)
    // KSP = Kotlin Symbol Processing. It reads annotations like @Entity and @Dao
    // at compile time and generates Room's database code (faster than the older kapt).
    alias(libs.plugins.ksp)
    // Room's Gradle plugin: exports the database schema as JSON so future app
    // versions can migrate users' data safely instead of wiping it.
    alias(libs.plugins.room)
    // Safe Args: generates type-safe classes for passing arguments between screens.
    alias(libs.plugins.navigation.safeargs)
}

import java.util.Properties

/*
 * RELEASE SIGNING. Play Store builds must be signed with your private upload key. The key's
 * passwords must never be in Git, so they live in keystore.properties (git-ignored, see
 * keystore.properties.example). If the file is missing - on GitHub Actions or on someone else's
 * clone - the release build is simply left unsigned instead of failing, so everyone can still build.
 *
 * KOTLIN NOTE - `apply { }` runs the block on the new object and returns that object, so the
 * Properties are created and loaded in one expression. `use { }` closes the stream afterwards
 * (Java's try-with-resources).
 */
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

android {
    namespace = "com.devking.cricmvp"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.devking.cricmvp"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (keystorePropsFile.exists()) signingConfig = signingConfigs.getByName("release")
            // R8 shrinks and obfuscates the release build (smaller download, harder to copy).
            optimization {
                // Whole-app optimisation. The template's experimental `packageScope` (optimise only
                // androidx / kotlin packages) made a release build that crashed on launch with an
                // IllegalAccessError, so it is not used.
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        // ViewBinding generates a class per XML layout (activity_main.xml -> ActivityMainBinding)
        // with a typed field for every view that has an id. No more findViewById or casts.
        viewBinding = true
        // BuildConfig: a generated class holding VERSION_NAME / VERSION_CODE, shown on the About screen.
        buildConfig = true
    }
}

room {
    // Room writes one JSON file per database version here. These files are committed to Git.
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.viewpager2)

    // Jetpack Navigation
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)

    // Kotlin coroutines (suspend functions, Flow). Pinned so app and test versions match.
    implementation(libs.kotlinx.coroutines.android)

    // Jetpack Lifecycle (ViewModel, lifecycleScope / repeatOnLifecycle)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // SavedStateHandle: lets a ViewModel read its navigation arguments (matchId) and survive process death
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)

    // Room (SQLite). "ksp" means: run this as a code generator at compile time, don't ship it.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Local unit tests (run on your computer's JVM, fast)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    // Instrumented tests (run on an emulator/device)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
