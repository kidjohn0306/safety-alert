package com.safetyalert.app.data.model

import com.google.gson.annotations.SerializedName

/**
 * 돌발상황정보 API 응답 데이터 모델 (XML 응답)
 * XML 응답이지만 JSON으로 파싱 가능하도록 구조화
 */
data class TrafficIncidentResponse(
    @SerializedName("response")
    val response: TrafficIncidentResponseBody?
)

data class TrafficIncidentResponseBody(
    @SerializedName("header")
    val header: TrafficIncidentHeader?,
    @SerializedName("body")
    val body: TrafficIncidentBody?
)

data class TrafficIncidentHeader(
    @SerializedName("resultCode")
    val resultCode: String,
    @SerializedName("resultMsg")
    val resultMsg: String
)

data class TrafficIncidentBody(
    @SerializedName("totalCount")
    val totalCount: String?,
    @SerializedName("items")
    val items: TrafficIncidentItems?
)

data class TrafficIncidentItems(
    @SerializedName("item")
    val item: List<TrafficIncident>?
)

/**
 * 돌발상황정보 (교통사고, 공사, 기상, 재난 등)
 */
data class TrafficIncident(
    /** 도로 유형 */
    @SerializedName("type")
    val type: String?,
    
    /** 이벤트 유형 */
    @SerializedName("eventType")
    val eventType: String?,
    
    /** 이벤트 세부 유형 */
    @SerializedName("eventDetailType")
    val eventDetailType: String?,
    
    /** 발생 일시 (YYYYMMDDHH24MISS) */
    @SerializedName("startDate")
    val startDate: String?,
    
    /** 종료 일시 (YYYYMMDDHH24MISS) */
    @SerializedName("endDate")
    val endDate: String?,
    
    /** 경도 좌표 */
    @SerializedName("coordX")
    val coordX: String?,
    
    /** 위도 좌표 */
    @SerializedName("coordY")
    val coordY: String?,
    
    /** 링크 ID */
    @SerializedName("linkId")
    val linkId: String?,
    
    /** 도로명 */
    @SerializedName("roadName")
    val roadName: String?,
    
    /** 도로 번호 */
    @SerializedName("roadNo")
    val roadNo: String?,
    
    /** 도로 방향 유형 */
    @SerializedName("roadDrcType")
    val roadDrcType: String?,
    
    /** 차단 통제 유형 */
    @SerializedName("lanesBlockType")
    val lanesBlockType: String?,
    
    /** 차단 차로 */
    @SerializedName("lanesBlocked")
    val lanesBlocked: String?,
    
    /** 돌발 내용 */
    @SerializedName("message")
    val message: String?
) {
    /**
     * 위도를 Double로 변환
     */
    val latitude: Double?
        get() = coordY?.toDoubleOrNull()
    
    /**
     * 경도를 Double로 변환
     */
    val longitude: Double?
        get() = coordX?.toDoubleOrNull()
    
    /**
     * 발생 일시를 읽기 쉬운 형식으로 변환
     * 예: 20201127075753 -> 2020.11.27 07:57:53
     */
    fun getFormattedStartDate(): String {
        return startDate?.let {
            if (it.length == 14) {
                "${it.substring(0, 4)}.${it.substring(4, 6)}.${it.substring(6, 8)} " +
                "${it.substring(8, 10)}:${it.substring(10, 12)}:${it.substring(12, 14)}"
            } else {
                it
            }
        } ?: "알 수 없음"
    }
    
    /**
     * 종료 일시를 읽기 쉬운 형식으로 변환
     */
    fun getFormattedEndDate(): String {
        return endDate?.let {
            if (it.length == 14) {
                "${it.substring(0, 4)}.${it.substring(4, 6)}.${it.substring(6, 8)} " +
                "${it.substring(8, 10)}:${it.substring(10, 12)}:${it.substring(12, 14)}"
            } else {
                it
            }
        } ?: "진행 중"
    }
    
    /**
     * 이벤트 유형을 한글로 변환
     */
    fun getEventTypeKorean(): String {
        return when (eventType) {
            "acc" -> "교통사고"
            "cor" -> "공사"
            "wea" -> "기상"
            "dis" -> "재난"
            "ete" -> "기타돌발"
            else -> eventType ?: "알 수 없음"
        }
    }
    
    /**
     * 도로 유형을 한글로 변환
     */
    fun getRoadTypeKorean(): String {
        return type ?: "알 수 없음"
    }
}

