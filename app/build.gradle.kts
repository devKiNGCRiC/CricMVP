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

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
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
