# SafetyAlertApp 유스케이스 다이어그램 및 전체 로직

## 📊 유스케이스 다이어그램

```
┌─────────────────────────────────────────────────────────────────┐
│                         사용자 (Actor)                           │
└─────────────────────────────────────────────────────────────────┘
                            │
                            │
        ┌───────────────────┼───────────────────┐
        │                   │                   │
        ▼                   ▼                   ▼
┌───────────────┐  ┌───────────────┐  ┌───────────────┐
│   지도/사건     │  │   사건 제보   │  │   즐겨찾기    │
│   조회/필터링  │  │   (온/오프)   │  │   관리        │
└───────────────┘  └───────────────┘  └───────────────┘
        │                   │                   │
        ▼                   ▼                   ▼
┌───────────────┐  ┌───────────────┐  ┌───────────────┐
│   알림 수신    │  │   통계 조회   │  │   계정 관리   │
│   (백그라운드) │  │   (차트)      │  │   (로그인)    │
└───────────────┘  └───────────────┘  └───────────────┘
        │                   │                   │
        └───────────────────┼───────────────────┘
                            │
                            ▼
                ┌───────────────────────┐
                │   데이터 소스          │
                │  - Firestore          │
                │  - 외부 API           │
                │  - Room DB (캐시)     │
                └───────────────────────┘
```

## 🏗️ 전체 아키텍처 및 데이터 흐름

### 1. 화면 구조 (Navigation)

```
MainActivity
├── BottomNavigation (하단 탭)
│   ├── 🗺️ 신고 (nav_map) → MapFragment
│   ├── ⭐ 저장 (nav_bookmark) → BookmarkFragment  
│   ├── 🔔 알림 (nav_alert) → AlertFragment
│   ├── 📊 통계 (nav_stats) → StatsFragment
│   └── 👤 MY (nav_my) → MyPageFragment
│
└── Sub Fragments
    ├── LoginFragment (로그인)
    ├── RegisterFragment (회원가입)
    ├── ReportBottomSheetFragment (사건 제보)
    ├── NoticeFragment (공지사항)
    ├── GradeFragment (나의 등급)
    └── MyReportsFragment (내 제보 내역)
```

### 2. 주요 기능별 로직

#### 📍 지도 화면 (MapFragment)

**주요 기능:**
- 지도 기반 사건 시각화 (Google Maps)
- 카테고리 필터 (전체, 화재, 자연재해, 교통사고, 범죄)
- 시간 필터 (일간, 월간, 연간)
- 범위 필터 (내 주변 10km / 전국 현황)
- 외부 API 데이터 표시 (화재, 자연재해, 교통사고 다발지역)

**데이터 흐름:**
```
사용자 액션 (카테고리/필터 선택)
    ↓
MapViewModel.filterIncidents()
    ↓
SyncRepository.getIncidentsStream()
    ├── Firestore 조회 (사용자 제보 사건)
    └── 외부 API 데이터 변환 (convertExternalApiDataToIncidents)
        ├── FireInformation → Incident
        ├── EmergencyDisasterMessage → Incident
        ├── TrafficAccidentZone → Incident
        └── TrafficIncident → Incident
    ↓
MapViewModel.incidents Flow 업데이트
    ↓
MapFragment.observeViewModel()
    ├── 지도 마커 업데이트
    ├── 사건 목록 업데이트 (RecyclerView)
    └── 외부 API 오버레이 업데이트 (원형/폴리곤)
```

**외부 API 통합:**
- **화재 정보**: 공공데이터포털 화재정보 API
- **자연재해**: 안전디딤돌 긴급재난문자 API
- **교통사고 다발지역**: 도로교통공사 보행자 교통사고 다발지역 API
- **돌발상황**: ITS 돌발상황정보 API

#### 📝 사건 제보 (ReportFragment)

**주요 기능:**
- 온라인/오프라인 제보
- 카테고리 선택 (범죄, 화재, 자연재해, 교통사고, 기타)
- 위치 선택 (현재 위치 / 지도에서 선택)
- 사진 첨부

**데이터 흐름:**
```
사용자 제보 입력
    ↓
ReportViewModel.reportIncident()
    ↓
SyncRepository.reportIncident()
    ├── 온라인: Firestore에 저장
    ├── 오프라인: Room DB에 저장 (isOffline=true)
    └── 동기화 대기
    ↓
Firestore 실시간 리스너 → 자동 업데이트
```

