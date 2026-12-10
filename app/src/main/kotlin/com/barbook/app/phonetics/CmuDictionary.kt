package com.barbook.app.phonetics

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

/**
 * Compact in-memory CMU Pronouncing Dictionary (BSD-2-Clause) with precomputed rhyme buckets.
 */
class CmuDictionary private constructor(
    private val entries: Map<String, String>,
    private val ranks: Map<String, Int>,
    val byPerfect: Map<String, List<String>>,
    val bySlant: Map<String, List<String>>,
    val byMulti: Map<String, List<String>>,
    val byConsonance: Map<String, List<String>>
) {
    fun lookup(word: String): List<String>? = entries[word]?.split(' ')

    /** Lower rank means higher everyday English frequency (cmudict.tsv is pre-sorted by frequency). */
    fun frequencyRank(word: String): Int = ranks[word] ?: Int.MAX_VALUE

    val size: Int get() = entries.size

    companion object {
        val EMPTY = CmuDictionary(emptyMap(), emptyMap(), emptyMap(), emptyMap(), emptyMap(), emptyMap())

        // loadFromStream reads plain UTF-8 word<TAB>ARPABET lines ordered by English frequency.
        fun loadFromStream(inputStream: InputStream): CmuDictionary {
            val entries = HashMap<String, String>(135_000)
            val ranks = HashMap<String, Int>(135_000)
            val perfect = HashMap<String, MutableList<String>>(24_000)
            val slant = HashMap<String, MutableList<String>>(4_000)
            val multi = HashMap<String, MutableList<String>>(8_000)
            val consonance = HashMap<String, MutableList<String>>(2_000)

            var lineRank = 0
            BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 65_536).useLines { lines ->
                for (line in lines) {
                    val tab = line.indexOf('\t')
                    if (tab <= 0) continue
                    val word = line.substring(0, tab)
                    val phoneStr = line.substring(tab + 1)
                    entries[word] = phoneStr
                    ranks[word] = lineRank++

                    if (!isSuggestible(word)) continue
                    val phones = phoneStr.split(' ')
                    val syllables = PhonemeUtils.toSyllables(phones)

                    val pKey = PhonemeUtils.perfectKey(syllables)
                    val pList = perfect.getOrPut(pKey) { ArrayList() }
                    if (pList.size < 220) pList.add(word)

                    val sKey = PhonemeUtils.slantKey(syllables)
                    val sList = slant.getOrPut(sKey) { ArrayList() }
                    if (sList.size < 260) sList.add(word)

                    val mKey = PhonemeUtils.trailingMultiKey(syllables)
                    if (mKey != null) {
                        val mList = multi.getOrPut(mKey) { ArrayList() }
                        if (mList.size < 220) mList.add(word)
                    }

                    val cKey = PhonemeUtils.consonanceKey(syllables)
                    if (cKey != null) {
                        val cList = consonance.getOrPut(cKey) { ArrayList() }
                        if (cList.size < 180) cList.add(word)
                    }
                }
            }

            return CmuDictionary(
                entries = entries,
                ranks = ranks,
                byPerfect = perfect,
                bySlant = slant,
                byMulti = multi,
                byConsonance = consonance
            )
        }

        fun fromMap(map: Map<String, String>): CmuDictionary {
            val payload = map.entries.joinToString("\n") { "${it.key.lowercase()}\t${it.value.trim()}" }
            return loadFromStream(payload.byteInputStream(Charsets.UTF_8))
        }

        private fun isSuggestible(word: String): Boolean {
            if (word.length !in 2..13) return false
            for (c in word) {
                if (c !in 'a'..'z' && c != '\'') return false
            }
            if (word.startsWith('\'') || word.endsWith('\'')) return false
            return true
        }
    }
}
