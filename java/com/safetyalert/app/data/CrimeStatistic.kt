package com.safetyalert.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.firebase.firestore.PropertyName

/**
 * 지역별 범죄 통계 Entity
 */
@Entity(tableName = "crime_statistics")
data class CrimeStatistic(
    @PrimaryKey
    val id: String = "",                    // 고유 ID (category_regionName_yyyyMMdd 형식)
    val category: String = "",              // 구분 (시도, 시군구 등)
    val regionName: String = "",           // 지역명
    val crimeType: String = "",            // 범죄 유형 (theft, robbery, murder 등)
    val count: Int = 0,                     // 해당 범죄 유형의 건수
    val year: Int = 0,                      // 통계 연도
    val month: Int = 0,                     // 통계 월 (0이면 연간 통계)
    val uploadedAt: Long = System.currentTimeMillis(), // 업로드 시간
    val source: String = "csv_import"      // 데이터 소스
) {
    companion object {
        /**
         * ID 생성 (category_regionName_crimeType_year_month 형식)
         */
        fun generateId(
            category: String,
            regionName: String,
            crimeType: String,
            year: Int,
            month: Int = 0
        ): String {
            val monthStr = if (month > 0) String.format("%02d", month) else "00"
            return "${category}_${regionName}_${crimeType}_${year}_${monthStr}"
        }
    }
}