#### ⭐ 즐겨찾기 (BookmarkFragment)

**주요 기능:**
- 사건 즐겨찾기 추가/제거
- 즐겨찾기한 사건 목록 조회

**데이터 흐름:**
```
사용자 즐겨찾기 토글
    ↓
BookmarkViewModel.toggleBookmark()
    ↓
SyncRepository.toggleBookmark()
    ├── Firestore users/{userId}/bookmarks/{incidentId} 업데이트
    └── 로컬 상태 즉시 반영
```

#### 🔔 알림 시스템

**주요 기능:**
- 주기적 근처 사건 알림 (WorkManager / AlarmManager)
- 즉시 알림 (위치 변경 시)
- 알림 기록 관리 (중복 알림 방지)

**알림 스케줄링:**
```
알림 설정 활성화
    ↓
NotificationScheduler.schedulePeriodicNotification()
    ├── 5분/10분: AlarmManager 사용 (정확한 시간)
    ├── 30분/60분: WorkManager 사용 (배터리 최적화)
    └── SCHEDULE_EXACT_ALARM 권한 필요 (Android 12+)
    ↓
주기적 실행
    ├── AlarmManager → NotificationAlarmReceiver
    └── WorkManager → EnhancedIncidentNotificationWorker
    ↓
근처 사건 조회
    ├── 사용자 위치 기준 반경 내 사건 필터링
    └── NotificationHistory 확인 (1시간 이내 알림 제외)
    ↓
알림 발송
    ├── 단일 사건: showIncidentNotification()
    └── 여러 사건: showGroupedIncidentNotification()
```

**즉시 알림:**
```
LocationService (백그라운드 위치 서비스)
    ↓
사용자 위치 변경 감지 (500m 이상 이동)
    ↓
checkForNearbyIncidents()
    ├── 일반 사건 확인 (Firestore)
    └── 보행자 위험지역 확인 (TrafficAccidentZone, 500m 내)
    ↓
신규 사건 발견 시 즉시 알림 발송
```

#### 📊 통계 (StatsFragment)

**주요 기능:**
- 카테고리별 사건 통계 (파이 차트)
- 연도별 통계
- 화재 정보 요약

**데이터 소스:**
- Firestore `incidents_cal` 컬렉션 (실시간 통계)
- Firebase Realtime Database (통계 집계)

#### 👤 마이페이지 (MyPageFragment)

**주요 기능:**
- 로그인/로그아웃
- 알림 설정 (반경, 주기)
- 테스트 기능 (즉시 알림, 테스트 사건 생성)

## 🔄 데이터 레이어 구조

```
┌─────────────────────────────────────────────────────────┐
│                     UI Layer                            │
│  (Fragments, ViewModels, Adapters)                      │
└─────────────────────────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────┐
│                  Repository Layer                       │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐│
│  │ SyncRepo     │  │ FireInfoRepo │  │ DisasterRepo ││
│  │ (통합)       │  │ (화재)       │  │ (재난)       ││
│  └──────────────┘  └──────────────┘  └──────────────┘│
│  ┌──────────────┐  ┌──────────────┐                  │
│  │ TrafficZone  │  │ TrafficIncident│                 │
│  │ Repo         │  │ Repo          │                 │
│  └──────────────┘  └──────────────┘                  │
└─────────────────────────────────────────────────────────┘
         │                    │                    │
         ▼                    ▼                    ▼
┌──────────────┐    ┌──────────────┐    ┌──────────────┐
│   Firestore  │    │  외부 API    │    │  Room DB    │
│   (온라인)    │    │  (공공데이터) │    │  (오프라인)  │
└──────────────┘    └──────────────┘    └──────────────┘
```

## 📱 주요 사용자 시나리오

### 시나리오 1: 근처 사건 조회
```
1. 앱 실행 → MapFragment 표시
2. 사용자 위치 권한 요청 및 획득
3. "내 주변" 탭 선택 (기본값)
4. "교통사고" 카테고리 선택
5. MapViewModel이 데이터 로드
   ├── Firestore에서 사용자 제보 사건 조회
   ├── 외부 API에서 교통사고 다발지역/돌발상황 조회
   └── 모든 데이터를 Incident로 변환하여 통합
6. 지도에 마커/원형 오버레이 표시
7. 하단 BottomSheet에 사건 목록 표시
```

