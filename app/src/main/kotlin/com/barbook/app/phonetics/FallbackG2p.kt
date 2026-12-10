package com.barbook.app.phonetics

import com.barbook.app.model.PhoneticWord
import com.barbook.app.model.PronunciationSource
import com.barbook.app.model.RhymeSensitivity
import com.barbook.app.model.SyllableInfo

object PhonemeUtils {
    val VOWELS = setOf(
        "AA", "AE", "AH", "AO", "AW", "AY",
        "EH", "ER", "EY", "IH", "IY", "OW",
        "OY", "UH", "UW"
    )

    val CONSONANTS = setOf(
        "B", "CH", "D", "DH", "F", "G", "HH", "JH", "K", "L",
        "M", "N", "NG", "P", "R", "S", "SH", "T", "TH", "V",
        "W", "Y", "Z", "ZH"
    )

    fun isVowel(phone: String): Boolean {
        val base = stripStress(phone)
        return base in VOWELS
    }

    fun isValidArpabet(tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return false
        return tokens.all { tok ->
            val clean = tok.uppercase()
            val base = stripStress(clean)
            if (base in VOWELS) {
                clean.length == base.length || (clean.length == base.length + 1 && clean.last() in '0'..'2')
            } else {
                clean in CONSONANTS
            }
        }
    }

    fun stripStress(phone: String): String {
        if (phone.isEmpty()) return phone
        val last = phone.last()
        return if (last in '0'..'2') phone.dropLast(1) else phone
    }

    fun stressOf(phone: String): Int {
        if (phone.isEmpty()) return 0
        return when (phone.last()) {
            '1' -> 1
            '2' -> 2
            else -> 0
        }
    }

    fun toSyllables(phones: List<String>): List<SyllableInfo> {
        val vowelIndices = phones.indices.filter { isVowel(phones[it]) }
        if (vowelIndices.isEmpty()) {
            return listOf(SyllableInfo(onset = emptyList(), vowel = "AH", coda = phones.map(::stripStress), stress = 1))
        }
        val result = ArrayList<SyllableInfo>(vowelIndices.size)
        var start = 0
        for (idxPos in vowelIndices.indices) {
            val vIdx = vowelIndices[idxPos]
            val nextVIdx = vowelIndices.getOrNull(idxPos + 1)
            val onset = phones.subList(start, vIdx).map(::stripStress)
            val vowelPhone = phones[vIdx]
            val vowel = stripStress(vowelPhone)
            val stress = stressOf(vowelPhone)
            val codaEnd = if (nextVIdx == null) {
                phones.size
            } else {
                val gap = nextVIdx - vIdx - 1
                if (gap <= 1) vIdx + 1 else vIdx + 1 + (gap / 2)
            }
            val coda = phones.subList(vIdx + 1, codaEnd).map(::stripStress)
            result += SyllableInfo(onset = onset, vowel = vowel, coda = coda, stress = stress)
            start = codaEnd
        }
        return result
    }

    fun normalizeVowel(vowel: String, sensitivity: RhymeSensitivity, stressed: Boolean): String =
        when (sensitivity) {
            RhymeSensitivity.TIGHT -> if (vowel == "AO") "AA" else vowel
            RhymeSensitivity.BALANCED -> when (vowel) {
                "AO" -> "AA"
                "IY" -> if (stressed) "IY" else "IH"
                "ER" -> if (stressed) "ER" else "AH"
                "UW" -> if (stressed) "UW" else "UH"
                else -> vowel
            }
            RhymeSensitivity.LOOSE -> when (vowel) {
                "AO" -> "AA"
                "UH" -> "UW"
                "IY" -> if (stressed) "IY" else "IH"
                "ER" -> if (stressed) "ER" else "AH"
                else -> vowel
            }
        }

    fun consonantClass(c: String): Char = when (stripStress(c)) {
        "M", "N", "NG" -> 'N'
        "P", "T", "K" -> 'T'
        "B", "D", "G" -> 'D'
        "F", "TH" -> 'F'
        "V", "DH" -> 'V'
        "S", "SH", "CH" -> 'S'
        "Z", "ZH", "JH" -> 'Z'
        "L" -> 'L'
        "R" -> 'R'
        else -> 'H'
    }

    fun codaBucket(coda: List<String>, loose: Boolean = false): String {
        if (coda.isEmpty()) return ""
        val mapped = StringBuilder(coda.size)
        for (c in coda) {
            var ch = consonantClass(c)
            if (loose) {
                ch = when (ch) {
                    'D' -> 'T'
                    'V' -> 'F'
                    'Z' -> 'S'
                    else -> ch
                }
            }
            if (mapped.isEmpty() || mapped.last() != ch) {
                mapped.append(ch)
            }
        }
        if (loose && mapped.length > 1 && mapped.last() == 'S') {
            mapped.deleteCharAt(mapped.length - 1)
        }
        return mapped.toString()
    }

