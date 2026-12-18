package com.knowra.feature.research.domain.usecase

import com.knowra.core.ai.pipeline.ResearchPipeline
import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import com.knowra.core.database.dao.KnowledgeBaseDao
import com.knowra.core.database.entity.DevelopmentEntity
import kotlinx.coroutines.flow.first
import java.util.UUID
import javax.inject.Inject

class IngestResearchUseCase @Inject constructor(
    private val researchPipeline: ResearchPipeline,
    private val knowledgeBaseDao: KnowledgeBaseDao
) {
    /**
     * Ingests raw text, extracts structured evidence via Gemini, checks for duplicates
     * against existing developments in the given topic, and saves if novel.
     */
    suspend operator fun invoke(rawText: String, topicId: String, topicName: String): Result<DevelopmentEntity> {
        // 1. Extract and structure via Gemini
        val extractionResult = researchPipeline.extractResearch(rawText, topicName)
        if (extractionResult is Result.Failure) {
            return Result.failure(extractionResult.error, extractionResult.cause)
        }
        val extracted = (extractionResult as Result.Success).data

        // 2. Fetch existing claims for deduplication
        val existingDevelopments = knowledgeBaseDao.getDevelopmentsForTopic(topicId).first()
        val existingClaims = existingDevelopments.map { it.title }

        // 3. AI Deduplication check
        val isDuplicate = researchPipeline.isDuplicate(extracted.claim, existingClaims)
        if (isDuplicate) {
            return Result.failure(AppError.DatabaseError.PersistenceFailed("Research claim is a duplicate of an existing development."))
        }

        // 4. Persist novel development
        val newDevelopment = DevelopmentEntity(
            id = UUID.randomUUID().toString(),
            topicId = topicId,
            title = extracted.claim,
            summary = extracted.summary,
            publishedAt = System.currentTimeMillis(),
            evidenceStatus = extracted.evidenceStatus
        )
        knowledgeBaseDao.upsertDevelopments(listOf(newDevelopment))

        return Result.success(newDevelopment)
    }
}