### 시나리오 2: 사건 제보
```
1. 지도 화면에서 "신고" 버튼 클릭
2. ReportBottomSheetFragment 표시
3. 카테고리, 위치, 설명 입력
4. "제보하기" 버튼 클릭
5. SyncRepository.reportIncident() 호출
   ├── 온라인: Firestore에 즉시 저장
   ├── 오프라인: Room DB에 저장 (나중에 동기화)
   └── 통계 업데이트 트리거
6. 지도에 새 마커 즉시 표시
```

### 시나리오 3: 알림 수신
```
1. 사용자가 알림 설정 활성화 (MY 페이지)
2. NotificationScheduler가 주기적 알림 예약
   ├── 5분/10분: AlarmManager 사용
   └── 30분/60분: WorkManager 사용
3. 주기 시간 도래
4. EnhancedIncidentNotificationWorker 실행
5. 사용자 위치 조회
6. 근처 사건 조회 (설정된 반경 내)
7. NotificationHistory와 비교 (중복 방지)
8. 신규 사건 발견 시 알림 발송
   ├── 진동 패턴 적용
   ├── 소리/LED 깜빡임
   └── 알림 클릭 시 지도로 이동
```

### 시나리오 4: 즐겨찾기 추가
```
1. 지도에서 사건 마커 클릭
2. 사건 상세 다이얼로그 표시
3. "즐겨찾기" 버튼 클릭
4. BookmarkViewModel.toggleBookmark() 호출
5. Firestore users/{userId}/bookmarks/{incidentId} 업데이트
6. 로컬 상태 즉시 반영 (별표 아이콘 변경)
7. "저장" 탭에서 즐겨찾기 목록 확인 가능
```

### 시나리오 5: 외부 API 데이터 통합
```
1. 사용자가 "화재" 카테고리 선택
2. MapViewModel.loadTodayFireInformation() 호출
3. FireInformationRepository가 공공데이터포털 API 호출
4. 응답 데이터를 FireInformation 모델로 파싱
5. Geocoding으로 좌표 변환 (주소 → 위도/경도)
6. MapViewModel._fireInformation Flow 업데이트
7. observeExternalApiData() 트리거
8. convertExternalApiDataToIncidents()로 Incident 변환
9. 기존 Firestore 사건과 통합
10. 지도에 화재 마커 표시
11. 사건 목록에 화재 정보 표시
```

## 🔧 기술 스택 및 아키텍처 패턴

### 아키텍처
- **MVVM (Model-View-ViewModel)**: UI와 비즈니스 로직 분리
- **Repository Pattern**: 데이터 소스 추상화
- **Dependency Injection**: Hilt 사용

### 주요 기술
- **UI**: AndroidX, Material Design 3, Navigation Component
- **비동기**: Kotlin Coroutines, Flow
- **데이터베이스**: 
  - Room (로컬 캐시, 오프라인 지원)
  - Firebase Firestore (온라인 동기화)
  - Firebase Realtime Database (통계)
- **지도/위치**: Google Maps SDK, Location Services
- **네트워킹**: Retrofit, OkHttp
- **백그라운드 작업**: WorkManager, AlarmManager
- **알림**: NotificationCompat, NotificationChannels

## 📂 주요 파일 구조

```
app/src/main/java/com/safetyalert/app/
├── MainActivity.kt                    # 메인 액티비티, 네비게이션 관리
├── SafetyAlertApplication.kt         # Application 클래스, Hilt/WorkManager 설정
│
├── ui/
│   ├── main/
│   │   ├── MapFragment.kt            # 지도 화면 (메인)
│   │   ├── ReportFragment.kt         # 사건 제보 화면
│   │   ├── BookmarkFragment.kt       # 즐겨찾기 화면
│   │   ├── AlertFragment.kt          # 알림 화면
│   │   ├── StatsFragment.kt         # 통계 화면
│   │   └── MyPageFragment.kt        # 마이페이지
│   │
│   ├── map/
│   │   └── MapViewModel.kt            # 지도 화면 ViewModel
│   │
│   └── auth/
│       ├── LoginFragment.kt           # 로그인
│       └── RegisterFragment.kt      # 회원가입
│
├── data/
│   ├── Incident.kt                  # 사건 데이터 모델
│   ├── model/                       # 외부 API 데이터 모델
│   │   ├── FireInformation.kt
│   │   ├── EmergencyDisasterMessage.kt
│   │   ├── TrafficAccidentZone.kt
│   │   └── TrafficIncident.kt
│   │
│   ├── repository/                  # Repository 계층
│   │   ├── SyncRepository.kt        # 통합 Repository (Firestore)
│   │   ├── FireInformationRepository.kt
│   │   ├── EmergencyDisasterMessageRepository.kt
│   │   ├── TrafficAccidentZoneRepository.kt
│   │   └── TrafficIncidentRepository.kt
│   │
│   ├── remote/                      # API 서비스
│   │   ├── FireInformationService.kt
│   │   ├── EmergencyDisasterMessageService.kt
│   │   └── TrafficAccidentZoneService.kt
│   │
│   └── local/                       # Room Database
│       ├── AppDatabase.kt
│       ├── IncidentDao.kt
│       └── NotificationHistory.kt
│
├── services/
│   └── LocationService.kt            # 백그라운드 위치 추적
│
├── notification/
│   ├── NotificationManager.kt       # 알림 발송
│   ├── NotificationScheduler.kt     # 알림 스케줄링
│   ├── EnhancedIncidentNotificationWorker.kt  # WorkManager Worker
│   └── NotificationAlarmReceiver.kt # AlarmManager Receiver
│
└── utils/
    ├── DistanceCalculator.kt        # 거리 계산
    ├── GeocodingUtils.kt           # 주소-좌표 변환
    └── Constants.kt                # 상수 정의
```

