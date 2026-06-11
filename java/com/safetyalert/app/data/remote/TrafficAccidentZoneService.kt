package com.safetyalert.app.data.remote

import com.safetyalert.app.data.model.TrafficAccidentZoneResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * 교통사고 다발지역 정보 API 서비스 인터페이스
 */
interface TrafficAccidentZoneService {
    
    /**
     * 보행자 교통사고 다발지역 정보 조회
     * 
     * @param authKey 인증키
     * @param searchYearCd 연도코드 (예: "2023")
     * @param siDo 시도코드 (예: "11" - 서울)
     * @param guGun 시군구코드 (예: "680" - 강남구)
     * @param type 데이터유형 (xml/json, 기본값: "json")
     * @param numOfRows 검색건수 (기본값: 100)
     * @param pageNo 페이지 번호 (기본값: 1)
     */
    @GET("data/rest/frequentzone/pedstrians")
    suspend fun getTrafficAccidentZones(
        @Query("authKey") authKey: String,
        @Query("searchYearCd") searchYearCd: String,
        @Query("siDo") siDo: String,
        @Query("guGun") guGun: String,
        @Query("type") type: String = "json",
        @Query("numOfRows") numOfRows: Int = 100,
        @Query("pageNo") pageNo: Int = 1
    ): Response<TrafficAccidentZoneResponse>
}

