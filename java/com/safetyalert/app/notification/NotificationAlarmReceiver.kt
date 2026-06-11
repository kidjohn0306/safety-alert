package com.safetyalert.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

/**
 * AlarmManager에 의해 트리거되는 BroadcastReceiver
 * 15분 미만의 간격으로 알림 Worker를 실행하기 위해 사용
 */
class NotificationAlarmReceiver : BroadcastReceiver() {
    
    companion object {
        private const val TAG = "NotificationAlarmReceiver"
        private const val ACTION_NOTIFICATION_CHECK = "com.safetyalert.app.NOTIFICATION_CHECK"
        private const val REQUEST_CODE_ALARM = 1001
    }
    
    override fun onReceive(context: Context, intent: Intent) {
        try {
            if (intent.action != ACTION_NOTIFICATION_CHECK) {
                return
            }
            
            Log.d(TAG, "알람 수신: 알림 체크 실행")
            
            // OneTimeWorkRequest로 Worker 실행
            val workRequest = OneTimeWorkRequestBuilder<EnhancedIncidentNotificationWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            
            WorkManager.getInstance(context).enqueue(workRequest)
            
            // 다음 알람 스케줄링 (반복을 위해)
            val intervalMinutes = intent.getIntExtra("interval_minutes", 15)
            if (intervalMinutes > 0 && intervalMinutes < 15) {
                scheduleNextAlarm(context, intervalMinutes)
            }
        } catch (e: Exception) {
            Log.e(TAG, "알람 수신 처리 중 오류 발생: ${e.message}", e)
        }
    }
    
    /**
     * 다음 알람 스케줄링
     */
    private fun scheduleNextAlarm(context: Context, intervalMinutes: Int) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager
            if (alarmManager == null) {
                Log.e(TAG, "AlarmManager를 가져올 수 없습니다")
                return
            }
            
            val intent = Intent(context, NotificationAlarmReceiver::class.java).apply {
                action = ACTION_NOTIFICATION_CHECK
                putExtra("interval_minutes", intervalMinutes)
            }
            
            val pendingIntent = android.app.PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_ALARM,
                intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            
            val intervalMillis = intervalMinutes * 60 * 1000L
            val triggerAtMillis = System.currentTimeMillis() + intervalMillis
            
            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(
                        android.app.AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.KITKAT) {
                    alarmManager.setExact(
                        android.app.AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.set(
                        android.app.AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                }
                
                Log.d(TAG, "다음 알람 스케줄: ${intervalMinutes}분 후")
            } catch (e: SecurityException) {
                Log.e(TAG, "다음 알람 스케줄링 권한 오류: ${e.message}", e)
            }
        } catch (e: Exception) {
            Log.e(TAG, "다음 알람 스케줄링 실패: ${e.message}", e)
        }
    }
}

