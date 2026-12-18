package com.knowra.core.network

import com.knowra.core.common.model.RetrievalStatus
import com.knowra.core.common.model.SourceType
import com.knowra.core.network.ingestion.SourceIngestionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SourceIngestionEngineTest {

    private lateinit var engine: SourceIngestionEngine

    @Before
    fun setUp() {
        engine = SourceIngestionEngine()
    }

    @Test
    fun normalizeUrl_stripsUtmParameters() {
        val input = "https://arxiv.org/abs/2402.12345?utm_source=twitter&utm_medium=social#abstract"
        val normalized = engine.normalizeUrl(input)
        assertFalse(normalized.contains("utm_source"))
        assertFalse(normalized.contains("utm_medium"))
        assertTrue(normalized.startsWith("https://arxiv.org/abs/2402.12345"))
    }

    @Test
    fun normalizeUrl_addsHttpsSchemeWhenMissing() {
        val input = "arxiv.org/abs/2402.12345"
        val normalized = engine.normalizeUrl(input)
        assertTrue(normalized.startsWith("https://arxiv.org"))
    }

    @Test
    fun computeSha256_producesConsistentDeterministicHash() {
        val text = "State Space Models with linear computational complexity."
        val hash1 = engine.computeSha256(text)
        val hash2 = engine.computeSha256(text)
        assertEquals(hash1, hash2)
        assertEquals(64, hash1.length)
    }

    @Test
    fun generateDeterministicSourceId_isPrefixedAndStable() {
        val canonicalUrl = "https://arxiv.org/abs/2402.12345"
        val id1 = engine.generateDeterministicSourceId(canonicalUrl)
        val id2 = engine.generateDeterministicSourceId(canonicalUrl)
        assertEquals(id1, id2)
        assertTrue(id1.startsWith("src-"))
    }

    @Test
    fun ingestUserText_createsValidCanonicalSourceRecord() {
        val text = "Empirical findings on test-time search."
        val source = engine.ingestUserText("Test Notes", text)

        assertEquals("Test Notes", source.title)
        assertEquals("User Researcher", source.publisher)
        assertEquals(SourceType.USER_TEXT, source.sourceType)
        assertEquals(RetrievalStatus.SUCCESS, source.retrievalStatus)
        assertEquals(engine.computeSha256(text), source.contentHash)
    }
}
