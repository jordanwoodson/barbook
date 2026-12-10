package com.barbook.app.phonetics

import com.barbook.app.model.CustomPronunciation
import com.barbook.app.model.PhoneticWord
import com.barbook.app.model.PronunciationSource
import com.barbook.app.model.RhymeCategory
import com.barbook.app.model.RhymeSensitivity
import com.barbook.app.model.RhymeSuggestion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

class PhoneticEngine(initialDictionary: CmuDictionary = CmuDictionary.EMPTY) {
    @Volatile
    private var dictionary: CmuDictionary = initialDictionary

    @Volatile
    private var overrides: Map<String, List<String>> = emptyMap()

    private val cache = ConcurrentHashMap<String, PhoneticWord>()

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    val isDictionaryLoaded: Boolean get() = dictionary.size > 0
    val dictionarySize: Int get() = dictionary.size

    fun installDictionary(dict: CmuDictionary) {
        dictionary = dict
        cache.clear()
        _revision.value += 1
    }

    fun setCustomPronunciations(list: List<CustomPronunciation>) {
        val next = HashMap<String, List<String>>(list.size)
        for (item in list) {
            val key = PhonemeUtils.normalizeToken(item.word)
            val phones = item.phonemes.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (key.isNotEmpty() && phones.isNotEmpty()) {
                next[key] = phones
            }
        }
        overrides = next
        cache.clear()
        _revision.value += 1
    }

    /**
     * Resolves a user-entered hint ("dinner" or "F IH1 N AH0") into ARPAbet space-delimited phonemes.
     */
    fun resolveOverrideInput(referenceOrArpabet: String): String? {
        val trimmed = referenceOrArpabet.trim()
        if (trimmed.isEmpty()) return null
        val parts = trimmed.split(Regex("\\s+"))
        if (PhonemeUtils.isValidArpabet(parts)) {
            return parts.joinToString(" ") { raw ->
                val up = raw.uppercase()
                if (PhonemeUtils.isVowel(up) && up.last() !in '0'..'2') "${up}1" else up
            }
        }
        val phones = parts.flatMap { token ->
            val norm = PhonemeUtils.normalizeToken(token)
            if (norm.isEmpty()) emptyList() else analyzeWithoutOverride(norm).phonemes
        }
        return phones.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    fun analyzeWord(raw: String): PhoneticWord {
        val norm = PhonemeUtils.normalizeToken(raw)
        if (norm.isEmpty()) {
            return PhonemeUtils.buildPhoneticWord("", emptyList(), PronunciationSource.ESTIMATED)
        }
        cache[norm]?.let { return it }

        val resolved = overrides[norm]?.let {
            PhonemeUtils.buildPhoneticWord(norm, it, PronunciationSource.CUSTOM)
        } ?: analyzeWithoutOverride(norm)

        if (cache.size > 16_000) cache.clear()
        cache[norm] = resolved
        return resolved
    }

    private fun analyzeWithoutOverride(norm: String): PhoneticWord {
        dictionary.lookup(norm)?.let {
            return PhonemeUtils.buildPhoneticWord(norm, it, PronunciationSource.CMUDICT)
        }

        // Dropped-g participle: runnin' -> running with final NG replaced by N
        if (norm.endsWith("in'") && norm.length >= 4) {
            val ing = norm.dropLast(1) + "g"
            dictionary.lookup(ing)?.let { phones ->
                val adjusted = if (phones.lastOrNull() == "NG") phones.dropLast(1) + "N" else phones
                return PhonemeUtils.buildPhoneticWord(norm, adjusted, PronunciationSource.CMUDICT)
            }
        }

        // Regular plural / possessive inflection
        if (norm.endsWith("'s") && norm.length >= 3) {
            dictionary.lookup(norm.dropLast(2))?.let { root ->
                return PhonemeUtils.buildPhoneticWord(norm, appendPlural(root), PronunciationSource.CMUDICT)
            }
        }
        if (norm.endsWith("s") && !norm.endsWith("ss") && norm.length >= 4) {
            dictionary.lookup(norm.dropLast(1))?.let { root ->
                return PhonemeUtils.buildPhoneticWord(norm, appendPlural(root), PronunciationSource.CMUDICT)
            }
        }

        // Regular past tense inflection
        if (norm.endsWith("ed") && norm.length >= 4) {
            val stem = dictionary.lookup(norm.dropLast(2)) ?: dictionary.lookup(norm.dropLast(1))
            if (stem != null) {
                return PhonemeUtils.buildPhoneticWord(norm, appendPast(stem), PronunciationSource.CMUDICT)
            }
        }

        return FallbackG2p.estimate(norm)
    }

    fun countLineSyllables(line: String): Int {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || (trimmed.startsWith("[") && trimmed.endsWith("]"))) return 0
        var total = 0
        val matcher = WORD_REGEX.findAll(trimmed)
        for (match in matcher) {
            val norm = PhonemeUtils.normalizeToken(match.value)
            if (norm.any { it.isLetter() }) {
                total += analyzeWord(norm).syllableCount
            }
        }
        return total
    }

