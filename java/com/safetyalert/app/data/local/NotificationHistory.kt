package com.safetyalert.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 알림 기록 Entity (중복 알림 방지용)
 */
@Entity(tableName = "notification_history")
data class NotificationHistory(
    @PrimaryKey val incidentId: String,
    val notifiedAt: Long = System.currentTimeMillis(), // 알림 발송 시간
    val distance: Double = 0.0, // 사건 발생 시 사용자와의 거리 (km)
    val userLatitude: Double = 0.0, // 알림 발송 시 사용자 위치
    val userLongitude: Double = 0.0
)

