# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build Commands

```bash
# Debug build
./gradlew assembleDebug

# Release build
./gradlew assembleRelease

# Run unit tests
./gradlew test

# Run instrumented tests
./gradlew connectedAndroidTest

# Lint
./gradlew lint
```

JVM target is **17**. Gradle JVM heap is configured to 2048m in `gradle.properties`.

## Required Setup (not committed)

Before building, two files must be present locally:

1. **`local.properties`** — API keys injected into `BuildConfig` and `AndroidManifest.xml`:
   ```
   MAPS_API_KEY=...
   ITS_AUTH_KEY=...
   TRAFFIC_ZONE_AUTH_KEY=...
   FIRE_SERVICE_KEY=...
   DISASTER_SERVICE_KEY=...
   ```

2. **`app/google-services.json`** — Firebase project config (Auth + Firestore).

CI/CD (`.github/workflows/android.yml`) injects these via GitHub Actions secrets.

## Architecture

This is an **offline-first Android app** (Kotlin, MVVM) that aggregates government safety data — fires, traffic incidents, crime statistics, emergency disaster broadcasts — onto a Google Maps overlay, with user incident reporting and push notifications.

### Layer Overview

```
UI (Activities/Fragments)
   └── ViewModels (Coroutines + Flow)
         └── Repositories
               ├── SyncRepository         ← primary data layer; merges Firestore + Room
               ├── OfflineIncidentRepository ← Room cache
               ├── IncidentRepository     ← Firestore CRUD
               ├── ExternalApiIncidentRepository ← converts gov API responses → Incident
               └── [Domain repositories for each API: Fire, Traffic, Disasters, Hospitals]
```

**`SyncRepository`** is the single point of truth for incident streams. It combines online (Firestore) and offline (Room) data, prioritizes Firestore when available, and queues pending user-submitted incidents in Room when offline, flushing them on reconnect.

### External APIs (4 Retrofit instances)

| Base URL | Services |
|---|---|
| `apis.data.go.kr` | Fire info, Emergency hospitals |
| `safetydata.go.kr` | Emergency disaster messages |
| `opendata.koroad.or.kr` | Traffic accident zones |
| `openapi.its.go.kr:9443` | ITS traffic incidents |

Each API has its own Retrofit instance configured in `di/AppModule.kt`, with an OkHttp interceptor that injects auth headers.

### Local Database (Room)

`AppDatabase` has four tables: `incidents`, `crime_statistics`, `notification_history`, `traffic_accident_zones`. Type converters live in `Converters.kt`.

### Notification System

Two parallel mechanisms handle notifications:
- **AlarmManager** (`NotificationAlarmReceiver`) — intervals shorter than 15 minutes
- **WorkManager** (`EnhancedIncidentNotificationWorker`) — intervals of 15+ minutes

User preferences (time window, categories, radius) are persisted via `NotificationSettingsRepository`.

### Dependency Injection

Hilt is used throughout. All repositories, Retrofit instances, Firebase singletons, and system services (NotificationManager, LocationManager) are provided in `di/AppModule.kt`.

### Key Entry Points

- **`MainActivity`** — navigation host; handles deep-link intents from notification taps
- **`FirebaseManager`** — singleton wrapping Firebase Auth + Firestore instances
- **`SyncRepository.getIncidentsStream()`** — start here when tracing map data flow