    fun anchorSyllableIndex(syllables: List<SyllableInfo>): Int {
        val lastPrimary = syllables.indexOfLast { it.stress == 1 }
        if (lastPrimary >= 0) return lastPrimary
        val lastSecondary = syllables.indexOfLast { it.stress == 2 }
        if (lastSecondary >= 0) return lastSecondary
        return syllables.lastIndex.coerceAtLeast(0)
    }

    fun perfectKey(syllables: List<SyllableInfo>): String {
        val anchor = anchorSyllableIndex(syllables)
        val sb = StringBuilder()
        for (i in anchor until syllables.size) {
            val s = syllables[i]
            if (i > anchor) {
                sb.append('|')
                s.onset.forEach { sb.append(it).append('.') }
            }
            val v = if (s.vowel == "AO") "AA" else s.vowel
            sb.append(v)
            if (s.coda.isNotEmpty()) {
                sb.append(':')
                s.coda.forEach { sb.append(it) }
            }
        }
        return sb.toString()
    }

    fun slantKey(syllables: List<SyllableInfo>, sensitivity: RhymeSensitivity = RhymeSensitivity.BALANCED): String {
        val anchor = anchorSyllableIndex(syllables)
        val main = syllables[anchor]
        val v = normalizeVowel(main.vowel, sensitivity, stressed = true)
        return when (sensitivity) {
            RhymeSensitivity.TIGHT -> {
                val tail = syllables.subList(anchor, syllables.size).joinToString("-") { s ->
                    "${normalizeVowel(s.vowel, sensitivity, s.stress > 0)}:${codaBucket(s.coda, loose = false)}"
                }
                tail
            }
            RhymeSensitivity.BALANCED -> {
                if (anchor == syllables.lastIndex) {
                    "$v:${codaBucket(main.coda, loose = true)}"
                } else {
                    val last = syllables.last()
                    val lv = normalizeVowel(last.vowel, sensitivity, stressed = false)
                    "$v-$lv:${codaBucket(last.coda, loose = true)}"
                }
            }
            RhymeSensitivity.LOOSE -> {
                if (anchor == syllables.lastIndex) {
                    v
                } else {
                    val last = syllables.last()
                    "$v-${normalizeVowel(last.vowel, sensitivity, stressed = false)}"
                }
            }
        }
    }

    fun trailingMultiKey(syllables: List<SyllableInfo>): String? {
        if (syllables.size < 2) return null
        val a = syllables[syllables.size - 2]
        val b = syllables[syllables.size - 1]
        val va = normalizeVowel(a.vowel, RhymeSensitivity.BALANCED, stressed = a.stress > 0)
        val vb = normalizeVowel(b.vowel, RhymeSensitivity.BALANCED, stressed = b.stress > 0)
        return "$va-$vb:${codaBucket(b.coda, loose = true)}"
    }

    fun consonanceKey(syllables: List<SyllableInfo>): String? {
        val last = syllables.lastOrNull() ?: return null
        if (last.coda.isEmpty()) return if (last.vowel == "ER") "R" else null
        val prefix = if (last.vowel == "ER" && last.coda.firstOrNull() != "R") "R" else ""
        return prefix + last.coda.joinToString("")
    }

    fun buildPhoneticWord(word: String, phones: List<String>, source: PronunciationSource): PhoneticWord {
        val syllables = toSyllables(phones)
        return PhoneticWord(
            word = word,
            phonemes = phones,
            syllables = syllables,
            source = source
        )
    }

    fun normalizeToken(raw: String): String {
        return raw.lowercase()
            .replace('\u2019', '\'')
            .replace('\u2018', '\'')
            .trim { !it.isLetterOrDigit() && it != '\'' }
            .trimEnd('\'').let { trimmed ->
                if (raw.lowercase().endsWith("in'") || raw.lowercase().endsWith("in\u2019")) {
                    "${trimmed}'"
                } else {
                    trimmed.trimStart('\'')
                }
            }
    }
}

/**
 * Deterministic grapheme-to-phoneme fallback for slang, proper nouns, and words outside CMUdict.
 */
