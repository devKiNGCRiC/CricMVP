package com.devking.cricmvp.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.devking.cricmvp.data.db.entities.BallEntity
import com.devking.cricmvp.data.db.entities.InningsEventEntity
import com.devking.cricmvp.data.db.entities.MatchEntity
import com.devking.cricmvp.data.db.entities.PlayerEntity

/**
 * The Room database: lists every table (entity) and the schema VERSION.
 *
 * exportSchema = true writes app/schemas/.../1.json at build time. That file is committed to Git.
 * When a future update changes a table, we bump `version` to 2 and write a Migration. Room uses
 * the JSON files to check it, so users keep their match history instead of losing it.
 *
 * Room generates the real implementation (AppDatabase_Impl) from this abstract class.
 * The app creates ONE instance, in AppContainer.
 */
@Database(
    entities = [MatchEntity::class, PlayerEntity::class, BallEntity::class, InningsEventEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun matchDao(): MatchDao

    companion object {
        const val NAME = "cricmvp.db"
        // KOTLIN NOTE - `const val`: a compile-time constant (Java: public static final String).
    }
}
