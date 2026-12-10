package com.barbook.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class SongStatus(val label: String) {
    SCRAP("Scrap"),
    DRAFT("Draft"),
    STUDIO("Studio"),
    FINISHED("Finished");

    companion object {
        fun fromString(raw: String?): SongStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) || it.label.equals(raw?.trim(), ignoreCase = true) }
                ?: DRAFT
    }
}

@Serializable
data class Folder(
    val id: String,
    val name: String,
    val createdAt: Long
)

@Serializable
data class Song(
    val id: String,
    val title: String,
    val artist: String = "",
    val body: String = "",
    val folderId: String? = null,
    val status: SongStatus = SongStatus.DRAFT,
    val bpm: Int = 92,
    val timeSigNumerator: Int = 4,
    val musicalKey: String = "",
    val targetSyllables: Int = 0, // 0 = auto section median
    val tags: List<String> = emptyList(),
    val beatUri: String? = null,
    val beatName: String? = null,
    val loopStartMs: Long = 0L,
    val loopEndMs: Long = 0L,
    val pinned: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
) {
    val barCount: Int
        get() = body.lineSequence().count { line ->
            val t = line.trim()
            t.isNotEmpty() && !(t.startsWith("[") && t.endsWith("]"))
        }

    val excerpt: String
        get() = body.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !(it.startsWith("[") && it.endsWith("]")) }
            .take(2)
            .joinToString("  ·  ")
}

@Serializable
data class AltBar(
    val id: String,
    val songId: String,
    val text: String,
    val note: String = "",
    val createdAt: Long
)

@Serializable
data class SongSnapshot(
    val id: String,
    val songId: String,
    val label: String,
    val title: String,
    val body: String,
    val isAuto: Boolean = false,
    val createdAt: Long
)

@Serializable
data class VoiceMemo(
    val id: String,
    val songId: String,
    val label: String,
    val filePath: String,
    val durationMs: Long,
    val createdAt: Long
)

@Serializable
data class CustomPronunciation(
    val word: String,
    val reference: String,
    val phonemes: String
)
