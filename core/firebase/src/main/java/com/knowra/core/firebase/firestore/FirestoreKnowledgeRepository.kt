package com.knowra.core.firebase.firestore

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.knowra.core.common.AppError
import com.knowra.core.common.ErrorMapper
import com.knowra.core.common.Result
import com.knowra.core.database.dao.KnowledgeBaseDao
import com.knowra.core.database.entity.DevelopmentEntity
import com.knowra.core.database.entity.DomainPackEntity
import com.knowra.core.database.entity.SourceEntity
import com.knowra.core.database.entity.TopicEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreKnowledgeRepository @Inject constructor(
    private val knowledgeBaseDao: KnowledgeBaseDao,
    @ApplicationContext private val context: Context
) {
    private val tag = "FirestoreKnowledgeRepo"

    private val isFirebaseInitialized: Boolean
        get() = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    private val firestore: FirebaseFirestore?
        get() = if (isFirebaseInitialized) runCatching { FirebaseFirestore.getInstance() }.getOrNull() else null

    suspend fun syncKnowledgeBase(): Result<Unit> {
        val db = firestore ?: return Result.failure(
            AppError.NetworkError.NoConnection("Firebase is not initialized. Cannot sync knowledge base.")
        )
        return try {
            val packs = mutableListOf<DomainPackEntity>()
            val topics = mutableListOf<TopicEntity>()
            val sources = mutableListOf<SourceEntity>()
            val developments = mutableListOf<DevelopmentEntity>()

            val packsSnapshot = db.collection("domainPacks").get().await()
            for (packDoc in packsSnapshot.documents) {
                val packId = packDoc.id
                packs.add(
                    DomainPackEntity(
                        id = packId,
                        title = packDoc.getString("title") ?: "",
                        description = packDoc.getString("description") ?: "",
                        category = packDoc.getString("category") ?: "",
                        isCurated = packDoc.getBoolean("isCurated") ?: true
                    )
                )

                val topicsSnapshot = packDoc.reference.collection("topics").get().await()
                for (topicDoc in topicsSnapshot.documents) {
                    val topicId = topicDoc.id
                    topics.add(
                        TopicEntity(
                            id = topicId,
                            domainPackId = packId,
                            name = topicDoc.getString("name") ?: "",
                            description = topicDoc.getString("description") ?: ""
                        )
                    )

                    val sourcesSnapshot = topicDoc.reference.collection("sources").get().await()
                    for (srcDoc in sourcesSnapshot.documents) {
                        sources.add(
                            SourceEntity(
                                id = srcDoc.id,
                                topicId = topicId,
                                title = srcDoc.getString("title") ?: "",
                                publisher = srcDoc.getString("publisher") ?: "",
                                url = srcDoc.getString("url"),
                                isPeerReviewed = srcDoc.getBoolean("isPeerReviewed") ?: false
                            )
                        )
                    }

                    val devSnapshot = topicDoc.reference.collection("developments").get().await()
                    for (devDoc in devSnapshot.documents) {
                        developments.add(
                            DevelopmentEntity(
                                id = devDoc.id,
                                topicId = topicId,
                                title = devDoc.getString("title") ?: "",
                                summary = devDoc.getString("summary") ?: "",
                                publishedAt = devDoc.getLong("publishedAt") ?: System.currentTimeMillis(),
                                evidenceStatus = devDoc.getString("evidenceStatus") ?: "UNVERIFIED"
                            )
                        )
                    }
                }
            }

            knowledgeBaseDao.upsertDomainPacks(packs)
            knowledgeBaseDao.upsertTopics(topics)
            knowledgeBaseDao.upsertSources(sources)
            knowledgeBaseDao.upsertDevelopments(developments)

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Failed to sync shared knowledge base", e)
            Result.failure(ErrorMapper.fromThrowable(e))
        }
    }
}
