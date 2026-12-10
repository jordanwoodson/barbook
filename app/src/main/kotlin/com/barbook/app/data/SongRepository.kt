package com.barbook.app.data

import com.barbook.app.model.AltBar
import com.barbook.app.model.CustomPronunciation
import com.barbook.app.model.Folder
import com.barbook.app.model.Song
import com.barbook.app.model.SongSnapshot
import com.barbook.app.model.SongStatus
import com.barbook.app.model.VoiceMemo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class LineDiffRow(
    val prefix: Char, // '+', '-', ' '
    val text: String
)

class SongRepository(
    private val db: BarbookDatabase,
    private val settingsRepository: SettingsRepository
) {
    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _folders = MutableStateFlow<List<Folder>>(emptyList())
    val folders: StateFlow<List<Folder>> = _folders.asStateFlow()

    private val _customPronunciations = MutableStateFlow<List<CustomPronunciation>>(emptyList())
    val customPronunciations: StateFlow<List<CustomPronunciation>> = _customPronunciations.asStateFlow()

    suspend fun initialize() = withContext(Dispatchers.IO) {
        val existing = db.getAllSongs()
        if (existing.isEmpty() && !settingsRepository.hasSeededSamples) {
            seedStarterNotebook()
            settingsRepository.hasSeededSamples = true
        }
        refreshAllLocked()
    }

    private fun refreshAllLocked() {
        _folders.value = db.getAllFolders()
        _songs.value = db.getAllSongs()
        _customPronunciations.value = db.getAllCustomPronunciations()
    }

    fun songById(id: String): Song? = _songs.value.firstOrNull { it.id == id }

    suspend fun createSong(folderId: String? = null, status: SongStatus = SongStatus.DRAFT, title: String = ""): Song =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val song = Song(
                id = UUID.randomUUID().toString(),
                title = title,
                folderId = folderId,
                status = status,
                bpm = 92,
                body = "[Verse 1]\n",
                createdAt = now,
                updatedAt = now
            )
            db.upsertSong(song)
            _songs.value = db.getAllSongs()
            song
        }

    suspend fun saveSong(song: Song) = withContext(Dispatchers.IO) {
        val updated = song.copy(updatedAt = System.currentTimeMillis())
        db.upsertSong(updated)
        _songs.value = db.getAllSongs()
    }

    suspend fun duplicateSong(songId: String): Song? = withContext(Dispatchers.IO) {
        val source = db.getAllSongs().firstOrNull { it.id == songId } ?: return@withContext null
        val now = System.currentTimeMillis()
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            title = if (source.title.isBlank()) "Untitled (copy)" else "${source.title} (copy)",
            pinned = false,
            createdAt = now,
            updatedAt = now
        )
        db.upsertSong(copy)
        for (bar in db.getAltBarsForSong(songId)) {
            db.upsertAltBar(bar.copy(id = UUID.randomUUID().toString(), songId = copy.id))
        }
        _songs.value = db.getAllSongs()
        copy
    }

    suspend fun deleteSong(songId: String) = withContext(Dispatchers.IO) {
        db.getVoiceMemosForSong(songId).forEach { memo ->
            runCatching { File(memo.filePath).delete() }
        }
        db.deleteSong(songId)
        _songs.value = db.getAllSongs()
    }

    suspend fun togglePin(songId: String) = withContext(Dispatchers.IO) {
        val song = db.getAllSongs().firstOrNull { it.id == songId } ?: return@withContext
        db.upsertSong(song.copy(pinned = !song.pinned))
        _songs.value = db.getAllSongs()
    }

    suspend fun updateSongStatus(songId: String, status: SongStatus) = withContext(Dispatchers.IO) {
        val song = db.getAllSongs().firstOrNull { it.id == songId } ?: return@withContext
        db.upsertSong(song.copy(status = status, updatedAt = System.currentTimeMillis()))
        _songs.value = db.getAllSongs()
    }

    suspend fun moveSongToFolder(songId: String, folderId: String?) = withContext(Dispatchers.IO) {
        val song = db.getAllSongs().firstOrNull { it.id == songId } ?: return@withContext
        db.upsertSong(song.copy(folderId = folderId, updatedAt = System.currentTimeMillis()))
        _songs.value = db.getAllSongs()
    }

    suspend fun createFolder(name: String): Folder? = withContext(Dispatchers.IO) {
        val clean = name.trim()
        if (clean.isEmpty()) return@withContext null
        val existing = db.getAllFolders().firstOrNull { it.name.equals(clean, ignoreCase = true) }
        if (existing != null) return@withContext existing
        val folder = Folder(id = UUID.randomUUID().toString(), name = clean, createdAt = System.currentTimeMillis())
        db.upsertFolder(folder)
        _folders.value = db.getAllFolders()
        folder
    }

    suspend fun deleteFolder(folderId: String) = withContext(Dispatchers.IO) {
        db.deleteFolder(folderId)
        refreshAllLocked()
    }

    suspend fun getAltBars(songId: String): List<AltBar> = withContext(Dispatchers.IO) {
        db.getAltBarsForSong(songId)
    }

    suspend fun addAltBar(songId: String, text: String, note: String = ""): List<AltBar> =
        withContext(Dispatchers.IO) {
            val clean = text.trim()
            if (clean.isNotEmpty()) {
                db.upsertAltBar(
                    AltBar(
                        id = UUID.randomUUID().toString(),
                        songId = songId,
                        text = clean,
                        note = note.trim(),
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
            db.getAltBarsForSong(songId)
        }

    suspend fun deleteAltBar(songId: String, altBarId: String): List<AltBar> = withContext(Dispatchers.IO) {
        db.deleteAltBar(altBarId)
        db.getAltBarsForSong(songId)
    }

    suspend fun getSnapshots(songId: String): List<SongSnapshot> = withContext(Dispatchers.IO) {
        db.getSnapshotsForSong(songId)
    }

    suspend fun createSnapshot(songId: String, label: String, title: String, body: String, isAuto: Boolean): List<SongSnapshot> =
        withContext(Dispatchers.IO) {
            val existing = db.getSnapshotsForSong(songId)
            val latest = existing.firstOrNull()
            if (isAuto && latest != null && latest.body == body && latest.title == title) {
                return@withContext existing
            }
            db.insertSnapshot(
                SongSnapshot(
                    id = UUID.randomUUID().toString(),
                    songId = songId,
                    label = label.trim().ifEmpty { if (isAuto) "Auto checkpoint" else "Saved take" },
                    title = title,
                    body = body,
                    isAuto = isAuto,
                    createdAt = System.currentTimeMillis()
                )
            )
            db.getSnapshotsForSong(songId)
        }

    suspend fun deleteSnapshot(songId: String, snapshotId: String): List<SongSnapshot> = withContext(Dispatchers.IO) {
        db.deleteSnapshot(snapshotId)
        db.getSnapshotsForSong(songId)
    }

    suspend fun getVoiceMemos(songId: String): List<VoiceMemo> = withContext(Dispatchers.IO) {
        db.getVoiceMemosForSong(songId)
    }

    suspend fun addVoiceMemo(memo: VoiceMemo): List<VoiceMemo> = withContext(Dispatchers.IO) {
        db.insertVoiceMemo(memo)
        db.getVoiceMemosForSong(memo.songId)
    }

    suspend fun deleteVoiceMemo(songId: String, memo: VoiceMemo): List<VoiceMemo> = withContext(Dispatchers.IO) {
        runCatching { File(memo.filePath).delete() }
        db.deleteVoiceMemo(memo.id)
        db.getVoiceMemosForSong(songId)
    }

    suspend fun saveCustomPronunciation(entry: CustomPronunciation) = withContext(Dispatchers.IO) {
        db.upsertCustomPronunciation(entry)
        _customPronunciations.value = db.getAllCustomPronunciations()
    }

    suspend fun deleteCustomPronunciation(word: String) = withContext(Dispatchers.IO) {
        db.deleteCustomPronunciation(word)
        _customPronunciations.value = db.getAllCustomPronunciations()
    }

    suspend fun exportMarkdown(songId: String): Pair<String, String>? = withContext(Dispatchers.IO) {
        val song = db.getAllSongs().firstOrNull { it.id == songId } ?: return@withContext null
        val folderName = song.folderId?.let { fid -> db.getAllFolders().firstOrNull { it.id == fid }?.name }
        val alts = db.getAltBarsForSong(songId)
        PortabilityCodec.safeFilename(song.title, "md") to PortabilityCodec.toMarkdown(song, folderName, alts)
    }

    suspend fun exportPlainText(songId: String, stripBeatTicks: Boolean = false): Pair<String, String>? =
        withContext(Dispatchers.IO) {
            val song = db.getAllSongs().firstOrNull { it.id == songId } ?: return@withContext null
            PortabilityCodec.safeFilename(song.title, "txt") to PortabilityCodec.toPlainText(song, stripBeatTicks)
        }

    suspend fun importMarkdownOrText(raw: String, filename: String): Song = withContext(Dispatchers.IO) {
        val parsed = PortabilityCodec.parseMarkdownOrText(raw, filename)
        val folderId = parsed.folderName?.let { name ->
            val existing = db.getAllFolders().firstOrNull { it.name.equals(name, ignoreCase = true) }
            existing?.id ?: Folder(UUID.randomUUID().toString(), name, System.currentTimeMillis()).also {
                db.upsertFolder(it)
            }.id
        }
        val now = System.currentTimeMillis()
        val song = Song(
            id = UUID.randomUUID().toString(),
            title = parsed.title,
            artist = parsed.artist,
            body = parsed.body,
            folderId = folderId,
            status = parsed.status,
            bpm = parsed.bpm,
            timeSigNumerator = parsed.timeSigNumerator,
            musicalKey = parsed.musicalKey,
            targetSyllables = parsed.targetSyllables,
            tags = parsed.tags,
            createdAt = now,
            updatedAt = now
        )
        db.upsertSong(song)
        refreshAllLocked()
        song
    }

    suspend fun exportVaultJson(): String = withContext(Dispatchers.IO) {
        val vault = BarbookVaultExport(
            exportedAt = System.currentTimeMillis(),
            folders = db.getAllFolders(),
            songs = db.getAllSongs(),
            altBars = db.getAllAltBars(),
            snapshots = db.getAllSnapshots(),
            customPronunciations = db.getAllCustomPronunciations()
        )
        PortabilityCodec.encodeVault(vault)
    }

    suspend fun importVaultJson(raw: String): Int = withContext(Dispatchers.IO) {
        val vault = PortabilityCodec.decodeVault(raw)
        val existingFolderIds = db.getAllFolders().mapTo(HashSet()) { it.id }
        for (folder in vault.folders) {
            if (folder.id !in existingFolderIds) {
                runCatching { db.upsertFolder(folder) }
            }
        }
        val validFolderIds = db.getAllFolders().mapTo(HashSet()) { it.id }
        for (song in vault.songs) {
            val safeFolder = song.folderId?.takeIf { it in validFolderIds }
            db.upsertSong(song.copy(folderId = safeFolder))
        }
        val validSongIds = db.getAllSongs().mapTo(HashSet()) { it.id }
        for (bar in vault.altBars) {
            if (bar.songId in validSongIds) db.upsertAltBar(bar)
        }
        for (snap in vault.snapshots) {
            if (snap.songId in validSongIds) db.insertSnapshot(snap)
        }
        for (pron in vault.customPronunciations) {
            db.upsertCustomPronunciation(pron)
        }
        refreshAllLocked()
        vault.songs.size
    }

    private fun seedStarterNotebook() {
        val now = System.currentTimeMillis()
        val tapeFolder = Folder(id = "folder-tape", name = "Late Tape", createdAt = now - 86_400_000L * 4)
        val acousticFolder = Folder(id = "folder-acoustic", name = "Acoustic", createdAt = now - 86_400_000L * 2)
        db.upsertFolder(tapeFolder)
        db.upsertFolder(acousticFolder)

        val southbound = Song(
            id = "song-southbound",
            title = "Southbound 94",
            artist = "Draft notebook",
            folderId = tapeFolder.id,
            status = SongStatus.STUDIO,
            bpm = 92,
            timeSigNumerator = 4,
            musicalKey = "Dm",
            tags = listOf("boom-bap", "verse"),
            pinned = true,
            createdAt = now - 86_400_000L * 3,
            updatedAt = now - 1_800_000L,
            body = """
[Verse 1]
Cold rain tapping on the corner store / count the spare change
Two blocks walking for a quarter more / out the bare frame
Steam keeps rising from the paper cup / trying to shake doubt
Five a.m. buses only wake us up / on the same route
Heavy coat holding every single note / folded receipts
Steady boat rolling where the river broke / over cold streets
Yellow meter blinking in the parking lot / engine runs rough
One old terrier is barking sharp / till the sun's up

[Hook]
Keep the windows cracked and let the highway hum
Left the second guessing where the gravel runs
Paper on the dash and an unlit stove
Everything I packed fits a winter coat
            """.trimIndent()
        )
        db.upsertSong(southbound)

        db.upsertAltBar(
            AltBar(
                id = "alt-1",
                songId = southbound.id,
                text = "Bus pass bent double in my denim fold / stiff from last snow",
                note = "Swap for bar 5",
                createdAt = now - 3_600_000L
            )
        )
        db.upsertAltBar(
            AltBar(
                id = "alt-2",
                songId = southbound.id,
                text = "Half-drunk coffee cooling by the gear shift knob",
                note = "Bridge opener",
                createdAt = now - 5_400_000L
            )
        )
        db.insertSnapshot(
            SongSnapshot(
                id = "snap-1",
                songId = southbound.id,
                label = "Before tightening verse",
                title = southbound.title,
                body = """
[Verse 1]
Cold rain tapping on the corner store / checking my jeans
Two blocks walking for a quarter more / catching the breeze
Steam keeps rising from the paper cup / trying to stay warm
Five a.m. buses only wake us up / right before dawn

[Hook]
Keep the windows cracked and let the highway hum
Left the second guessing where the gravel runs
                """.trimIndent(),
                isAuto = false,
                createdAt = now - 7_200_000L
            )
        )

        val tinRoof = Song(
            id = "song-tin-roof",
            title = "Tin Roof Sunday",
            folderId = acousticFolder.id,
            status = SongStatus.DRAFT,
            bpm = 78,
            timeSigNumerator = 3,
            musicalKey = "G",
            tags = listOf("waltz", "acoustic"),
            pinned = false,
            createdAt = now - 86_400_000L,
            updatedAt = now - 14_400_000L,
            body = """
[Verse 1]
Copper kettle hums behind the painted screen
Sweeping cedar crumbs away from in between
Boots beside the radiator drying slow
Cards left open from a week ago

[Chorus]
Leave the porch light burning on the north side wall
I don't mind the gravel when the apples fall
            """.trimIndent()
        )
        db.upsertSong(tinRoof)
    }

    companion object {
        fun computeSimpleDiff(older: String, current: String): List<LineDiffRow> {
            val a = older.lines()
            val b = current.lines()
            val n = a.size
            val m = b.size
            val dp = Array(n + 1) { IntArray(m + 1) }
            for (i in n - 1 downTo 0) {
                for (j in m - 1 downTo 0) {
                    dp[i][j] = if (a[i] == b[j]) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
            val rows = mutableListOf<LineDiffRow>()
            var i = 0
            var j = 0
            while (i < n && j < m) {
                when {
                    a[i] == b[j] -> { rows += LineDiffRow(' ', a[i]); i++; j++ }
                    dp[i + 1][j] >= dp[i][j + 1] -> { rows += LineDiffRow('-', a[i]); i++ }
                    else -> { rows += LineDiffRow('+', b[j]); j++ }
                }
            }
            while (i < n) rows += LineDiffRow('-', a[i++])
            while (j < m) rows += LineDiffRow('+', b[j++])
            return rows
        }
    }
}
