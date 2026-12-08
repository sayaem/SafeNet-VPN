package com.example.data.local.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ServerDao {
    @Query("SELECT * FROM vpn_servers ORDER BY score DESC")
    fun getAllServers(): Flow<List<ServerEntity>>

    @Query("SELECT * FROM vpn_servers ORDER BY score DESC")
    suspend fun getAllServersOnce(): List<ServerEntity>

    @Query("SELECT * FROM vpn_servers WHERE ip = :ip LIMIT 1")
    suspend fun getServerByIp(ip: String): ServerEntity?

    @Query("SELECT * FROM vpn_servers WHERE isFast = 1 ORDER BY score DESC")
    fun getFastServers(): Flow<List<ServerEntity>>

    @Query("SELECT * FROM vpn_servers WHERE isFavorite = 1 ORDER BY score DESC")
    fun getFavoriteServers(): Flow<List<ServerEntity>>

    @Query("SELECT * FROM vpn_servers WHERE lastConnectedAt > 0 ORDER BY lastConnectedAt DESC LIMIT 20")
    fun getRecentServers(): Flow<List<ServerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(servers: List<ServerEntity>)

    @Query("DELETE FROM vpn_servers WHERE isFavorite = 0 AND lastConnectedAt = 0")
    suspend fun clearNonPinnedServers()

    @Query("UPDATE vpn_servers SET isFavorite = :isFavorite WHERE ip = :ip")
    suspend fun setFavorite(ip: String, isFavorite: Boolean)

    @Query("UPDATE vpn_servers SET lastConnectedAt = :timestamp WHERE ip = :ip")
    suspend fun updateLastConnected(ip: String, timestamp: Long)

    @Query("UPDATE vpn_servers SET measuredSpeedBps = :measuredSpeedBps, hasNoDataFlag = :hasNoDataFlag WHERE ip = :ip")
    suspend fun updateServerPerformance(ip: String, measuredSpeedBps: Long, hasNoDataFlag: Boolean)

    @Query("DELETE FROM vpn_servers")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceServersPreservingUserFlags(fresh: List<ServerEntity>) {
        val existing = getAllServersOnce().associateBy { it.ip }
        val merged = fresh.map { server ->
            val old = existing[server.ip]
            if (old != null) {
                server.copy(
                    isFavorite = old.isFavorite,
                    lastConnectedAt = old.lastConnectedAt,
                    measuredSpeedBps = old.measuredSpeedBps,
                    hasNoDataFlag = old.hasNoDataFlag
                )
            } else {
                server
            }
        }
        clearAll()
        insertAll(merged)
    }
}

@Dao
interface SessionHistoryDao {
    @Query("SELECT * FROM session_history ORDER BY startedAtMillis DESC")
    fun getAllSessions(): Flow<List<SessionHistoryEntity>>

    @Query("SELECT COALESCE(SUM(blockedAdsCount), 0) FROM session_history")
    fun getTotalBlockedAds(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SessionHistoryEntity)

    @Query("DELETE FROM session_history")
    suspend fun clearSessions()
}

@Dao
interface SpeedTestDao {
    @Query("SELECT * FROM speed_tests ORDER BY timestampMillis DESC LIMIT 30")
    fun getAllSpeedTests(): Flow<List<SpeedTestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpeedTest(result: SpeedTestEntity)

    @Query("DELETE FROM speed_tests")
    suspend fun clearSpeedTests()
}

@Database(
    entities = [
        ServerEntity::class,
        SessionHistoryEntity::class,
        SpeedTestEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class SafeNetDatabase : RoomDatabase() {
    abstract fun serverDao(): ServerDao
    abstract fun sessionHistoryDao(): SessionHistoryDao
    abstract fun speedTestDao(): SpeedTestDao
}
