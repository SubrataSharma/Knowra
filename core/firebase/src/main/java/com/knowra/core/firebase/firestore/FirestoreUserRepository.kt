package com.knowra.core.firebase.firestore

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.knowra.core.common.AppError
import com.knowra.core.common.ErrorMapper
import com.knowra.core.common.Result
import com.knowra.core.database.dao.ChatMessageDao
import com.knowra.core.database.dao.ConversationDao
import com.knowra.core.database.dao.FollowedTopicDao
import com.knowra.core.database.dao.SavedResearchDao
import com.knowra.core.database.dao.UserNoteDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

data class FirebaseUserProfile(
    val uid: String,
    val displayName: String,
    val email: String,
    val followedTopicIds: Set<String> = emptySet(),
    val subscriptionTier: String = "Research Tier (Gemini 2.5)",
    val preferredLanguage: String = "en-US",
    val speechSpeed: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val isDailyBriefingEnabled: Boolean = true
)

@Singleton
class FirestoreUserRepository @Inject constructor(
    private val conversationDao: ConversationDao,
    private val chatMessageDao: ChatMessageDao,
    private val savedResearchDao: SavedResearchDao,
    private val userNoteDao: UserNoteDao,
    private val followedTopicDao: FollowedTopicDao,
    @ApplicationContext private val context: Context
) {
    private val tag = "FirestoreUserRepo"

    private val isFirebaseInitialized: Boolean
        get() = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    private val firestore: FirebaseFirestore?
        get() = if (isFirebaseInitialized) runCatching { FirebaseFirestore.getInstance() }.getOrNull() else null

    fun getUserProfile(userId: String): Flow<FirebaseUserProfile?> = flow {
        val db = firestore
        if (db == null) {
            emit(FirebaseUserProfile(uid = userId, displayName = "Researcher", email = "researcher@knowra.ai"))
            return@flow
        }

        try {
            val doc = db.collection("users").document(userId).get().await()
            if (doc.exists()) {
                val profile = FirebaseUserProfile(
                    uid = userId,
                    displayName = doc.getString("displayName") ?: "Researcher",
                    email = doc.getString("email") ?: "",
                    followedTopicIds = (doc.get("followedTopics") as? List<*>)?.filterIsInstance<String>()?.toSet() ?: emptySet(),
                    subscriptionTier = doc.getString("subscriptionTier") ?: "Research Tier (Gemini 2.5)"
                )
                emit(profile)
            } else {
                emit(null)
            }
        } catch (e: Exception) {
            Log.e(tag, "Failed to fetch user profile", e)
            emit(null)
        }
    }

    suspend fun saveUserProfile(profile: FirebaseUserProfile): Result<Unit> {
        val db = firestore ?: return Result.failure(
            AppError.NetworkError.NoConnection("Firebase is not initialized. Cannot save user profile.")
        )
        return try {
            val data = hashMapOf(
                "uid" to profile.uid,
                "displayName" to profile.displayName,
                "email" to profile.email,
                "followedTopics" to profile.followedTopicIds.toList(),
                "preferredLanguage" to profile.preferredLanguage,
                "speechSpeed" to profile.speechSpeed,
                "speechPitch" to profile.speechPitch,
                "isDailyBriefingEnabled" to profile.isDailyBriefingEnabled,
                "subscriptionTier" to profile.subscriptionTier
            )
            db.collection("users").document(profile.uid).set(data).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(ErrorMapper.fromThrowable(e))
        }
    }

    suspend fun deleteUserData(userId: String): Result<Unit> {
        conversationDao.clearUserConversations(userId)
        chatMessageDao.clearUserMessages(userId)
        savedResearchDao.clearUserSavedResearch(userId)
        userNoteDao.clearUserNotes(userId)
        followedTopicDao.clearUserFollowedTopics(userId)

        val db = firestore ?: return Result.success(Unit)
        return try {
            val userDoc = db.collection("users").document(userId)

            val conversations = userDoc.collection("conversations").get().await()
            for (conv in conversations.documents) {
                val messages = conv.reference.collection("messages").get().await()
                for (msg in messages.documents) {
                    msg.reference.delete().await()
                }
                conv.reference.delete().await()
            }

            val savedResearch = userDoc.collection("savedResearch").get().await()
            for (doc in savedResearch.documents) {
                doc.reference.delete().await()
            }

            val notes = userDoc.collection("notes").get().await()
            for (doc in notes.documents) {
                doc.reference.delete().await()
            }

            userDoc.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(ErrorMapper.fromThrowable(e))
        }
    }
}
