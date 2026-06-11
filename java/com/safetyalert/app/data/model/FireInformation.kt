package com.safetyalert.app.data.model

import com.google.gson.annotations.SerializedName

/**
 * 화재 정보 API 응답 데이터 모델
 * 실제 API 응답 구조:
 * {
 *   "header": {...},
 *   "body": {...},
 *   "numOfRows": 100,
 *   "pageNo": 1,
 *   "totalCount": 49
 * }
 */
data class FireInformationResponse(
    @SerializedName("header")
    val header: FireInformationHeader?,
    @SerializedName("body")
    val body: FireInformationItems?,
    @SerializedName("numOfRows")
    val numOfRows: Int = 0,
    @SerializedName("pageNo")
    val pageNo: Int = 0,
    @SerializedName("totalCount")
    val totalCount: Int = 0
)

data class FireInformationHeader(
    @SerializedName("resultCode")
    val resultCode: String,
    @SerializedName("resultMsg")
    val resultMsg: String
)

data class FireInformationItems(
    @SerializedName("items")
    val items: List<FireInformation>?,
    @SerializedName("numOfRows")
    val numOfRows: Int,
    @SerializedName("pageNo")
    val pageNo: Int,
    @SerializedName("totalCount")
    val totalCount: Int
)

/**
 * 화재 정보 데이터 (소방서별 접수/진행 현황)
 */
data class FireInformation(
    /** 발생일자 */
    @SerializedName("OCRN_YMD")
    val ocrnYmd: String,
    
    /** 화재접수건수 */
    @SerializedName("FIRE_RCPT_MNB")
    val fireRcptMnb: String,
    
    /** 화재진행건수 */
    @SerializedName("FIRE_PROG_MNB")
    val fireProgMnb: String,
    
    /** 오보처리건수 */
    @SerializedName("FLSRP_PRCS_MNB")
    val flsrpPrcsMnb: String,
    
    /** 허위신고건수 */
    @SerializedName("FALS_DCLR_MNB")
    val falsDclrMnb: String? = "0",
    
    /** 상황종료건수 */
    @SerializedName("STN_END_MNB")
    val stnEndMnb: String,
    
    /** 자체진화건수 */
    @SerializedName("SLF_EXTSH_MNB")
    val slfExtshMnb: String,
    
    /** 소방서센터명 */
    @SerializedName("FRST_CETR_NM")
    val frstCetrNm: String,
    
    /** 소방서센터 ID */
    @SerializedName("FRST_CNTRID")
    val frstCntrid: String? = null,
    
    /** 시도본부소방서센터 명 */
    @SerializedName("SIDO_HQ_FRST_CETR_NM")
    val sidoHqFrstCetrNm: String,
    
    /** 시도본부소방서센터 ID */
    @SerializedName("SIDO_HQ_FRST_CNTRID")
    val sidoHqFrstCntrid: String? = null,
    
    /** 적재일시 (선택) */
    @SerializedName("LOAD_DT")
    val loadDt: String? = null,
    
    /** 위도 (Geocoding으로 설정) */
    val latitude: Double? = null,
    
    /** 경도 (Geocoding으로 설정) */
    val longitude: Double? = null
) {
    /**
     * 화재접수건수를 숫자로 변환
     */
    fun getFireReceiptCount(): Int {
        return fireRcptMnb.toIntOrNull() ?: 0
    }
    
    /**
     * 화재진행건수를 숫자로 변환
     */
    fun getFireProgressCount(): Int {
        return fireProgMnb.toIntOrNull() ?: 0
    }
    
    /**
     * 오보처리건수를 숫자로 변환
     */
    fun getFalseReportProcessCount(): Int {
        return flsrpPrcsMnb.toIntOrNull() ?: 0
    }
    
    /**
     * 허위신고건수를 숫자로 변환
     */
    fun getFalseDeclarationCount(): Int {
        return (falsDclrMnb ?: "0").toIntOrNull() ?: 0
    }
    
    /**
     * 상황종료건수를 숫자로 변환
     */
    fun getSituationEndCount(): Int {
        return stnEndMnb.toIntOrNull() ?: 0
    }
    
    /**
     * 자체진화건수를 숫자로 변환
     */
    fun getSelfExtinguishCount(): Int {
        return slfExtshMnb.toIntOrNull() ?: 0
    }
    
    /**
     * 총 화재 관련 건수 (접수건수 기준)
     */
    fun getTotalFireCount(): Int {
        return getFireReceiptCount()
    }
    
    /**
     * 발생건수 (기존 호환성 유지 - 접수건수 반환)
     */
    @Deprecated("getFireReceiptCount() 사용 권장", ReplaceWith("getFireReceiptCount()"))
    fun getOccurrenceCount(): Int {
        return getFireReceiptCount()
    }
    
    /**
     * 부동산피해금액 (호환성 유지 - 이 API에서는 제공하지 않음)
     */
    @Deprecated("이 API에서는 제공하지 않습니다", level = DeprecationLevel.ERROR)
    fun getRealEstateDamageAmount(): Long {
        return 0L
    }
    
    /**
     * 동산피해금액 (호환성 유지 - 이 API에서는 제공하지 않음)
     */
    @Deprecated("이 API에서는 제공하지 않습니다", level = DeprecationLevel.ERROR)
    fun getPersonalPropertyDamageAmount(): Long {
        return 0L
    }
    
    /**
     * 재산피해소계금액 (호환성 유지 - 이 API에서는 제공하지 않음)
     */
    @Deprecated("이 API에서는 제공하지 않습니다", level = DeprecationLevel.ERROR)
    fun getTotalPropertyDamageAmount(): Long {
        return 0L
    }
    
    /**
     * 날짜를 읽기 쉬운 형식으로 변환 (예: 20180429 -> 2018.04.29)
     */
    fun getFormattedDate(): String {
        return if (ocrnYmd.length == 8) {
            "${ocrnYmd.substring(0, 4)}.${ocrnYmd.substring(4, 6)}.${ocrnYmd.substring(6, 8)}"
        } else {
            ocrnYmd
        }
    }
    
}

