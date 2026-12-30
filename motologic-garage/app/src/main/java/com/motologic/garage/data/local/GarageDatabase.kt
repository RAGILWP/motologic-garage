package com.motologic.garage.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        VehicleEntity::class,
        ComponentEntity::class,
        ServiceRecordEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class GarageDatabase : RoomDatabase() {

    abstract fun garageDao(): GarageDao

    companion object {
        private const val DATABASE_NAME = "motologic_garage.db"

        /**
         * Migrasi non-destruktif v1 -> v2: menambahkan kolom detail Work Order
         * (`complaint`, `mechanic_notes`, `mechanic_name`) pada `cached_service_records`.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_service_records ADD COLUMN complaint TEXT")
                db.execSQL("ALTER TABLE cached_service_records ADD COLUMN mechanic_notes TEXT")
                db.execSQL("ALTER TABLE cached_service_records ADD COLUMN mechanic_name TEXT")
            }
        }

        @Volatile
        private var instance: GarageDatabase? = null

        fun getInstance(context: Context): GarageDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GarageDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
