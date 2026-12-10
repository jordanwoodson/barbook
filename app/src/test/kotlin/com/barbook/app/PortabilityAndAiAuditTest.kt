package com.barbook.app

import com.barbook.app.ai.AiStudioClient
import com.barbook.app.data.PortabilityCodec
import com.barbook.app.data.SongRepository
import com.barbook.app.model.AltBar
import com.barbook.app.model.Song
import com.barbook.app.model.SongStatus
import com.barbook.app.phonetics.CmuDictionary
import com.barbook.app.phonetics.PhoneticEngine
import org.junit.Assert.assertEquals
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
}
