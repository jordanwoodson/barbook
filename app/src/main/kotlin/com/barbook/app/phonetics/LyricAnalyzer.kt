package com.barbook.app.phonetics

import com.barbook.app.model.AnalyzedLine
import com.barbook.app.model.HighlightMode
import com.barbook.app.model.HighlightSpan
import com.barbook.app.model.LyricAnalysis
import com.barbook.app.model.MeterStatus
import com.barbook.app.model.RhymeSensitivity
import com.barbook.app.model.TokenSpan
import kotlin.math.abs

class LyricAnalyzer(private val engine: PhoneticEngine) {

    fun analyze(
        text: String,
        mode: HighlightMode,
        sensitivity: RhymeSensitivity,
        explicitTargetSyllables: Int = 0
    ): LyricAnalysis {
        val rawLines = text.split('\n')
        val lineDrafts = ArrayList<LineDraft>(rawLines.size)
        val allTokens = ArrayList<TokenSpan>()
        var offset = 0

        for ((index, rawLine) in rawLines.withIndex()) {
            val endOffset = offset + rawLine.length
            val trimmed = rawLine.trim()
            val isBlank = trimmed.isEmpty()
            val isHeader = !isBlank && trimmed.startsWith("[") && trimmed.endsWith("]")
            val lineTokens = ArrayList<TokenSpan>()
            var syllables = 0

            if (!isBlank && !isHeader) {
                for (match in PhoneticEngine.WORD_REGEX.findAll(rawLine)) {
                    val norm = PhonemeUtils.normalizeToken(match.value)
                    if (norm.none { it.isLetter() }) continue
                    val phonetic = engine.analyzeWord(norm)
                    val span = TokenSpan(
                        raw = match.value,
                        normalized = norm,
                        start = offset + match.range.first,
                        end = offset + match.range.last + 1,
                        lineIndex = index,
                        phonetic = phonetic
                    )
                    lineTokens += span
                    allTokens += span
                    syllables += phonetic.syllableCount
                }
            }

            lineDrafts += LineDraft(
                lineIndex = index,
                startOffset = offset,
                endOffset = endOffset,
                text = rawLine,
                isBlank = isBlank,
                isSectionHeader = isHeader,
                syllableCount = syllables,
                tokens = lineTokens
            )
            offset = endOffset + 1
        }

        // Split into sections at [Header] lines so scheme letters & color families reset cleanly per section.
        val sections = mutableListOf<List<LineDraft>>()
        var current = mutableListOf<LineDraft>()
        for (draft in lineDrafts) {
            if (draft.isSectionHeader) {
                if (current.isNotEmpty()) sections += current
                sections += listOf(draft)
                current = mutableListOf()
            } else {
                current += draft
            }
        }
        if (current.isNotEmpty()) sections += current

        val endFamilyByLine = HashMap<Int, Int>()
        val schemeLetterByLine = HashMap<Int, String>()
        val targetByLine = HashMap<Int, Int>()
        val spans = ArrayList<HighlightSpan>()
        val usedFamilies = HashSet<Int>()

        for (section in sections) {
            val lyricLines = section.filter { !it.isBlank && !it.isSectionHeader && it.tokens.isNotEmpty() }
            if (lyricLines.isEmpty()) continue

            val sectionTarget = if (explicitTargetSyllables > 0) {
                explicitTargetSyllables
            } else {
                medianSyllables(lyricLines.map { it.syllableCount })
            }
            for (line in lyricLines) {
                targetByLine[line.lineIndex] = sectionTarget
            }

            val familyKeyToIndex = LinkedHashMap<String, Int>()
            fun allocateFamily(key: String): Int =
                familyKeyToIndex.getOrPut(key) {
                    val idx = familyKeyToIndex.size % PALETTE_SIZE
                    usedFamilies += idx
                    idx
                }

            // 1. Always compute end-of-line scheme letters per section (displayed in gutter when enabled).
            val endTokens = lyricLines.mapNotNull { line -> line.tokens.lastOrNull() }
            val endGroups = groupTokensByRhyme(endTokens, sensitivity, maxLineDistance = 8, includeStopWords = true)
            val schemeLetterByKey = LinkedHashMap<String, String>()
            for ((groupKey, members) in endGroups) {
                if (members.size < 2) continue
                // Require at least two distinct surface words OR adjacent intentional refrain lines
                val distinctWords = members.mapTo(HashSet()) { it.normalized }.size
                val isCloseRefrain = members.size >= 2 && (members.last().lineIndex - members.first().lineIndex) <= 2
                if (distinctWords < 2 && !isCloseRefrain) continue

                val familyIdx = allocateFamily("end:$groupKey")
                val letter = schemeLetterByKey.getOrPut(groupKey) { schemeLabel(schemeLetterByKey.size) }
                for (tok in members) {
                    endFamilyByLine[tok.lineIndex] = familyIdx
                    schemeLetterByLine[tok.lineIndex] = letter
                }
            }

            if (mode == HighlightMode.OFF) continue

            val claimedRanges = mutableListOf<IntRange>()
            fun isClaimed(start: Int, end: Int): Boolean =
                claimedRanges.any { start <= it.last && end - 1 >= it.first }

            // 2. Cross-word multisyllabic vowel chains (2 and 3 consecutive syllables).
            if (mode == HighlightMode.MULTIS || mode == HighlightMode.FAMILIES) {
                val multiSpans = findMultiSyllableChains(lyricLines, sensitivity, ::allocateFamily)
                for (ms in multiSpans) {
                    if (!isClaimed(ms.start, ms.end)) {
                        spans += ms
                        claimedRanges += (ms.start until ms.end)
                        val matchingEnd = endTokens.firstOrNull { it.start >= ms.start && it.end <= ms.end }
                        if (matchingEnd != null && endFamilyByLine.containsKey(matchingEnd.lineIndex)) {
                            endFamilyByLine[matchingEnd.lineIndex] = ms.familyIndex
                        }
                    }
                }
            }

            // 3. End-of-line highlights (inherit existing end family index).
            if (mode == HighlightMode.END || mode == HighlightMode.FAMILIES) {
                for (tok in endTokens) {
                    val fam = endFamilyByLine[tok.lineIndex] ?: continue
                    if (!isClaimed(tok.start, tok.end)) {
                        spans += HighlightSpan(
                            start = tok.start,
                            end = tok.end,
                            familyIndex = fam,
                            isMulti = false,
                            isEndWord = true
                        )
                        claimedRanges += (tok.start until tok.end)
                    }
                }
            }

            // 4. Internal + end-connected word rhymes in Families mode.
            if (mode == HighlightMode.FAMILIES) {
                val sectionTokens = lyricLines.flatMap { it.tokens }
                val endKeyByTokenStart = endTokens.associate { it.start to PhonemeUtils.slantKey(it.phonetic.syllables, sensitivity) }
                val internalGroups = groupTokensByRhyme(sectionTokens, sensitivity, maxLineDistance = 6, includeStopWords = false)
                for ((groupKey, members) in internalGroups) {
                    val distinctWords = members.mapTo(HashSet()) { it.normalized }
                    if (distinctWords.size < 2) continue
                    // Link internal rhyme color to any end rhyme in the section with the same slant key.
                    val matchingEndLine = members.firstNotNullOfOrNull { m ->
                        if (endKeyByTokenStart[m.start] == groupKey) endFamilyByLine[m.lineIndex] else null
                    }
                    val familyIdx = matchingEndLine ?: allocateFamily("int:$groupKey")
                    for (tok in members) {
                        if (!isClaimed(tok.start, tok.end)) {
                            spans += HighlightSpan(
                                start = tok.start,
                                end = tok.end,
                                familyIndex = familyIdx,
                                isMulti = false,
                                isEndWord = endKeyByTokenStart.containsKey(tok.start)
                            )
                            claimedRanges += (tok.start until tok.end)
                        }
                    }
                }
            }
        }

        val sortedSpans = spans.sortedBy { it.start }
        val analyzedLines = lineDrafts.map { d ->
            val target = targetByLine[d.lineIndex] ?: 0
            val meter = when {
                d.isBlank || d.isSectionHeader || target <= 2 || d.syllableCount == 0 -> MeterStatus.NEUTRAL
                abs(d.syllableCount - target) <= 1 -> MeterStatus.TIGHT
                d.syllableCount - target >= 3 -> MeterStatus.LONG
                target - d.syllableCount >= 3 -> MeterStatus.SHORT
                else -> MeterStatus.NEUTRAL
            }
            AnalyzedLine(
                lineIndex = d.lineIndex,
                startOffset = d.startOffset,
                endOffset = d.endOffset,
                text = d.text,
                isBlank = d.isBlank,
                isSectionHeader = d.isSectionHeader,
                syllableCount = d.syllableCount,
                endFamilyIndex = endFamilyByLine[d.lineIndex],
                schemeLetter = schemeLetterByLine[d.lineIndex],
                sectionTargetSyllables = target,
                meterStatus = meter,
                tokens = d.tokens
            )
        }

        return LyricAnalysis(
            lines = analyzedLines,
            spans = sortedSpans,
            tokens = allTokens,
            totalBars = analyzedLines.count { !it.isBlank && !it.isSectionHeader },
            totalWords = allTokens.size,
            totalSyllables = analyzedLines.sumOf { it.syllableCount },
            activeFamilyCount = usedFamilies.size
        )
    }