object FallbackG2p {
    private val builtinSlang = mapOf(
        "finna" to listOf("F", "IH1", "N", "AH0"),
        "tryna" to listOf("T", "R", "AY1", "N", "AH0"),
        "gonna" to listOf("G", "AH1", "N", "AH0"),
        "wanna" to listOf("W", "AA1", "N", "AH0"),
        "outta" to listOf("AW1", "T", "AH0"),
        "kinda" to listOf("K", "AY1", "N", "D", "AH0"),
        "sorta" to listOf("S", "AO1", "R", "T", "AH0"),
        "gotta" to listOf("G", "AA1", "T", "AH0"),
        "lemme" to listOf("L", "EH1", "M", "IY0"),
        "gimme" to listOf("G", "IH1", "M", "IY0"),
        "y'all" to listOf("Y", "AO1", "L"),
        "ain't" to listOf("EY1", "N", "T"),
        "bruh" to listOf("B", "R", "AH1"),
        "bro" to listOf("B", "R", "OW1"),
        "vibe" to listOf("V", "AY1", "B"),
        "vibes" to listOf("V", "AY1", "B", "Z"),
        "vibin'" to listOf("V", "AY1", "B", "IH0", "N"),
        "lowkey" to listOf("L", "OW1", "K", "IY2"),
        "highkey" to listOf("HH", "AY1", "K", "IY2"),
        "ima" to listOf("AY1", "M", "AH0"),
        "imma" to listOf("AY1", "M", "AH0"),
        "'cause" to listOf("K", "AH1", "Z"),
        "cuz" to listOf("K", "AH1", "Z"),
        "'til" to listOf("T", "IH1", "L"),
        "til" to listOf("T", "IH1", "L"),
        "yeah" to listOf("Y", "AE1"),
        "nah" to listOf("N", "AA1"),
        "uh" to listOf("AH1"),
        "woah" to listOf("W", "OW1"),
        "whoa" to listOf("W", "OW1"),
        "drip" to listOf("D", "R", "IH1", "P"),
        "flex" to listOf("F", "L", "EH1", "K", "S"),
        "bussin" to listOf("B", "AH1", "S", "IH0", "N"),
        "bussin'" to listOf("B", "AH1", "S", "IH0", "N")
    )

