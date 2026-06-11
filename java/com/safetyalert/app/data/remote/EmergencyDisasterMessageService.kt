package com.safetyalert.app.data.remote

import com.safetyalert.app.data.model.EmergencyDisasterMessageResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * 긴급재난문자 API 서비스 인터페이스
 * 베이스 URL: https://www.safetydata.go.kr
 */
interface EmergencyDisasterMessageService {
    
    /**
     * 긴급재난문자 조회
     * 
     * @param serviceKey 서비스 인증키 (encoded = false로 설정하여 URL 인코딩 방지)
     * @param pageNo 페이지 번호 (기본값: 1)
     * @param numOfRows 한 페이지 결과 수 (기본값: 10, 최대 100)
     * @param resultType 결과 형식 (json/xml, 기본값: json)
     * 
     * 참고: 공공데이터포털 API는 serviceKey를 URL 인코딩하지 않고 그대로 전달해야 할 수 있습니다.
     */
    @GET("V2/api/DSSP-IF-00247")
    suspend fun getEmergencyDisasterMessages(
        @Query("serviceKey", encoded = false) serviceKey: String,
        @Query("pageNo") pageNo: Int = 1,
        @Query("numOfRows") numOfRows: Int = 10,
        @Query("resultType") resultType: String = "json"
    ): Response<EmergencyDisasterMessageResponse>
}