    private fun groupTokensByRhyme(
        tokens: List<TokenSpan>,
        sensitivity: RhymeSensitivity,
        maxLineDistance: Int,
        includeStopWords: Boolean
    ): Map<String, List<TokenSpan>> {
        val byKey = LinkedHashMap<String, MutableList<TokenSpan>>()
        for (tok in tokens) {
            if (!includeStopWords && (tok.normalized in STOP_WORDS || tok.normalized.length <= 1)) continue
            val key = PhonemeUtils.slantKey(tok.phonetic.syllables, sensitivity)
            if (key.isEmpty()) continue
            byKey.getOrPut(key) { ArrayList() }.add(tok)
        }
        val filtered = LinkedHashMap<String, List<TokenSpan>>()
        for ((key, list) in byKey) {
            val active = list.filter { tok ->
                list.any { other -> other !== tok && abs(other.lineIndex - tok.lineIndex) <= maxLineDistance }
            }
            if (active.size >= 2) {
                filtered[key] = active
            }
        }
        return filtered
    }

    private fun findMultiSyllableChains(
        lyricLines: List<LineDraft>,
        sensitivity: RhymeSensitivity,
        allocateFamily: (String) -> Int
    ): List<HighlightSpan> {
        val flat = ArrayList<SyllableNode>()
        for (line in lyricLines) {
            for (tok in line.tokens) {
                for (syl in tok.phonetic.syllables) {
                    flat += SyllableNode(
                        lineIndex = line.lineIndex,
                        token = tok,
                        vowel = PhonemeUtils.normalizeVowel(syl.vowel, sensitivity, stressed = syl.stress > 0),
                        codaBucket = PhonemeUtils.codaBucket(syl.coda, loose = true),
                        stress = syl.stress
                    )
                }
            }
        }

        val usedIndices = BooleanArray(flat.size)
        val out = ArrayList<HighlightSpan>()

        for (ngram in intArrayOf(3, 2)) {
            val buckets = LinkedHashMap<String, MutableList<Int>>()
            for (i in 0..(flat.size - ngram)) {
                val slice = flat.subList(i, i + ngram)
                // Keep multi-chains within a single bar and on whole-word boundaries for legible pill rendering.
                val lineIdx = slice.first().lineIndex
                if (slice.any { it.lineIndex != lineIdx }) continue
                if (i > 0 && flat[i - 1].token === slice.first().token) continue
                if (i + ngram < flat.size && flat[i + ngram].token === slice.last().token) continue
                if (slice.none { it.stress > 0 }) continue
                if (slice.all { it.token.normalized in STOP_WORDS }) continue

                val vowels = slice.joinToString("-") { it.vowel }
                val key = if (sensitivity == RhymeSensitivity.LOOSE) {
                    vowels
                } else {
                    "$vowels:${slice.last().codaBucket}"
                }
                buckets.getOrPut(key) { ArrayList() }.add(i)
            }

            for ((key, starts) in buckets) {
                if (starts.size < 2) continue
                val qualifying = starts.filter { s ->
                    if ((s until s + ngram).any { usedIndices[it] }) return@filter false
                    val sWords = phraseSignature(flat, s, ngram)
                    val sLine = flat[s].lineIndex
                    starts.any { other ->
                        other != s &&
                            abs(other - s) >= ngram &&
                            abs(flat[other].lineIndex - sLine) <= 5 &&
                            phraseSignature(flat, other, ngram) != sWords &&
                            sharesLessThanAllContentWords(flat, s, other, ngram)
                    }
                }
                if (qualifying.size < 2) continue
                // Favor pairs anchored at content words or distinct phrases rather than noisy double schwas.
                if (key.startsWith("AH-AH")) continue
                val familyIdx = allocateFamily("multi:$ngram:$key")
                for (s in qualifying) {
                    if ((s until s + ngram).any { usedIndices[it] }) continue
                    for (k in s until s + ngram) usedIndices[k] = true
                    val firstTok = flat[s].token
                    val lastTok = flat[s + ngram - 1].token
                    out += HighlightSpan(
                        start = firstTok.start,
                        end = lastTok.end,
                        familyIndex = familyIdx,
                        isMulti = true,
                        isEndWord = false
                    )
                }
            }
        }
        return out
    }

