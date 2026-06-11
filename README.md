# SafetyAlertApp

안전/사건 정보를 지도와 리스트로 제공하고, 사용자가 사건을 제보하고 즐겨찾기/알림을 받을 수 있는 Android 앱입니다.

## 주요 기능
- 지도 기반 사건 시각화(Google Maps)
- 카테고리/기간 필터 및 주변/전국 보기
- 사건 리스트/요약 통계, 즐겨찾기, 공유
- 사건 제보(온라인/오프라인 지원, 동기화)
- 백그라운드 위치 추적 서비스(옵션)
- 오프라인 캐시(Room) 및 온라인 연동(Firebase Firestore)

## 기술 스택
- Kotlin, AndroidX, Material Components
- Hilt(DI), Navigation, ViewBinding/DataBinding
- Firebase(Auth/Firestore), Google Maps/Location
- Room(Database), Coroutines/Flow
- CI: GitHub Actions

## 프로젝트 구조(요약)
- `app/src/main/java/com/safetyalert/app/`
  - `ui/` UI 레이어(Fragments, Adapters)
  - `ui/map/MapViewModel.kt` 지도/리스트 상태 관리
  - `data/` 데이터 도메인(Entity, Repository, Local/Remote)
  - `data/repository/` 온라인/오프라인/동기화 리포지토리
  - `data/local/` Room DB/DAO
  - `di/AppModule.kt` 의존성 주입 설정(Hilt)
  - `services/LocationService.kt` 백그라운드 위치 서비스
  - `utils/` 공용 유틸/상수
  - `notification/` 알림 관련
- `app/src/main/AndroidManifest.xml` 매니페스트(Manifest Placeholders 사용)

## 빠른 시작
### 1) 필수 키 준비
- Google Maps API Key
- Firebase `google-services.json` (Android 앱 등록 후 다운로드)

### 2) 로컬 개발 환경 설정
1. `app/google-services.json` 파일을 추가합니다.
2. 루트의 `local.properties`에 지도 키를 추가합니다(커밋 금지 파일):
```
MAPS_API_KEY=YOUR_REAL_MAPS_API_KEY
```
3. 빌드/실행:
```
./gradlew assembleDebug
```

앱은 Gradle Manifest Placeholder를 통해 `MAPS_API_KEY`를 매니페스트로 주입합니다. Firebase 키는 `google-services.json`에서 자동 사용됩니다.

### 3) API 키 보안 권장 설정
- Google Cloud 콘솔에서 Maps 키를 Android 앱으로 제한(패키지명 + 앱 서명 SHA-1)
- 필요 시 키 로테이션을 고려(로컬/CI 시크릿 값만 교체)

## CI/CD(GitHub Actions)
- 워크플로우: `.github/workflows/android.yml`
- 리포지토리 시크릿 설정(Settings → Secrets and variables → Actions)
  - `MAPS_API_KEY`: Google Maps API Key
  - `GOOGLE_SERVICES_JSON`(선택): `google-services.json`을 base64로 인코딩한 문자열
    - macOS/Linux: `base64 -i app/google-services.json | pbcopy` 또는 `cat app/google-services.json | base64 -w 0`
    - Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("app\google-services.json"))`
- 빌드 명령:
  - CI에서: `./gradlew assembleDebug -PMAPS_API_KEY=$MAPS_API_KEY`
  - 성공 시 `Artifacts`에 `app-debug.apk` 업로드

## 아키텍처 개요
- 단방향 데이터 흐름: Repository → ViewModel(Flow) → UI(Fragment)
- 온라인/오프라인 통합 스트림: `SyncRepository`
  - 온라인 우선 수신(성공 시 로컬 캐시 저장)
  - 실패 시 오프라인 캐시로 폴백
- 제보/동기화: 오프라인 생성 건은 네트워크 복구 시 업로드

### 주요 컴포넌트
- `IncidentRepository`: Firestore 조회/제보/북마크 토글
- `OfflineIncidentRepository`: Room 캐시/오프라인 데이터 관리
- `SyncRepository`: 온라인/오프라인 병합/동기화/에러 폴백
- `MapViewModel`: 필터/사용자 위치/사건 목록 상태 관리
- `LocationService`: Foreground Service로 실시간 위치 업데이트

## 빌드 설정 메모
- Gradle `defaultConfig.manifestPlaceholders`로 `MAPS_API_KEY` 전달
- Navigation/Room/Hilt/Coroutines 등 버전은 `app/build.gradle` 참고
- Lint는 기본 실패 중단 비활성화(릴리즈 시 정책에 맞게 조정 권장)

## 문제 해결(Troubleshooting)
- 지도에 타일/마커가 보이지 않음
  - `local.properties`의 `MAPS_API_KEY` 확인
  - Google Cloud 콘솔에서 앱 제한(패키지명/SHA-1) 설정 확인
- Firebase 초기화 오류
  - `app/google-services.json` 위치/내용 확인
  - Firebase 콘솔에 등록된 패키지명이 앱과 동일한지 확인
- 위치 권한 거부 시 기본 위치로 이동(서울역)
  - 권한 허용 후 GPS 버튼으로 현재 위치 이동

## 라이선스
- 본 저장소의 소스는 프로젝트 요구사항에 따라 사용됩니다. 외부 라이브러리 라이선스는 각 프로젝트를 참고하세요.