## 🔄 데이터 동기화 흐름

```
┌──────────────┐
│   Firestore  │ (온라인)
└──────┬───────┘
       │
       │ 실시간 리스너
       ▼
┌──────────────┐
│ SyncRepository│ (통합 관리)
└──────┬───────┘
       │
       ├──► Room DB (로컬 캐시)
       │    ├── 사건 캐시
       │    ├── 알림 기록
       │    └── 오프라인 제보
       │
       └──► ViewModel (상태 관리)
            └──► Fragment (UI 업데이트)
```

## 🎯 핵심 비즈니스 로직

### 1. 사건 필터링 및 통합
- **사용자 제보 사건**: Firestore에서 실시간 조회
- **외부 API 사건**: 공공데이터포털, 안전디딤돌, 도로교통공사, ITS API
- **통합**: 모든 데이터를 `Incident` 모델로 변환하여 통합 관리
- **필터링**: 카테고리, 시간 범위, 거리 기준 필터링

### 2. 알림 시스템
- **주기적 알림**: WorkManager (15분 이상) / AlarmManager (5분, 10분)
- **즉시 알림**: LocationService에서 위치 변경 감지 시
- **중복 방지**: NotificationHistory 테이블로 1시간 내 동일 사건 알림 방지
- **그룹 알림**: 여러 사건 발생 시 요약 알림 표시

### 3. 오프라인 지원
- **오프라인 제보**: Room DB에 저장, 나중에 동기화
- **캐시**: 외부 API 데이터를 Room DB에 캐시 (24시간 유효)
- **동기화**: SyncRepository가 오프라인 데이터를 Firestore에 업로드

### 4. 지도 표시
- **일반 사건**: 클러스터링된 마커 (Google Maps Utils)
- **화재**: 주황색 마커
- **자연재해**: 파란색 마커
- **교통사고 다발지역**: 빨간색 원형/폴리곤 오버레이
- **돌발상황**: 빨간색 마커

## 📊 상태 관리 (State Management)

### ViewModel 상태
- **MapViewModel**: 
  - `incidents`: 사건 목록
  - `selectedType`: 선택된 카테고리
  - `selectedDateFilter`: 시간 필터
  - `isRadiusFilterEnabled`: 반경 필터 활성화 여부
  - `userLocation`: 사용자 현재 위치

### Flow 기반 반응형 아키텍처
- StateFlow를 통한 상태 관리
- Flow.collectLatest로 UI 자동 업데이트
- 여러 Flow 통합 관찰 (`observeExternalApiData`)

## 🔐 권한 및 보안

### 필수 권한
- `ACCESS_FINE_LOCATION`: 정확한 위치 추적
- `ACCESS_COARSE_LOCATION`: 대략적인 위치
- `VIBRATE`: 알림 진동
- `SCHEDULE_EXACT_ALARM`: 정확한 시간 알림 (Android 12+)

### 데이터 보안
- Firebase Authentication으로 사용자 인증
- Firestore 보안 규칙 (사용자별 데이터 접근 제어)
- API 키는 local.properties에 저장 (버전 관리 제외)

---

이 다이어그램과 설명은 SafetyAlertApp의 전체적인 구조와 로직을 보여줍니다.

