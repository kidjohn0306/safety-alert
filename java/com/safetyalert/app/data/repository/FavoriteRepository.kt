package com.safetyalert.app.data.repository

import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions // ★★★ SetOptions 임포트
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.tasks.await

class FavoriteRepository {

    private val firestore = Firebase.firestore
    private val auth = Firebase.auth

    private fun getFavoritesCollection() = auth.currentUser?.uid?.let { userId ->
        firestore.collection("favorites").document(userId)
    }

    suspend fun getFavoriteIncidentIds(): List<String> {
        val document = getFavoritesCollection()?.get()?.await()
        return document?.get("incidents") as? List<String> ?: emptyList()
    }

    suspend fun addFavorite(incidentId: String) {
        val favoriteData = mapOf("incidents" to FieldValue.arrayUnion(incidentId))
        // 문서가 없으면 새로 만들고, 있으면 incidents 필드를 병합(추가)합니다.
        getFavoritesCollection()?.set(favoriteData, SetOptions.merge())?.await()
    }

    suspend fun removeFavorite(incidentId: String) {
        val favoriteData = mapOf("incidents" to FieldValue.arrayRemove(incidentId))
        // 문서가 없으면 새로 만들고, 있으면 incidents 필드를 병합(삭제)합니다.
        getFavoritesCollection()?.set(favoriteData, SetOptions.merge())?.await()
    }

    suspend fun isFavorite(incidentId: String): Boolean {
        return getFavoriteIncidentIds().contains(incidentId)
    }
}
