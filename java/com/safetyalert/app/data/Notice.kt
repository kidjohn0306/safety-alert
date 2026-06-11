package com.safetyalert.app.data

import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

data class Notice(
    val title: String = "",
    val content: String = "",
    @ServerTimestamp
    val timestamp: Date? = null,
    val isNew: Boolean = false // "NEW" 태그 표시 여부
)