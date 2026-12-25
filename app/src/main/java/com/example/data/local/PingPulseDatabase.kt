package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SpeedTestResultEntity::class, ServerTargetEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PingPulseDatabase : RoomDatabase() {
    abstract fun dao(): PingPulseDao

    companion object {
        @Volatile
        private var INSTANCE: PingPulseDatabase? = null

        fun getInstance(context: Context): PingPulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PingPulseDatabase::class.java,
                    "pingpulse.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
