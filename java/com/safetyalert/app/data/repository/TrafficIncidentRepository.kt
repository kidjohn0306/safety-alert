package com.safetyalert.app.data.repository

import android.content.Context
import android.util.Log
import com.safetyalert.app.BuildConfig
import com.safetyalert.app.data.model.TrafficIncident
import com.safetyalert.app.data.remote.TrafficIncidentService
import com.safetyalert.app.utils.DistanceCalculator
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrafficIncidentRepository @Inject constructor(
    private val trafficIncidentService: TrafficIncidentService
) {
    companion object {
        private const val TAG = "TrafficIncidentRepo"
        private val AUTH_KEY = BuildConfig.ITS_AUTH_KEY
    }
    
    /**
     * 근처 돌발상황 정보 조회 (교통사고만)
     * @param userLatitude 사용자 위도
     * @param userLongitude 사용자 경도
     * @param radiusKm 반경 (km)
     */
    suspend fun getNearbyTrafficIncidents(
        userLatitude: Double,
        userLongitude: Double,
        radiusKm: Double = 20.0
    ): Result<List<TrafficIncident>> {
        return try {
            Log.d(TAG, "근처 돌발상황 조회: 위치=($userLatitude, $userLongitude), 반경=${radiusKm}km")
            
            // 사용자 위치 기준 경계 영역 계산 (대략적인 경계)
            val minX = userLongitude - (radiusKm / 111.0) // 1도 ≈ 111km
            val maxX = userLongitude + (radiusKm / 111.0)
            val minY = userLatitude - (radiusKm / 111.0)
            val maxY = userLatitude + (radiusKm / 111.0)
            
            Log.d(TAG, "조회 영역: minX=$minX, maxX=$maxX, minY=$minY, maxY=$maxY")
            
            // 먼저 전체 이벤트 조회 시도 (데이터가 더 많을 수 있음)
            var response = trafficIncidentService.getTrafficIncidents(
                apiKey = AUTH_KEY,
                type = "all",
                eventType = "all", // 전체 이벤트 먼저 시도
                minX = minX,
                maxX = maxX,
                minY = minY,
                maxY = maxY,
                getType = "xml"
            )
            
            Log.d(TAG, "HTTP 응답 코드 (eventType='all'): ${response.code()}, 메시지: ${response.message()}")
            
            var xmlString: String? = null
            var incidents: List<TrafficIncident> = emptyList()
            
            if (response.isSuccessful && response.body() != null) {
                xmlString = response.body()?.string()
                if (xmlString != null) {
                    Log.d(TAG, "XML 응답 (eventType='all'): ${xmlString.take(500)}...") // 처음 500자만 로깅
                    incidents = parseTrafficIncidentsXml(xmlString)
                    Log.d(TAG, "전체 이벤트 파싱 결과: ${incidents.size}개")
                }
            }
            
            // 전체 이벤트에서 데이터가 없으면 교통사고만 시도
            if (incidents.isEmpty()) {
                Log.d(TAG, "전체 이벤트에 데이터 없음, eventType='acc' 시도")
                response = trafficIncidentService.getTrafficIncidents(
                    apiKey = AUTH_KEY,
                    type = "all",
                    eventType = "acc", // 교통사고
                    minX = minX,
                    maxX = maxX,
                    minY = minY,
                    maxY = maxY,
                    getType = "xml"
                )
                
                Log.d(TAG, "HTTP 응답 코드 (eventType='acc'): ${response.code()}, 메시지: ${response.message()}")
                
                // 두 번째 호출(acc) 결과 처리
                if (response.isSuccessful && response.body() != null) {
                    val responseBody = response.body()
                    if (responseBody != null) {
                        xmlString = responseBody.string()
                        if (xmlString != null) {
                            Log.d(TAG, "XML 응답 (eventType='acc'): ${xmlString.take(500)}...")
                            incidents = parseTrafficIncidentsXml(xmlString)
                            Log.d(TAG, "교통사고 이벤트 파싱 결과: ${incidents.size}개")
                        }
                    }
                }
            }
            
            // 에러 처리
            if (incidents.isEmpty() && !response.isSuccessful) {
                val errorBody = response.errorBody()?.string()
                Log.e(TAG, "API 호출 실패: ${response.code()} ${response.message()}, 에러 본문: $errorBody")
                // 첫 번째 호출이 성공했으면 그 데이터를 반환, 아니면 에러 반환
                if (incidents.isNotEmpty()) {
                    Log.d(TAG, "이전 호출에서 데이터가 있어 반환합니다: ${incidents.size}개")
                } else {
                    return Result.failure(Exception("API 호출 실패: ${response.code()}"))
                }
            }
            
            // 데이터가 없으면 좌표 없이 전체 조회 시도
            if (incidents.isEmpty()) {
                Log.d(TAG, "좌표 필터 없이 전체 조회 시도")
                val allResponse = trafficIncidentService.getTrafficIncidents(
                    apiKey = AUTH_KEY,
                    type = "all",
                    eventType = "all",
                    minX = null,
                    maxX = null,
                    minY = null,
                    maxY = null,
                    getType = "xml"
                )
                
                if (allResponse.isSuccessful && allResponse.body() != null) {
                    val allXmlString = allResponse.body()?.string()
                    if (allXmlString != null) {
                        Log.d(TAG, "전체 조회 XML 응답: ${allXmlString.take(500)}...")
                        val allIncidents = parseTrafficIncidentsXml(allXmlString)
                        Log.d(TAG, "전체 조회 파싱 결과: ${allIncidents.size}개")
                        
                        // 전체 데이터에서 사용자 반경 내만 필터링
                        incidents = allIncidents.filter { incident ->
                            val incidentLat = incident.latitude
                            val incidentLng = incident.longitude
                            
                            if (incidentLat == null || incidentLng == null) {
                                return@filter false
                            }
                            
                            val distance = DistanceCalculator.calculateDistance(
                                userLatitude, userLongitude,
                                incidentLat, incidentLng
                            )
                            
                            distance <= radiusKm
                        }
                        Log.d(TAG, "전체 조회 후 필터링 결과: ${incidents.size}개")
                    }
                }
            }
            
            Log.d(TAG, "최종 돌발상황 개수: ${incidents.size}개")
            
            // 이미 필터링된 incidents가 있으면 그대로 반환
            // (전체 조회의 경우 이미 필터링했고, 좌표 필터 조회의 경우 API가 이미 필터링함)
            val nearbyIncidents = if (incidents.isEmpty()) {
                // 마지막으로 한 번 더 정확한 거리 필터링 (혹시 모를 경우 대비)
                emptyList()
            } else {
                incidents.filter { incident ->
                    val incidentLat = incident.latitude
                    val incidentLng = incident.longitude
                    
                    if (incidentLat == null || incidentLng == null) {
                        return@filter false
                    }
                    
                    val distance = DistanceCalculator.calculateDistance(
                        userLatitude, userLongitude,
                        incidentLat, incidentLng
                    )
                    
                    distance <= radiusKm
                }
            }
            
            Log.d(TAG, "근처 돌발상황 조회 완료: ${nearbyIncidents.size}개 (반경 ${radiusKm}km 내)")
            Result.success(nearbyIncidents)
            
        } catch (e: Exception) {
            Log.e(TAG, "근처 돌발상황 조회 실패", e)
            Result.failure(e)
        }
    }
    
    /**
     * 돌발상황 정보 조회 (좌표 필터링 없이)
     */
    suspend fun getTrafficIncidents(
        eventType: String = "acc"
    ): Result<List<TrafficIncident>> {
        return try {
            val response = trafficIncidentService.getTrafficIncidents(
                apiKey = AUTH_KEY,
                type = "all",
                eventType = eventType,
                minX = null,
                maxX = null,
                minY = null,
                maxY = null,
                getType = "xml"
            )
            
            Log.d(TAG, "전체 돌발상황 조회 시작: eventType=$eventType")
            
            if (!response.isSuccessful) {
                val errorBody = response.errorBody()?.string()
                Log.e(TAG, "API 호출 실패: ${response.code()}, 에러 본문: $errorBody")
                return Result.failure(Exception("API 호출 실패: ${response.code()}"))
            }
            
            val responseBody = response.body()
            if (responseBody == null) {
                Log.w(TAG, "응답 본문이 null입니다")
                return Result.success(emptyList())
            }
            
            // XML 응답 파싱
            val xmlString = responseBody.string()
            val incidents = parseTrafficIncidentsXml(xmlString)
            Result.success(incidents)
            
        } catch (e: Exception) {
            Log.e(TAG, "돌발상황 조회 실패", e)
            Result.failure(e)
        }
    }
    
    /**
     * XML 응답 파싱
     * 샘플 구조:
     * <response>
     *   <header><resultCode>0</resultCode><resultMsg>SUCCESS</resultMsg></header>
     *   <body>
     *     <totalCount>24</totalCount>
     *     <items>
     *       <item>...</item>
     *     </items>
     *   </body>
     * </response>
     */
    private fun parseTrafficIncidentsXml(xmlString: String): List<TrafficIncident> {
        val incidents = mutableListOf<TrafficIncident>()
        
        try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xmlString))
            
            var eventType = parser.eventType
            var currentIncident: MutableMap<String, String?>? = null
            var inItem = false
            var inHeader = false
            var inBody = false
            var inItems = false
            var resultCode: String? = null
            var resultMsg: String? = null
            
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "header" -> inHeader = true
                            "body" -> inBody = true
                            "items" -> inItems = true
                            "item" -> {
                                inItem = true
                                currentIncident = mutableMapOf()
                            }
                            "resultCode" -> {
                                if (inHeader) {
                                    resultCode = parser.nextText().trim()
                                    if (resultCode != "0") {
                                        Log.e(TAG, "API 오류 코드: $resultCode")
                                    }
                                }
                            }
                            "resultMsg" -> {
                                if (inHeader) {
                                    resultMsg = parser.nextText().trim()
                                    if (resultCode != null && resultCode != "0") {
                                        throw Exception("API 오류: $resultMsg (코드: $resultCode)")
                                    }
                                }
                            }
                            else -> {
                                if (inItem && currentIncident != null) {
                                    val tagName = parser.name
                                    val text = parser.nextText().trim()
                                    currentIncident[tagName] = if (text.isEmpty()) null else text
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        when (parser.name) {
                            "header" -> inHeader = false
                            "body" -> inBody = false
                            "items" -> inItems = false
                            "item" -> {
                                if (currentIncident != null) {
                                    // TrafficIncident 객체 생성
                                    val incident = TrafficIncident(
                                        type = currentIncident["type"],
                                        eventType = currentIncident["eventType"],
                                        eventDetailType = currentIncident["eventDetailType"],
                                        startDate = currentIncident["startDate"],
                                        endDate = currentIncident["endDate"],
                                        coordX = currentIncident["coordX"],
                                        coordY = currentIncident["coordY"],
                                        linkId = currentIncident["linkId"],
                                        roadName = currentIncident["roadName"],
                                        roadNo = currentIncident["roadNo"],
                                        roadDrcType = currentIncident["roadDrcType"],
                                        lanesBlockType = currentIncident["lanesBlockType"],
                                        lanesBlocked = currentIncident["lanesBlocked"],
                                        message = currentIncident["message"]
                                    )
                                    incidents.add(incident)
                                }
                                currentIncident = null
                                inItem = false
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
            
            Log.d(TAG, "XML 파싱 완료: resultCode=$resultCode, resultMsg=$resultMsg, incidents=${incidents.size}개")
            
        } catch (e: Exception) {
            Log.e(TAG, "XML 파싱 실패", e)
            throw e
        }
        
        return incidents
    }
}

