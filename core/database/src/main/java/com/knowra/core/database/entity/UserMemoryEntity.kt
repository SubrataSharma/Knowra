package com.knowra.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "user_memory",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["userId", "category"])
    ]
)
data class UserMemoryEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val category: String, // e.g. "RESEARCH_FOCUS", "METHODOLOGY_PREFERENCE", "BACKGROUND_KNOWLEDGE"
    val fact: String, // e.g. "The user is actively researching test-time compute scaling on formal math benchmarks."
    val confidence: Float = 1.0f,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
