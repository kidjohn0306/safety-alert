package com.safetyalert.app.data.remote

import com.safetyalert.app.data.model.EmergencyHospital
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * 응급의료기관 정보 API 서비스 인터페이스
 * 보건복지부 응급의료기관 조회 서비스
 * 베이스 URL: http://apis.data.go.kr
 * 
 * 참고: 공공데이터포털 API는 serviceKey를 URL 인코딩하지 않고 그대로 전달해야 할 수 있습니다.
 */
interface EmergencyHospitalService {
    
    /**
     * 응급의료기관 목록 조회
     * 
     * @param serviceKey 서비스 인증키 (encoded = false로 설정하여 URL 인코딩 방지)
     * @param pageNo 페이지 번호 (기본값: 1)
     * @param numOfRows 한 페이지 결과 수 (기본값: 100)
     * @param latitude 중심 위도 (선택)
     * @param longitude 중심 경도 (선택)
     * @param radius 반경 (km, 선택)
     */
    @GET("B552657/ErmctInfoInqireService/getEgytListInfoInqire")
    suspend fun getEmergencyHospitals(
        @Query("serviceKey", encoded = false) serviceKey: String,
        @Query("pageNo") pageNo: Int = 1,
        @Query("numOfRows") numOfRows: Int = 100,
        @Query("WGS84_LAT") latitude: Double? = null,
        @Query("WGS84_LON") longitude: Double? = null,
        @Query("radius") radius: Int? = null
    ): Response<EmergencyHospitalResponse>
    
    /**
     * 응급의료기관 실시간 가용 병상 정보 조회 (기관 ID 기준)
     * 
     * @param serviceKey 서비스 인증키 (encoded = false로 설정하여 URL 인코딩 방지)
     * @param hpid 기관 ID
     */
    @GET("B552657/ErmctInfoInqireService/getEmrrmRltmUsefulSckbdInfoInqire")
    suspend fun getHospitalStatusByHpid(
        @Query("serviceKey", encoded = false) serviceKey: String,
        @Query("HPID") hpid: String
    ): Response<EmergencyHospitalStatusResponse>
    
    /**
     * 응급의료기관 실시간 가용 병상 정보 조회 (지역 기준)
     * 
     * @param serviceKey 서비스 인증키 (encoded = false로 설정하여 URL 인코딩 방지)
     * @param stage1 시도 (필수)
     * @param stage2 시군구 (필수)
     * @param pageNo 페이지 번호 (기본값: 1)
     * @param numOfRows 한 페이지 결과 수 (기본값: 10)
     */
    @GET("B552657/ErmctInfoInqireService/getEmrrmRltmUsefulSckbdInfoInqire")
    suspend fun getHospitalStatusByArea(
        @Query("serviceKey", encoded = false) serviceKey: String,
        @Query("STAGE1") stage1: String,
        @Query("STAGE2") stage2: String,
        @Query("pageNo") pageNo: Int = 1,
        @Query("numOfRows") numOfRows: Int = 10
    ): Response<EmergencyHospitalStatusResponse>
}

/**
 * 응급의료기관 목록 API 응답
 */
data class EmergencyHospitalResponse(
    val response: EmergencyHospitalResponseBody?
)

data class EmergencyHospitalResponseBody(
    val header: EmergencyHospitalHeader?,
    val body: EmergencyHospitalBody?
)

data class EmergencyHospitalHeader(
    val resultCode: String?,
    val resultMsg: String?
)

data class EmergencyHospitalBody(
    val items: EmergencyHospitalItems?,
    val numOfRows: Int?,
    val pageNo: Int?,
    val totalCount: Int?
)

data class EmergencyHospitalItems(
    val item: List<EmergencyHospitalItem>?
)

