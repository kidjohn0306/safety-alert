package com.safetyalert.app.data.remote

import com.safetyalert.app.data.model.FireInformationResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * 화재 정보 API 서비스 인터페이스
 */
interface FireInformationService {
    
    /**
     * 화재 접수/진행 현황 조회 (소방서별)
     * 
     * @param serviceKey 서비스 인증키
     * @param pageNo 페이지 번호
     * @param numOfRows 한 페이지 결과 수
     * @param resultType 결과형식 (xml/json)
     * @param ocrnYmd 발생일자 (YYYYMMDD 형식)
     */
    @GET("1661000/FireInformationService/getOcByfrstFireSmrzPcnd")
    suspend fun getFireInformation(
        @Query("serviceKey") serviceKey: String,
        @Query("pageNo") pageNo: Int = 1,
        @Query("numOfRows") numOfRows: Int = 10,
        @Query("resultType") resultType: String = "json",
        @Query("ocrn_ymd") ocrnYmd: String
    ): Response<FireInformationResponse>
}

