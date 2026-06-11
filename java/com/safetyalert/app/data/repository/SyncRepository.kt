package com.safetyalert.app.data.repository

import com.safetyalert.app.data.Incident
import com.safetyalert.app.utils.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncRepository @Inject constructor(
    private val onlineRepository: IncidentRepository,
    private val offlineRepository: OfflineIncidentRepository,
    private val favoriteRepository: FavoriteRepository
) {

    /**
     * 온라인/오프라인 통합 사건 데이터 스트림
     */
    fun getIncidentsStream(
        type: String = Constants.TYPE_ALL,
        dateFilter: String = Constants.FILTER_MONTH,
        userLatitude: Double? = null,
        userLongitude: Double? = null,
        radiusKm: Double = Constants.DEFAULT_RADIUS_KM
    ): Flow<List<Incident>> = flow {
        try {
            // 온라인 데이터 우선 사용 (한 번만 emit하는 Flow이므로 first() 또는 collect() 사용)
            onlineRepository.getIncidentsStream(type, dateFilter, userLatitude, userLongitude, radiusKm)
                .collect { incidents ->
                    // 즐겨찾기 병합
                    val favoriteIds = try { 
                        favoriteRepository.getFavoriteIncidentIds() 
                    } catch (_: Exception) { 
                        emptyList() 
                    }
                    val merged = incidents.map { it.copy(isBookmarked = favoriteIds.contains(it.id)) }
                    
                    // 온라인 데이터를 로컬에 캐시 (비동기로 수행하여 블로킹 방지)
                    try {
                    offlineRepository.saveIncidents(merged)
                    } catch (e: Exception) {
                        // 캐시 실패는 무시 (비동기 처리)
                    }
                    
                    emit(merged)
                    return@collect // 한 번 emit하고 종료 (무한 루프 방지)
                }
        } catch (e: Exception) {
            // 오류 발생 시 오프라인 데이터로 폴백
            offlineRepository.getOfflineIncidentsStream(type, dateFilter)
                .collect { incidents ->
                    emit(incidents)
                    return@collect // 한 번 emit하고 종료
                }
        }
    }

    /**
     * 사건 제보 (온라인/오프라인 대응)
     */
    suspend fun reportIncident(incident: Incident): Result<String> {
        return try {
            val onlineResult = onlineRepository.reportIncident(incident)
            if (onlineResult.isSuccess) {
                offlineRepository.deleteIncident(incident) // 온라인 성공 시 오프라인에서 삭제
            }
            onlineResult
        } catch (e: Exception) {
            // 온라인 제보 실패 시 오프라인에 저장
            offlineRepository.saveIncident(incident.copy(isOffline = true))
            Result.failure(e)
        }
    }

    /**
     * 오프라인 데이터 동기화
     */
    suspend fun syncOfflineData(): Result<Unit> {
        return try {
            val offlineIncidents = offlineRepository.getAllIncidentsOnce()
            offlineIncidents.forEach { incident ->
                if (incident.isOffline) {
                    onlineRepository.reportIncident(incident)
                    offlineRepository.deleteIncident(incident)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 북마크 토글 (온라인/오프라인 대응)
     */
    suspend fun toggleBookmark(incidentId: String, userId: String): Result<Boolean> {
        return try {
            // FavoriteRepository 기반으로 토글 처리(일관성)
            val isFavorite = favoriteRepository.isFavorite(incidentId)
            if (isFavorite) {
                favoriteRepository.removeFavorite(incidentId)
                offlineRepository.updateBookmarkStatus(incidentId, false)
                Result.success(false)
            } else {
                favoriteRepository.addFavorite(incidentId)
                offlineRepository.updateBookmarkStatus(incidentId, true)
                Result.success(true)
            }
        } catch (e: Exception) {
            // 온라인 실패 시 오프라인에서만 토글
            offlineRepository.updateBookmarkStatus(incidentId, true)
            Result.failure(e)
        }
    }
}
