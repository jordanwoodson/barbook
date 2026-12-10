package com.barbook.app.data

import com.barbook.app.model.AltBar
import com.barbook.app.model.CustomPronunciation
import com.barbook.app.model.Folder
import com.barbook.app.model.Song
import com.barbook.app.model.SongSnapshot
import com.barbook.app.model.SongStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class BarbookVaultExport(
    val formatVersion: Int = 1,
    val exportedAt: Long,
    val folders: List<Folder>,
    val songs: List<Song>,
    val altBars: List<AltBar>,
    val snapshots: List<SongSnapshot>,
    val customPronunciations: List<CustomPronunciation>
)

data class ImportedMarkdownSong(
    val title: String,
    val artist: String,
    val status: SongStatus,
    val bpm: Int,
    val timeSigNumerator: Int,
    val musicalKey: String,
    val targetSyllables: Int,
    val folderName: String?,
    val tags: List<String>,
    val body: String
)

object PortabilityCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun toMarkdown(song: Song, folderName: String?, altBars: List<AltBar> = emptyList()): String {
        val sb = StringBuilder()
        sb.appendLine("---")
        sb.appendLine("title: ${yamlEscape(song.title.ifBlank { "Untitled" })}")
        if (song.artist.isNotBlank()) sb.appendLine("artist: ${yamlEscape(song.artist)}")
        sb.appendLine("status: ${song.status.label.lowercase()}")
        sb.appendLine("bpm: ${song.bpm}")
        sb.appendLine("time_signature: ${song.timeSigNumerator}/4")
        if (song.musicalKey.isNotBlank()) sb.appendLine("key: ${yamlEscape(song.musicalKey)}")
        if (song.targetSyllables > 0) sb.appendLine("target_syllables: ${song.targetSyllables}")
        if (!folderName.isNullOrBlank()) sb.appendLine("folder: ${yamlEscape(folderName)}")
        if (song.tags.isNotEmpty()) sb.appendLine("tags: [${song.tags.joinToString(", ") { yamlEscape(it) }}]")
        sb.appendLine("---")
        sb.appendLine()
        sb.append(song.body.trimEnd())
        sb.appendLine()
        if (altBars.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("<!-- barbook:alt-bars -->")
            for (bar in altBars) {
                sb.append("- ").append(bar.text.replace("\n", " / "))
                if (bar.note.isNotBlank()) sb.append("  # ").append(bar.note)
                sb.appendLine()
            }
        }
        return sb.toString()
    }

    fun toPlainText(song: Song, stripBeatTicks: Boolean = false): String {
        val header = buildList {
            add(song.title.ifBlank { "Untitled" })
            val meta = buildList {
                if (song.artist.isNotBlank()) add(song.artist)
                if (song.bpm > 0) add("${song.bpm} BPM")
                if (song.musicalKey.isNotBlank()) add(song.musicalKey)
            }.joinToString(" · ")
            if (meta.isNotBlank()) add(meta)
        }.joinToString("\n")

        val body = if (stripBeatTicks) {
            song.body.replace(Regex("\\s*/\\s*"), " ").replace(Regex(" {2,}"), " ")
        } else {
            song.body
        }
        return "$header\n\n${body.trimEnd()}\n"
    }

    fun parseMarkdownOrText(raw: String, fallbackFileName: String): ImportedMarkdownSong {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val meta = mutableMapOf<String, String>()
        var body = normalized

        if (normalized.startsWith("---\n")) {
            val endIdx = normalized.indexOf("\n---", startIndex = 4)
            if (endIdx != -1) {
                val fmBlock = normalized.substring(4, endIdx)
                for (line in fmBlock.lineSequence()) {
                    val colon = line.indexOf(':')
                    if (colon <= 0) continue
                    val k = line.substring(0, colon).trim().lowercase()
                    val v = unquoteYaml(line.substring(colon + 1).trim())
                    meta[k] = v
                }
                val after = endIdx + 4
                body = normalized.substring(after).trimStart('\n')
            }
        }

        // Strip optional alt-bars appendix comment if re-importing a Barbook Markdown file
        val altMarker = body.indexOf("<!-- barbook:alt-bars -->")
        if (altMarker >= 0) {
            body = body.substring(0, altMarker).trimEnd()
        }

        val cleanName = fallbackFileName
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { "Imported sheet" }

        val title = meta["title"]?.takeIf { it.isNotBlank() } ?: cleanName
        val bpm = meta["bpm"]?.toIntOrNull()?.coerceIn(30, 260) ?: 92
        val timeSig = meta["time_signature"]?.substringBefore('/')?.toIntOrNull()?.takeIf { it in listOf(3, 4, 6) } ?: 4
        val targetSyl = meta["target_syllables"]?.toIntOrNull()?.coerceIn(0, 48) ?: 0
        val tags = meta["tags"]
            ?.trim()
            ?.removePrefix("[")
            ?.removeSuffix("]")
            ?.split(',')
            ?.map { unquoteYaml(it.trim()) }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

        return ImportedMarkdownSong(
            title = title,
            artist = meta["artist"].orEmpty(),
            status = SongStatus.fromString(meta["status"]),
            bpm = bpm,
            timeSigNumerator = timeSig,
            musicalKey = meta["key"].orEmpty(),
            targetSyllables = targetSyl,
            folderName = meta["folder"]?.takeIf { it.isNotBlank() },
            tags = tags,
            body = body.trimEnd()
        )
    }

    fun encodeVault(vault: BarbookVaultExport): String =
        json.encodeToString(BarbookVaultExport.serializer(), vault)

    fun decodeVault(raw: String): BarbookVaultExport =
        json.decodeFromString(BarbookVaultExport.serializer(), raw)

    fun safeFilename(title: String, extension: String): String {
        val slug = title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "untitled-${UUID.randomUUID().toString().take(6)}" }
        return "$slug.$extension"
    }

    private fun yamlEscape(value: String): String {
        val clean = value.replace("\n", " ").trim()
        return if (clean.any { it in ":#[]{},&*!|>'\"%@`" } || clean.isEmpty()) {
            "\"${clean.replace("\\", "\\\\").replace("\"", "\\\"")}\""
        } else {
            clean
        }
    }

    private fun unquoteYaml(value: String): String {
        return if (value.length >= 2 && ((value.startsWith('"') && value.endsWith('"')) || (value.startsWith('\'') && value.endsWith('\'')))) {
            value.substring(1, value.length - 1).replace("\\\"", "\"").replace("\\\\", "\\")
        } else {
            value
        }
    }
}
