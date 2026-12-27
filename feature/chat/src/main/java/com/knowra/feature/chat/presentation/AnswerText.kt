package com.knowra.feature.chat.presentation

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

private val HEADING = Regex("""(?m)^\s*#{1,6}\s+(.+)$""")
private val BULLET = Regex("""(?m)^(\s*)[-*]\s+""")
private val BOLD = Regex("""\*\*(.+?)\*\*""")

/** Shows Gemini's bold text, headings and lists properly instead of as signs such as ** and ##. */
internal fun answerText(markdown: String): AnnotatedString {
    val text = markdown.replace(HEADING, "**$1**").replace(BULLET, "$1• ")
    return buildAnnotatedString {
        var position = 0
        BOLD.findAll(text).forEach { match ->
            append(text, position, match.range.first)
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(match.groupValues[1].replace("**", "")) }
            position = match.range.last + 1
        }
        append(text, position, text.length)
    }
}
