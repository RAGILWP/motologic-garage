package com.motologic.garage.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        VehicleEntity::class,
        ComponentEntity::class,
        ServiceRecordEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class GarageDatabase : RoomDatabase() {

    abstract fun garageDao(): GarageDao

    companion object {
        private const val DATABASE_NAME = "motologic_garage.db"

        @Volatile
        private var instance: GarageDatabase? = null

        fun getInstance(context: Context): GarageDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GarageDatabase::class.java,
                    DATABASE_NAME,
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
