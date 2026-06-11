package com.safetyalert.app.data.repository

import android.content.Context
import android.util.Log
import com.safetyalert.app.data.Incident
import com.safetyalert.app.data.model.FireInformation
import com.safetyalert.app.utils.Constants
import com.safetyalert.app.utils.DistanceCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 외부 API에서 사건 정보를 가져와 Incident로 변환
 * 여러 API를 통합하여 DB에 저장하기 전 처리
 */
@Singleton
class ExternalApiIncidentRepository @Inject constructor(
    private val fireInformationRepository: FireInformationRepository,
    private val incidentRepository: IncidentRepository
) {
    companion object {
        private const val TAG = "ExternalApiIncidentRepo"
    }
    
    /**
     * 외부 API에서 최근 사건 정보를 가져와서 Incident 리스트로 변환
     * 
     * @param context Context (Geocoding용)
     * @param userLatitude 사용자 위도 (필터링용)
     * @param userLongitude 사용자 경도 (필터링용)
     * @param radiusKm 반경 (km)
     * @return Incident 리스트
     */
    suspend fun fetchRecentIncidentsFromExternalApis(
        context: Context,
        userLatitude: Double? = null,
        userLongitude: Double? = null,
        radiusKm: Double = 5.0
    ): List<Incident> = withContext(Dispatchers.IO) {
        val incidents = mutableListOf<Incident>()
        
        try {
            // 1. 화재 정보 API에서 데이터 가져오기 (좌표 포함)
            fetchFireIncidents(context, userLatitude, userLongitude, radiusKm)?.let {
                incidents.addAll(it)
            }
            
            // 2. 향후 다른 API 추가 가능 (교통사고, 범죄, 자연재해 등)
            // fetchTrafficIncidents(...)
            // fetchCrimeIncidents(...)
            // fetchDisasterIncidents(...)
            
            Log.d(TAG, "외부 API에서 ${incidents.size}개 사건 조회 완료")
        } catch (e: Exception) {
            Log.e(TAG, "외부 API 사건 조회 실패", e)
        }
        
        incidents
    }
    
    /**
     * 화재 정보를 Incident로 변환
     */
    private suspend fun fetchFireIncidents(
        context: Context,
        userLatitude: Double?,
        userLongitude: Double?,
        radiusKm: Double
    ): List<Incident>? {
        return try {
            // 화재 정보 조회 (좌표 포함)
            val fireInfoList = fireInformationRepository.getTodayFireInformationWithCoordinates(context)
                .getOrNull() ?: return null
            
            fireInfoList
                .filter { it.latitude != null && it.longitude != null }
                .filter { fireInfo ->
                    // 반경 필터링
                    if (userLatitude != null && userLongitude != null) {
                        val distance = DistanceCalculator.calculateDistance(
                            userLatitude, userLongitude,
                            fireInfo.latitude!!, fireInfo.longitude!!
                        )
                        distance <= radiusKm
                    } else {
                        true // 위치 정보가 없으면 모든 항목 포함
                    }
                }
                .mapNotNull { fireInfo ->
                    // FireInformation을 Incident로 변환
                    Incident(
                        id = "fire_${fireInfo.frstCetrNm}_${fireInfo.ocrnYmd}_${System.currentTimeMillis()}",
                        title = "🔥 ${fireInfo.frstCetrNm} 화재 발생",
                        description = buildString {
                            append("화재접수: ${fireInfo.getFireReceiptCount()}건\n")
                            append("진행중: ${fireInfo.getFireProgressCount()}건\n")
                            append("종료: ${fireInfo.getSituationEndCount()}건\n")
                            append("자체진화: ${fireInfo.getSelfExtinguishCount()}건")
                        },
                        type = Incident.TYPE_FIRE,
                        latitude = fireInfo.latitude ?: return@mapNotNull null,
                        longitude = fireInfo.longitude ?: return@mapNotNull null,
                        address = "${fireInfo.sidoHqFrstCetrNm} ${fireInfo.frstCetrNm}",
                        locationName = fireInfo.frstCetrNm,
                        timestamp = System.currentTimeMillis(),
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                        reportedBy = null,
                        source = "fire_api", // 외부 API에서 가져온 데이터임을 표시
                        distance = if (userLatitude != null && userLongitude != null) {
                            DistanceCalculator.calculateDistance(
                                userLatitude, userLongitude,
                                fireInfo.latitude!!, fireInfo.longitude!!
                            )
                        } else null,
                        isBookmarked = false,
                        isOffline = false,
                        lastUpdated = System.currentTimeMillis()
                    )
                }
        } catch (e: Exception) {
            Log.e(TAG, "화재 사건 변환 실패", e)
            null
        }
    }
    
    /**
     * 외부 API에서 가져온 Incident를 DB에 저장 (중복 방지)
     * 중복 체크: 같은 source, 같은 위치(100m 이내), 같은 날짜의 사건이 있으면 스킵
     * 
     * @param incidents 저장할 사건 리스트
     * @return 실제로 저장된 사건 수
     */
    suspend fun saveIncidentsIfNotExists(incidents: List<Incident>): Int {
        return try {
            val oneHourAgo = System.currentTimeMillis() - (60 * 60 * 1000)
            
            // Firestore에서 최근 1시간 내 같은 source의 사건 조회
            val existingIncidents = try {
                incidentRepository.getIncidentsStream(
                    type = Constants.TYPE_ALL,
                    dateFilter = Constants.FILTER_DAY,
                    userLatitude = null,
                    userLongitude = null,
                    radiusKm = 1000.0 // 넓은 범위로 조회
                ).first()
                    .filter { 
                        it.timestamp >= oneHourAgo && 
                        it.source.startsWith("fire_api") &&
                        it.latitude != 0.0 && 
                        it.longitude != 0.0
                    }
            } catch (e: Exception) {
                Log.w(TAG, "기존 사건 조회 실패, 모두 저장 시도", e)
                emptyList()
            }
            
            var savedCount = 0
            incidents.forEach { incident ->
                // 중복 체크: 위치와 시간을 고려한 정확한 중복 판단
                val isDuplicate = isDuplicateIncident(incident, existingIncidents)
                
                if (!isDuplicate) {
                    try {
                        val result = incidentRepository.reportIncident(incident)
                        if (result.isSuccess) {
                            savedCount++
                            Log.d(TAG, "신규 사건 저장: ${incident.title} (${incident.address})")
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "사건 저장 실패: ${incident.id}", e)
                    }
                } else {
                    Log.d(TAG, "중복 사건 스킵: ${incident.title} (${incident.address})")
                }
            }
            
            if (savedCount > 0) {
                Log.d(TAG, "$savedCount 개 신규 사건 저장 완료")
            }
            
            savedCount
        } catch (e: Exception) {
            Log.e(TAG, "사건 저장 실패", e)
            0
        }
    }
    
    /**
     * 중복 사건인지 확인
     * - 같은 source
     * - 같은 위치 (100m 이내)
     * - 같은 날짜 (날짜 문자열 기준)
     */
    private fun isDuplicateIncident(
        newIncident: Incident,
        existingIncidents: List<Incident>
    ): Boolean {
        // 1. 같은 source 체크
        val sameSourceIncidents = existingIncidents.filter { 
            it.source == newIncident.source 
        }
        
        if (sameSourceIncidents.isEmpty()) return false
        
        // 2. 위치 기반 중복 체크 (100m 이내)
        val duplicateDistanceThresholdKm = 0.1 // 100m
        
        val isNearby = sameSourceIncidents.any { existing ->
            val distance = DistanceCalculator.calculateDistance(
                existing.latitude,
                existing.longitude,
                newIncident.latitude,
                newIncident.longitude
            )
            distance <= duplicateDistanceThresholdKm
        }
        
        if (!isNearby) return false
        
        // 3. 같은 날짜인지 체크 (타임스탬프를 날짜로 변환)
        val newDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            .format(java.util.Date(newIncident.timestamp))
        
        val sameDateIncidents = sameSourceIncidents.filter { existing ->
            val existingDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                .format(java.util.Date(existing.timestamp))
            existingDate == newDate
        }
        
        // 같은 날짜, 같은 위치(100m 이내), 같은 source면 중복으로 판단
        return sameDateIncidents.isNotEmpty()
    }
}

