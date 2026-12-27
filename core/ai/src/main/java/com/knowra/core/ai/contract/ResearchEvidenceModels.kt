package com.knowra.core.ai.contract

data class ResearchSource(
    val id: String,
    val title: String,
    val authorOrPublisher: String,
    val year: String? = null,
    val urlOrDoi: String? = null,
    val isPeerReviewed: Boolean = false
)

data class ResearchCitation(
    val index: Int,
    val sourceId: String,
    val title: String,
    val publisher: String,
    /** Only known right after the answer: links aren't saved with the chat. */
    val url: String? = null
)

data class ResearchEvidence(
    val id: String,
    val excerpt: String,
    val sourceId: String? = null,
    val isConflicting: Boolean = false
)

data class ResearchResponse(
    val directAnswer: String,
    val detailedExplanation: String,
    val keyFindings: List<String> = emptyList(),
    val citations: List<ResearchCitation> = emptyList(),
    val supportingEvidence: List<ResearchEvidence> = emptyList(),
    val conflictingEvidence: List<ResearchEvidence> = emptyList(),
    val suggestedFollowUps: List<String> = emptyList(),
    val evidenceStatus: EvidenceStatus = EvidenceStatus.UNVERIFIED,
    val searchSuggestionsHtml: String? = null
)
