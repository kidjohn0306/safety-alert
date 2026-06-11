package com.safetyalert.app.data.model

import com.google.gson.annotations.SerializedName

/**
 * 긴급재난문자 API 응답 데이터 모델
 * 실제 API 응답: body가 배열로 직접 오는 경우를 처리
 */
data class EmergencyDisasterMessageResponse(
    @SerializedName("header")
    val header: EmergencyDisasterMessageHeader?,
    @SerializedName("body")
    val body: List<EmergencyDisasterMessage>?, // body가 배열로 직접 오는 경우
    @SerializedName("numOfRows")
    val numOfRows: Int = 0,
    @SerializedName("pageNo")
    val pageNo: Int = 0,
    @SerializedName("totalCount")
    val totalCount: Int = 0
)

data class EmergencyDisasterMessageHeader(
    @SerializedName("resultCode")
    val resultCode: String,
    @SerializedName("resultMsg")
    val resultMsg: String
)

/**
 * body가 객체로 감싸져 있는 경우를 위한 백업 구조
 * (일부 API는 {header: {...}, body: {items: [...]}} 형식일 수 있음)
 */
data class EmergencyDisasterMessageItems(
    @SerializedName("items")
    val items: List<EmergencyDisasterMessage>?,
    @SerializedName("numOfRows")
    val numOfRows: Int,
    @SerializedName("pageNo")
    val pageNo: Int,
    @SerializedName("totalCount")
    val totalCount: Int
)

/**
 * 긴급재난문자 데이터
 * 실제 API 응답 필드명에 맞춰 조정 필요
 */
