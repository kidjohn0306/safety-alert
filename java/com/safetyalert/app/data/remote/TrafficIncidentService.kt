package com.safetyalert.app.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * 돌발상황정보 API 서비스
 * XML 응답을 받아서 수동 파싱
 */
interface TrafficIncidentService {
    
    @GET("eventInfo")
    suspend fun getTrafficIncidents(
        @Query("apiKey") apiKey: String,
        @Query("type") type: String = "all", // all: 전체 / ex: 고속도로 / its: 국도 / loc: 지방도 / sgg: 시군도 / etc: 기타
        @Query("eventType") eventType: String, // all: 전체 / acc: 교통사고 / cor: 공사 / wea: 기상 / ete: 기타돌발 / dis: 재난 / etc: 기타 (문서에서는 문자열, 샘플에서는 "1" 등 숫자)
        @Query("minX") minX: Double? = null, // 최소 경도
        @Query("maxX") maxX: Double? = null, // 최대 경도
        @Query("minY") minY: Double? = null, // 최소 위도
        @Query("maxY") maxY: Double? = null, // 최대 위도
        @Query("getType") getType: String = "xml" // xml 또는 json (기본값: xml)
    ): Response<ResponseBody>
}

