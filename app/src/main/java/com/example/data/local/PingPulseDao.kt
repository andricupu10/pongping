package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PingPulseDao {

    @Query("SELECT * FROM speed_test_results ORDER BY timestamp DESC")
    fun observeResults(): Flow<List<SpeedTestResultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResult(result: SpeedTestResultEntity): Long

    @Query("DELETE FROM speed_test_results WHERE id = :id")
    suspend fun deleteResultById(id: Long)

    @Query("DELETE FROM speed_test_results")
    suspend fun clearAllResults()

    @Query("SELECT * FROM server_targets ORDER BY isCustom ASC, id ASC")
    fun observeServers(): Flow<List<ServerTargetEntity>>

    @Query("SELECT COUNT(*) FROM server_targets")
    suspend fun getServerCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServers(servers: List<ServerTargetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServer(server: ServerTargetEntity): Long

    @Query("DELETE FROM server_targets WHERE id = :id AND isCustom = 1")
    suspend fun deleteCustomServer(id: Long)
}
