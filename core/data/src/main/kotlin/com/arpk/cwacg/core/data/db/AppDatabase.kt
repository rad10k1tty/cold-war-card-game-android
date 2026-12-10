package com.arpk.cwacg.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [MatchEntity::class, ActionEntity::class, MatchSummaryEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun matchDao(): MatchDao

    companion object {
        const val NAME = "coldwar.db"
    }
}
