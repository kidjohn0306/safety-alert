package com.safetyalert.app.data.local

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import android.content.Context
import com.safetyalert.app.data.Incident

@Database(
    entities = [
        Incident::class, 
        com.safetyalert.app.data.CrimeStatistic::class, 
        NotificationHistory::class,
        TrafficAccidentZoneEntity::class
    ],
    version = 4, // 버전 업데이트
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    
    abstract fun incidentDao(): IncidentDao
    abstract fun crimeStatisticDao(): CrimeStatisticDao
    abstract fun notificationHistoryDao(): NotificationHistoryDao
    abstract fun trafficAccidentZoneDao(): TrafficAccidentZoneDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "safety_alert_database"
                )
                    .fallbackToDestructiveMigration() // 버전 변경 시 기존 데이터 삭제 (개발 단계)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
