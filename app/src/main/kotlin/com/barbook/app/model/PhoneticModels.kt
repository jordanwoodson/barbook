package com.barbook.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class HighlightMode(val shortLabel: String, val label: String) {
    FAMILIES("Fam", "Rhyme families"),
    END("End", "End scheme"),
    MULTIS("Multi", "Multisyllabic"),
    OFF("Off", "No highlight");

    fun next(): HighlightMode {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }
}

@Serializable
enum class RhymeSensitivity(val label: String, val description: String) {
    TIGHT("Tight", "Exact vowel and close ending consonants"),
    BALANCED("Balanced", "Natural slant rhymes and consonant classes"),
    LOOSE("Loose", "Broad stressed-vowel assonance")
}

enum class RhymeCategory(val label: String) {
    NEAR("Near"),
    EXACT("Exact"),
    MULTI("Multi"),
    CONSONANCE("Consonance")
}

enum class PronunciationSource(val label: String) {
    CUSTOM("custom"),
    CMUDICT("CMUdict"),
    ESTIMATED("estimated")
}

data class SyllableInfo(
    val onset: List<String>,
    val vowel: String,
    val coda: List<String>,
    val stress: Int
)

data class PhoneticWord(
    val word: String,
    val phonemes: List<String>,
    val syllables: List<SyllableInfo>,
    val source: PronunciationSource
) {
    val syllableCount: Int get() = syllables.size.coerceAtLeast(1)
    val displayPhones: String get() = phonemes.joinToString(" ")
}

data class HighlightSpan(
    val start: Int,
    val end: Int,
    val familyIndex: Int,
    val isMulti: Boolean = false,
    val isEndWord: Boolean = false,
    val isExact: Boolean = true
)

data class TokenSpan(
    val raw: String,
    val normalized: String,
    val start: Int,
    val end: Int,
    val lineIndex: Int,
    val phonetic: PhoneticWord
)

enum class MeterStatus {
    NEUTRAL,
    TIGHT,
    LONG,
    SHORT
}

data class AnalyzedLine(
    val lineIndex: Int,
    val startOffset: Int,
    val endOffset: Int,
    val text: String,
    val isBlank: Boolean,
    val isSectionHeader: Boolean,
    val syllableCount: Int,
    val endFamilyIndex: Int?,
    val schemeLetter: String?,
    val sectionTargetSyllables: Int,
    val meterStatus: MeterStatus,
    val tokens: List<TokenSpan>
)

data class LyricAnalysis(
    val lines: List<AnalyzedLine> = emptyList(),
    val spans: List<HighlightSpan> = emptyList(),
    val tokens: List<TokenSpan> = emptyList(),
    val totalBars: Int = 0,
    val totalWords: Int = 0,
    val totalSyllables: Int = 0,
    val activeFamilyCount: Int = 0
) {
    fun tokenAt(cursor: Int): TokenSpan? {
        if (tokens.isEmpty()) return null
        return tokens.firstOrNull { cursor in it.start..it.end }
            ?: tokens.lastOrNull { it.end < cursor && cursor - it.end <= 2 }
    }

    fun familyAt(cursor: Int): Int? =
        spans.firstOrNull { cursor in it.start..it.end }?.familyIndex

    fun activeSectionFamilies(lineIndex: Int): Set<Int> {
        val result = mutableSetOf<Int>()
        for (span in spans) {
            val line = lines.firstOrNull { span.start >= it.startOffset && span.start <= it.endOffset }
            if (line != null && kotlin.math.abs(line.lineIndex - lineIndex) <= 6) {
                result += span.familyIndex
            }
        }
        return result
    }
}

data class RhymeSuggestion(
    val word: String,
    val syllableCount: Int,
    val category: RhymeCategory,
    val score: Int
)
