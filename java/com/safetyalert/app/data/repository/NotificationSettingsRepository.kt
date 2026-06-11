package com.safetyalert.app.data.repository

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 알림 설정 저장소 (SharedPreferences)
 */
@Singleton
class NotificationSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences = 
        context.getSharedPreferences("notification_settings", Context.MODE_PRIVATE)
    
    companion object {
        private const val KEY_NOTIFICATION_ENABLED = "notification_enabled"
        private const val KEY_NOTIFICATION_RADIUS = "notification_radius_km"
        private const val KEY_WORKER_INTERVAL = "worker_interval_minutes"
        private const val KEY_IMMEDIATE_NOTIFICATION = "immediate_notification_enabled"
        
        // 기본값
        const val DEFAULT_RADIUS_KM = 5.0
        val AVAILABLE_RADIUS_OPTIONS = listOf(3.0, 5.0, 15.0, 20.0)
        
        // Worker 실행 주기 옵션 (분 단위)
        val WORKER_INTERVAL_5_MIN = 5
        val WORKER_INTERVAL_10_MIN = 10  // 기본값
        val WORKER_INTERVAL_30_MIN = 30
        val WORKER_INTERVAL_60_MIN = 60 // 배터리 최적화
        
        val AVAILABLE_WORKER_INTERVALS = listOf(
            WORKER_INTERVAL_5_MIN,
            WORKER_INTERVAL_10_MIN,
            WORKER_INTERVAL_30_MIN,
            WORKER_INTERVAL_60_MIN
        )
        
        const val DEFAULT_WORKER_INTERVAL = 10  // 기본값: 10분
    }
    
    /**
     * 알림 활성화 여부
     */
    var isNotificationEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATION_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATION_ENABLED, value).apply()
    
    /**
     * 알림 반경 (km)
     */
    var notificationRadiusKm: Double
        get() = prefs.getFloat(KEY_NOTIFICATION_RADIUS, DEFAULT_RADIUS_KM.toFloat()).toDouble()
        set(value) = prefs.edit().putFloat(KEY_NOTIFICATION_RADIUS, value.toFloat()).apply()
    
    /**
     * 사용 가능한 반경 옵션
     */
    fun getAvailableRadiusOptions(): List<Double> = AVAILABLE_RADIUS_OPTIONS
    
    /**
     * Worker 실행 주기 (분)
     */
    var workerIntervalMinutes: Int
        get() = prefs.getInt(KEY_WORKER_INTERVAL, DEFAULT_WORKER_INTERVAL)
        set(value) = prefs.edit().putInt(KEY_WORKER_INTERVAL, value).apply()
    
    /**
     * 즉시 알림 활성화 여부 (위치 변경 시 즉시 체크)
     */
    var isImmediateNotificationEnabled: Boolean
        get() = prefs.getBoolean(KEY_IMMEDIATE_NOTIFICATION, true)
        set(value) = prefs.edit().putBoolean(KEY_IMMEDIATE_NOTIFICATION, value).apply()
    
    /**
     * 사용 가능한 Worker 실행 주기 옵션
     */
    fun getAvailableWorkerIntervals(): List<Int> = AVAILABLE_WORKER_INTERVALS
}

