package com.safetyalert.app.data.model

import com.google.gson.annotations.SerializedName

/**
 * 교통사고 다발지역 정보 API 응답 데이터 모델
 */
data class TrafficAccidentZoneResponse(
    @SerializedName("resultCode")
    val resultCode: String,
    
    @SerializedName("resultMsg")
    val resultMsg: String,
    
    @SerializedName("items")
    val items: TrafficAccidentZoneItems?,
    
    @SerializedName("totalCount")
    val totalCount: Int = 0,
    
    @SerializedName("numOfRows")
    val numOfRows: Int = 0,
    
    @SerializedName("pageNo")
    val pageNo: Int = 0
)

data class TrafficAccidentZoneItems(
    @SerializedName("item")
    val item: List<TrafficAccidentZone>?
)

/**
 * 보행자 교통사고 다발지역 정보
 */
data class TrafficAccidentZone(
    /** 다발지역 FID */
    @SerializedName("afos_fid")
    val afosFid: Long?,
    
    /** 다발지역 ID */
    @SerializedName("afos_id")
    val afosId: String?,
    
    /** 법정동코드 */
    @SerializedName("bjd_cd")
    val bjdCd: String?,
    
    /** 지점코드 */
    @SerializedName("spot_cd")
    val spotCd: String?,
    
    /** 시도시군구명 */
    @SerializedName("sido_sgg_nm")
    val sidoSggNm: String?,
    
    /** 지점명 (다발지역 위치) */
    @SerializedName("spot_nm")
    val spotNm: String?,
    
    /** 사고건수 */
    @SerializedName("occrrnc_cnt")
    val occrrncCnt: Int = 0,
    
    /** 사상자수 */
    @SerializedName("caslt_cnt")
    val casltCnt: Int = 0,
    
    /** 사망자수 */
    @SerializedName("dth_dnv_cnt")
    val dthDnvCnt: Int = 0,
    
    /** 중상자수 */
    @SerializedName("se_dnv_cnt")
    val seDnvCnt: Int = 0,
    
    /** 경상자수 */
    @SerializedName("sl_dnv_cnt")
    val slDnvCnt: Int = 0,
    
    /** 부상신고자수 */
    @SerializedName("wnd_dnv_cnt")
    val wndDnvCnt: Int = 0,
    
    /** 경도 */
    @SerializedName("lo_crd")
    val loCrd: String?,
    
    /** 위도 */
    @SerializedName("la_crd")
    val laCrd: String?,
    
    /** 다발지역 폴리곤 정보 (JSON) */
    @SerializedName("geom_json")
    val geomJson: String?
) {
    /**
     * 위도를 Double로 변환
     */
    val latitude: Double?
        get() = laCrd?.toDoubleOrNull()
    
    /**
     * 경도를 Double로 변환
     */
    val longitude: Double?
        get() = loCrd?.toDoubleOrNull()
    
    /**
     * 안전 등급 계산 (사고건수 기준)
     * - 15건 이상: 매우 위험
     * - 10-14건: 위험
     * - 7-9건: 주의
     */
    fun getSafetyGrade(): String {
        return when {
            occrrncCnt >= 15 -> "매우 위험"
            occrrncCnt >= 10 -> "위험"
            occrrncCnt >= 7 -> "주의"
            else -> "일반"
        }
    }
    
    /**
     * 다발지역 기간 정보 추출 (afos_id로부터)
     * 예: "2024051" -> "2021-2023년"
     */
    fun getPeriodInfo(): String {
        return when {
            afosId?.startsWith("2025") == true -> "2022-2024년"
            afosId?.startsWith("2024") == true -> "2021-2023년"
            afosId?.startsWith("2023") == true -> "2020-2022년"
            afosId?.startsWith("2022") == true -> "2019-2021년"
            else -> "기간 정보 없음"
        }
    }
    
    /**
     * 안전 등급 색상 (HUE 값)
     */
    fun getSafetyGradeColor(): Float {
        return when {
            occrrncCnt >= 15 -> com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_RED // 빨강
            occrrncCnt >= 10 -> com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_ORANGE // 주황
            occrrncCnt >= 7 -> com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_YELLOW // 노랑
            else -> com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_GREEN // 초록
        }
    }
    
    /**
     * 지점명을 읽기 쉽게 정리 (예: "서울 강남구 역삼동(선릉역사거리 부근)" -> "역삼동(선릉역사거리)")
     */
    fun getFormattedSpotName(): String {
        return spotNm?.let {
            // "서울 강남구 역삼동(선릉역사거리 부근)" -> "역삼동(선릉역사거리)"
            val parts = it.split(" ")
            if (parts.size >= 3) {
                parts.drop(2).joinToString(" ")
            } else {
                it
            }
        } ?: "위치 정보 없음"
    }
}