    fun estimate(normalized: String): PhoneticWord {
        builtinSlang[normalized]?.let { phones ->
            return PhonemeUtils.buildPhoneticWord(normalized, phones, PronunciationSource.ESTIMATED)
        }

        val clean = normalized.filter { it.isLetter() }
        if (clean.isEmpty()) {
            return PhonemeUtils.buildPhoneticWord(normalized, listOf("AH1"), PronunciationSource.ESTIMATED)
        }

        val silentE = clean.length >= 3 &&
            clean.endsWith('e') &&
            !clean.endsWith("le") &&
            !isVowelChar(clean[clean.length - 2]) &&
            clean.dropLast(1).any { isVowelChar(it) }
        val core = if (silentE) clean.dropLast(1) else clean
        val phones = mutableListOf<String>()
        var i = 0

        while (i < core.length) {
            val rem = core.substring(i)
            when {
                rem.startsWith("tion") -> { phones += listOf("SH", "AH0", "N"); i += 4 }
                rem.startsWith("sion") -> { phones += listOf("ZH", "AH0", "N"); i += 4 }
                rem.startsWith("eigh") -> { phones += "EY"; i += 4 }
                rem.startsWith("ough") -> { phones += "OW"; i += 4 }
                rem.startsWith("ould") -> { phones += listOf("UH", "D"); i += 4 }
                rem.startsWith("igh") -> { phones += "AY"; i += 3 }
                rem.startsWith("tch") -> { phones += "CH"; i += 3 }
                rem.startsWith("dge") -> { phones += "JH"; i += 3 }
                rem.startsWith("air") || rem.startsWith("are") -> { phones += listOf("EH", "R"); i += 3 }
                rem.startsWith("ear") -> { phones += listOf("IH", "R"); i += 3 }
                rem.startsWith("ing") && i + 3 == core.length -> { phones += listOf("IH0", "NG"); i += 3 }
                rem.startsWith("ch") -> { phones += "CH"; i += 2 }
                rem.startsWith("sh") -> { phones += "SH"; i += 2 }
                rem.startsWith("th") -> { phones += "TH"; i += 2 }
                rem.startsWith("ph") -> { phones += "F"; i += 2 }
                rem.startsWith("ng") -> { phones += "NG"; i += 2 }
                rem.startsWith("ck") -> { phones += "K"; i += 2 }
                rem.startsWith("qu") -> { phones += listOf("K", "W"); i += 2 }
                rem.startsWith("wh") -> { phones += "W"; i += 2 }
                rem.startsWith("wr") -> { phones += "R"; i += 2 }
                rem.startsWith("kn") && i == 0 -> { phones += "N"; i += 2 }
                rem.startsWith("ee") || rem.startsWith("ea") || rem.startsWith("ie") -> { phones += "IY"; i += 2 }
                rem.startsWith("oo") -> { phones += "UW"; i += 2 }
                rem.startsWith("ai") || rem.startsWith("ay") || rem.startsWith("ey") -> { phones += "EY"; i += 2 }
                rem.startsWith("oa") -> { phones += "OW"; i += 2 }
                rem.startsWith("oi") || rem.startsWith("oy") -> { phones += "OY"; i += 2 }
                rem.startsWith("ou") || rem.startsWith("ow") -> { phones += if (i + 2 == core.length && rem.startsWith("ow")) "OW" else "AW"; i += 2 }
                rem.startsWith("au") || rem.startsWith("aw") -> { phones += "AO"; i += 2 }
                rem.startsWith("ar") -> { phones += listOf("AA", "R"); i += 2 }
                rem.startsWith("or") -> { phones += listOf("AO", "R"); i += 2 }
                rem.startsWith("er") || rem.startsWith("ir") || rem.startsWith("ur") -> { phones += "ER"; i += 2 }
                else -> {
                    val c = core[i]
                    val isLastVowelBeforeSilentE = silentE && isVowelChar(c) && (i + 1 until core.length).none { isVowelChar(core[it]) }
                    val isDoubleCons = i + 1 < core.length && core[i + 1] == c && !isVowelChar(c)
                    when (c) {
                        'a' -> phones += if (isLastVowelBeforeSilentE) "EY" else "AE"
                        'e' -> phones += if (isLastVowelBeforeSilentE || (i == core.lastIndex && core.none { it != 'e' && isVowelChar(it) })) "IY" else "EH"
                        'i' -> phones += if (isLastVowelBeforeSilentE) "AY" else "IH"
                        'o' -> phones += if (isLastVowelBeforeSilentE || i == core.lastIndex) "OW" else "AA"
                        'u' -> phones += if (isLastVowelBeforeSilentE) "UW" else "AH"
                        'y' -> {
                            val hasOtherVowel = core.any { isVowelChar(it) }
                            phones += when {
                                i == 0 -> "Y"
                                !hasOtherVowel -> "AY"
                                i == core.lastIndex -> "IY"
                                else -> "IH"
                            }
                        }
                        'b' -> phones += "B"
                        'c' -> phones += if (i + 1 < core.length && core[i + 1] in "eiy") "S" else "K"
                        'd' -> phones += "D"
                        'f' -> phones += "F"
                        'g' -> phones += if (i + 1 < core.length && core[i + 1] in "eiy") "JH" else "G"
                        'h' -> phones += "HH"
                        'j' -> phones += "JH"
                        'k' -> phones += "K"
                        'l' -> {
                            if (clean.endsWith("le") && i == core.lastIndex - 1 && i > 0 && !isVowelChar(core[i - 1])) {
                                phones += listOf("AH0", "L")
                                i++ // skip trailing 'e'
                            } else {
                                phones += "L"
                            }
                        }
                        'm' -> phones += "M"
                        'n' -> phones += "N"
                        'p' -> phones += "P"
                        'q' -> phones += "K"
                        'r' -> phones += "R"
                        's' -> phones += if (i == core.lastIndex && i > 0 && core[i - 1] in "aeiouybdglmnrv") "Z" else "S"
                        't' -> phones += "T"
                        'v' -> phones += "V"
                        'w' -> phones += "W"
                        'x' -> phones += listOf("K", "S")
                        'z' -> phones += "Z"
                    }
                    i += if (isDoubleCons) 2 else 1
                }
            }
        }

        // Assign primary stress if no vowel has explicit stress
        val vIndices = phones.indices.filter { PhonemeUtils.isVowel(phones[it]) }
        if (vIndices.isEmpty()) {
            phones += "AH1"
        } else if (vIndices.none { phones[it].last() == '1' }) {
            val primaryIdx = if (vIndices.size == 1) vIndices[0] else vIndices[0]
            for (vi in vIndices) {
                if (phones[vi].last() !in '0'..'2') {
                    phones[vi] = phones[vi] + if (vi == primaryIdx) "1" else "0"
                }
            }
        }

        return PhonemeUtils.buildPhoneticWord(normalized, phones, PronunciationSource.ESTIMATED)
    }

    private fun isVowelChar(c: Char): Boolean = c in "aeiou"
}
