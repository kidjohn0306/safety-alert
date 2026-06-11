package com.safetyalert.app.data.repository

import android.content.Context
import android.util.Log
import com.safetyalert.app.BuildConfig
import com.safetyalert.app.data.model.FireInformation
import com.safetyalert.app.data.remote.FireInformationService
import com.safetyalert.app.utils.GeocodingUtils
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 화재 정보 Repository
 */
@Singleton
class FireInformationRepository @Inject constructor(
    private val fireInformationService: FireInformationService
) {
    companion object {
        private const val TAG = "FireInformationRepo"
        // 공공데이터포털 인증키
        private val SERVICE_KEY = BuildConfig.FIRE_SERVICE_KEY
    }

    /**
     * 특정 날짜의 화재 정보 조회
     * 
     * @param date 날짜 (YYYYMMDD 형식, 예: "20180429")
     * @return 화재 정보 리스트
     */
    suspend fun getFireInformationByDate(date: String): Result<List<FireInformation>> {
        return try {
            Log.d(TAG, "화재 정보 조회 시작: 날짜=$date")
            Log.d(TAG, "API 요청 URL: http://apis.data.go.kr/1661000/FireInformationService/getOcFirePrcnd?serviceKey=...&pageNo=1&numOfRows=100&resultType=json&ocrn_ymd=$date")
            
            val retrofitResponse = fireInformationService.getFireInformation(
                serviceKey = SERVICE_KEY,
                pageNo = 1,
                numOfRows = 100, // 최대 100개까지 조회
                resultType = "json",
                ocrnYmd = date
            )
            
            // HTTP 응답 상태 확인
            if (!retrofitResponse.isSuccessful) {
                val errorBody = retrofitResponse.errorBody()?.string()
                Log.e(TAG, "HTTP 오류: ${retrofitResponse.code()}, 응답: $errorBody")
                return Result.failure(Exception("HTTP 오류: ${retrofitResponse.code()}"))
            }
            
            val response = retrofitResponse.body()
            
            Log.d(TAG, "API 응답 수신: response=${response}")
            Log.d(TAG, "API 응답 - header: ${response?.header}, body: ${response?.body}")
            
            // null 체크 추가
            if (response == null) {
                Log.e(TAG, "응답 body가 null입니다")
                return Result.failure(Exception("API 응답이 비어있습니다"))
            }
            
            val header = response.header
            if (header == null) {
                Log.e(TAG, "응답 header가 null입니다")
                return Result.failure(Exception("API 응답 헤더가 없습니다"))
            }
            
            Log.d(TAG, "API 응답 - resultCode: ${header.resultCode}, resultMsg: ${header.resultMsg}")
            
            if (header.resultCode != "00") {
                val errorMsg = header.resultMsg
                Log.e(TAG, "화재 정보 API 에러: $errorMsg")
                return Result.failure(Exception("API 오류: $errorMsg"))
            }
            
            val body = response.body
            if (body == null) {
                Log.e(TAG, "응답 body가 null입니다")
                return Result.failure(Exception("API 응답 바디가 없습니다"))
            }
            
            val items = body.items ?: emptyList()
            Log.d(TAG, "화재 정보 조회 성공: ${items.size}개 항목 (총 ${response.totalCount}개)")
            
            Result.success(items)
        } catch (e: Exception) {
            Log.e(TAG, "화재 정보 조회 실패", e)
            Result.failure(e)
        }
    }

    /**
     * 날짜 범위의 화재 정보 조회
     * 
     * @param startDate 시작 날짜 (YYYYMMDD 형식)
     * @param endDate 종료 날짜 (YYYYMMDD 형식)
     * @return 화재 정보 리스트 (날짜별로 정렬)
     */
    suspend fun getFireInformationByDateRange(
        startDate: String,
        endDate: String
    ): Result<List<FireInformation>> {
        return try {
            Log.d(TAG, "화재 정보 범위 조회 시작: $startDate ~ $endDate")
            
            val allItems = mutableListOf<FireInformation>()
            
            // 날짜 범위를 순회하며 각 날짜별로 조회
            val start = java.time.LocalDate.parse(startDate, java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))
            val end = java.time.LocalDate.parse(endDate, java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))
            
            var currentDate = start
            while (!currentDate.isAfter(end)) {
                val dateStr = currentDate.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))
                val result = getFireInformationByDate(dateStr)
                
                result.onSuccess { items ->
                    allItems.addAll(items)
                }.onFailure { e ->
                    Log.w(TAG, "날짜 $dateStr 조회 실패: ${e.message}")
                }
                
                currentDate = currentDate.plusDays(1)
                
                // API 호출 제한을 고려한 딜레이 (너무 많은 호출 방지)
                kotlinx.coroutines.delay(100)
            }
            
            // 날짜순으로 정렬
            allItems.sortBy { it.ocrnYmd }
            
            Log.d(TAG, "화재 정보 범위 조회 완료: 총 ${allItems.size}개 항목")
            Result.success(allItems)
        } catch (e: Exception) {
            Log.e(TAG, "화재 정보 범위 조회 실패", e)
            Result.failure(e)
        }
    }
    
    /**
     * 화재 정보에 좌표 추가 (Geocoding)
     * 
     * @param context Context (Geocoding을 위해 필요)
     * @param fireInfoList 화재 정보 리스트
     * @return 좌표가 추가된 화재 정보 리스트
     */
    suspend fun addCoordinatesToFireInformation(
        context: Context,
        fireInfoList: List<FireInformation>
    ): List<FireInformation> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val result = mutableListOf<FireInformation>()
        
        fireInfoList.forEach { fireInfo ->
            if (fireInfo.latitude == null || fireInfo.longitude == null) {
                // 지역명 추출
                val region = GeocodingUtils.extractRegionFromSidoHq(fireInfo.sidoHqFrstCetrNm)
                
                // Geocoding 수행
                val coordinates = GeocodingUtils.geocodeFireStation(
                    context = context,
                    fireStationName = fireInfo.frstCetrNm,
                    regionName = region
                )
                
                if (coordinates != null) {
                    val updatedInfo = fireInfo.copy(
                        latitude = coordinates.first,
                        longitude = coordinates.second
                    )
                    result.add(updatedInfo)
                    Log.d(TAG, "좌표 추가: ${fireInfo.frstCetrNm} -> (${coordinates.first}, ${coordinates.second})")
                } else {
                    // Geocoding 실패 시 좌표 없이 추가
                    result.add(fireInfo)
                    Log.w(TAG, "좌표 추가 실패: ${fireInfo.frstCetrNm}")
                }
            } else {
                // 이미 좌표가 있으면 그대로 추가
                result.add(fireInfo)
            }
        }
        
        result
    }
    
    /**
     * 오늘 날짜의 화재 정보 조회 (좌표 포함)
     */
    suspend fun getTodayFireInformationWithCoordinates(context: Context): Result<List<FireInformation>> {
        val today = java.time.LocalDate.now()
        val dateStr = today.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))
        
        return getFireInformationByDate(dateStr).map { fireInfoList ->
            addCoordinatesToFireInformation(context, fireInfoList)
        }
    }
}

