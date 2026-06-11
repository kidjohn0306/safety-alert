package com.safetyalert.app.data.local

import androidx.room.*
import com.safetyalert.app.data.CrimeStatistic
import kotlinx.coroutines.flow.Flow

@Dao
interface CrimeStatisticDao {
    
    @Query("SELECT * FROM crime_statistics ORDER BY year DESC, regionName ASC")
    fun getAllStatistics(): Flow<List<CrimeStatistic>>
    
    @Query("SELECT * FROM crime_statistics WHERE regionName = :regionName ORDER BY year DESC, crimeType ASC")
    fun getStatisticsByRegion(regionName: String): Flow<List<CrimeStatistic>>
    
    @Query("SELECT * FROM crime_statistics WHERE crimeType = :crimeType ORDER BY count DESC")
    fun getStatisticsByCrimeType(crimeType: String): Flow<List<CrimeStatistic>>
    
    @Query("SELECT * FROM crime_statistics WHERE year = :year ORDER BY count DESC")
    fun getStatisticsByYear(year: Int): Flow<List<CrimeStatistic>>
    
    @Query("SELECT * FROM crime_statistics WHERE regionName = :regionName AND year = :year")
    fun getStatisticsByRegionAndYear(regionName: String, year: Int): Flow<List<CrimeStatistic>>
    
    /**
     * 지역별 총 범죄 건수 집계 (그룹화)
     */
    @Query("""
        SELECT regionName, SUM(count) as totalCount 
        FROM crime_statistics 
        WHERE year = :year 
        GROUP BY regionName 
        ORDER BY totalCount DESC
    """)
    suspend fun getTotalCountsByRegion(year: Int): List<RegionTotalCount>
    
    /**
     * 범죄 유형별 총 건수 집계
     */
    @Query("""
        SELECT crimeType, SUM(count) as totalCount 
        FROM crime_statistics 
        WHERE year = :year 
        GROUP BY crimeType 
        ORDER BY totalCount DESC
    """)
    suspend fun getTotalCountsByCrimeType(year: Int): List<CrimeTypeTotalCount>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStatistic(statistic: CrimeStatistic)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStatistics(statistics: List<CrimeStatistic>)
    
    @Query("DELETE FROM crime_statistics WHERE year = :year")
    suspend fun deleteStatisticsByYear(year: Int)
    
    @Query("DELETE FROM crime_statistics")
    suspend fun deleteAllStatistics()
}

/**
 * 지역별 총 건수 결과
 */
data class RegionTotalCount(
    val regionName: String,
    val totalCount: Long
)

/**
 * 범죄 유형별 총 건수 결과
 */
data class CrimeTypeTotalCount(
    val crimeType: String,
    val totalCount: Long
)