    fun findRhymes(
        rawQuery: String,
        category: RhymeCategory,
        syllableFilter: Int? = null,
        limit: Int = 48
    ): List<RhymeSuggestion> {
        val norm = PhonemeUtils.normalizeToken(rawQuery)
        if (norm.isEmpty()) return emptyList()
        val target = analyzeWord(norm)
        val pKey = PhonemeUtils.perfectKey(target.syllables)
        val sKey = PhonemeUtils.slantKey(target.syllables, RhymeSensitivity.BALANCED)
        val mKey = PhonemeUtils.trailingMultiKey(target.syllables)
        val cKey = PhonemeUtils.consonanceKey(target.syllables)
        val targetLastVowel = target.syllables.lastOrNull()?.vowel
        val dict = dictionary

        val seen = HashSet<String>(limit * 2)
        seen += norm
        val out = ArrayList<RhymeSuggestion>(limit)

        fun collect(words: List<String>?, cat: RhymeCategory, baseScore: Int, maxFromBucket: Int = limit, filter: (PhoneticWord) -> Boolean = { true }) {
            if (words == null) return
            var added = 0
            for (candidate in words) {
                if (added >= maxFromBucket) break
                if (!seen.add(candidate)) continue
                val analyzed = analyzeWord(candidate)
                if (syllableFilter != null) {
                    if (syllableFilter >= 4 && analyzed.syllableCount < 4) continue
                    if (syllableFilter in 1..3 && analyzed.syllableCount != syllableFilter) continue
                }
                if (!filter(analyzed)) continue
                val rank = dict.frequencyRank(candidate)
                val freqBonus = when {
                    rank < 2_500 -> 48
                    rank < 8_000 -> 40
                    rank < 20_000 -> 30
                    rank < 45_000 -> 18
                    rank < 80_000 -> 6
                    else -> -28
                }
                val sylMatchBonus = if (analyzed.syllableCount == target.syllableCount) 6 else 0
                out += RhymeSuggestion(
                    word = candidate,
                    syllableCount = analyzed.syllableCount,
                    category = cat,
                    score = baseScore + freqBonus + sylMatchBonus
                )
                added++
            }
        }

        when (category) {
            RhymeCategory.EXACT -> {
                collect(dict.byPerfect[pKey], RhymeCategory.EXACT, 100) { cand ->
                    // Skip trivial homophone endings with identical onset
                    cand.phonemes != target.phonemes
                }
            }
            RhymeCategory.NEAR -> {
                collect(dict.byPerfect[pKey], RhymeCategory.EXACT, 96, maxFromBucket = limit) { it.phonemes != target.phonemes }
                collect(dict.bySlant[sKey], RhymeCategory.NEAR, 88, maxFromBucket = limit) { PhonemeUtils.perfectKey(it.syllables) != pKey }
                if (mKey != null) {
                    collect(dict.byMulti[mKey], RhymeCategory.MULTI, 84, maxFromBucket = limit / 2) { it.syllableCount >= 2 }
                }
            }
            RhymeCategory.MULTI -> {
                if (mKey != null) {
                    collect(dict.byMulti[mKey], RhymeCategory.MULTI, 95, maxFromBucket = limit) { it.syllableCount >= 2 }
                }
                collect(dict.byPerfect[pKey], RhymeCategory.EXACT, 78, maxFromBucket = limit) { it.syllableCount >= 2 && it.phonemes != target.phonemes }
            }
            RhymeCategory.CONSONANCE -> {
                collect(dict.byConsonance[cKey], RhymeCategory.CONSONANCE, 65) { cand ->
                    cand.syllables.lastOrNull()?.vowel != targetLastVowel
                }
            }
        }

        return out
            .sortedWith(compareByDescending<RhymeSuggestion> { it.score }.thenBy { dict.frequencyRank(it.word) })
            .take(limit)
    }

    private fun appendPlural(root: List<String>): List<String> {
        val last = PhonemeUtils.stripStress(root.lastOrNull().orEmpty())
        return when (last) {
            "S", "Z", "SH", "ZH", "CH", "JH" -> root + listOf("IH0", "Z")
            "P", "T", "K", "F", "TH" -> root + "S"
            else -> root + "Z"
        }
    }

    private fun appendPast(root: List<String>): List<String> {
        val last = PhonemeUtils.stripStress(root.lastOrNull().orEmpty())
        return when (last) {
            "T", "D" -> root + listOf("IH0", "D")
            "P", "K", "F", "TH", "S", "SH", "CH" -> root + "T"
            else -> root + "D"
        }
    }

    companion object {
        val WORD_REGEX = Regex("[A-Za-z][A-Za-z0-9'\u2019]*|[A-Za-z0-9'\u2019]*[A-Za-z]")
    }
}
