package com.safetyalert.app.data.repository

import android.content.Context
import android.util.Log
import com.safetyalert.app.data.model.EmergencyHospital
import com.safetyalert.app.data.remote.EmergencyHospitalService
import com.safetyalert.app.data.remote.EmergencyHospitalItem
import com.safetyalert.app.data.remote.EmergencyHospitalStatusItem
import com.safetyalert.app.utils.AddressParser
import com.safetyalert.app.utils.DistanceCalculator
import com.safetyalert.app.utils.GeocodingUtils
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 응급의료기관 정보 Repository
 */
@Singleton
class EmergencyHospitalRepository @Inject constructor(
    private val emergencyHospitalService: EmergencyHospitalService
) {
    companion object {
        private const val TAG = "EmergencyHospitalRepo"
    }

    /**
     * 근처 응급의료기관 목록 조회
     * 
     * @param userLatitude 사용자 위도
     * @param userLongitude 사용자 경도
     * @param radiusKm 반경 (km)
     * @param serviceKey API 서비스 키
     * @return 응급의료기관 리스트
     */
    suspend fun getNearbyEmergencyHospitals(
        userLatitude: Double,
        userLongitude: Double,
        radiusKm: Double = 20.0,
        serviceKey: String
    ): Result<List<EmergencyHospital>> = withContext(Dispatchers.IO) {
        return@withContext try {
            Log.d(TAG, "근처 응급의료기관 조회: 위치=($userLatitude, $userLongitude), 반경=${radiusKm}km")
            
            val retrofitResponse = emergencyHospitalService.getEmergencyHospitals(
                serviceKey = serviceKey,
                pageNo = 1,
                numOfRows = 100,
                latitude = userLatitude,
                longitude = userLongitude,
                radius = radiusKm.toInt()
            )
            
            if (!retrofitResponse.isSuccessful) {
                val errorBody = retrofitResponse.errorBody()?.string()
                Log.e(TAG, "HTTP 오류: ${retrofitResponse.code()}, 응답: $errorBody")
                return@withContext Result.failure(Exception("HTTP 오류: ${retrofitResponse.code()}"))
            }
            
            val response = retrofitResponse.body()
            if (response == null || response.response == null) {
                Log.e(TAG, "응답 body가 null입니다")
                return@withContext Result.failure(Exception("API 응답이 비어있습니다"))
            }
            
            val header = response.response.header
            if (header?.resultCode != "00") {
                val errorMsg = header?.resultMsg ?: "알 수 없는 오류"
                Log.e(TAG, "응급의료기관 API 에러: $errorMsg (코드: ${header?.resultCode})")
                return@withContext Result.failure(Exception("API 오류: $errorMsg"))
            }
            
            val items = response.response.body?.items?.item ?: emptyList()
            Log.d(TAG, "응급의료기관 조회 성공: ${items.size}개 항목")
            
            // EmergencyHospitalItem을 EmergencyHospital로 변환
            val hospitals = items.mapNotNull { item ->
                if (item.hpid == null || item.dutyName == null) {
                    return@mapNotNull null
                }
                
                EmergencyHospital(
                    hpid = item.hpid,
                    dutyName = item.dutyName,
                    dutyTel3 = item.dutyTel3,
                    dutyAddr = item.dutyAddr,
                    hvcc = null,
                    hvncc = null,
                    hvccc = null,
                    hvicc = null,
                    hvec = null,
                    hvoc = null,
                    hvgc = null,
                    // 장비 정보는 실시간 병상 정보 조회에서 가져옴
                    hvctayn = null,
                    hvmriayn = null,
                    hvangioayn = null,
                    hvventiayn = null,
                    hvamyn = null,
                    latitude = item.getLatitude(),
                    longitude = item.getLongitude()
                )
            }
            
            // 거리 필터링 (API가 반경 필터를 지원하지 않는 경우를 대비)
            val nearbyHospitals = hospitals.filter { hospital ->
                hospital.latitude != null && hospital.longitude != null && run {
                    val distance = DistanceCalculator.calculateDistance(
                        userLatitude, userLongitude,
                        hospital.latitude!!, hospital.longitude!!
                    )
                    distance <= radiusKm
                }
            }
            
            Log.d(TAG, "근처 응급의료기관 조회 완료: ${nearbyHospitals.size}개 (반경 ${radiusKm}km 내)")
            Result.success(nearbyHospitals)
            
        } catch (e: Exception) {
            Log.e(TAG, "근처 응급의료기관 조회 실패", e)
            Result.failure(e)
        }
    }
    
    /**
     * 기관 ID로 실시간 병상 정보 조회
     */
    suspend fun fetchHospitalStatusByHpid(
        context: Context,
        serviceKey: String,
        hpid: String
    ): Result<EmergencyHospital> = withContext(Dispatchers.IO) {
        return@withContext try {
            Log.d(TAG, "병상 정보 조회 (기관 ID): $hpid, serviceKey 길이: ${serviceKey.length}")
            
            val retrofitResponse = emergencyHospitalService.getHospitalStatusByHpid(
                serviceKey = serviceKey,
                hpid = hpid
            )
            
            Log.d(TAG, "병상 정보 API 응답: code=${retrofitResponse.code()}, isSuccessful=${retrofitResponse.isSuccessful}")
            
            if (!retrofitResponse.isSuccessful) {
                val errorBody = retrofitResponse.errorBody()?.string()
                Log.e(TAG, "HTTP 오류: ${retrofitResponse.code()}, errorBody: $errorBody")
                return@withContext Result.failure(Exception("HTTP 오류: ${retrofitResponse.code()}"))
            }
            
            val response = retrofitResponse.body()
            Log.d(TAG, "병상 정보 응답 body: ${response != null}, response?.response: ${response?.response != null}, body: ${response?.response?.body != null}")
            
            val items = response?.response?.body?.items?.item ?: emptyList()
            Log.d(TAG, "병상 정보 items 개수: ${items.size}")
            
            if (items.isEmpty()) {
                Log.w(TAG, "병상 정보가 없습니다 (items가 비어있음)")
                // 응답 구조를 자세히 로깅
                Log.d(TAG, "응답 구조 확인: response?.response?.body?.items: ${response?.response?.body?.items}")
                return@withContext Result.failure(Exception("병상 정보 없음"))
            }
            
            val statusItem = items.firstOrNull()
            if (statusItem == null) {
                Log.w(TAG, "statusItem이 null입니다")
                return@withContext Result.failure(Exception("병상 정보 없음"))
            }
            
            Log.d(TAG, "병상 정보 파싱: hvec=${statusItem.hvec}, hvctayn=${statusItem.hvctayn}, hvmriayn=${statusItem.hvmriayn}, hvangioayn=${statusItem.hvangioayn}, hvventiayn=${statusItem.hvventiayn}, hvamyn=${statusItem.hvamyn}")
            
            // 기존 병원 정보에 병상 정보 및 장비 정보 추가
            val hospital = EmergencyHospital(
                hpid = hpid,
                dutyName = statusItem.dutyname ?: "",
                dutyTel3 = statusItem.dutytel3,
                dutyAddr = null,
                hvcc = statusItem.hvcc?.toIntOrNull(),         // 신경중환자
                hvncc = statusItem.getNewbornICU(),             // 신생중환자
                hvccc = statusItem.getChestICU(),               // 흉부중환자
                hvicc = statusItem.getGeneralICU(),             // 일반중환자
                hvec = statusItem.getEmergencyRoom(),           // 핵심: 응급실 병상 수
                hvoc = statusItem.getOperatingRoom(),          // 수술실
                hvgc = statusItem.getGeneralWard(),             // 입원실
                // 핵심: 진단 장비 가용 여부
                hvctayn = statusItem.hvctayn,
                hvmriayn = statusItem.hvmriayn,
                hvangioayn = statusItem.hvangioayn,
                hvventiayn = statusItem.hvventiayn,
                hvamyn = statusItem.hvamyn,
                latitude = null,
                longitude = null
            )
            
            Log.d(TAG, "병상 정보 생성 완료: hvec=${hospital.hvec}, hvctayn=${hospital.hvctayn}, hvmriayn=${hospital.hvmriayn}")
            
            Result.success(hospital)
            
        } catch (e: Exception) {
            Log.e(TAG, "병상 정보 조회 실패", e)
            Result.failure(e)
        }
    }
    
    /**
     * 지역으로 실시간 병상 정보 조회 (특정 병원의 hpid로 필터링)
     */
    suspend fun fetchHospitalStatusByAreaAndHpid(
        context: Context,
        serviceKey: String,
        stage1: String,
        stage2: String,
        hpid: String
    ): Result<EmergencyHospital> = withContext(Dispatchers.IO) {
        return@withContext try {
            Log.d(TAG, "병상 정보 조회 (지역 + hpid): $stage1 $stage2, hpid=$hpid")
            
            val retrofitResponse = emergencyHospitalService.getHospitalStatusByArea(
                serviceKey = serviceKey,
                stage1 = stage1,
                stage2 = stage2,
                pageNo = 1,
                numOfRows = 100 // hpid로 필터링하기 위해 충분한 수 조회
            )
            
            if (!retrofitResponse.isSuccessful) {
                Log.e(TAG, "HTTP 오류: ${retrofitResponse.code()}")
                return@withContext Result.failure(Exception("HTTP 오류: ${retrofitResponse.code()}"))
            }
            
            val response = retrofitResponse.body()
            val items = response?.response?.body?.items?.item ?: emptyList()
            if (items.isEmpty()) {
                Log.d(TAG, "병상 정보가 없습니다")
                return@withContext Result.failure(Exception("병상 정보 없음"))
            }
            
            // hpid로 필터링하여 해당 병원 찾기
            val statusItem = items.find { it.hpid == hpid }
            if (statusItem == null) {
                Log.d(TAG, "해당 hpid($hpid)의 병상 정보가 없습니다")
                return@withContext Result.failure(Exception("해당 병원의 병상 정보 없음"))
            }
            
            val hospital = EmergencyHospital(
                hpid = hpid,
                dutyName = statusItem.dutyname ?: "",
                dutyTel3 = statusItem.dutytel3,
                dutyAddr = null,
                hvcc = statusItem.hvcc?.toIntOrNull(),          // 신경중환자
                hvncc = statusItem.getNewbornICU(),             // 신생중환자
                hvccc = statusItem.getChestICU(),               // 흉부중환자
                hvicc = statusItem.getGeneralICU(),             // 일반중환자
                hvec = statusItem.getEmergencyRoom(),           // 응급실 (핵심)
                hvoc = statusItem.getOperatingRoom(),          // 수술실
                hvgc = statusItem.getGeneralWard(),             // 입원실
                // 핵심: 진단 장비 가용 여부
                hvctayn = statusItem.hvctayn,
                hvmriayn = statusItem.hvmriayn,
                hvangioayn = statusItem.hvangioayn,
                hvventiayn = statusItem.hvventiayn,
                hvamyn = statusItem.hvamyn,
                latitude = null,
                longitude = null
            )
            
            Log.d(TAG, "병상 정보 생성 완료: hvec=${hospital.hvec}, hvoc=${hospital.hvoc}, hvcc=${hospital.hvcc}, hvncc=${hospital.hvncc}, hvicc=${hospital.hvicc}, hvgc=${hospital.hvgc}")
            
            Result.success(hospital)
            
        } catch (e: Exception) {
            Log.e(TAG, "병상 정보 조회 실패", e)
            Result.failure(e)
        }
    }
    
    /**
     * 지역으로 실시간 병상 정보 조회 (레거시 - 호환성 유지)
     */
    suspend fun fetchHospitalStatusByArea(
        context: Context,
        serviceKey: String,
        stage1: String,
        stage2: String?
    ): Result<EmergencyHospital> = withContext(Dispatchers.IO) {
        return@withContext try {
            // stage2가 null이면 실패
            if (stage2 == null) {
                return@withContext Result.failure(Exception("STAGE2(시군구)는 필수입니다"))
            }
            
            Log.d(TAG, "병상 정보 조회 (지역): $stage1 $stage2")
            
            val retrofitResponse = emergencyHospitalService.getHospitalStatusByArea(
                serviceKey = serviceKey,
                stage1 = stage1,
                stage2 = stage2,
                pageNo = 1,
                numOfRows = 10
            )
            
            if (!retrofitResponse.isSuccessful) {
                Log.e(TAG, "HTTP 오류: ${retrofitResponse.code()}")
                return@withContext Result.failure(Exception("HTTP 오류: ${retrofitResponse.code()}"))
            }
            
            val response = retrofitResponse.body()
            val items = response?.response?.body?.items?.item ?: emptyList()
            if (items.isEmpty()) {
                Log.d(TAG, "병상 정보가 없습니다")
                return@withContext Result.failure(Exception("병상 정보 없음"))
            }
            
            // 첫 번째 항목의 병상 정보 사용 (집계된 정보일 수 있음)
            val statusItem = items.firstOrNull()
            if (statusItem == null) {
                return@withContext Result.failure(Exception("병상 정보 없음"))
            }
            
            val hospital = EmergencyHospital(
                hpid = "",
                dutyName = statusItem.dutyname ?: "",
                dutyTel3 = statusItem.dutytel3,
                dutyAddr = null,
                hvcc = statusItem.hvcc?.toIntOrNull(),         // 신경중환자
                hvncc = statusItem.getNewbornICU(),             // 신생중환자
                hvccc = statusItem.getChestICU(),               // 흉부중환자
                hvicc = statusItem.getGeneralICU(),             // 일반중환자
                hvec = statusItem.getEmergencyRoom(),           // 핵심: 응급실 병상 수
                hvoc = statusItem.getOperatingRoom(),          // 수술실
                hvgc = statusItem.getGeneralWard(),             // 입원실
                // 핵심: 진단 장비 가용 여부
                hvctayn = statusItem.hvctayn,
                hvmriayn = statusItem.hvmriayn,
                hvangioayn = statusItem.hvangioayn,
                hvventiayn = statusItem.hvventiayn,
                hvamyn = statusItem.hvamyn,
                latitude = null,
                longitude = null
            )
            
            Result.success(hospital)
            
        } catch (e: Exception) {
            Log.e(TAG, "병상 정보 조회 실패", e)
            Result.failure(e)
        }
    }
}