    private fun phraseSignature(flat: List<SyllableNode>, start: Int, count: Int): String =
        (start until start + count).map { flat[it].token.normalized }.distinct().joinToString(" ")

    private fun sharesLessThanAllContentWords(flat: List<SyllableNode>, a: Int, b: Int, count: Int): Boolean {
        val wa = (a until a + count).map { flat[it].token.normalized }.filter { it !in STOP_WORDS }.toSet()
        val wb = (b until b + count).map { flat[it].token.normalized }.filter { it !in STOP_WORDS }.toSet()
        if (wa.isEmpty() || wb.isEmpty()) return false
        return wa != wb
    }

    private fun medianSyllables(values: List<Int>): Int {
        val nonZero = values.filter { it > 0 }.sorted()
        if (nonZero.isEmpty()) return 0
        return nonZero[nonZero.size / 2]
    }

    private fun schemeLabel(index: Int): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        return if (index < alphabet.length) {
            alphabet[index].toString()
        } else {
            "${alphabet[index % alphabet.length]}${(index / alphabet.length) + 1}"
        }
    }

    private data class LineDraft(
        val lineIndex: Int,
        val startOffset: Int,
        val endOffset: Int,
        val text: String,
        val isBlank: Boolean,
        val isSectionHeader: Boolean,
        val syllableCount: Int,
        val tokens: List<TokenSpan>
    )

    private data class SyllableNode(
        val lineIndex: Int,
        val token: TokenSpan,
        val vowel: String,
        val codaBucket: String,
        val stress: Int
    )

    companion object {
        const val PALETTE_SIZE = 8

        private val STOP_WORDS = setOf(
            "a", "an", "and", "are", "as", "at", "be", "but", "by", "did",
            "do", "for", "from", "got", "had", "has", "have", "he", "her",
            "him", "his", "i", "if", "in", "into", "is", "it", "its", "just",
            "me", "my", "no", "not", "of", "on", "or", "our", "out", "she",
            "so", "than", "that", "the", "their", "them", "then", "there",
            "they", "this", "to", "up", "us", "was", "we", "were", "what",
            "when", "who", "will", "with", "you", "your", "i'm", "it's"
        )
    }
}
