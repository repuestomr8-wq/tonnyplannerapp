package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [TaskOrHabitEntity::class], version = 3, exportSchema = false)
abstract class TonnyDatabase : RoomDatabase() {
    abstract fun taskOrHabitDao(): TaskOrHabitDao

    companion object {
        @Volatile
        private var INSTANCE: TonnyDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE planner_items ADD COLUMN iconKey TEXT")
            }
        }

        fun getInstance(context: Context): TonnyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TonnyDatabase::class.java,
                    "tonny_planner_db"
                )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
