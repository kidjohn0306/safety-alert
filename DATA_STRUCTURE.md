# SafetyAlertApp 데이터 구조 문서

## 📊 데이터 모델 개요

### 1. Incident (기본 사건 데이터)
**테이블**: `incidents` (Room Database)
**저장소**: Firebase Firestore + Room Database (로컬 캐시)

```kotlin
@Entity(tableName = "incidents")
data class Incident(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val type: String,              // fire, crime, accident, disaster, other
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val locationName: String,
    val timestamp: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val reportedBy: String?,
    val source: String,           // "user_report", "api", etc.
    val distance: Double?,        // 사용자로부터의 거리 (km)
    val isBookmarked: Boolean,
    val isOffline: Boolean,
    val lastUpdated: Long
)
```

**사용처**:
- 지도 화면: 마커 표시 (클러스터링 사용)
- 통계 화면: 범죄 통계 계산
- 목록 화면: 사건 목록 표시

---

### 2. FireInformation (화재 정보)
**소스**: 공공데이터포털 API (소방청 화재정보서비스)
**형식**: JSON
**API**: `http://apis.data.go.kr/1661000/FireInformationService/getOcByfrstFireSmrzPcnd`

```kotlin
data class FireInformation(
    val ocrnYmd: String,              // 발생일자 (YYYYMMDD)
    val fireRcptMnb: String,          // 화재접수건수
    val fireProgMnb: String,          // 화재진행건수
    val flsrpPrcsMnb: String,         // 오보처리건수
    val falsDclrMnb: String?,         // 허위신고건수
    val stnEndMnb: String,            // 상황종료건수
    val slfExtshMnb: String,          // 자체진화건수
    val frstCetrNm: String,           // 소방서센터명
    val frstCntrid: String?,          // 소방서센터 ID
    val sidoHqFrstCetrNm: String,     // 시도본부소방서센터 명
    val sidoHqFrstCntrid: String?,    // 시도본부소방서센터 ID
    val loadDt: String?,              // 적재일시
    val latitude: Double?,            // 위도 (Geocoding으로 설정)
    val longitude: Double?            // 경도 (Geocoding으로 설정)
)
```

**표시 조건**: 화재 카테고리 선택 시
**마커 색상**: 주황색 (HUE_ORANGE)
**표시 위치**: 
- 통계 화면: 화재 발생 정보 카드
- 지도 화면: 주황색 마커로 표시

---

## 🗄️ 데이터 저장소 구조

### Room Database (로컬 데이터베이스)
- **테이블 1**: `incidents` - 사건 정보 캐시
- **테이블 2**: `crime_statistics` - 범죄 통계 (사용 안 함)

### Firebase
- **Firestore**: 
  - `incidents` 컬렉션 - 사건 정보 (온라인)
  - `incidents_cal/{year}` - 연도별 카테고리별 통계 (2018-2024)
  
- **Realtime Database**:
  - `statistics/region` - 지역별 통계
  - `statistics/time` - 시간대별 통계
  - `statistics/day` - 요일별 통계

### 외부 API
- **공공데이터포털** (소방청): 화재 정보

---

## 📁 Repository 구조

```
data/repository/
├── IncidentRepository.kt          # Firestore에서 사건 조회
├── OfflineIncidentRepository.kt  # Room DB 조회/저장
├── SyncRepository.kt             # 온라인/오프라인 동기화
├── FireInformationRepository.kt  # 화재 정보 API
├── FavoriteRepository.kt         # 즐겨찾기 관리
└── LocationRepository.kt         # 위치 계산 유틸리티
```

---

## 🎯 데이터 흐름

### 1. 사건 정보 (Incident)
```
Firebase Firestore → IncidentRepository → SyncRepository → MapViewModel → MapFragment
                                      ↓
                              Room DB (캐시)
```

### 2. 화재 정보 (FireInformation)
```
공공데이터포털 API → FireInformationRepository → Geocoding → MapViewModel → MapFragment
                                                            ↓
                                                    StatsViewModel → StatsFragment
```

---

## 🔑 주요 상수

```kotlin
// 사건 유형
TYPE_FIRE = "fire"        → "화재"
TYPE_CRIME = "crime"      → "범죄"
TYPE_ACCIDENT = "accident" → "교통사고"
TYPE_DISASTER = "disaster" → "자연재해"
TYPE_OTHER = "other"      → "기타"
TYPE_ALL = "all"          → "전체"

// 날짜 필터
FILTER_DAY = "일간"
FILTER_WEEK = "주간"
FILTER_MONTH = "월간"
FILTER_YEAR = "연간"
```

---

## 🗺️ 지도 마커 표시 로직

### 마커 종류
1. **Incident 마커** (클러스터링)
   - 항상 표시
   - 타입별 색상 (화재=주황, 범죄=빨강, 사고=노랑, 재난=파랑, 기타=회색)
   - 클러스터링 사용

2. **화재 마커** (FireInformation)
   - 조건: 화재 카테고리 선택 시
   - 색상: 주황색
   - Geocoding으로 좌표 변환

---

## 📈 통계 데이터 구조

### Firebase Realtime Database
```
statistics/
├── region/
│   ├── 서울특별시: {count: 100}
│   ├── 부산광역시: {count: 80}
│   └── ...
├── time/
│   ├── 0: {count: 10}    // 0시~1시
│   ├── 1: {count: 15}    // 1시~2시
│   └── ...
└── day/
    ├── 월요일: {count: 50}
    ├── 화요일: {count: 45}
    └── ...
```

### Firestore
```
incidents_cal/
├── 2018/
│   ├── 화재: 100
│   ├── 범죄: 200
│   └── ...
├── 2019/
│   └── ...
└── 2024/
    └── ...
```

---

## 🔄 데이터 동기화

### SyncRepository 역할
- Firebase ↔ Room DB 동기화
- 오프라인 모드 지원
- 즐겨찾기 동기화
- 반경 필터링 (10km 기본)

---

## 📝 주요 파일 위치

```
app/src/main/java/com/safetyalert/app/
├── data/
│   ├── Incident.kt                      # 기본 사건 모델
│   ├── local/                           # Room Database
│   │   ├── AppDatabase.kt
│   │   ├── IncidentDao.kt
│   │   └── ...
│   ├── model/                           # API 응답 모델
│   │   ├── FireInformation.kt
│   │   └── User.kt
│   ├── remote/                          # API 서비스
│   │   └── FireInformationService.kt
│   └── repository/                      # 데이터 저장소
│       ├── IncidentRepository.kt
│       ├── FireInformationRepository.kt
│       └── SyncRepository.kt
└── ui/
    ├── main/
    │   ├── MapFragment.kt               # 지도 화면
    │   └── StatsFragment.kt              # 통계 화면
    └── map/
        └── MapViewModel.kt               # 지도 ViewModel
```

