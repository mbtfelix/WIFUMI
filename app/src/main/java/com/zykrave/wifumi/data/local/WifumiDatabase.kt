package com.zykrave.wifumi.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SpeedTestEntity::class,
        WifiScanSnapshotEntity::class,
        SecurityEventEntity::class,
        TrustedDeviceEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class WifumiDatabase : RoomDatabase() {
    abstract fun speedTestDao(): SpeedTestDao
    abstract fun wifiScanDao(): WifiScanDao
    abstract fun securityEventDao(): SecurityEventDao
    abstract fun trustedDeviceDao(): TrustedDeviceDao

    companion object {
        const val DB_NAME = "wifumi_local.db"

        fun create(context: Context): WifumiDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                WifumiDatabase::class.java,
                DB_NAME
            ).build()
        }
    }
}
