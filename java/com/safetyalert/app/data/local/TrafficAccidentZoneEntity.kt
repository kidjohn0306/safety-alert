package com.safetyalert.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 교통사고 다발지역 정보 Entity (Room DB 캐싱용)
 */
@Entity(tableName = "traffic_accident_zones")
data class TrafficAccidentZoneEntity(
    @PrimaryKey
    val uniqueId: String, // "${afosFid}_${spotCd}" 형식으로 고유 ID 생성
    
    /** 다발지역 FID */
    val afosFid: Long?,
    
    /** 다발지역 ID (기간 코드) */
    val afosId: String?,
    
    /** 법정동코드 */
    val bjdCd: String?,
    
    /** 지점코드 */
    val spotCd: String?,
    
    /** 시도시군구명 */
    val sidoSggNm: String?,
    
    /** 지점명 */
    val spotNm: String?,
    
    /** 사고건수 */
    val occrrncCnt: Int = 0,
    
    /** 사상자수 */
    val casltCnt: Int = 0,
    
    /** 사망자수 */
    val dthDnvCnt: Int = 0,
    
    /** 중상자수 */
    val seDnvCnt: Int = 0,
    
    /** 경상자수 */
    val slDnvCnt: Int = 0,
    
    /** 부상신고자수 */
    val wndDnvCnt: Int = 0,
    
    /** 경도 */
    val longitude: Double?,
    
    /** 위도 */
    val latitude: Double?,
    
    /** 다발지역 폴리곤 정보 (JSON) */
    val geomJson: String?,
    
    /** 캐시 저장 시간 */
    val cachedAt: Long = System.currentTimeMillis(),
    
    /** 기간 코드 (캐시 만료 관리용) */
    val periodCode: String
) {
    /**
     * TrafficAccidentZone 모델로 변환
     */
    fun toTrafficAccidentZone(): com.safetyalert.app.data.model.TrafficAccidentZone {
        return com.safetyalert.app.data.model.TrafficAccidentZone(
            afosFid = afosFid,
            afosId = afosId,
            bjdCd = bjdCd,
            spotCd = spotCd,
            sidoSggNm = sidoSggNm,
            spotNm = spotNm,
            occrrncCnt = occrrncCnt,
            casltCnt = casltCnt,
            dthDnvCnt = dthDnvCnt,
            seDnvCnt = seDnvCnt,
            slDnvCnt = slDnvCnt,
            wndDnvCnt = wndDnvCnt,
            loCrd = longitude?.toString(),
            laCrd = latitude?.toString(),
            geomJson = geomJson
        )
    }
    
    companion object {
        /**
         * TrafficAccidentZone 모델에서 Entity로 변환
         */
        fun fromTrafficAccidentZone(
            zone: com.safetyalert.app.data.model.TrafficAccidentZone,
            periodCode: String
        ): TrafficAccidentZoneEntity {
            return TrafficAccidentZoneEntity(
                uniqueId = "${zone.afosFid}_${zone.spotCd}",
                afosFid = zone.afosFid,
                afosId = zone.afosId,
                bjdCd = zone.bjdCd,
                spotCd = zone.spotCd,
                sidoSggNm = zone.sidoSggNm,
                spotNm = zone.spotNm,
                occrrncCnt = zone.occrrncCnt,
                casltCnt = zone.casltCnt,
                dthDnvCnt = zone.dthDnvCnt,
                seDnvCnt = zone.seDnvCnt,
                slDnvCnt = zone.slDnvCnt,
                wndDnvCnt = zone.wndDnvCnt,
                longitude = zone.longitude,
                latitude = zone.latitude,
                geomJson = zone.geomJson,
                periodCode = periodCode
            )
        }
    }
}

