package com.knowra.feature.research.domain.model

data class DomainPack(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val topicsCount: Int,
    val isCurated: Boolean = true
)

data class Topic(
    val id: String,
    val domainPackId: String,
    val name: String,
    val description: String,
    val isFollowed: Boolean = false,
    val developmentsCount: Int = 0
)
