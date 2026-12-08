package com.devking.cricmvp

import android.content.Context
import androidx.room.Room
import com.devking.cricmvp.data.MatchRepository
import com.devking.cricmvp.data.MatchStore
import com.devking.cricmvp.data.db.AppDatabase

/**
 * Manual dependency injection container.
 *
 * "Dependency injection" just means: objects receive the things they need (a database,
 * a repository) from outside instead of creating them themselves. That makes them easy
 * to test, because a test can hand in a fake.
 *
 * Big apps use a library (Hilt) for this. For an app this size a single class is
 * clearer: it creates the database and repository ONCE, and every ViewModel gets them from here.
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

    /*
     * KOTLIN NOTE - `by lazy { }`: the block runs the FIRST time the property is read, and
     * the result is reused after that. So the database file is only opened when a screen
     * actually needs it, which keeps app start-up fast. It's thread-safe by default.
     * Java: a getter with `if (database == null) database = ...` plus synchronization.
     */
    val database: AppDatabase by lazy {
        Room.databaseBuilder(appContext, AppDatabase::class.java, AppDatabase.NAME).build()
    }

    /** ViewModels depend on the MatchStore interface, not on Room. */
    val matchStore: MatchStore by lazy { MatchRepository(database.matchDao()) }
}
