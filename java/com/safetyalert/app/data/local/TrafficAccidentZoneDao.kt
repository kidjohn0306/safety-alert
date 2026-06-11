package com.safetyalert.app.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * 교통사고 다발지역 정보 DAO
 */
@Dao
interface TrafficAccidentZoneDao {
    
    /**
     * 모든 다발지역 조회
     */
    @Query("SELECT * FROM traffic_accident_zones WHERE periodCode = :periodCode ORDER BY occrrncCnt DESC")
    suspend fun getAllZones(periodCode: String): List<TrafficAccidentZoneEntity>
    
    /**
     * 특정 기간 코드의 다발지역 개수
     */
    @Query("SELECT COUNT(*) FROM traffic_accident_zones WHERE periodCode = :periodCode")
    suspend fun getZoneCount(periodCode: String): Int
    
    /**
     * 캐시 만료된 데이터 삭제 (7일 이상 된 데이터)
     */
    @Query("DELETE FROM traffic_accident_zones WHERE cachedAt < :expiryTime")
    suspend fun deleteExpiredZones(expiryTime: Long = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000L))
    
    /**
     * 특정 기간 코드의 모든 데이터 삭제
     */
    @Query("DELETE FROM traffic_accident_zones WHERE periodCode = :periodCode")
    suspend fun deleteZonesByPeriod(periodCode: String)
    
    /**
     * 모든 데이터 삭제
     */
    @Query("DELETE FROM traffic_accident_zones")
    suspend fun deleteAllZones()
    
    /**
     * 다발지역 저장 (중복 시 교체)
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertZone(zone: TrafficAccidentZoneEntity)
    
    /**
     * 다발지역 목록 저장 (중복 시 교체)
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertZones(zones: List<TrafficAccidentZoneEntity>)
    
    /**
     * 특정 기간 코드의 캐시 시간 확인
     */
    @Query("SELECT MAX(cachedAt) FROM traffic_accident_zones WHERE periodCode = :periodCode")
    suspend fun getLatestCacheTime(periodCode: String): Long?
    
    /**
     * 캐시가 최신인지 확인 (24시간 이내)
     */
    @Query("SELECT COUNT(*) > 0 FROM traffic_accident_zones WHERE periodCode = :periodCode AND cachedAt > :minTime")
    suspend fun isCacheFresh(periodCode: String, minTime: Long = System.currentTimeMillis() - (24 * 60 * 60 * 1000L)): Boolean
}

