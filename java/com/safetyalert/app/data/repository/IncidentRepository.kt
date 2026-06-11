package com.safetyalert.app.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.safetyalert.app.data.Incident
import com.safetyalert.app.utils.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IncidentRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val INCIDENTS_COLLECTION = "incidents"
        private const val USERS_COLLECTION = "users"
    }

    /**
     * 실시간 사건 데이터 스트림
     */
    fun getIncidentsStream(
        type: String = Constants.TYPE_ALL,
        dateFilter: String = Constants.FILTER_MONTH,
        userLatitude: Double? = null,
        userLongitude: Double? = null,
        radiusKm: Double = Constants.DEFAULT_RADIUS_KM
    ): Flow<List<Incident>> = flow {
        try {
            // 날짜 필터
            val now = System.currentTimeMillis()
            val timeRange = when (dateFilter) {
                Constants.FILTER_DAY -> 24 * 60 * 60 * 1000L
                Constants.FILTER_WEEK -> 7 * 24 * 60 * 60 * 1000L
                Constants.FILTER_MONTH -> 30 * 24 * 60 * 60 * 1000L
                Constants.FILTER_YEAR -> 365 * 24 * 60 * 60 * 1000L
                else -> 30 * 24 * 60 * 60 * 1000L
            }
            
            // Firestore 인덱스 문제를 피하기 위해 timestamp만 필터링하고,
            // 타입 필터는 클라이언트 측에서 처리
            var query: Query = firestore.collection(INCIDENTS_COLLECTION)
                .whereGreaterThan("timestamp", now - timeRange)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(1000) // 최대 1000개만 가져오기 (성능 향상)
            
            val snapshot = query.get().await()
            
            val incidents = snapshot.documents.mapNotNull { document ->
                try {
                    val data = document.data ?: return@mapNotNull null
                    // Firestore 필드명과 코드 필드명이 다르므로 수동 매핑
                    val timestamp = (data["timestamp"] as? Number)?.toLong() 
                        ?: (data["timestamp"] as? com.google.firebase.Timestamp)?.toDate()?.time 
                        ?: System.currentTimeMillis()
                    val createdAt = (data["createdAt"] as? Number)?.toLong()
                        ?: (data["createdAt"] as? com.google.firebase.Timestamp)?.toDate()?.time
                        ?: timestamp
                    val updatedAt = (data["updatedAt"] as? Number)?.toLong()
                        ?: (data["updatedAt"] as? com.google.firebase.Timestamp)?.toDate()?.time
                        ?: timestamp
                    val lastUpdated = (data["lastUpdated"] as? Number)?.toLong()
                        ?: updatedAt
                    
                    Incident(
                        id = document.id,
                        title = data["title"] as? String ?: "",
                        description = data["description"] as? String ?: "",
                        type = data["type"] as? String ?: "",
                        latitude = (data["latitude"] as? Number)?.toDouble() ?: 0.0,
                        longitude = (data["longitude"] as? Number)?.toDouble() ?: 0.0,
                        address = data["address"] as? String ?: "",
                        locationName = data["locationName"] as? String ?: "",
                        timestamp = timestamp,
                        createdAt = createdAt,
                        updatedAt = updatedAt,
                        reportedBy = data["reportedBy"] as? String,
                        source = data["source"] as? String ?: "user_report",
                        distance = (data["distance"] as? Number)?.toDouble(),
                        isBookmarked = (data["bookmarked"] as? Boolean) ?: false, // DB는 "bookmarked"
                        isOffline = (data["offline"] as? Boolean) ?: false, // DB는 "offline"
                        lastUpdated = lastUpdated
                    )
                } catch (e: Exception) {
                    android.util.Log.e("IncidentRepository", "Error parsing incident ${document.id}: ${e.message}", e)
                    null
                }
            }
            
            // 타입 필터링 (클라이언트 측에서 처리)
            val typeFilteredIncidents = if (type != Constants.TYPE_ALL) {
                incidents.filter { it.type == type }
            } else {
                incidents
            }
            
            // 위치 기반 필터링
            val filteredIncidents = if (userLatitude != null && userLongitude != null) {
                typeFilteredIncidents.filter { incident ->
                    calculateDistance(
                        userLatitude, userLongitude,
                        incident.latitude, incident.longitude
                    ) <= radiusKm
                }
            } else {
                typeFilteredIncidents
            }
            
            emit(filteredIncidents)
        } catch (e: CancellationException) {
            // Coroutine 취소는 정상적인 동작 (무한 루프 방지 등)
            // 에러 로그 출력하지 않고 그냥 재throw하여 정상적인 취소 처리
            throw e
        } catch (e: Exception) {
            // 실제 에러 발생 시에만 로그 출력 후 빈 리스트 반환
            android.util.Log.e("IncidentRepository", "Error fetching incidents: ${e.message}", e)
            emit(emptyList())
        }
    }

    /**
     * 사건 제보
     */
    suspend fun reportIncident(incident: Incident): Result<String> {
        return try {
            val docRef = firestore.collection(INCIDENTS_COLLECTION).add(incident).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 사건 북마크 토글
     */
    suspend fun toggleBookmark(incidentId: String, userId: String): Result<Boolean> {
        return try {
            val userRef = firestore.collection(USERS_COLLECTION).document(userId)
            val userDoc = userRef.get().await()
            
            val bookmarks = userDoc.get("bookmarks") as? List<String> ?: emptyList()
            val newBookmarks = if (bookmarks.contains(incidentId)) {
                bookmarks - incidentId
            } else {
                bookmarks + incidentId
            }
            
            userRef.update("bookmarks", newBookmarks).await()
            Result.success(!bookmarks.contains(incidentId))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 사용자 북마크 목록 가져오기
     */
    suspend fun getUserBookmarks(userId: String): Result<List<Incident>> {
        return try {
            val userDoc = firestore.collection(USERS_COLLECTION).document(userId).get().await()
            val bookmarks = userDoc.get("bookmarks") as? List<String> ?: emptyList()
            
            if (bookmarks.isEmpty()) {
                return Result.success(emptyList())
            }
            
            val incidents = firestore.collection(INCIDENTS_COLLECTION)
                .whereIn("id", bookmarks)
                .get()
                .await()
                .documents
                .mapNotNull { document ->
                    try {
                        val data = document.data ?: return@mapNotNull null
                        // Firestore 필드명과 코드 필드명이 다르므로 수동 매핑
                        val timestamp = (data["timestamp"] as? Number)?.toLong() 
                            ?: (data["timestamp"] as? com.google.firebase.Timestamp)?.toDate()?.time 
                            ?: System.currentTimeMillis()
                        val createdAt = (data["createdAt"] as? Number)?.toLong()
                            ?: (data["createdAt"] as? com.google.firebase.Timestamp)?.toDate()?.time
                            ?: timestamp
                        val updatedAt = (data["updatedAt"] as? Number)?.toLong()
                            ?: (data["updatedAt"] as? com.google.firebase.Timestamp)?.toDate()?.time
                            ?: timestamp
                        val lastUpdated = (data["lastUpdated"] as? Number)?.toLong()
                            ?: updatedAt
                        
                        Incident(
                            id = document.id,
                            title = data["title"] as? String ?: "",
                            description = data["description"] as? String ?: "",
                            type = data["type"] as? String ?: "",
                            latitude = (data["latitude"] as? Number)?.toDouble() ?: 0.0,
                            longitude = (data["longitude"] as? Number)?.toDouble() ?: 0.0,
                            address = data["address"] as? String ?: "",
                            locationName = data["locationName"] as? String ?: "",
                            timestamp = timestamp,
                            createdAt = createdAt,
                            updatedAt = updatedAt,
                            reportedBy = data["reportedBy"] as? String,
                            source = data["source"] as? String ?: "user_report",
                            distance = (data["distance"] as? Number)?.toDouble(),
                            isBookmarked = (data["bookmarked"] as? Boolean) ?: false,
                            isOffline = (data["offline"] as? Boolean) ?: false,
                            lastUpdated = lastUpdated
                        )
                    } catch (e: Exception) {
                        android.util.Log.e("IncidentRepository", "Error parsing bookmark incident ${document.id}: ${e.message}", e)
                        null
                    }
                }
            
            Result.success(incidents)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }


    /**
     * 총 사건 개수 조회
     */
    suspend fun getTotalIncidentCount(): Result<Int> {
        return try {
            val snapshot = firestore.collection(INCIDENTS_COLLECTION).get().await()
            Result.success(snapshot.size())
        } catch (e: Exception) {
            android.util.Log.e("IncidentRepository", "Error getting total count: ${e.message}", e)
            Result.failure(e)
        }
    }
    
    /**
     * 오늘 발생한 사건 개수 조회
     */
    suspend fun getTodayIncidentCount(): Result<Int> {
        return try {
            val todayStart = com.safetyalert.app.utils.SafetyScoreCalculator.getTodayStartTime()
            val todayEnd = com.safetyalert.app.utils.SafetyScoreCalculator.getTodayEndTime()
            
            val snapshot = firestore.collection(INCIDENTS_COLLECTION)
                .whereGreaterThanOrEqualTo("timestamp", todayStart)
                .whereLessThanOrEqualTo("timestamp", todayEnd)
                .get()
                .await()
            
            Result.success(snapshot.size())
        } catch (e: Exception) {
            android.util.Log.e("IncidentRepository", "Error getting today count: ${e.message}", e)
            Result.failure(e)
        }
    }
    
    /**
     * 오늘 발생한 사건 목록 조회
     */
    suspend fun getTodayIncidents(): Result<List<Incident>> {
        return try {
            val todayStart = com.safetyalert.app.utils.SafetyScoreCalculator.getTodayStartTime()
            val todayEnd = com.safetyalert.app.utils.SafetyScoreCalculator.getTodayEndTime()
            
            val snapshot = firestore.collection(INCIDENTS_COLLECTION)
                .whereGreaterThanOrEqualTo("timestamp", todayStart)
                .whereLessThanOrEqualTo("timestamp", todayEnd)
                .limit(1000)
                .get()
                .await()
            
            val incidents = snapshot.documents.mapNotNull { document ->
                try {
                    val data = document.data ?: return@mapNotNull null
                    val timestamp = (data["timestamp"] as? Number)?.toLong() 
                        ?: (data["timestamp"] as? com.google.firebase.Timestamp)?.toDate()?.time 
                        ?: System.currentTimeMillis()
                    val createdAt = (data["createdAt"] as? Number)?.toLong()
                        ?: (data["createdAt"] as? com.google.firebase.Timestamp)?.toDate()?.time
                        ?: timestamp
                    val updatedAt = (data["updatedAt"] as? Number)?.toLong()
                        ?: (data["updatedAt"] as? com.google.firebase.Timestamp)?.toDate()?.time
                        ?: timestamp
                    val lastUpdated = (data["lastUpdated"] as? Number)?.toLong()
                        ?: updatedAt
                    
                    Incident(
                        id = document.id,
                        title = data["title"] as? String ?: "",
                        description = data["description"] as? String ?: "",
                        type = data["type"] as? String ?: "",
                        latitude = (data["latitude"] as? Number)?.toDouble() ?: 0.0,
                        longitude = (data["longitude"] as? Number)?.toDouble() ?: 0.0,
                        address = data["address"] as? String ?: "",
                        locationName = data["locationName"] as? String ?: "",
                        timestamp = timestamp,
                        createdAt = createdAt,
                        updatedAt = updatedAt,
                        reportedBy = data["reportedBy"] as? String,
                        source = data["source"] as? String ?: "user_report",
                        distance = (data["distance"] as? Number)?.toDouble(),
                        isBookmarked = (data["bookmarked"] as? Boolean) ?: false,
                        isOffline = (data["offline"] as? Boolean) ?: false,
                        lastUpdated = lastUpdated
                    )
                } catch (e: Exception) {
                    android.util.Log.e("IncidentRepository", "Error parsing today incident ${document.id}: ${e.message}", e)
                    null
                }
            }
            
            Result.success(incidents)
        } catch (e: Exception) {
            android.util.Log.e("IncidentRepository", "Error getting today incidents: ${e.message}", e)
            Result.failure(e)
        }
    }
    
    /**
     * 사용자가 제보한 사건 개수 조회
     */
    suspend fun getUserReportedCount(userId: String?): Result<Int> {
        if (userId == null) {
            return Result.success(0)
        }
        
        return try {
            val snapshot = firestore.collection(INCIDENTS_COLLECTION)
                .whereEqualTo("reportedBy", userId)
                .get()
                .await()
            
            Result.success(snapshot.size())
        } catch (e: Exception) {
            android.util.Log.e("IncidentRepository", "Error getting user reported count: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * 두 지점 간의 거리 계산 (Haversine formula)
     */
    private fun calculateDistance(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        val earthRadius = 6371.0 // 지구 반지름 (km)
        
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        
        val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
                kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
                kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
        
        val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
        
        return earthRadius * c
    }
}