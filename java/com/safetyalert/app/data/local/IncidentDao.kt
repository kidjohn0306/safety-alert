package com.safetyalert.app.data.local

import androidx.room.*
import com.safetyalert.app.data.Incident
import kotlinx.coroutines.flow.Flow

@Dao
interface IncidentDao {
    
    @Query("SELECT * FROM incidents ORDER BY timestamp DESC")
    fun getAllIncidents(): Flow<List<Incident>>

    @Query("SELECT * FROM incidents WHERE type = :type ORDER BY timestamp DESC")
    fun getIncidentsByType(type: String): Flow<List<Incident>>

    @Query("SELECT * FROM incidents WHERE timestamp >= :startTime AND timestamp <= :endTime ORDER BY timestamp DESC")
    fun getIncidentsByTimeRange(startTime: Long, endTime: Long): Flow<List<Incident>>

    @Query("SELECT * FROM incidents WHERE type = :type AND timestamp >= :startTime AND timestamp <= :endTime ORDER BY timestamp DESC")
    fun getIncidentsByTypeAndTimeRange(
        type: String, 
        startTime: Long, 
        endTime: Long
    ): Flow<List<Incident>>

    @Query("SELECT * FROM incidents WHERE id = :incidentId")
    suspend fun getIncidentById(incidentId: String): Incident?

    @Query("SELECT * FROM incidents WHERE isBookmarked = 1 ORDER BY timestamp DESC")
    fun getBookmarkedIncidents(): Flow<List<Incident>>

    @Query("SELECT * FROM incidents WHERE isOffline = 1 ORDER BY timestamp DESC")
    suspend fun getOfflineCreatedIncidents(): List<Incident>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncident(incident: Incident)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncidents(incidents: List<Incident>)

    @Update
    suspend fun updateIncident(incident: Incident)

    @Query("UPDATE incidents SET isBookmarked = :isBookmarked WHERE id = :incidentId")
    suspend fun updateBookmarkStatus(incidentId: String, isBookmarked: Boolean)

    @Delete
    suspend fun deleteIncident(incident: Incident)

    @Query("DELETE FROM incidents WHERE id = :incidentId")
    suspend fun deleteIncidentById(incidentId: String)

    @Query("DELETE FROM incidents")
    suspend fun deleteAllIncidents()

    @Query("DELETE FROM incidents WHERE timestamp < :cutoffTime")
    suspend fun deleteOldIncidents(cutoffTime: Long)
    
    /**
     * 지역별 사건 집계 (주소 기준)
     */
    @Query("""
        SELECT address, COUNT(*) as count 
        FROM incidents 
        WHERE address != '' 
        GROUP BY address 
        ORDER BY count DESC 
        LIMIT :limit
    """)
    suspend fun getIncidentsByRegion(limit: Int = 20): List<RegionIncidentCount>
    
    /**
     * 범죄 유형별 사건 집계
     */
    @Query("""
        SELECT type, COUNT(*) as count 
        FROM incidents 
        GROUP BY type 
        ORDER BY count DESC
    """)
    suspend fun getIncidentsByType(): List<TypeIncidentCount>
    
    /**
     * 기간별 사건 집계 (일별)
     */
    @Query("""
        SELECT date(timestamp/1000, 'unixepoch') as date, COUNT(*) as count 
        FROM incidents 
        WHERE timestamp >= :startTime AND timestamp <= :endTime
        GROUP BY date 
        ORDER BY date ASC
    """)
    suspend fun getIncidentsByDateRange(startTime: Long, endTime: Long): List<DateIncidentCount>
}

/**
 * 지역별 사건 수 결과
 */
data class RegionIncidentCount(
    val address: String,
    val count: Int
)

/**
 * 유형별 사건 수 결과
 */
data class TypeIncidentCount(
    val type: String,
    val count: Int
)

/**
 * 날짜별 사건 수 결과
 */
data class DateIncidentCount(
    val date: String,
    val count: Int
)