data class EmergencyHospitalItem(
    val hpid: String?,
    val dutyName: String?,
    val dutyTel3: String?,
    val dutyAddr: String?,
    val wgs84Lat: Any?,  // API 응답에서 숫자 또는 문자열로 올 수 있음
    val wgs84Lon: Any?   // API 응답에서 숫자 또는 문자열로 올 수 있음
) {
    /**
     * 위도를 Double로 변환
     */
    fun getLatitude(): Double? {
        return when (val lat = wgs84Lat) {
            is Double -> lat
            is Number -> lat.toDouble()
            is String -> lat.toDoubleOrNull()
            else -> null
        }
    }
    
    /**
     * 경도를 Double로 변환
     */
    fun getLongitude(): Double? {
        return when (val lon = wgs84Lon) {
            is Double -> lon
            is Number -> lon.toDouble()
            is String -> lon.toDoubleOrNull()
            else -> null
        }
    }
}

/**
 * 응급의료기관 실시간 병상 정보 API 응답
 */
data class EmergencyHospitalStatusResponse(
    val response: EmergencyHospitalStatusResponseBody?
)

data class EmergencyHospitalStatusResponseBody(
    val header: EmergencyHospitalHeader?,
    val body: EmergencyHospitalStatusBody?
)

data class EmergencyHospitalStatusBody(
    val items: EmergencyHospitalStatusItems?
)

data class EmergencyHospitalStatusItems(
    val item: List<EmergencyHospitalStatusItem>?
)

data class EmergencyHospitalStatusItem(
    val rnum: String?,
    val hpid: String?,
    val phpid: String?,
    val hvidate: String?,
    val hvec: String?,      // 응급실 (핵심)
    val hvoc: String?,      // 수술실
    val hvcc: String?,      // 신경중환자
    val hvncc: String?,     // 신생중환자 (음압격리 병상으로 사용 가능)
    val hvccc: String?,     // 흉부중환자
    val hvicc: String?,     // 일반중환자
    val hvgc: String?,      // 입원실
    val hvdnm: String?,     // 당직의
    val hvctayn: String?,   // CT가용(가/부) - 핵심
    val hvmriayn: String?,  // MRI가용(가/부) - 핵심
    val hvangioayn: String?, // 조영촬영기가용(가/부) - 핵심
    val hvventiayn: String?, // 인공호흡기가용(가/부) - 핵심
    val hvamyn: String?,    // 구급차가용여부 - 핵심
    val hv1: String?,       // 응급실 당직의 직통연락처
    val hv2: String?,       // 내과중환자실
    val hv3: String?,       // 외과중환자실
    val hv4: String?,       // 외과입원실(정형외과)
    val hv5: String?,       // 신경과입원실
    val hv6: String?,       // 신경외과중환자실
    val hv7: String?,       // 약물중환자
    val hv8: String?,       // 화상중환자
    val hv9: String?,       // 외상중환자
    val hv10: String?,      // VENTI(소아)
    val hv11: String?,      // 인큐베이터(보육기)
    val hv12: String?,      // 소아당직의 직통연락처
    val dutyname: String?,  // 기관명 - 핵심
    val dutytel3: String?   // 응급실전화 - 핵심
) {
    /**
     * 문자열을 Int로 변환 (안전하게)
     */
    private fun String?.toIntOrNull(): Int? {
        return this?.toIntOrNull()
    }
    
    /**
     * 응급실 병상 수
     */
    fun getEmergencyRoom(): Int? = hvec?.toIntOrNull()
    
    /**
     * 수술실 수
     */
    fun getOperatingRoom(): Int? = hvoc?.toIntOrNull()
    
    /**
     * 일반중환자실 병상 수
     */
    fun getGeneralICU(): Int? = hvicc?.toIntOrNull()
    
    /**
     * 신생중환자실 (음압격리) 병상 수
     */
    fun getNewbornICU(): Int? = hvncc?.toIntOrNull()
    
    /**
     * 흉부중환자실 병상 수
     */
    fun getChestICU(): Int? = hvccc?.toIntOrNull()
    
    /**
     * 입원실 병상 수
     */
    fun getGeneralWard(): Int? = hvgc?.toIntOrNull()
}

