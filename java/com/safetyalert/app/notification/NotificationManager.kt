package com.safetyalert.app.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.safetyalert.app.R
import com.safetyalert.app.data.Incident
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        private const val CHANNEL_ID_INCIDENT = "incident_notifications"
        private const val CHANNEL_ID_SAFETY = "safety_notifications"
        private const val NOTIFICATION_ID_INCIDENT = 1000
        private const val NOTIFICATION_ID_SAFETY = 2000
        private const val NOTIFICATION_ID_GROUP = 9999 // 그룹 알림 ID
        private const val GROUP_KEY_INCIDENTS = "com.safetyalert.app.INCIDENT_GROUP"
    }

    init {
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // 사건 알림 채널
            val incidentChannel = NotificationChannel(
                CHANNEL_ID_INCIDENT,
                "사건 알림",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "근처에서 발생한 사건에 대한 알림"
                enableVibration(true)
                setShowBadge(true)
            }

            // 안전 알림 채널
            val safetyChannel = NotificationChannel(
                CHANNEL_ID_SAFETY,
                "안전 알림",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "안전 점수 및 일반적인 안전 정보 알림"
                enableVibration(false)
                setShowBadge(true)
            }

            notificationManager.createNotificationChannel(incidentChannel)
            notificationManager.createNotificationChannel(safetyChannel)
        }
    }

    fun showIncidentNotification(incident: Incident) {
        val intent = Intent().apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("incident_id", incident.id)
            putExtra("latitude", incident.latitude)
            putExtra("longitude", incident.longitude)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            incident.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 진동 패턴: 0, 500, 200, 500, 200, 500 (0.5초 진동, 0.2초 대기, 반복)
        val vibratePattern = longArrayOf(0, 500, 200, 500, 200, 500)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_INCIDENT)
            .setSmallIcon(R.drawable.ic_alert_circle)
            .setContentTitle("🚨 근처 사건 발생")
            .setContentText("${incident.type}: ${incident.title}")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${incident.description}\n\n위치: ${incident.address}")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setGroup(GROUP_KEY_INCIDENTS) // 그룹에 추가
            .setVibrate(vibratePattern) // 진동 패턴 설정
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_LIGHTS) // 소리 및 LED 깜빡임
            .build()

        notificationManager.notify(NOTIFICATION_ID_INCIDENT + incident.id.hashCode(), notification)
    }
    
    /**
     * 여러 사건을 그룹 알림으로 표시
     */
    fun showGroupedIncidentNotification(incidents: List<Incident>) {
        if (incidents.isEmpty()) return
        
        // 여러 사건이 있을 때는 그룹 알림 표시
        if (incidents.size > 1) {
            // 그룹 요약 알림 생성
            val groupSummary = NotificationCompat.InboxStyle()
                .setBigContentTitle("🚨 근처에서 ${incidents.size}건의 사건 발생")
            
            incidents.take(5).forEach { incident -> // 최대 5개만 표시
                val category = com.safetyalert.app.data.Incident.getCategoryFromType(incident.type)
                groupSummary.addLine("• $category: ${incident.title}")
            }
            
            if (incidents.size > 5) {
                groupSummary.addLine("...외 ${incidents.size - 5}건")
            }
            
            // 지도로 이동하는 Intent
            val intent = Intent().apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra("tab", "map")
                putExtra("show_incidents", true)
            }
            
            val pendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID_GROUP,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            
            val groupNotification = NotificationCompat.Builder(context, CHANNEL_ID_INCIDENT)
                .setSmallIcon(R.drawable.ic_alert_circle)
                .setContentTitle("🚨 근처에서 ${incidents.size}건의 사건 발생")
                .setContentText("지도에서 확인하세요")
                .setStyle(groupSummary)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setGroup(GROUP_KEY_INCIDENTS)
                .setGroupSummary(true) // 그룹 요약으로 설정
                .build()
            
            notificationManager.notify(NOTIFICATION_ID_GROUP, groupNotification)
        }
        
        // 각 사건에 대한 개별 알림도 표시 (사용자가 펼쳤을 때 보임)
        incidents.forEach { incident ->
            showIncidentNotification(incident)
        }
    }

    fun showSafetyScoreNotification(score: Int, level: String) {
        val intent = Intent().apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("tab", "stats")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val emoji = when (level) {
            "매우안전" -> "🟢"
            "안전" -> "🔵"
            "보통" -> "🟡"
            "주의" -> "🟠"
            else -> "🔴"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_SAFETY)
            .setSmallIcon(R.drawable.ic_nav_stats)
            .setContentTitle("$emoji 안전 점수 업데이트")
            .setContentText("현재 안전 점수: ${score}점 ($level)")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(NOTIFICATION_ID_SAFETY, notification)
    }

    fun showNearbyIncidentAlert(incidentCount: Int, radius: Double) {
        val intent = Intent().apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("tab", "report")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_INCIDENT)
            .setSmallIcon(R.drawable.ic_alert_circle)
            .setContentTitle("⚠️ 주변 사건 알림")
            .setContentText("${radius}km 내에 ${incidentCount}건의 사건이 발생했습니다")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(NOTIFICATION_ID_INCIDENT, notification)
    }

    fun cancelNotification(notificationId: Int) {
        notificationManager.cancel(notificationId)
    }

    fun cancelAllNotifications() {
        notificationManager.cancelAll()
    }

    fun showMemoryCleanupNotification() {
        val intent = Intent().apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_SAFETY)
            .setSmallIcon(R.drawable.ic_nav_stats)
            .setContentTitle("🧹 메모리 정리 완료")
            .setContentText("앱 성능이 최적화되었습니다")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(3000, notification)
    }
    
    /**
     * 교통사고 다발지역 알림 표시
     */
    fun showTrafficAccidentZoneNotification(
        zone: com.safetyalert.app.data.model.TrafficAccidentZone,
        title: String,
        message: String,
        distance: Double
    ) {
        val intent = Intent().apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("tab", "map")
            putExtra("show_traffic_accident", true)
            putExtra("zone_latitude", zone.latitude)
            putExtra("zone_longitude", zone.longitude)
        }

        val zoneId = "traffic_zone_${zone.afosFid}_${zone.spotCd}"
        val pendingIntent = PendingIntent.getActivity(
            context,
            zoneId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val distanceInMeters = (distance * 1000).toInt()
        val safetyGrade = zone.getSafetyGrade()
        val emoji = when (safetyGrade) {
            "매우 위험" -> "🔴"
            "위험" -> "🟠"
            "주의" -> "🟡"
            else -> "🟢"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_INCIDENT)
            .setSmallIcon(R.drawable.ic_alert_circle)
            .setContentTitle("$emoji $title")
            .setContentText("${zone.getFormattedSpotName()}에서 ${distanceInMeters}m 떨어진 위치")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(message)
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setGroup(GROUP_KEY_INCIDENTS)
            .build()

        notificationManager.notify(NOTIFICATION_ID_INCIDENT + zoneId.hashCode(), notification)
    }
}