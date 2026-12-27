package com.knowra.core.ai.parsing

import com.knowra.core.ai.contract.EvidenceStatus
import com.knowra.core.ai.contract.ResearchCitation
import com.knowra.core.ai.contract.ResearchEvidence
import com.knowra.core.ai.contract.ResearchResponse
import java.util.UUID

object AIResponseParser {
    // The space matters: a line that starts with **bold** isn't a bullet.
    private val BULLET = Regex("^[-*•]\\s+")

    fun parse(rawMarkdown: String): ResearchResponse {
        val trimmed = rawMarkdown.trim()
        if (trimmed.isEmpty()) {
            return ResearchResponse(
                directAnswer = "",
                detailedExplanation = "",
                evidenceStatus = EvidenceStatus.UNVERIFIED
            )
        }

        val lines = trimmed.lines()
        val hasHeaders = lines.any { it.trim().startsWith("#") }

        if (!hasHeaders) {
            val paragraphs = trimmed.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }
            val directAnswer = paragraphs.firstOrNull() ?: ""
            val explanation = if (paragraphs.size > 1) paragraphs.drop(1).joinToString("\n\n") else ""

            return ResearchResponse(
                directAnswer = directAnswer,
                detailedExplanation = explanation,
                evidenceStatus = EvidenceStatus.UNVERIFIED
            )
        }

        var directAnswer = ""
        val explanationBuilder = StringBuilder()
        val findings = mutableListOf<String>()
        val followUps = mutableListOf<String>()
        val citations = mutableListOf<ResearchCitation>()
        val supportingEvidence = mutableListOf<ResearchEvidence>()
        val conflictingEvidence = mutableListOf<ResearchEvidence>()

        var currentSection = "DIRECT_ANSWER"

        for (line in lines) {
            val trimmedLine = line.trim()
            val headerText = trimmedLine.replace(Regex("^#+\\s*"), "").lowercase()

            if (trimmedLine.startsWith("#")) {
                currentSection = when {
                    headerText.contains("direct answer") -> "DIRECT_ANSWER"
                    headerText.contains("explanation") || headerText.contains("detailed") || headerText.contains("analysis") -> "EXPLANATION"
                    headerText.contains("key finding") || headerText.contains("finding") -> "KEY_FINDINGS"
                    headerText.contains("source") || headerText.contains("citation") || headerText.contains("provenance") -> "SOURCES"
                    headerText.contains("conflicting") || headerText.contains("contradiction") -> "CONFLICTING"
                    headerText.contains("evidence") || headerText.contains("verification") -> "SUPPORTING"
                    headerText.contains("follow") -> "FOLLOW_UPS"
                    else -> currentSection
                }
                continue
            }

            if (trimmedLine.isEmpty()) continue

            when (currentSection) {
                "DIRECT_ANSWER" -> {
                    directAnswer = if (directAnswer.isEmpty()) trimmedLine else "$directAnswer $trimmedLine"
                }
                "EXPLANATION" -> {
                    if (explanationBuilder.isNotEmpty()) explanationBuilder.append("\n\n")
                    explanationBuilder.append(trimmedLine)
                }
                "KEY_FINDINGS" -> {
                    if (BULLET.containsMatchIn(trimmedLine)) {
                        findings.add(trimmedLine.replace(BULLET, ""))
                    } else if (trimmedLine.matches(Regex("^\\d+\\..*"))) {
                        findings.add(trimmedLine.replace(Regex("^\\d+\\.\\s*"), "").trim())
                    }
                }
                "SOURCES" -> {
                    val citationRegex = Regex("^\\[?(\\d+)\\]?[.:]\\s*(.*)")
                    val match = citationRegex.find(trimmedLine)
                    if (match != null) {
                        val index = match.groupValues[1].toIntOrNull() ?: (citations.size + 1)
                        val text = match.groupValues[2].trim()
                        val pub = text.substringAfter("—", "").substringAfter("-", "").trim().ifBlank { text }
                        citations.add(
                            ResearchCitation(
                                index = index,
                                sourceId = "src-$index",
                                title = text,
                                publisher = pub
                            )
                        )
                    } else if (BULLET.containsMatchIn(trimmedLine)) {
                        val text = trimmedLine.replace(BULLET, "")
                        citations.add(
                            ResearchCitation(
                                index = citations.size + 1,
                                sourceId = "src-${citations.size + 1}",
                                title = text,
                                publisher = text
                            )
                        )
                    }
                }
                "SUPPORTING" -> {
                    if (BULLET.containsMatchIn(trimmedLine) || trimmedLine.length > 10) {
                        supportingEvidence.add(
                            ResearchEvidence(
                                id = UUID.randomUUID().toString(),
                                excerpt = trimmedLine.replace(BULLET, ""),
                                isConflicting = false
                            )
                        )
                    }
                }
                "CONFLICTING" -> {
                    if (BULLET.containsMatchIn(trimmedLine) || trimmedLine.length > 10) {
                        conflictingEvidence.add(
                            ResearchEvidence(
                                id = UUID.randomUUID().toString(),
                                excerpt = trimmedLine.replace(BULLET, ""),
                                isConflicting = true
                            )
                        )
                    }
                }
                "FOLLOW_UPS" -> {
                    if (BULLET.containsMatchIn(trimmedLine)) {
                        followUps.add(trimmedLine.replace(BULLET, ""))
                    } else if (trimmedLine.matches(Regex("^\\d+\\..*"))) {
                        followUps.add(trimmedLine.replace(Regex("^\\d+\\.\\s*"), "").trim())
                    }
                }
            }
        }

        return ResearchResponse(
            directAnswer = directAnswer,
            detailedExplanation = explanationBuilder.toString().trim(),
            keyFindings = findings,
            citations = citations,
            supportingEvidence = supportingEvidence,
            conflictingEvidence = conflictingEvidence,
            suggestedFollowUps = followUps,
            // The text alone proves nothing. GroundedAnswer rates answers from what Google Search found.
            evidenceStatus = EvidenceStatus.UNVERIFIED
        )
    }
}
