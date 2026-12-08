package com.devking.cricmvp

import android.app.Application

/**
 * The Application class. Android creates exactly one instance of it when the app process
 * starts, before any Activity. It's registered in AndroidManifest.xml (android:name=".CricMvpApp").
 *
 * We use it to own the AppContainer, so the database is created once per process.
 *
 * KOTLIN NOTE - `lateinit var`:
 * Normally a non-null Kotlin property must get a value immediately. `lateinit` says
 * "I'll assign it later, before anyone reads it" (here: in onCreate). Reading it before
 * that throws a clear UninitializedPropertyAccessException instead of a vague NullPointerException.
 * Java has no direct equivalent; you'd just leave the field null.
 *
 * `private set` means other classes can READ `container` but only this class can assign it.
 */
class CricMvpApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // `this` is the Application, which is a Context.
        container = AppContainer(this)
    }
}
