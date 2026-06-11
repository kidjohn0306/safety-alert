package com.safetyalert.app.data.repository

import android.content.Context
import android.util.Log
import com.safetyalert.app.BuildConfig
import com.safetyalert.app.data.local.AppDatabase
import com.safetyalert.app.data.local.TrafficAccidentZoneEntity
import com.safetyalert.app.data.model.TrafficAccidentZone
import com.safetyalert.app.data.remote.TrafficAccidentZoneService
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 교통사고 다발지역 정보 Repository
 */
@Singleton
class TrafficAccidentZoneRepository @Inject constructor(
    private val trafficAccidentZoneService: TrafficAccidentZoneService
) {
    companion object {
        private const val TAG = "TrafficAccidentZoneRepo"
        // 한국도로공사 인증키 (원본, Retrofit이 자동 인코딩함)
        // 주의: 이미 인코딩된 키를 사용하면 이중 인코딩이 발생하므로 원본 키 사용
        private val AUTH_KEY = BuildConfig.TRAFFIC_ZONE_AUTH_KEY
        
        /**
         * 기간별 다발지역 코드
         * 3년간의 보행자 교통사고 다발지역 데이터
         */
        object PeriodCodes {
            // 가장 최신 기간 우선 사용
            const val LATEST_PERIOD_2022_2024 = "2025083"  // 2022-2024년
            const val PERIOD_2021_2023 = "2024051"        // 2021-2023년
            const val PERIOD_2020_2022 = "2023060"        // 2020-2022년
            const val PERIOD_2019_2021 = "2022040"        // 2019-2021년
            
            // 사용할 기간 목록 (최신 순)
            val AVAILABLE_PERIODS = listOf(
                LATEST_PERIOD_2022_2024,
                PERIOD_2021_2023,
                PERIOD_2020_2022
            )
        }
    }

    /**
     * 특정 연도와 지역의 교통사고 다발지역 정보 조회
     * 
     * @param year 연도 (예: "2023")
     * @param siDo 시도코드 (예: "11" - 서울)
     * @param guGun 시군구코드 (예: "680" - 강남구)
     * @return 교통사고 다발지역 리스트
     */
    suspend fun getTrafficAccidentZones(
        year: String,
        siDo: String,
        guGun: String
    ): Result<List<TrafficAccidentZone>> {
        return try {
            Log.d(TAG, "교통사고 다발지역 조회 시작: 연도=$year, 시도=$siDo, 시군구=$guGun")
            
            val retrofitResponse = trafficAccidentZoneService.getTrafficAccidentZones(
                authKey = AUTH_KEY,
                searchYearCd = year,
                siDo = siDo,
                guGun = guGun,
                type = "json",
                numOfRows = 100,
                pageNo = 1
            )
            
            // HTTP 응답 상태 확인
            if (!retrofitResponse.isSuccessful) {
                val errorBody = retrofitResponse.errorBody()?.string()
                Log.e(TAG, "HTTP 오류: ${retrofitResponse.code()}, 응답: $errorBody")
                return Result.failure(Exception("HTTP 오류: ${retrofitResponse.code()}"))
            }
            
            val response = retrofitResponse.body()
            
            if (response == null) {
                Log.e(TAG, "응답 body가 null입니다")
                return Result.failure(Exception("API 응답이 비어있습니다"))
            }
            
            // 결과 코드 확인
            if (response.resultCode != "00") {
                val errorMsg = response.resultMsg
                Log.e(TAG, "교통사고 다발지역 API 에러: $errorMsg (코드: ${response.resultCode})")
                
                // 데이터 없음은 정상적인 경우로 처리
                if (response.resultCode == "03") {
                    Log.d(TAG, "조회된 데이터가 없습니다")
                    return Result.success(emptyList())
                }
                
                return Result.failure(Exception("API 오류: $errorMsg"))
            }
            
            val items = response.items?.item ?: emptyList()
            Log.d(TAG, "교통사고 다발지역 조회 성공: ${items.size}개 항목 (총 ${response.totalCount}개)")
            
            Result.success(items)
        } catch (e: Exception) {
            Log.e(TAG, "교통사고 다발지역 조회 실패", e)
            Result.failure(e)
        }
    }

    /**
     * 사용자 위치 근처의 교통사고 다발지역 조회
     * 최신 기간(2022-2024년) 데이터 우선 조회
     * 
     * @param context Context
     * @param userLatitude 사용자 위도
     * @param userLongitude 사용자 경도
     * @param radiusKm 반경 (km)
     * @return 교통사고 다발지역 리스트
     */
    suspend fun getNearbyTrafficAccidentZones(
        context: Context,
        userLatitude: Double,
        userLongitude: Double,
        radiusKm: Double = 20.0
    ): Result<List<TrafficAccidentZone>> {
        return try {
            Log.d(TAG, "근처 교통사고 다발지역 조회: 위치=($userLatitude, $userLongitude), 반경=${radiusKm}km")
            
            // 최신 기간(2022-2024년) 코드 사용
            val periodCode = PeriodCodes.LATEST_PERIOD_2022_2024 // "2025083" - 2022-2024년 기간
            val database = AppDatabase.getDatabase(context)
            val zoneDao = database.trafficAccidentZoneDao()
            
            // 먼저 DB 캐시 확인
            val isCacheFresh = try {
                zoneDao.isCacheFresh(periodCode)
            } catch (e: Exception) {
                Log.w(TAG, "캐시 상태 확인 실패, API 호출로 진행", e)
                false
            }
            
            // 캐시가 최신이면 DB에서 조회
            if (isCacheFresh) {
                try {
                    val cachedZones = zoneDao.getAllZones(periodCode).map { it.toTrafficAccidentZone() }
                    if (cachedZones.isNotEmpty()) {
                        Log.d(TAG, "캐시가 최신입니다. DB에서 조회합니다. (전체 ${cachedZones.size}개)")
                        
                        // 반경 내 필터링
                        val nearbyZones = cachedZones.filter { zone ->
                            val zoneLat = zone.latitude ?: return@filter false
                            val zoneLng = zone.longitude ?: return@filter false
                            val distance = com.safetyalert.app.utils.DistanceCalculator.calculateDistance(
                                userLatitude, userLongitude, zoneLat, zoneLng
                            )
                            distance <= radiusKm
                        }
                        Log.d(TAG, "DB 캐시에서 조회 완료: ${nearbyZones.size}개 (반경 ${radiusKm}km 내)")
                        return Result.success(nearbyZones)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "캐시 조회 실패, API 호출로 진행", e)
                }
            } else {
                Log.d(TAG, "캐시가 오래되었거나 없습니다. API에서 최신 데이터를 가져옵니다.")
            }
            
            // 캐시가 없거나 오래된 경우 API 호출
            Log.d(TAG, "API에서 데이터를 가져와 캐시를 업데이트합니다.")
            val allZones = mutableListOf<TrafficAccidentZone>()
            
            // 전국 모든 시도별 주요 시군구 코드
            // 법정동 코드 기준 (시군구 코드 3자리)
            val majorRegions = listOf(
                // 서울특별시 (11)
                "11" to "110", "11" to "140", "11" to "170", "11" to "200", "11" to "215",
                "11" to "230", "11" to "260", "11" to "290", "11" to "305", "11" to "320",
                "11" to "350", "11" to "380", "11" to "410", "11" to "440", "11" to "470",
                "11" to "500", "11" to "530", "11" to "560", "11" to "590", "11" to "620",
                "11" to "650", "11" to "680", "11" to "710", "11" to "740", "11" to "770",
                "11" to "800", "11" to "830", "11" to "860", "11" to "890", "11" to "920",
                "11" to "950", "11" to "980", "11" to "995",
                
                // 부산광역시 (26)
                "26" to "110", "26" to "140", "26" to "170", "26" to "200", "26" to "230",
                "26" to "260", "26" to "290", "26" to "320", "26" to "350", "26" to "380",
                "26" to "410", "26" to "440", "26" to "470", "26" to "500", "26" to "530",
                "26" to "545", "26" to "560", "26" to "590", "26" to "620", "26" to "650",
                
                // 대구광역시 (27)
                "27" to "110", "27" to "140", "27" to "170", "27" to "200", "27" to "230",
                "27" to "260", "27" to "290", "27" to "320", "27" to "350",
                
                // 인천광역시 (28)
                "28" to "110", "28" to "140", "28" to "170", "28" to "200", "28" to "215",
                "28" to "230", "28" to "260", "28" to "290", "28" to "320", "28" to "350",
                "28" to "380", "28" to "410",
                
                // 광주광역시 (29)
                "29" to "110", "29" to "140", "29" to "155", "29" to "170", "29" to "200",
                
                // 대전광역시 (30)
                "30" to "110", "30" to "140", "30" to "170", "30" to "200", "30" to "230",
                
                // 울산광역시 (31)
                "31" to "110", "31" to "140", "31" to "170", "31" to "200", "31" to "230",
                
                // 세종특별자치시 (36)
                "36" to "100",
                
                // 경기도 (41)
                "41" to "110", "41" to "130", "41" to "150", "41" to "170", "41" to "190",
                "41" to "210", "41" to "250", "41" to "271", "41" to "273", "41" to "281",
                "41" to "285", "41" to "290", "41" to "310", "41" to "330", "41" to "340",
                "41" to "350", "41" to "370", "41" to "390", "41" to "410", "41" to "430",
                "41" to "450", "41" to "460", "41" to "480", "41" to "500", "41" to "510",
                "41" to "530", "41" to "550", "41" to "570", "41" to "590", "41" to "610",
                "41" to "630", "41" to "650", "41" to "670", "41" to "690", "41" to "710",
                "41" to "730", "41" to "750", "41" to "770", "41" to "790", "41" to "800",
                "41" to "820", "41" to "830", "41" to "850", "41" to "870", "41" to "890",
                "41" to "910",
                
                // 강원특별자치도 (42)
                "42" to "110", "42" to "130", "42" to "150", "42" to "170", "42" to "190",
                "42" to "210", "42" to "230", "42" to "250", "42" to "270", "42" to "290",
                "42" to "310", "42" to "330", "42" to "350", "42" to "370", "42" to "390",
                "42" to "410", "42" to "430", "42" to "450", "42" to "470", "42" to "480",
                "42" to "490", "42" to "500", "42" to "510", "42" to "520", "42" to "530",
                "42" to "540", "42" to "550", "42" to "570", "42" to "580", "42" to "590",
                "42" to "600", "42" to "610", "42" to "620", "42" to "630", "42" to "640",
                "42" to "650", "42" to "670", "42" to "680", "42" to "690", "42" to "700",
                "42" to "710", "42" to "720", "42" to "730", "42" to "750", "42" to "760",
                "42" to "770", "42" to "780", "42" to "790", "42" to "800", "42" to "810",
                
                // 충청북도 (43)
                "43" to "111", "43" to "112", "43" to "113", "43" to "114", "43" to "115",
                "43" to "120", "43" to "130", "43" to "140", "43" to "150", "43" to "160",
                "43" to "170", "43" to "180", "43" to "190", "43" to "210", "43" to "220",
                "43" to "230", "43" to "240", "43" to "250", "43" to "270", "43" to "280",
                "43" to "290", "43" to "300", "43" to "310", "43" to "320", "43" to "330",
                "43" to "340", "43" to "350", "43" to "360", "43" to "370", "43" to "380",
                "43" to "390", "43" to "400", "43" to "410", "43" to "420", "43" to "430",
                "43" to "440", "43" to "450", "43" to "460", "43" to "470", "43" to "480",
                "43" to "500", "43" to "510", "43" to "520", "43" to "530", "43" to "540",
                "43" to "550", "43" to "570", "43" to "580", "43" to "590", "43" to "600",
                "43" to "610", "43" to "620", "43" to "630", "43" to "640", "43" to "650",
                "43" to "660", "43" to "670", "43" to "680", "43" to "690", "43" to "700",
                "43" to "710", "43" to "720", "43" to "730", "43" to "740", "43" to "750",
                "43" to "760", "43" to "770", "43" to "780", "43" to "790", "43" to "800",
                
                // 충청남도 (44)
                "44" to "110", "44" to "130", "44" to "150", "44" to "180", "44" to "200",
                "44" to "210", "44" to "230", "44" to "250", "44" to "270", "44" to "290",
                "44" to "300", "44" to "310", "44" to "330", "44" to "340", "44" to "350",
                "44" to "360", "44" to "370", "44" to "380", "44" to "390", "44" to "400",
                "44" to "410", "44" to "430", "44" to "450", "44" to "460", "44" to "470",
                "44" to "480", "44" to "500", "44" to "510", "44" to "530", "44" to "550",
                "44" to "570", "44" to "580", "44" to "600", "44" to "610", "44" to "620",
                "44" to "630", "44" to "640", "44" to "650", "44" to "660", "44" to "670",
                "44" to "680", "44" to "690", "44" to "700", "44" to "710", "44" to "720",
                "44" to "730", "44" to "740", "44" to "750", "44" to "760", "44" to "770",
                "44" to "800", "44" to "810", "44" to "820", "44" to "830", "44" to "840",
                "44" to "850", "44" to "900", "44" to "910", "44" to "920",
                
                // 전북특별자치도 (45)
                "45" to "110", "45" to "111", "45" to "113", "45" to "130", "45" to "140",
                "45" to "180", "45" to "190", "45" to "210", "45" to "220", "45" to "230",
                "45" to "250", "45" to "270", "45" to "290", "45" to "310", "45" to "320",
                "45" to "330", "45" to "340", "45" to "350", "45" to "360", "45" to "370",
                "45" to "380", "45" to "390", "45" to "400", "45" to "410", "45" to "420",
                "45" to "430", "45" to "440", "45" to "450", "45" to "460", "45" to "470",
                "45" to "480", "45" to "490", "45" to "500", "45" to "510", "45" to "520",
                "45" to "530", "45" to "540", "45" to "550", "45" to "560", "45" to "570",
                "45" to "580", "45" to "590", "45" to "600", "45" to "610", "45" to "620",
                "45" to "630", "45" to "640", "45" to "650", "45" to "660", "45" to "670",
                "45" to "680", "45" to "690", "45" to "700", "45" to "710", "45" to "720",
                "45" to "730", "45" to "740", "45" to "750", "45" to "760", "45" to "770",
                "45" to "780", "45" to "790", "45" to "800", "45" to "810", "45" to "820",
                "45" to "830", "45" to "840", "45" to "850", "45" to "860", "45" to "870",
                "45" to "880", "45" to "890", "45" to "900", "45" to "910", "45" to "920",
                
                // 전라남도 (46)
                "46" to "110", "46" to "130", "46" to "150", "46" to "170", "46" to "190",
                "46" to "210", "46" to "230", "46" to "250", "46" to "270", "46" to "290",
                "46" to "310", "46" to "330", "46" to "350", "46" to "370", "46" to "390",
                "46" to "410", "46" to "430", "46" to "450", "46" to "470", "46" to "490",
                "46" to "510", "46" to "530", "46" to "550", "46" to "570", "46" to "590",
                "46" to "610", "46" to "630", "46" to "650", "46" to "670", "46" to "690",
                "46" to "710", "46" to "730", "46" to "770", "46" to "790", "46" to "810",
                "46" to "830", "46" to "850", "46" to "870", "46" to "890", "46" to "910",
                "46" to "930", "46" to "950", "46" to "970", "46" to "990", "46" to "1000",
                "46" to "1010", "46" to "1020", "46" to "1030", "46" to "1040", "46" to "1050",
                "46" to "1060", "46" to "1070", "46" to "1080", "46" to "1090", "46" to "1100",
                "46" to "1110", "46" to "1120", "46" to "1130", "46" to "1140", "46" to "1150",
                "46" to "1160", "46" to "1170", "46" to "1180", "46" to "1190",
                
                // 경상북도 (47)
                "47" to "110", "47" to "111", "47" to "113", "47" to "130", "47" to "150",
                "47" to "170", "47" to "190", "47" to "210", "47" to "230", "47" to "250",
                "47" to "280", "47" to "290", "47" to "310", "47" to "330", "47" to "350",
                "47" to "370", "47" to "390", "47" to "410", "47" to "430", "47" to "450",
                "47" to "470", "47" to "490", "47" to "510", "47" to "530", "47" to "550",
                "47" to "570", "47" to "590", "47" to "610", "47" to "630", "47" to "650",
                "47" to "670", "47" to "690", "47" to "710", "47" to "730", "47" to "750",
                "47" to "760", "47" to "770", "47" to "780", "47" to "790", "47" to "800",
                "47" to "810", "47" to "820", "47" to "830", "47" to "840", "47" to "850",
                "47" to "900", "47" to "920", "47" to "930", "47" to "940", "47" to "950",
                
                // 경상남도 (48)
                "48" to "110", "48" to "111", "48" to "113", "48" to "130", "48" to "150",
                "48" to "170", "48" to "190", "48" to "210", "48" to "230", "48" to "250",
                "48" to "270", "48" to "290", "48" to "310", "48" to "330", "48" to "350",
                "48" to "370", "48" to "390", "48" to "410", "48" to "430", "48" to "450",
                "48" to "470", "48" to "490", "48" to "510", "48" to "530", "48" to "550",
                "48" to "570", "48" to "590", "48" to "610", "48" to "630", "48" to "650",
                "48" to "670", "48" to "690", "48" to "710", "48" to "730", "48" to "750",
                "48" to "760", "48" to "770", "48" to "780", "48" to "790", "48" to "800",
                "48" to "810", "48" to "820", "48" to "830", "48" to "840", "48" to "850",
                "48" to "860", "48" to "870", "48" to "880", "48" to "890", "48" to "910",
                "48" to "920", "48" to "930", "48" to "940", "48" to "950",
                
                // 제주특별자치도 (50)
                "50" to "110", "50" to "130"
            )
            
            // 위치 기반으로 시도코드 감지
            val detectedSido = detectSidoFromLocation(userLatitude, userLongitude)
            
            // 감지된 시도의 모든 시군구 조회 (전국 지원)
            val targetRegions = majorRegions.filter { it.first == detectedSido }
            
            Log.d(TAG, "감지된 시도: $detectedSido, 조회할 시군구: ${targetRegions.size}개, 기간코드=$periodCode (2022-2024년) 조회")
            
            // 감지된 시도에 해당하는 시군구가 없으면 서울 지역만 조회 (폴백)
            val regionsToQuery = if (targetRegions.isEmpty()) {
                Log.w(TAG, "감지된 시도($detectedSido)에 대한 시군구 코드가 없습니다. 서울 지역을 조회합니다.")
                majorRegions.filter { it.first == "11" }.take(10) // 서울 10개 구만
            } else {
                targetRegions // 해당 시도의 모든 시군구 조회
            }
            
            for ((sido, guGun) in regionsToQuery) {
                kotlinx.coroutines.delay(200) // API 호출 제한 고려
                
                // 최신 기간 코드를 사용하여 데이터 조회
                val result = getTrafficAccidentZones(periodCode, sido, guGun)
                result.onSuccess { zones ->
                    // 기간 코드를 사용했으므로 모든 zones는 해당 기간의 데이터임
                    // 추가 필터링 불필요 (API에서 이미 필터링된 데이터)
                    
                    // 반경 내 필터링
                    val nearbyZones = zones.filter { zone ->
                        val zoneLat = zone.latitude ?: return@filter false
                        val zoneLng = zone.longitude ?: return@filter false
                        val distance = com.safetyalert.app.utils.DistanceCalculator.calculateDistance(
                            userLatitude, userLongitude, zoneLat, zoneLng
                        )
                        distance <= radiusKm
                    }
                    
                    allZones.addAll(nearbyZones)
                    Log.d(TAG, "시도=$sido, 시군구=$guGun: ${zones.size}개 중 ${nearbyZones.size}개가 반경 내")
                }.onFailure { e ->
                    Log.w(TAG, "교통사고 다발지역 조회 실패: 시도=$sido, 시군구=$guGun", e)
                }
            }
            
            Log.d(TAG, "근처 교통사고 다발지역 조회 완료: ${allZones.size}개 (기간코드=$periodCode, 2022-2024년)")
            
            // 중복 제거
            val uniqueZones = allZones.distinctBy { "${it.afosFid}_${it.spotCd}" }
            
            // DB에 캐시 저장 (백그라운드)
            try {
                val entities = uniqueZones.map { 
                    TrafficAccidentZoneEntity.fromTrafficAccidentZone(it, periodCode) 
                }
                zoneDao.deleteZonesByPeriod(periodCode) // 기존 캐시 삭제
                zoneDao.insertZones(entities) // 새 캐시 저장
                Log.d(TAG, "캐시 저장 완료: ${entities.size}개")
            } catch (e: Exception) {
                Log.e(TAG, "캐시 저장 실패", e)
            }
            
            // 만료된 캐시 정리 (7일 이상 된 데이터)
            try {
                zoneDao.deleteExpiredZones()
            } catch (e: Exception) {
                Log.w(TAG, "만료 캐시 정리 실패", e)
            }
            
            Result.success(uniqueZones)
        } catch (e: Exception) {
            Log.e(TAG, "근처 교통사고 다발지역 조회 실패", e)
            Result.failure(e)
        }
    }
    
    /**
     * 위치 기반으로 시도코드 감지 (전국 지원)
     */
    private fun detectSidoFromLocation(latitude: Double, longitude: Double): String {
        return when {
            // 서울특별시 (11)
            latitude in 37.4..37.7 && longitude in 126.8..127.2 -> "11"
            // 부산광역시 (26)
            latitude in 35.0..35.3 && longitude in 129.0..129.3 -> "26"
            // 대구광역시 (27)
            latitude in 35.7..36.0 && longitude in 128.4..128.7 -> "27"
            // 인천광역시 (28)
            latitude in 37.4..37.6 && longitude in 126.5..126.8 -> "28"
            // 광주광역시 (29)
            latitude in 35.0..35.3 && longitude in 126.6..126.9 -> "29"
            // 대전광역시 (30)
            latitude in 36.2..36.5 && longitude in 127.3..127.5 -> "30"
            // 울산광역시 (31)
            latitude in 35.4..35.6 && longitude in 129.2..129.4 -> "31"
            // 세종특별자치시 (36)
            latitude in 36.4..36.6 && longitude in 127.2..127.3 -> "36"
            // 경기도 (41)
            latitude in 37.0..38.5 && longitude in 126.5..128.0 -> "41"
            // 강원특별자치도 (42)
            latitude in 37.1..38.6 && longitude in 127.4..129.5 -> "42"
            // 충청북도 (43)
            latitude in 36.0..37.5 && longitude in 127.2..128.8 -> "43"
            // 충청남도 (44)
            latitude in 36.0..37.0 && longitude in 126.0..127.5 -> "44"
            // 전북특별자치도 (45)
            latitude in 35.4..36.4 && longitude in 126.4..127.8 -> "45"
            // 전라남도 (46)
            latitude in 34.3..35.6 && longitude in 125.8..127.5 -> "46"
            // 경상북도 (47)
            latitude in 35.7..37.2 && longitude in 128.0..130.0 -> "47"
            // 경상남도 (48)
            latitude in 34.7..36.0 && longitude in 127.8..129.5 -> "48"
            // 제주특별자치도 (50)
            latitude in 33.1..33.6 && longitude in 126.1..126.9 -> "50"
            else -> "11" // 기본값: 서울
        }
    }

    /**
     * 현재 기간의 교통사고 다발지역 조회 (좌표 포함)
     * 최신 기간(2022-2024년) 데이터 사용
     * 사용자 위치 기반 근처 지역 조회
     */
    suspend fun getCurrentYearTrafficAccidentZonesWithCoordinates(
        context: Context,
        userLatitude: Double? = null,
        userLongitude: Double? = null,
        radiusKm: Double = 20.0
    ): Result<List<TrafficAccidentZone>> {
        // 최신 기간 코드 사용
        val periodCode = PeriodCodes.LATEST_PERIOD_2022_2024 // "2025083"
        
        return if (userLatitude != null && userLongitude != null) {
            // 사용자 위치가 있으면 근처 지역 조회
            getNearbyTrafficAccidentZones(context, userLatitude, userLongitude, radiusKm)
        } else {
            // 사용자 위치가 없으면 서울 강남구 기본 조회 (최신 기간)
            getTrafficAccidentZones(periodCode, "11", "680")
        }
    }
}

