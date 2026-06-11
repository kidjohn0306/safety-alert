package com.safetyalert.app.di

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.safetyalert.app.data.local.AppDatabase
import com.safetyalert.app.data.remote.FireInformationService
import com.safetyalert.app.data.repository.IncidentRepository
import com.safetyalert.app.data.repository.OfflineIncidentRepository
import com.safetyalert.app.data.repository.SyncRepository
import com.safetyalert.app.data.repository.LocationRepository
import com.safetyalert.app.data.repository.FavoriteRepository
import com.safetyalert.app.data.repository.FireInformationRepository
import com.safetyalert.app.data.repository.NotificationSettingsRepository
import com.safetyalert.app.data.repository.ExternalApiIncidentRepository
import com.safetyalert.app.notification.NotificationTestHelper
import com.safetyalert.app.utils.NetworkMonitor
import com.safetyalert.app.utils.ImageLoader
import com.safetyalert.app.utils.MemoryManager
import com.safetyalert.app.utils.PerformanceMonitor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore {
        return FirebaseFirestore.getInstance()
    }

    @Provides
    @Singleton
    fun provideIncidentRepository(firestore: FirebaseFirestore): IncidentRepository {
        return IncidentRepository(firestore)
    }

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return AppDatabase.getDatabase(context)
    }

    @Provides
    @Singleton
    fun provideOfflineIncidentRepository(database: AppDatabase): OfflineIncidentRepository {
        return OfflineIncidentRepository(database)
    }

    @Provides
    @Singleton
    fun provideLocationRepository(): LocationRepository {
        return LocationRepository()
    }

    @Provides
    @Singleton
    fun provideNetworkMonitor(@ApplicationContext context: Context): NetworkMonitor {
        return NetworkMonitor(context)
    }

    @Provides
    @Singleton
    fun provideSyncRepository(
        onlineRepository: IncidentRepository,
        offlineRepository: OfflineIncidentRepository,
        favoriteRepository: FavoriteRepository
    ): SyncRepository {
        return SyncRepository(onlineRepository, offlineRepository, favoriteRepository)
    }

    @Provides
    @Singleton
    fun provideFavoriteRepository(): FavoriteRepository {
        return FavoriteRepository()
    }

    @Provides
    @Singleton
    fun provideImageLoader(): ImageLoader {
        return ImageLoader()
    }

    @Provides
    @Singleton
    fun provideNotificationManager(@ApplicationContext context: Context): com.safetyalert.app.notification.AppNotificationManager {
        return com.safetyalert.app.notification.AppNotificationManager(context)
    }

    @Provides
    @Singleton
    fun provideMemoryManager(
        @ApplicationContext context: Context,
        imageLoader: ImageLoader,
        notificationManager: com.safetyalert.app.notification.AppNotificationManager
    ): MemoryManager {
        return MemoryManager(context, imageLoader, notificationManager)
    }

    @Provides
    @Singleton
    fun provideNotificationScheduler(
        @ApplicationContext context: Context,
        notificationSettingsRepository: com.safetyalert.app.data.repository.NotificationSettingsRepository
    ): com.safetyalert.app.notification.NotificationScheduler {
        return com.safetyalert.app.notification.NotificationScheduler(context, notificationSettingsRepository)
    }

    @Provides
    @Singleton
    fun providePerformanceMonitor(
        @ApplicationContext context: Context,
        memoryManager: MemoryManager
    ): PerformanceMonitor {
        return PerformanceMonitor(context, memoryManager)
    }

    @Provides
    @Singleton
    fun provideGson(): Gson {
        return GsonBuilder()
            .setLenient()
            .create()
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
        
        // 공공데이터포털 API 호환성을 위한 헤더 인터셉터
        val headerInterceptor = okhttp3.Interceptor { chain ->
            val originalRequest = chain.request()
            val requestWithHeaders = originalRequest.newBuilder()
                .header("User-Agent", "SafetyAlertApp/Android")
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .build()
            chain.proceed(requestWithHeaders)
        }
        
        return OkHttpClient.Builder()
            .addInterceptor(headerInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(
        okHttpClient: OkHttpClient,
        gson: Gson
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl("http://apis.data.go.kr/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }
    
    /**
     * 안전데이터 API용 Retrofit 인스턴스 (별도 베이스 URL)
     */
    @Provides
    @Singleton
    @Named("SafetyDataRetrofit")
    fun provideSafetyDataRetrofit(
        okHttpClient: OkHttpClient,
        gson: Gson
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://www.safetydata.go.kr/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }
    
    /**
     * 한국도로공사 API용 Retrofit 인스턴스 (별도 베이스 URL)
     */
    @Provides
    @Singleton
    @Named("KoroadRetrofit")
    fun provideKoroadRetrofit(
        okHttpClient: OkHttpClient,
        gson: Gson
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://opendata.koroad.or.kr/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }
    
    /**
     * ITS 돌발상황정보 API용 Retrofit 인스턴스 (별도 베이스 URL)
     */
    @Provides
    @Singleton
    @Named("ITSRetrofit")
    fun provideITSRetrofit(
        okHttpClient: OkHttpClient,
        gson: Gson
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://openapi.its.go.kr:9443/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @Provides
    @Singleton
    fun provideFireInformationService(retrofit: Retrofit): FireInformationService {
        return retrofit.create(FireInformationService::class.java)
    }
    
    @Provides
    @Singleton
    fun provideEmergencyDisasterMessageService(
        @Named("SafetyDataRetrofit") retrofit: Retrofit
    ): com.safetyalert.app.data.remote.EmergencyDisasterMessageService {
        return retrofit.create(com.safetyalert.app.data.remote.EmergencyDisasterMessageService::class.java)
    }
    
    @Provides
    @Singleton
    fun provideEmergencyDisasterMessageRepository(
        emergencyDisasterMessageService: com.safetyalert.app.data.remote.EmergencyDisasterMessageService
    ): com.safetyalert.app.data.repository.EmergencyDisasterMessageRepository {
        return com.safetyalert.app.data.repository.EmergencyDisasterMessageRepository(emergencyDisasterMessageService)
    }

    @Provides
    @Singleton
    fun provideFireInformationRepository(
        fireInformationService: FireInformationService
    ): FireInformationRepository {
        return FireInformationRepository(fireInformationService)
    }
    
    @Provides
    @Singleton
    fun provideTrafficAccidentZoneService(
        @Named("KoroadRetrofit") retrofit: Retrofit
    ): com.safetyalert.app.data.remote.TrafficAccidentZoneService {
        return retrofit.create(com.safetyalert.app.data.remote.TrafficAccidentZoneService::class.java)
    }
    
    @Provides
    @Singleton
    fun provideTrafficAccidentZoneRepository(
        trafficAccidentZoneService: com.safetyalert.app.data.remote.TrafficAccidentZoneService
    ): com.safetyalert.app.data.repository.TrafficAccidentZoneRepository {
        return com.safetyalert.app.data.repository.TrafficAccidentZoneRepository(trafficAccidentZoneService)
    }
    
    @Provides
    @Singleton
    fun provideTrafficIncidentService(
        @Named("ITSRetrofit") retrofit: Retrofit
    ): com.safetyalert.app.data.remote.TrafficIncidentService {
        return retrofit.create(com.safetyalert.app.data.remote.TrafficIncidentService::class.java)
    }
    
    @Provides
    @Singleton
    fun provideTrafficIncidentRepository(
        trafficIncidentService: com.safetyalert.app.data.remote.TrafficIncidentService
    ): com.safetyalert.app.data.repository.TrafficIncidentRepository {
        return com.safetyalert.app.data.repository.TrafficIncidentRepository(trafficIncidentService)
    }
    
    @Provides
    @Singleton
    fun provideEmergencyHospitalService(
        retrofit: Retrofit
    ): com.safetyalert.app.data.remote.EmergencyHospitalService {
        return retrofit.create(com.safetyalert.app.data.remote.EmergencyHospitalService::class.java)
    }
    
    @Provides
    @Singleton
    fun provideEmergencyHospitalRepository(
        emergencyHospitalService: com.safetyalert.app.data.remote.EmergencyHospitalService
    ): com.safetyalert.app.data.repository.EmergencyHospitalRepository {
        return com.safetyalert.app.data.repository.EmergencyHospitalRepository(emergencyHospitalService)
    }
    
    @Provides
    @Singleton
    fun provideNotificationSettingsRepository(
        @ApplicationContext context: Context
    ): NotificationSettingsRepository {
        return NotificationSettingsRepository(context)
    }
    
    @Provides
    @Singleton
    fun provideExternalApiIncidentRepository(
        fireInformationRepository: FireInformationRepository,
        incidentRepository: IncidentRepository
    ): ExternalApiIncidentRepository {
        return ExternalApiIncidentRepository(fireInformationRepository, incidentRepository)
    }
    
    @Provides
    @Singleton
    fun provideNotificationTestHelper(
        @ApplicationContext context: Context,
        incidentRepository: IncidentRepository,
        locationRepository: LocationRepository,
        appNotificationManager: com.safetyalert.app.notification.AppNotificationManager,
        notificationSettingsRepository: NotificationSettingsRepository
    ): NotificationTestHelper {
        return NotificationTestHelper(context, incidentRepository, locationRepository, appNotificationManager, notificationSettingsRepository)
    }
}
