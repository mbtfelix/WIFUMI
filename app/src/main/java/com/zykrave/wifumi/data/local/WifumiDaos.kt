package com.zykrave.wifumi.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SpeedTestDao {
    @Query("SELECT * FROM speed_tests ORDER BY timestampMs DESC")
    fun observeAll(): Flow<List<SpeedTestEntity>>

    @Query("SELECT * FROM speed_tests ORDER BY timestampMs DESC LIMIT 1")
    fun observeLatest(): Flow<SpeedTestEntity?>

    @Query("SELECT * FROM speed_tests WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SpeedTestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SpeedTestEntity): Long

    @Query("DELETE FROM speed_tests WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM speed_tests")
    suspend fun deleteAll()
}

@Dao
interface WifiScanDao {
    @Query("SELECT * FROM wifi_scan_snapshots ORDER BY timestampMs DESC LIMIT 20")
    fun observeRecent(): Flow<List<WifiScanSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WifiScanSnapshotEntity): Long

    @Query("DELETE FROM wifi_scan_snapshots")
    suspend fun deleteAll()
}

@Dao
interface SecurityEventDao {
    @Query("SELECT * FROM security_events ORDER BY timestampMs DESC LIMIT 100")
    fun observeRecent(): Flow<List<SecurityEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SecurityEventEntity): Long

    @Query("DELETE FROM security_events")
    suspend fun deleteAll()
}

@Dao
interface TrustedDeviceDao {
    @Query("SELECT * FROM trusted_devices ORDER BY lastSeenMs DESC")
    fun observeAll(): Flow<List<TrustedDeviceEntity>>

    @Query("SELECT * FROM trusted_devices")
    suspend fun getAllNow(): List<TrustedDeviceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TrustedDeviceEntity)

    @Query("DELETE FROM trusted_devices WHERE deviceKey = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM trusted_devices")
    suspend fun deleteAll()
}
