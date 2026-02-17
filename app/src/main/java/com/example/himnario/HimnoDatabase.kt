package com.example.himnario

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Himno::class], version = 2, exportSchema = false) // Version updated to 2
abstract class HimnoDatabase : RoomDatabase() {

    abstract fun himnoDao(): HimnoDao

    companion object {
        @Volatile
        private var INSTANCE: HimnoDatabase? = null

        fun getDatabase(context: Context): HimnoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    HimnoDatabase::class.java,
                    "himno_database"
                )
                .fallbackToDestructiveMigration() // Added destructive migration
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