data class EmergencyDisasterMessage(
    /** 발령 시각 (예상: YYYYMMDDHHMM 또는 타임스탬프) */
    @SerializedName("announceTime")
    val announceTime: String? = null,
    
    /** 발령 기관 */
    @SerializedName("announceOrg")
    val announceOrg: String? = null,
    
    /** 메시지 내용 */
    @SerializedName("message")
    val message: String? = null,
    
    /** 지역명 (시도/시군구) */
    @SerializedName("region")
    val region: String? = null,
    
    /** 상세 지역명 */
    @SerializedName("detailRegion")
    val detailRegion: String? = null,
    
    /** 수신 지역명 (공공데이터포털 RCPTN_RGN_NM) */
    @SerializedName("RCPTN_RGN_NM")
    val rcptnRegionName: String? = null,
    
    /** 재난 유형 */
    @SerializedName("disasterType")
    val disasterType: String? = null,
    
    /** 발령 ID */
    @SerializedName("announceId")
    val announceId: String? = null,
    
    /** 위도 (Geocoding으로 설정) */
    val latitude: Double? = null,
    
    /** 경도 (Geocoding으로 설정) */
    val longitude: Double? = null,
    
    /** 추출된 지역명 (파싱된 지역 정보) */
    val extractedRegion: String? = null,
    
    /** 같은 지역 내 재난문자 개수 (지역별 집계 시 설정) */
    val regionMessageCount: Int? = null
) {
    /**
     * 메시지에서 지역명 추출
     * 일반적으로 "[지역명]" 형식으로 포함되어 있음
     */
    fun extractRegionFromMessage(): String? {
        val msg = message ?: return null
        
        // 다양한 패턴 시도
        // 1. [지역명] 패턴
        val bracketPattern = Regex("\\[(.*?)\\]")
        bracketPattern.find(msg)?.let {
            val candidate = it.groupValues[1].trim()
            if (candidate.isNotBlank() && candidate != "기타") return candidate
        }
        
        // 2. 지역명 키워드 추출 (시/도, 시/군/구 등)
        val regionKeywords = listOf("서울", "부산", "대구", "인천", "광주", "대전", "울산", "세종",
            "경기", "강원", "충북", "충남", "전북", "전남", "경북", "경남", "제주")
        
        regionKeywords.forEach { keyword ->
            if (msg.contains(keyword)) {
                // 패턴: (서울|경기)(특별시|광역시|도)?(\s?[가-힣]{1,6}(시|군|구))?
                val pattern = Regex("${keyword}(특별시|광역시|도)?\\s?[가-힣]{0,6}?(시|군|구)?")
                pattern.find(msg)?.let { m ->
                    val value = m.value.replace("\n", " ").trim()
                    if (value.isNotBlank() && value != "기타") return value
                }
                return keyword
            }
        }
        
        // 3. region 필드가 있으면 사용
        val fallback = region ?: detailRegion
        return if (fallback == "기타") null else fallback
    }
    
    /**
     * 발송기관(announceOrg)에서 지역명 추출
     * 예: "서울특별시청", "경기도청", "부산광역시 재난안전대책본부", "대구시청", "수원시청"
     */
    fun extractRegionFromOrg(): String? {
        val org = announceOrg ?: return null
        val orgTrim = org.replace("\n", " ").trim()
        if (orgTrim.isBlank()) return null
        // 중앙부처/전국 단위 기관은 스킵
        val centralKeywords = listOf("중앙재난", "행정안전부", "기상청", "교육부", "보건복지부", "경찰청", "국토교통부")
        if (centralKeywords.any { orgTrim.contains(it) }) return null
        
        // 1) 시/도 전체 명칭 매칭
        val sidoFull = Regex("(서울특별시|부산광역시|대구광역시|인천광역시|광주광역시|대전광역시|울산광역시|세종특별자치시|경기도|강원특별자치도|충청북도|충청남도|전북특별자치도|전라남도|경상북도|경상남도|제주특별자치도)")
        sidoFull.find(orgTrim)?.let { return it.value.replace("특별자치도", "").replace("광역시", "").replace("특별시", "") }
        
        // 2) "OO시청", "OO군청", "OO구청" 형태
        val siGunGu = Regex("([가-힣]{2,10})(시|군|구)청")
        siGunGu.find(orgTrim)?.let { return it.groupValues[1] + it.groupValues[2] }
        
        // 3) "OO시 재난안전대책본부" 등
        val siGunGuAlt = Regex("([가-힣]{2,10})(시|군|구)\\s?.{0,10}(본부|센터|대책본부)")
        siGunGuAlt.find(orgTrim)?.let { return it.groupValues[1] + it.groupValues[2] }
        
        // 4) "OO도청"
        val doCheong = Regex("([가-힣]{2,10})(도)청")
        doCheong.find(orgTrim)?.let { return it.groupValues[1] }
        
        // 5) 키워드 기반 시/도 추정 (마지막 폴백)
        val regionKeywords = listOf("서울", "부산", "대구", "인천", "광주", "대전", "울산", "세종",
            "경기", "강원", "충북", "충남", "전북", "전남", "경북", "경남", "제주")
        regionKeywords.firstOrNull { orgTrim.contains(it) }?.let { return it }
        
        return null
    }
    
    /**
     * 발령 시각을 타임스탬프로 변환
     */
    fun getAnnounceTimestamp(): Long {
        return try {
            announceTime?.let {
                // YYYYMMDDHHMM 형식 가정
                if (it.length >= 12) {
                    val year = it.substring(0, 4).toInt()
                    val month = it.substring(4, 6).toInt()
                    val day = it.substring(6, 8).toInt()
                    val hour = it.substring(8, 10).toInt()
                    val minute = it.substring(10, 12).toInt()
                    
                    java.util.Calendar.getInstance().apply {
                        set(year, month - 1, day, hour, minute, 0)
                    }.timeInMillis
                } else {
                    System.currentTimeMillis()
                }
            } ?: System.currentTimeMillis()
        } catch (e: Exception) {
            System.currentTimeMillis()
        }
    }
    
    /**
     * 발령 시각을 읽기 쉬운 형식으로 변환
     */
    fun getFormattedAnnounceTime(): String {
        return try {
            val timestamp = getAnnounceTimestamp()
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(timestamp))
        } catch (e: Exception) {
            announceTime ?: "알 수 없음"
        }
    }
}

