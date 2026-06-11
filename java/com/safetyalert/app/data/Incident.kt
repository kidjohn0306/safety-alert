package com.safetyalert.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "incidents")
data class Incident(
    @PrimaryKey val id: String = "",
    val title: String = "",
    val description: String = "",
    val type: String = "", // 사건 유형 (fire, crime, accident, disaster)
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val address: String = "",
    val locationName: String = "", // 현재 위치 (주소 변환 필요)
    val timestamp: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(), // 생성 시간
    val updatedAt: Long = System.currentTimeMillis(), // 업데이트 시간
    val reportedBy: String? = null, // 신고자 (nullable)
    val source: String = "user_report", // 신고 소스
    val distance: Double? = null, // 사용자로부터의 거리 (km)
    // 앱에서만 사용하는 필드들
    val isBookmarked: Boolean = false,
    val isOffline: Boolean = false, // 오프라인에서 생성된 사건인지 구분
    val lastUpdated: Long = System.currentTimeMillis() // 마지막 업데이트 시간
) {
    companion object {
        // Firebase DB의 실제 type 값들
        const val TYPE_FIRE = "fire"
        const val TYPE_CRIME = "crime"
        const val TYPE_ACCIDENT = "accident"
        const val TYPE_DISASTER = "disaster"
        const val TYPE_MEDICAL = "medical"
        const val TYPE_OTHER = "other"
        const val TYPE_ALL = "all"
        
        // 한국어 표시용
        const val CATEGORY_CRIME = "응급"
        const val CATEGORY_DISASTER = "자연재해"
        const val CATEGORY_ACCIDENT = "교통사고"
        const val CATEGORY_FIRE = "화재"
        const val CATEGORY_MEDICAL = "응급의료기관"
        const val CATEGORY_OTHER = "기타"
        const val CATEGORY_ALL = "전체"
        
        // type을 한국어로 변환
        fun getCategoryFromType(type: String): String {
            return when (type) {
                TYPE_FIRE -> CATEGORY_FIRE
                TYPE_CRIME -> CATEGORY_CRIME
                TYPE_ACCIDENT -> CATEGORY_ACCIDENT
                TYPE_DISASTER -> CATEGORY_DISASTER
                TYPE_MEDICAL -> CATEGORY_MEDICAL
                else -> CATEGORY_OTHER
            }
        }
        
        // 한국어 카테고리를 영어 type으로 변환
        fun getTypeFromCategory(category: String): String {
            return when (category) {
                CATEGORY_FIRE -> TYPE_FIRE
                CATEGORY_CRIME -> TYPE_CRIME
                CATEGORY_ACCIDENT -> TYPE_ACCIDENT
                CATEGORY_DISASTER -> TYPE_DISASTER
                CATEGORY_MEDICAL -> TYPE_MEDICAL
                CATEGORY_OTHER -> TYPE_OTHER
                CATEGORY_ALL -> TYPE_ALL
                else -> TYPE_ALL
            }
        }
    }
}