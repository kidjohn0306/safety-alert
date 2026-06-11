package com.safetyalert.app.data.model

data class User(
    val id: String = "",
    val email: String = "",
    val nickname: String = "",
    val region: String = "",
    val phoneNumber: String? = null,
    val safetyScore: Int = 60,  // 기본 60점
    val notificationsEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    constructor() : this("", "", "", "", null, 60, true, System.currentTimeMillis())
    
    fun getSafetyLevel(): String {
        return when (safetyScore) {
            in 0..19 -> "위험"
            in 20..39 -> "주의"
            in 40..59 -> "보통"
            in 60..79 -> "안전"
            else -> "매우안전"
        }
    }
}
