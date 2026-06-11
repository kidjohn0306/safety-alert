package com.safetyalert.app.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationHistoryDao {
    
    @Query("SELECT * FROM notification_history WHERE incidentId = :incidentId LIMIT 1")
    suspend fun getNotificationHistory(incidentId: String): NotificationHistory?
    
    @Query("SELECT * FROM notification_history ORDER BY notifiedAt DESC")
    fun getAllNotificationHistory(): Flow<List<NotificationHistory>>
    
    @Query("SELECT incidentId FROM notification_history WHERE notifiedAt >= :sinceTimestamp")
    suspend fun getNotifiedIncidentIdsSince(sinceTimestamp: Long): List<String>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotificationHistory(history: NotificationHistory)
    
    @Delete
    suspend fun deleteNotificationHistory(history: NotificationHistory)
    
    @Query("DELETE FROM notification_history WHERE notifiedAt < :beforeTimestamp")
    suspend fun deleteOldHistory(beforeTimestamp: Long)
    
    @Query("DELETE FROM notification_history")
    suspend fun deleteAllHistory()
}

