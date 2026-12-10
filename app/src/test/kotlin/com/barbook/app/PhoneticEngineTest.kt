package com.barbook.app

import com.barbook.app.model.CustomPronunciation
import com.barbook.app.model.HighlightMode
import com.barbook.app.model.MeterStatus
import com.barbook.app.model.PronunciationSource
import com.barbook.app.model.RhymeCategory
import com.barbook.app.model.RhymeSensitivity
import com.barbook.app.phonetics.CmuDictionary
import com.barbook.app.phonetics.LyricAnalyzer
import com.barbook.app.phonetics.PhoneticEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PhoneticEngineTest {
    private lateinit var engine: PhoneticEngine
    private lateinit var analyzer: LyricAnalyzer

    @Before
    fun setUp() {
        val sampleDict = CmuDictionary.fromMap(
            mapOf(
                "corner" to "K AO1 R N ER0",
                "quarter" to "K W AO1 R T ER0",
                "store" to "S T AO1 R",
                "more" to "M AO1 R",
                "floor" to "F L AO1 R",
                "paper" to "P EY1 P ER0",
                "cup" to "K AH1 P",
                "wake" to "W EY1 K",
                "us" to "AH1 S",
                "up" to "AH1 P",
                "time" to "T AY1 M",
                "grind" to "G R AY1 N D",
                "line" to "L AY1 N",
                "running" to "R AH1 N IH0 NG",
                "dinner" to "D IH1 N ER0",
                "winner" to "W IH1 N ER0",
                "cat" to "K AE1 T",
                "hat" to "HH AE1 T",
                "bat" to "B AE1 T",
                "heavy" to "HH EH1 V IY0",
                "steady" to "S T EH1 D IY0",
                "coat" to "K OW1 T",
                "boat" to "B OW1 T",
                "note" to "N OW1 T",
                "dark" to "D AA1 R K",
                "work" to "W ER1 K",
                "cold" to "K OW1 L D",
                "rain" to "R EY1 N",
                "hum" to "HH AH1 M",
                "runs" to "R AH1 N Z"
            )
        )
        engine = PhoneticEngine(sampleDict)
        analyzer = LyricAnalyzer(engine)
    }

    @Test
    fun resolvesInflectionsAndDroppedGParticiples() {
        val runnin = engine.analyzeWord("runnin'")
        assertEquals(PronunciationSource.CMUDICT, runnin.source)
        assertEquals(2, runnin.syllableCount)
        assertEquals("N", runnin.phonemes.last())

        val coats = engine.analyzeWord("coats")
        assertEquals(PronunciationSource.CMUDICT, coats.source)
        assertEquals("S", coats.phonemes.last())
    }

    @Test
    fun customSoundsLikeAndArpabetOverridesTakePriority() {
        val fromRef = engine.resolveOverrideInput("dinner")
        assertEquals("D IH1 N ER0", fromRef)
        engine.setCustomPronunciations(listOf(CustomPronunciation("finna", "dinner", fromRef!!)))
        val analyzed = engine.analyzeWord("finna")
        assertEquals(PronunciationSource.CUSTOM, analyzed.source)
        assertEquals(2, analyzed.syllableCount)

        val rawPhones = engine.resolveOverrideInput("K AE1 T")
        assertEquals("K AE1 T", rawPhones)
    }

    @Test
    fun findsExactSlantMultiAndConsonanceRhymes() {
        val exact = engine.findRhymes("store", RhymeCategory.EXACT).map { it.word }
        assertTrue("Expected more in $exact", "more" in exact)
        assertTrue("Expected floor in $exact", "floor" in exact)

        val near = engine.findRhymes("time", RhymeCategory.NEAR).map { it.word }
        assertTrue("Expected line slant match in $near", "line" in near)

        val multi = engine.findRhymes("corner", RhymeCategory.MULTI).map { it.word }
        assertTrue("Expected quarter multi match in $multi", "quarter" in multi)

        val cons = engine.findRhymes("dark", RhymeCategory.CONSONANCE).map { it.word }
        assertTrue("Expected work consonance match in $cons", "work" in cons)
    }

    @Test
    fun analyzerDetectsEndSchemeMultisAndExcludesHeaders() {
        val lyrics = """
            [Verse 1]
            corner store
            quarter more
            heavy coat
            steady boat
        """.trimIndent()

        val result = analyzer.analyze(lyrics, HighlightMode.FAMILIES, RhymeSensitivity.BALANCED)
        assertEquals(4, result.totalBars)
        assertTrue(result.lines[0].isSectionHeader)
        assertEquals(0, result.lines[0].syllableCount)
        assertEquals("A", result.lines[1].schemeLetter)
        assertEquals("A", result.lines[2].schemeLetter)
        assertEquals("B", result.lines[3].schemeLetter)
        assertEquals("B", result.lines[4].schemeLetter)
        assertEquals(result.lines[1].endFamilyIndex, result.lines[2].endFamilyIndex)
        assertNotNull(result.spans.firstOrNull { it.isMulti })
    }

    @Test
    fun analyzerFlagsMeterDriftRelativeToExplicitTarget() {
        val lyrics = "cold rain\ncold rain corner store quarter more heavy steady paper cup"
        val result = analyzer.analyze(lyrics, HighlightMode.END, RhymeSensitivity.BALANCED, explicitTargetSyllables = 6)
        assertEquals(MeterStatus.SHORT, result.lines[0].meterStatus)
        assertEquals(MeterStatus.LONG, result.lines[1].meterStatus)
    }

    @Test
    fun fallbackG2pProducesReasonableEstimateForOov() {
        val word = engine.analyzeWord("skyline")
        assertEquals(PronunciationSource.ESTIMATED, word.source)
        assertEquals(2, word.syllableCount)
    }

    @Test
    fun slantClusterMatchesTrailingPluralAfterConsonant() {
        val near = engine.findRhymes("hum", RhymeCategory.NEAR).map { it.word }
        assertTrue("Expected runs in $near", "runs" in near)
    }

    @Test
    fun bundledCmuDictionaryAssetLoadsCompletely() {
        val file = java.io.File("src/main/assets/cmudict.tsv")
        assertTrue("Missing cmudict.tsv at ${file.absolutePath}", file.exists())
        val dict = file.inputStream().use { CmuDictionary.loadFromStream(it) }
        assertTrue("Expected >120k entries, got ${dict.size}", dict.size > 120_000)
        assertNotNull(dict.lookup("receipts"))
        val realEngine = PhoneticEngine(dict)
        val topCorner = realEngine.findRhymes("corner", RhymeCategory.NEAR, limit = 10).map { it.word }
        assertTrue("Expected everyday rhymes like border/order/quarter in $topCorner", topCorner.any { it in setOf("border", "order", "quarter") })
    }
}
