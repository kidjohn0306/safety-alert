package com.safetyalert.app.notification

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.safetyalert.app.data.Incident
import com.safetyalert.app.data.local.AppDatabase
import com.safetyalert.app.data.repository.ExternalApiIncidentRepository
import com.safetyalert.app.data.repository.IncidentRepository
import com.safetyalert.app.data.repository.LocationRepository
import com.safetyalert.app.data.repository.NotificationSettingsRepository
import com.safetyalert.app.utils.DistanceCalculator
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

/**
 * 개선된 알림 Worker
 * - 사용자 설정 반경 사용
 * - 중복 알림 방지 (NotificationHistory)
 * - 외부 API 데이터 수집 및 저장
 */
@HiltWorker
class EnhancedIncidentNotificationWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val incidentRepository: IncidentRepository,
    private val locationRepository: LocationRepository,
    private val appNotificationManager: AppNotificationManager,
    private val notificationSettingsRepository: NotificationSettingsRepository,
    private val externalApiIncidentRepository: ExternalApiIncidentRepository
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "EnhancedNotificationWorker"
        private const val MAX_RETRY_ATTEMPTS = 3 // 최대 재시도 횟수
        private const val RETRY_DELAY_MINUTES = 15L // 재시도 간격 (분)
    }
    
    /**
     * 재시도 횟수를 추적하기 위한 키
     */
    private val retryCountKey = "retry_count"

    override suspend fun doWork(): Result {
        val currentRetryCount = inputData.getInt(retryCountKey, 0)
        
        return try {
            // 알림이 비활성화되어 있으면 종료
            if (!notificationSettingsRepository.isNotificationEnabled) {
                Log.d(TAG, "알림이 비활성화되어 있음")
                return Result.success()
            }

            // 사용자 위치 가져오기
            val userLocation = locationRepository.getCurrentLocation()
            if (userLocation == null) {
                Log.w(TAG, "사용자 위치를 가져올 수 없음")
                return Result.success()
            }

            // 사용자 설정 반경 가져오기
            val notificationRadiusKm = notificationSettingsRepository.notificationRadiusKm

            // 1. 외부 API에서 최신 사건 정보 가져오기 및 DB 저장
            fetchAndSaveExternalApiIncidents(applicationContext, userLocation.latitude, userLocation.longitude, notificationRadiusKm)

            // 2. DB에서 반경 내 사건 조회
            val incidents = incidentRepository
                .getIncidentsStream(
                    type = com.safetyalert.app.utils.Constants.TYPE_ALL,
                    dateFilter = com.safetyalert.app.utils.Constants.FILTER_DAY,
                    userLatitude = userLocation.latitude,
                    userLongitude = userLocation.longitude,
                    radiusKm = notificationRadiusKm
                )
                .first()

            // 3. 반경 내 사건 필터링
            val nearbyIncidents = incidents.filter { incident ->
                val distance = DistanceCalculator.calculateDistance(
                    userLocation.latitude,
                    userLocation.longitude,
                    incident.latitude,
                    incident.longitude
                )
                distance <= notificationRadiusKm
            }

            Log.d(TAG, "반경 ${notificationRadiusKm}km 내 ${nearbyIncidents.size}개 사건 발견")

            // 4. 중복 알림 방지: NotificationHistory 확인
            val database = AppDatabase.getDatabase(applicationContext)
            val notificationHistoryDao = database.notificationHistoryDao()

            // 최근 24시간 내 알림 기록 조회
            val oneDayAgo = System.currentTimeMillis() - (24 * 60 * 60 * 1000)
            val notifiedIncidentIds = notificationHistoryDao.getNotifiedIncidentIdsSince(oneDayAgo)

            val newIncidents = nearbyIncidents.filter { incident ->
                !notifiedIncidentIds.contains(incident.id)
            }

            Log.d(TAG, "신규 사건: ${newIncidents.size}개 (전체 ${nearbyIncidents.size}개 중)")

            // 5. 알림 발송 및 기록 저장
            if (newIncidents.isNotEmpty()) {
                // 여러 사건이 있으면 그룹 알림으로 표시, 하나면 개별 알림
                if (newIncidents.size > 1) {
                    // 그룹 알림 표시
                    appNotificationManager.showGroupedIncidentNotification(newIncidents)
                    Log.d(TAG, "그룹 알림 발송: ${newIncidents.size}건의 사건")
                } else {
                    // 단일 알림 표시
                    appNotificationManager.showIncidentNotification(newIncidents.first())
                    Log.d(TAG, "개별 알림 발송: ${newIncidents.first().title}")
                }
                
                // 알림 기록 저장 (모든 사건에 대해)
                newIncidents.forEach { incident ->
                    try {
                        val distance = DistanceCalculator.calculateDistance(
                            userLocation.latitude,
                            userLocation.longitude,
                            incident.latitude,
                            incident.longitude
                        )
                        
                        val history = com.safetyalert.app.data.local.NotificationHistory(
                            incidentId = incident.id,
                            notifiedAt = System.currentTimeMillis(),
                            distance = distance,
                            userLatitude = userLocation.latitude,
                            userLongitude = userLocation.longitude
                        )
                        
                        notificationHistoryDao.insertNotificationHistory(history)
                    } catch (e: Exception) {
                        Log.e(TAG, "알림 기록 저장 실패: ${incident.id}", e)
                    }
                }
            }

            // 6. 오래된 알림 기록 정리 (7일 이상 지난 기록 삭제)
            val sevenDaysAgo = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000)
            notificationHistoryDao.deleteOldHistory(sevenDaysAgo)

            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "알림 Worker 실행 실패 (재시도 횟수: $currentRetryCount)", e)
            
            // 재시도 정책: 최대 3회까지 재시도
            if (currentRetryCount < MAX_RETRY_ATTEMPTS) {
                Log.d(TAG, "재시도 예정: ${currentRetryCount + 1}/${MAX_RETRY_ATTEMPTS}")
                
                // WorkManager의 재시도 백오프 정책 사용
                // Result.retry()는 WorkManager가 자동으로 재시도하되,
                // 여기서는 재시도 횟수를 전달하기 위해 새로운 작업을 스케줄
                val retryData = androidx.work.workDataOf(
                    retryCountKey to (currentRetryCount + 1)
                )
                
                // 재시도 작업 스케줄 (15분 후)
                val retryWorkRequest = androidx.work.OneTimeWorkRequestBuilder<EnhancedIncidentNotificationWorker>()
                    .setInputData(retryData)
                    .setInitialDelay(RETRY_DELAY_MINUTES, java.util.concurrent.TimeUnit.MINUTES)
                    .setConstraints(
                        androidx.work.Constraints.Builder()
                            .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                            .build()
                    )
                    .build()
                
                androidx.work.WorkManager.getInstance(applicationContext)
                    .enqueue(retryWorkRequest)
                
                // 현재 작업은 실패로 처리 (재시도는 새 작업으로 진행)
                return Result.failure()
            } else {
                // 최대 재시도 횟수 초과
                Log.e(TAG, "최대 재시도 횟수 초과 (${MAX_RETRY_ATTEMPTS}회). 작업 중단: ${e.message}")
                
                // 영구적 오류 판단
                val isPermanentFailure = when {
                    e.message?.contains("permission", ignoreCase = true) == true -> true
                    e.message?.contains("location", ignoreCase = true) == true && 
                    e.message?.contains("null", ignoreCase = true) == true -> true
                    else -> false
                }
                
                return if (isPermanentFailure) {
                    // 영구 실패: 권한 없음, 위치 없음 등
                    Result.failure()
                } else {
                    // 일시적 오류지만 재시도 횟수 초과 - 다음 주기까지 대기
                    Log.d(TAG, "일시적 오류로 판단. 다음 주기에 재시도")
                    Result.success() // 성공으로 처리하여 다음 주기에 다시 시도
                }
            }
        }
    }

    /**
     * 외부 API에서 사건 정보를 가져와서 DB에 저장
     */
    private suspend fun fetchAndSaveExternalApiIncidents(
        context: Context,
        userLatitude: Double,
        userLongitude: Double,
        radiusKm: Double
    ) {
        try {
            // 외부 API에서 사건 정보 가져오기
            val incidents = externalApiIncidentRepository.fetchRecentIncidentsFromExternalApis(
                context = context,
                userLatitude = userLatitude,
                userLongitude = userLongitude,
                radiusKm = radiusKm
            )

            if (incidents.isNotEmpty()) {
                // 중복 방지하여 DB에 저장
                val savedCount = externalApiIncidentRepository.saveIncidentsIfNotExists(incidents)
                Log.d(TAG, "외부 API 사건 ${savedCount}개 저장 완료")
            }
        } catch (e: Exception) {
            Log.w(TAG, "외부 API 사건 조회/저장 실패", e)
            // 실패해도 기존 DB 데이터로 알림 발송 가능하므로 계속 진행
        }
    }
}

