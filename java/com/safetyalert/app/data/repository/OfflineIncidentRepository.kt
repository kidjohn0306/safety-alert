package com.safetyalert.app.data.repository

import com.safetyalert.app.data.Incident
import com.safetyalert.app.data.local.AppDatabase
import com.safetyalert.app.data.local.IncidentDao
import com.safetyalert.app.utils.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OfflineIncidentRepository @Inject constructor(
    private val database: AppDatabase
) {
    private val incidentDao: IncidentDao = database.incidentDao()

    /**
     * 오프라인 사건 데이터 스트림
     */
    fun getOfflineIncidentsStream(
        type: String = Constants.TYPE_ALL,
        dateFilter: String = Constants.FILTER_MONTH
    ): Flow<List<Incident>> = flow {
        try {
            val timeRange = getTimeRange(dateFilter)
            val incidents = if (type == Constants.TYPE_ALL) {
                incidentDao.getIncidentsByTimeRange(timeRange.first, timeRange.second)
            } else {
                incidentDao.getIncidentsByTypeAndTimeRange(type, timeRange.first, timeRange.second)
            }
            incidents.collect { incidentList ->
                emit(incidentList)
            }
        } catch (e: Exception) {
            emit(emptyList())
        }
    }

    /**
     * 사건 저장 (오프라인)
     */
    suspend fun saveIncident(incident: Incident): Result<String> {
        return try {
            incidentDao.insertIncident(incident)
            Result.success(incident.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 여러 사건 일괄 저장
     */
    suspend fun saveIncidents(incidents: List<Incident>): Result<Unit> {
        return try {
            incidentDao.insertIncidents(incidents)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 북마크 토글
     */
    suspend fun toggleBookmark(incidentId: String, isBookmarked: Boolean): Result<Boolean> {
        return try {
            incidentDao.updateBookmarkStatus(incidentId, isBookmarked)
            Result.success(isBookmarked)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 북마크 상태 업데이트
     */
    suspend fun updateBookmarkStatus(incidentId: String, isBookmarked: Boolean): Result<Boolean> {
        return try {
            incidentDao.updateBookmarkStatus(incidentId, isBookmarked)
            Result.success(isBookmarked)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 북마크된 사건들 가져오기
     */
    fun getBookmarkedIncidents(): Flow<List<Incident>> {
        return incidentDao.getBookmarkedIncidents()
    }

    /**
     * 오프라인에서 생성된 사건들 가져오기 (동기화용)
     */
    suspend fun getOfflineCreatedIncidents(): List<Incident> {
        return try {
            incidentDao.getOfflineCreatedIncidents()
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * 모든 사건들 가져오기 (동기화용)
     */
    suspend fun getAllIncidentsOnce(): List<Incident> {
        return try {
            // Flow를 collect하여 List로 변환
            var incidents = emptyList<Incident>()
            incidentDao.getAllIncidents().collect { incidentList ->
                incidents = incidentList
            }
            incidents
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * 오래된 사건들 정리 (30일 이상)
     */
    suspend fun cleanupOldIncidents(): Result<Unit> {
        return try {
            val cutoffTime = System.currentTimeMillis() - (30 * 24 * 60 * 60 * 1000L)
            incidentDao.deleteOldIncidents(cutoffTime)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 특정 사건 삭제
     */
    suspend fun deleteIncident(incident: Incident): Result<Unit> {
        return try {
            incidentDao.deleteIncident(incident)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 모든 오프라인 데이터 삭제
     */
    suspend fun clearAllData(): Result<Unit> {
        return try {
            incidentDao.deleteAllIncidents()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun getTimeRange(dateFilter: String): Pair<Long, Long> {
        val now = System.currentTimeMillis()
        val timeRange = when (dateFilter) {
            Constants.FILTER_DAY -> 24 * 60 * 60 * 1000L
            Constants.FILTER_WEEK -> 7 * 24 * 60 * 60 * 1000L
            Constants.FILTER_MONTH -> 30 * 24 * 60 * 60 * 1000L
            Constants.FILTER_YEAR -> 365 * 24 * 60 * 60 * 1000L
            else -> 30 * 24 * 60 * 60 * 1000L
        }
        return Pair(now - timeRange, now)
    }
}
