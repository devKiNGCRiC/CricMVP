package com.devking.cricmvp

import android.content.Context

/**
 * Manual dependency injection container.
 *
 * "Dependency injection" just means: objects receive the things they need (a database,
 * a repository) from outside instead of creating them themselves. That makes them easy
 * to test, because a test can hand in a fake.
 *
 * Big apps use a library (Hilt) for this. For an app this size a single class is
 * clearer: it creates the database and repository ONCE, and every ViewModel gets them from here.
 * Task 5 adds the Room database and MatchRepository to this class.
 *
 * KOTLIN NOTE - primary constructor:
 * `class AppContainer(context: Context)` declares the constructor right in the class header.
 * Java equivalent:
 *     public final class AppContainer {
 *         public AppContainer(Context context) { ... }
 *     }
 */
class AppContainer(context: Context) {

    /*
     * We keep the APPLICATION context, never an Activity, because this container lives
     * as long as the app. Holding an Activity here would leak it after rotation.
     */
    val appContext: Context = context.applicationContext
}
