package com.knowra.feature.home.domain.usecase

import com.knowra.core.database.dao.FollowedTopicDao
import com.knowra.core.database.dao.KnowledgeBaseDao
import com.knowra.core.database.entity.TopicEntity
import com.knowra.core.firebase.auth.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import javax.inject.Inject

class GetRecommendationsUseCase @Inject constructor(
    private val followedTopicDao: FollowedTopicDao,
    private val knowledgeBaseDao: KnowledgeBaseDao,
    private val authRepository: AuthRepository
) {
    operator fun invoke(limit: Int = 3): Flow<List<TopicEntity>> {
        val userId = authRepository.getCurrentUserId() ?: return emptyFlow()

        return combine(
            knowledgeBaseDao.getAllTopics(),
            followedTopicDao.getFollowedTopics(userId)
        ) { allTopics, followed ->
            val followedIds = followed.map { it.topicId }.toSet()
            allTopics.filterNot { it.id in followedIds }.take(limit)
        }
    }
}
