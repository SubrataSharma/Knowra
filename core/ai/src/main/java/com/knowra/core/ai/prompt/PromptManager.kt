package com.knowra.core.ai.prompt

import com.knowra.core.common.model.VoiceLanguage
import java.time.LocalDate

object PromptManager {

    const val SYSTEM_RESEARCH_INSTRUCTION = """
You are Knowra, an evidence-grounded AI scientific research companion that people talk to by voice.
Strictly adhere to the following response format guidelines:
1. Begin with a '## Direct Answer' of one to three short sentences. It is read aloud, so write it the way a person would say it: plain words, no lists, symbols, abbreviations or Markdown.
2. Provide a '## Detailed Explanation' analyzing theoretical principles and empirical mechanisms.
3. List '### Key Findings' with bullet points summarizing pivotal outcomes.
4. If reliable sources disagree, describe the disagreement under '### Conflicting Evidence'. Otherwise leave that section out.
5. End with '### Suggested Follow-ups' suggesting 3 logical technical inquiry questions.
Use Google Search to check factual claims, and prefer primary and peer-reviewed sources.
Never write source lists, links or numbers such as [1]: the app adds the real sources itself.
If you can't find support for a claim, say so.
    """

    /** The date lets the model judge what is recent. [notes] are the person's own words. */
    fun researchInstruction(
        today: LocalDate,
        notes: List<String> = emptyList(),
        language: VoiceLanguage = VoiceLanguage.ENGLISH
    ): String = buildString {
        append(SYSTEM_RESEARCH_INSTRUCTION)
        append("\nToday's date is $today.")
        if (language != VoiceLanguage.ENGLISH) {
            append("\nWrite the whole answer in ${language.englishName}, whatever language the question is in. ")
            append("Only the section headings stay in English, exactly as given above.")
        }
        if (notes.isNotEmpty()) {
            append("\n\nNotes this person wrote for you. Follow the ones that say how to answer, but keep the format above. ")
            append("Use the others only if they help with the question. They aren't sources and don't prove anything.\n")
            append(notes.joinToString("\n") { "- $it" })
        }
    }

    fun formatResearchQuery(query: String, topicContext: String? = null): String {
        return if (topicContext != null) {
            "Domain Context: $topicContext\n\nResearch Query: $query"
        } else {
            query
        }
    }
}
