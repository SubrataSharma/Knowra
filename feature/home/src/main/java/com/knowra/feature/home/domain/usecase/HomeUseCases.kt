package com.knowra.feature.home.domain.usecase

import com.knowra.core.database.dao.FollowedTopicDao
import com.knowra.core.database.dao.KnowledgeBaseDao
import com.knowra.core.database.entity.DevelopmentEntity
import com.knowra.core.database.entity.FollowedTopicEntity
import com.knowra.core.firebase.auth.AuthRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject

class GetFollowedTopicsUseCase @Inject constructor(
    private val followedTopicDao: FollowedTopicDao,
    private val authRepository: AuthRepository
) {
    operator fun invoke(): Flow<List<FollowedTopicEntity>> {
        val userId = authRepository.getCurrentUserId() ?: return emptyFlow()
        return followedTopicDao.getFollowedTopics(userId)
    }
}

class GetDailyBriefingUseCase @Inject constructor(
    private val followedTopicDao: FollowedTopicDao,
    private val knowledgeBaseDao: KnowledgeBaseDao,
    private val authRepository: AuthRepository
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<List<DevelopmentEntity>> {
        val userId = authRepository.getCurrentUserId() ?: return emptyFlow()

        return followedTopicDao.getFollowedTopics(userId).flatMapLatest { topics ->
            if (topics.isEmpty()) {
                emptyFlow()
            } else {
                val topicIds = topics.map { it.topicId }
                knowledgeBaseDao.getRecentDevelopmentsForTopics(topicIds, limit = 5)
            }
        }
    }
}
