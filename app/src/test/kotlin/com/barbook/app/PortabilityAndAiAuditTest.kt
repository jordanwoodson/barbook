package com.barbook.app

import com.barbook.app.ai.AiStudioClient
import com.barbook.app.data.PortabilityCodec
import com.barbook.app.data.SongRepository
import com.barbook.app.model.AiProvider
import com.barbook.app.model.AiProviderTier
import com.barbook.app.model.AiWireProtocol
import com.barbook.app.model.AltBar
import com.barbook.app.model.ProviderConfig
import com.barbook.app.model.Song
import com.barbook.app.model.SongStatus
import com.barbook.app.phonetics.CmuDictionary
import com.barbook.app.phonetics.PhoneticEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PortabilityAndAiAuditTest {

    @Test
    fun markdownRoundTripsFrontmatterAndStripsAltAppendix() {
        val song = Song(
            id = "s1",
            title = "Southbound: 94",
            artist = "Jordan",
            body = "[Verse 1]\nCold rain / spare change",
            status = SongStatus.STUDIO,
            bpm = 94,
            timeSigNumerator = 3,
            musicalKey = "F#m",
            targetSyllables = 12,
            tags = listOf("tape", "late"),
            createdAt = 1L,
            updatedAt = 2L
        )
        val md = PortabilityCodec.toMarkdown(
            song = song,
            folderName = "EP 1",
            altBars = listOf(AltBar("a1", "s1", "Extra line", "maybe hook", 1L))
        )
        val parsed = PortabilityCodec.parseMarkdownOrText(md, "fallback.md")
        assertEquals("Southbound: 94", parsed.title)
        assertEquals("Jordan", parsed.artist)
        assertEquals(SongStatus.STUDIO, parsed.status)
        assertEquals(94, parsed.bpm)
        assertEquals(3, parsed.timeSigNumerator)
        assertEquals("F#m", parsed.musicalKey)
        assertEquals(12, parsed.targetSyllables)
        assertEquals("EP 1", parsed.folderName)
        assertEquals(listOf("tape", "late"), parsed.tags)
        assertEquals("[Verse 1]\nCold rain / spare change", parsed.body)
    }

    @Test
    fun plainTextCanStripBeatTicks() {
        val song = Song(id = "1", title = "Test", body = "Line one / half two", createdAt = 1L, updatedAt = 1L)
        val plain = PortabilityCodec.toPlainText(song, stripBeatTicks = true)
        assertTrue(plain.contains("Line one half two"))
    }

    @Test
    fun aiParserHandlesFencedJsonAndLocalAuditFlagsCliches() {
        val engine = PhoneticEngine(
            CmuDictionary.fromMap(
                mapOf(
                    "neon" to "N IY1 AA2 N",
                    "rain" to "R EY1 N",
                    "falls" to "F AO1 L Z",
                    "cold" to "K OW1 L D",
                    "tile" to "T AY1 L"
                )
            )
        )
        val client = AiStudioClient(engine)
        val raw = """
            ```json
            {"options":[
              {"tag":"Grittier","text":"Neon rain falls","note":"Brighter hook"},
              {"tag":"Grounded","text":"Cold tile rain","note":"Concrete noun"}
            ]}
            ```
        """.trimIndent()
        val parsed = client.parseOptions(raw)
        assertEquals(2, parsed.size)
        assertEquals("Grittier", parsed[0].tag)

        val auditHit = client.auditText(parsed[0].text, listOf("neon", "shadows"))
        assertEquals(4, auditHit.single().syllableCount)
        assertEquals(listOf("neon"), auditHit.single().matchedCliches)

        val auditClean = client.auditText(parsed[1].text, listOf("neon", "shadows"))
        assertEquals(3, auditClean.single().syllableCount)
        assertTrue(auditClean.single().matchedCliches.isEmpty())
    }

    @Test
    fun lineDiffReportsAdditionsAndRemovals() {
        val diff = SongRepository.computeSimpleDiff("line a\nold b\nline c", "line a\nnew b\nline c")
        assertTrue(diff.any { it.prefix == '-' && it.text == "old b" })
        assertTrue(diff.any { it.prefix == '+' && it.text == "new b" })
        assertTrue(diff.any { it.prefix == ' ' && it.text == "line a" })
    }

    @Test
    fun aiProviderPresetsAreCompleteWellFormedAndBackwardCompatible() {
        val entries = AiProvider.entries
        assertEquals(60, entries.size)
        // Existing serialized enum keys from v1.0.x remain intact.
        assertEquals(AiProvider.OPENAI, AiProvider.valueOf("OPENAI"))
        assertEquals(AiProvider.ANTHROPIC, AiProvider.valueOf("ANTHROPIC"))
        assertEquals(AiProvider.CUSTOM, AiProvider.valueOf("CUSTOM"))
        // Every tier has presets.
        for (tier in AiProviderTier.entries) {
            assertTrue("Expected presets for $tier", entries.any { it.tier == tier })
        }
        // Labels are unique and every preset has valid scheme, URL, and default model.
        assertEquals(entries.size, entries.map { it.label }.distinct().size)
        for (p in entries) {
            assertTrue("${p.name} missing http(s) URL", p.defaultBaseUrl.startsWith("https://") || p.defaultBaseUrl.startsWith("http://"))
            assertFalse("${p.name} URL has trailing slash", p.defaultBaseUrl.endsWith("/"))
            assertTrue("${p.name} missing tagline", p.tagline.isNotBlank())
            assertTrue("${p.name} default model missing from suggestions", p.defaultModel in p.suggestedModels)
            assertTrue("${p.name} duplicate suggested models", p.suggestedModels.size == p.suggestedModels.distinct().size)
        }
        assertEquals(AiWireProtocol.ANTHROPIC, AiProvider.ANTHROPIC.protocol)
        assertEquals(AiWireProtocol.AZURE_OPENAI, AiProvider.AZURE_OPENAI.protocol)
        assertFalse(AiProvider.OLLAMA.requiresApiKey)
        assertFalse(AiProvider.CUSTOM.requiresApiKey)
        assertTrue(AiProvider.GEMINI.requiresApiKey)
    }

    @Test
    fun aiProviderSearchAndQuickSwitchWorkAsExpected() {
        assertTrue(AiProvider.OPENROUTER.matchesQuery("claude"))
        assertTrue(AiProvider.QWEN.matchesQuery("dashscope"))
        assertTrue(AiProvider.GROQ.matchesQuery("lpu"))
        assertFalse(AiProvider.OPENAI.matchesQuery("cerebras"))

        val configs = mapOf(
            AiProvider.GROQ to ProviderConfig(AiProvider.GROQ, hasApiKey = true),
            AiProvider.VENICE to ProviderConfig(AiProvider.VENICE, hasApiKey = true)
        )
        val quick = AiProvider.quickSwitchList(AiProvider.MISTRAL, configs)
        assertEquals(AiProvider.MISTRAL, quick[0])
        assertTrue(quick.indexOf(AiProvider.VENICE) in 1..2)
        assertTrue(quick.indexOf(AiProvider.GROQ) in 1..2)
        assertEquals(quick.size, quick.distinct().size)
    }

    @Test
    fun aiClientParsesModelCatalogFormatsAndGuardsReasoningTemperature() {
        val client = AiStudioClient(PhoneticEngine(CmuDictionary.fromMap(emptyMap())))
        val geminiIds = client.parseModelIds(
            AiProvider.GEMINI,
            """{"data":[{"id":"models/gemini-4-neon"},{"id":"models/text-embedding-004"},{"id":"models/gemini-3.8-flash"}]}"""
        )
        assertEquals(listOf("gemini-4-neon", "gemini-3.8-flash"), geminiIds)

        val githubArrayIds = client.parseModelIds(
            AiProvider.GITHUB_MODELS,
            """[{"id":"openai/gpt-4o"},{"id":"meta/meta-llama-3.1-70b-instruct"}]"""
        )
        assertEquals(listOf("meta/meta-llama-3.1-70b-instruct", "openai/gpt-4o"), githubArrayIds)

        assertFalse(AiStudioClient.supportsTemperature(AiProvider.OPENAI, "gpt-6.2-sol"))
        assertFalse(AiStudioClient.supportsTemperature(AiProvider.OPENAI, "o3-mini"))
        assertTrue(AiStudioClient.supportsTemperature(AiProvider.OPENAI, "gpt-4o"))
        assertTrue(AiStudioClient.supportsTemperature(AiProvider.OPENAI, "gpt-5.2-chat-latest"))
        assertTrue(AiStudioClient.supportsTemperature(AiProvider.OPENROUTER, "openai/gpt-6.2-sol"))
        assertEquals("{resource}", AiStudioClient.findBaseUrlPlaceholder(AiProvider.AZURE_OPENAI.defaultBaseUrl))
        assertEquals("{account_id}", AiStudioClient.findBaseUrlPlaceholder(AiProvider.CLOUDFLARE.defaultBaseUrl))
        assertEquals("{product_id}", AiStudioClient.findBaseUrlPlaceholder(AiProvider.INFOMANIAK.defaultBaseUrl))
        assertNull(AiStudioClient.findBaseUrlPlaceholder(AiProvider.OPENAI.defaultBaseUrl))
    }
}
