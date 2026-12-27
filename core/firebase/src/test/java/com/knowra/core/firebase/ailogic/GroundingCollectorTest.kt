package com.knowra.core.firebase.ailogic

import com.google.firebase.ai.type.GroundingChunk
import com.google.firebase.ai.type.GroundingMetadata
import com.google.firebase.ai.type.GroundingSupport
import com.google.firebase.ai.type.SearchEntryPoint
import com.google.firebase.ai.type.Segment
import com.google.firebase.ai.type.WebGroundingChunk
import com.knowra.core.ai.contract.GroundedClaim
import com.knowra.core.ai.contract.WebSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GroundingCollectorTest {
    private val collector = GroundingCollector()

    private fun part(pages: List<Pair<String, String>>, claims: List<Pair<String, List<Int>>>, html: String? = null) =
        create<GroundingMetadata>(
            emptyList<String>(),
            html?.let { create<SearchEntryPoint>(it, null) },
            emptyList<String>(),
            pages.map { (title, url) -> create<GroundingChunk>(create<WebGroundingChunk>(url, title, null), null) },
            claims.map { (text, numbers) -> create<GroundingSupport>(create<Segment>(0, 0, 0, text), numbers) }
        )

    /** The library keeps these constructors to itself, so Kotlin can't call them directly. */
    private inline fun <reified T> create(vararg values: Any?): T =
        T::class.java.constructors.first { it.parameterCount == values.size }.newInstance(*values) as T

    @Test
    fun parts_thatNumberTheirOwnSources_areJoinedCorrectly() {
        collector.add(part(listOf("a.com" to "https://a.com"), listOf("One." to listOf(0)), html = "<p>chips</p>"))
        collector.add(part(listOf("b.com" to "https://b.com"), listOf("Two." to listOf(0))))

        val result = collector.result()!!
        val a = WebSource("a.com", "https://a.com")
        val b = WebSource("b.com", "https://b.com")
        assertEquals(listOf(GroundedClaim("One.", listOf(a)), GroundedClaim("Two.", listOf(b))), result.claims)
        assertEquals("<p>chips</p>", result.searchSuggestionsHtml)
    }

    @Test
    fun missingAndUnsafeSources_supportNothing() {
        collector.add(part(listOf("bad" to "javascript:alert(1)"), listOf("One." to listOf(0, 7))))
        assertEquals(emptyList<GroundedClaim>(), collector.result()!!.claims)
        assertEquals(emptyList<WebSource>(), collector.result()!!.sources)
    }

    @Test
    fun answerWithoutSearch_hasNoFindings() {
        collector.add(part(emptyList(), emptyList()))
        assertNull(collector.result())
    }
}
