package com.safetyalert.app.data.repository

import android.content.Context
import android.util.Log
import com.safetyalert.app.BuildConfig
import com.safetyalert.app.data.model.EmergencyDisasterMessage
import com.safetyalert.app.data.remote.EmergencyDisasterMessageService
import com.safetyalert.app.utils.GeocodingUtils
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 긴급재난문자 Repository
 * 지역 단위로 그룹화하여 처리
 */
@Singleton
class EmergencyDisasterMessageRepository @Inject constructor(
    private val emergencyDisasterMessageService: EmergencyDisasterMessageService
) {
    companion object {
        private const val TAG = "EmergencyDisasterRepo"
        private val SERVICE_KEY = BuildConfig.DISASTER_SERVICE_KEY
    }

    /**
     * 긴급재난문자 조회
     * 
     * @param pageNo 페이지 번호
     * @param numOfRows 한 페이지 결과 수 (일일 제한 100건 고려)
     * @return 긴급재난문자 리스트
     */
    suspend fun getEmergencyDisasterMessages(
        pageNo: Int = 1,
        numOfRows: Int = 100
    ): Result<List<EmergencyDisasterMessage>> {
        return try {
            Log.d(TAG, "긴급재난문자 조회 시작: pageNo=$pageNo, numOfRows=$numOfRows")
            Log.d(TAG, "서비스 키: $SERVICE_KEY")
            
            // 실제 요청 URL 로깅을 위해 인터셉터에서 확인 가능
            // HttpLoggingInterceptor가 BODY 레벨로 설정되어 있어 실제 요청 URL을 볼 수 있음
            val retrofitResponse = emergencyDisasterMessageService.getEmergencyDisasterMessages(
                serviceKey = SERVICE_KEY,
                pageNo = pageNo,
                numOfRows = numOfRows,
                resultType = "json"  // JSON 형식 명시
            )
            
            Log.d(TAG, "HTTP 응답 코드: ${retrofitResponse.code()}")
            Log.d(TAG, "HTTP 응답 메시지: ${retrofitResponse.message()}")
            
            if (!retrofitResponse.isSuccessful) {
                val errorBody = retrofitResponse.errorBody()?.string()
                Log.e(TAG, "HTTP 오류: ${retrofitResponse.code()}, 응답: $errorBody")
                
                // 에러 응답도 로깅
                Log.e(TAG, "에러 응답 상세: ${errorBody}")
                
                return Result.failure(Exception("HTTP 오류: ${retrofitResponse.code()} - ${errorBody}"))
            }
            
            val response = retrofitResponse.body()
            
            if (response == null) {
                // body가 null인 경우에도 errorBody 확인
                val errorBody = retrofitResponse.errorBody()?.string()
                Log.e(TAG, "응답 body가 null입니다. errorBody: $errorBody")
                return Result.failure(Exception("API 응답이 비어있습니다. 에러: $errorBody"))
            }
            
            val header = response.header
            if (header == null) {
                Log.e(TAG, "응답 header가 null입니다. 전체 응답: $response")
                return Result.failure(Exception("API 응답 헤더가 없습니다"))
            }
            
            Log.d(TAG, "API 응답 - resultCode: ${header.resultCode}, resultMsg: ${header.resultMsg}")
            
            // IP 등록 오류 (32) 또는 기타 오류 처리
            if (header.resultCode != "00" && header.resultCode != "0" && header.resultCode != "200") {
                val errorMsg = header.resultMsg
                Log.e(TAG, "긴급재난문자 API 에러: resultCode=${header.resultCode}, resultMsg=$errorMsg")
                
                // IP 등록 오류인 경우 특별 메시지
                if (header.resultCode == "32" || errorMsg.contains("IP", ignoreCase = true)) {
                    return Result.failure(Exception("IP 등록 오류: 공공데이터포털에서 API 키에 IP를 등록해야 합니다. 관리 페이지에서 IP 등록을 확인해주세요."))
                }
                
                return Result.failure(Exception("API 오류 (코드: ${header.resultCode}): $errorMsg"))
            }
            
            // body가 배열로 직접 오는 경우
            val items = response.body ?: emptyList()
            Log.d(TAG, "긴급재난문자 조회 성공: ${items.size}개 항목 (총 ${response.totalCount}개)")
            
            Result.success(items)
        } catch (e: Exception) {
            Log.e(TAG, "긴급재난문자 조회 실패", e)
            Result.failure(e)
        }
    }

    /**
     * 지역별로 그룹화된 긴급재난문자 조회
     * 같은 지역의 메시지는 하나로 합쳐서 반환
     * 
     * @param context Context (Geocoding용)
     * @return 지역별로 그룹화된 메시지 리스트 (지역별 1개)
     */
    suspend fun getEmergencyDisasterMessagesByRegion(
        context: Context,
        pageNo: Int = 1,
        numOfRows: Int = 100
    ): Result<List<EmergencyDisasterMessage>> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            // 1. API에서 데이터 조회
            val messagesResult = getEmergencyDisasterMessages(pageNo, numOfRows)
            val allMessages = messagesResult.getOrNull() ?: return@withContext Result.failure(
                Exception("긴급재난문자 조회 실패")
            )
            
            // 2. RCPTN_RGN_NM 기반 확장: 다지역이면 메시지를 복제하여 지역별로 나눔
            val expandedMessages = allMessages.flatMap { message ->
                val rcptn = message.rcptnRegionName
                val regions = parseRcptnRegions(rcptn)
                if (regions.isNotEmpty()) {
                    regions.map { r -> message.copy(extractedRegion = r) }
                } else listOf(message)
            }

            // 3. 지역명 추출 및 그룹화 (수신지역명 우선, "기타" 회피 및 필드 폴백)
            val regionGroups = expandedMessages.groupBy { message ->
                val fromRcptn = message.extractedRegion
                val fromOrg = message.extractRegionFromOrg()
                val extracted = message.extractRegionFromMessage()
                when {
                    !fromRcptn.isNullOrBlank() && fromRcptn != "기타" -> fromRcptn
                    !fromOrg.isNullOrBlank() && fromOrg != "기타" -> fromOrg
                    !extracted.isNullOrBlank() && extracted != "기타" -> extracted
                    !message.region.isNullOrBlank() && message.region != "기타" -> message.region!!
                    !message.detailRegion.isNullOrBlank() && message.detailRegion != "기타" -> message.detailRegion!!
                    else -> "기타"
                }
            }
            
            Log.d(TAG, "지역별 그룹화 완료: ${regionGroups.size}개 지역")
            
            // 4. 지역별로 하나의 메시지로 합치기 (가장 최근 메시지 기준)
            val regionMessages = regionGroups.map { (region, messages) ->
                // 가장 최근 메시지 선택
                val latestMessage = messages.maxByOrNull { it.getAnnounceTimestamp() }
                    ?: messages.first()
                
                // 지역명 설정 및 좌표 계산
                // 그룹 키가 "기타"인 경우 지오코딩을 시도하지 않음
                val regionName = if (region == "기타") {
                    // 메시지 내부의 다른 필드로 재시도
                    val alt = latestMessage.region ?: latestMessage.detailRegion
                    alt ?: region
                } else region
                
                // 중앙부처/전국 여부
                val isNational = com.safetyalert.app.utils.RegionMapper.isCentralOrg(latestMessage.announceOrg) || regionName == "전국"
                
                // 시/도 중심 좌표 혹은 전국 좌표 폴백
                val centerFromSido = com.safetyalert.app.utils.RegionMapper.getSidoCenter(regionName)
                val coordinates = when {
                    isNational -> com.safetyalert.app.utils.RegionMapper.nationalCenter
                    centerFromSido != null -> centerFromSido
                    // RCPTN 파싱으로 얻은 키는 resolveCoordinates에서 세분화 가능
                    com.safetyalert.app.utils.RegionMapper.resolveCoordinates(regionName) != null -> com.safetyalert.app.utils.RegionMapper.resolveCoordinates(regionName)
                    else -> GeocodingUtils.geocodeAddress(
                        context = context,
                        address = regionName
                    )
                }
                
                latestMessage.copy(
                    extractedRegion = regionName,
                    latitude = coordinates?.first,
                    longitude = coordinates?.second,
                    regionMessageCount = messages.size
                )
            }
            
            // 5. 좌표가 있는 항목만 필터링
            val messagesWithLocation = regionMessages.filter { 
                it.latitude != null && it.longitude != null 
            }
            
            Log.d(TAG, "지역별 메시지 준비 완료: ${messagesWithLocation.size}개 지역 (좌표 있음)")
            
            Result.success(messagesWithLocation)
        } catch (e: Exception) {
            Log.e(TAG, "지역별 긴급재난문자 조회 실패", e)
            Result.failure(e)
        }
    }

    /**
     * RCPTN_RGN_NM 파싱: 다지역 문자열을 표준 지역명 리스트로 변환
     * 예: "부산광역시 전체" -> ["부산"], "경상남도 양산시" -> ["경남 양산시"]
     */
    private fun parseRcptnRegions(rcptn: String?): List<String> {
        if (rcptn.isNullOrBlank()) return emptyList()
        // 구분자 분리 (쉼표, 슬래시 등)
        val parts = rcptn.split(',', '/', '·').map { it.trim() }.filter { it.isNotBlank() }
        if (parts.isEmpty()) return emptyList()
        val cleaned = parts.map { part ->
            part.replace("전체|전역|일부".toRegex(), "").trim()
        }.filter { it.isNotBlank() }
        return cleaned.map { raw ->
            // 시/도 정규화 후 시군구가 없으면 시/도만 반환
            val norm = com.safetyalert.app.utils.RegionMapper.normalizeSidoName(raw) ?: raw
            // 간단 규칙: "서울특별시 강남구" -> "서울 강남구"
            norm
                .replace("특별자치도", "")
                .replace("광역시", "")
                .replace("특별시", "")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }

    /**
     * 오늘 날짜의 긴급재난문자 조회 (지역별 그룹화, 좌표 포함)
     */
    suspend fun getTodayEmergencyDisasterMessagesWithCoordinates(
        context: Context
    ): Result<List<EmergencyDisasterMessage>> {
        return getEmergencyDisasterMessagesByRegion(context, pageNo = 1, numOfRows = 100)
    }
}

