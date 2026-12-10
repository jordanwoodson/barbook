package com.barbook.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.barbook.app.model.AltBar
import com.barbook.app.model.CustomPronunciation
import com.barbook.app.model.Folder
import com.barbook.app.model.Song
import com.barbook.app.model.SongSnapshot
import com.barbook.app.model.SongStatus
import com.barbook.app.model.VoiceMemo

class BarbookDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE folders (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL UNIQUE,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE songs (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                artist TEXT NOT NULL DEFAULT '',
                body TEXT NOT NULL DEFAULT '',
                folder_id TEXT REFERENCES folders(id) ON DELETE SET NULL,
                status TEXT NOT NULL DEFAULT 'DRAFT',
                bpm INTEGER NOT NULL DEFAULT 92,
                time_sig_num INTEGER NOT NULL DEFAULT 4,
                musical_key TEXT NOT NULL DEFAULT '',
                target_syllables INTEGER NOT NULL DEFAULT 0,
                tags TEXT NOT NULL DEFAULT '',
                beat_uri TEXT,
                beat_name TEXT,
                loop_start_ms INTEGER NOT NULL DEFAULT 0,
                loop_end_ms INTEGER NOT NULL DEFAULT 0,
                pinned INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_songs_updated ON songs(pinned DESC, updated_at DESC)")

        db.execSQL(
            """
            CREATE TABLE alt_bars (
                id TEXT PRIMARY KEY,
                song_id TEXT NOT NULL REFERENCES songs(id) ON DELETE CASCADE,
                text TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_alt_bars_song ON alt_bars(song_id, created_at DESC)")

        db.execSQL(
            """
            CREATE TABLE snapshots (
                id TEXT PRIMARY KEY,
                song_id TEXT NOT NULL REFERENCES songs(id) ON DELETE CASCADE,
                label TEXT NOT NULL,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                is_auto INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_snapshots_song ON snapshots(song_id, created_at DESC)")

        db.execSQL(
            """
            CREATE TABLE voice_memos (
                id TEXT PRIMARY KEY,
                song_id TEXT NOT NULL REFERENCES songs(id) ON DELETE CASCADE,
                label TEXT NOT NULL,
                file_path TEXT NOT NULL,
                duration_ms INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_memos_song ON voice_memos(song_id, created_at DESC)")

        db.execSQL(
            """
            CREATE TABLE custom_prons (
                word TEXT PRIMARY KEY,
                reference TEXT NOT NULL,
                phonemes TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Initial v1 schema; additive ALTER migrations will live here on future releases.
    }

    fun getAllFolders(): List<Folder> {
        val list = mutableListOf<Folder>()
        readableDatabase.rawQuery(
            "SELECT id, name, created_at FROM folders ORDER BY LOWER(name) ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += Folder(
                    id = c.getString(0),
                    name = c.getString(1),
                    createdAt = c.getLong(2)
                )
            }
        }
        return list
    }

    fun upsertFolder(folder: Folder) {
        val cv = ContentValues().apply {
            put("id", folder.id)
            put("name", folder.name.trim())
            put("created_at", folder.createdAt)
        }
        writableDatabase.insertWithOnConflict("folders", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteFolder(id: String) {
        writableDatabase.delete("folders", "id = ?", arrayOf(id))
    }

    fun getAllSongs(): List<Song> {
        val list = mutableListOf<Song>()
        readableDatabase.rawQuery(
            """
            SELECT id, title, artist, body, folder_id, status, bpm, time_sig_num, musical_key,
                   target_syllables, tags, beat_uri, beat_name, loop_start_ms, loop_end_ms,
                   pinned, created_at, updated_at
            FROM songs
            ORDER BY pinned DESC, updated_at DESC
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                val rawTags = c.getString(10).orEmpty()
                list += Song(
                    id = c.getString(0),
                    title = c.getString(1),
                    artist = c.getString(2),
                    body = c.getString(3),
                    folderId = if (c.isNull(4)) null else c.getString(4),
                    status = SongStatus.fromString(c.getString(5)),
                    bpm = c.getInt(6),
                    timeSigNumerator = c.getInt(7),
                    musicalKey = c.getString(8),
                    targetSyllables = c.getInt(9),
                    tags = rawTags.split(',').map { it.trim() }.filter { it.isNotEmpty() },
                    beatUri = if (c.isNull(11)) null else c.getString(11),
                    beatName = if (c.isNull(12)) null else c.getString(12),
                    loopStartMs = c.getLong(13),
                    loopEndMs = c.getLong(14),
                    pinned = c.getInt(15) == 1,
                    createdAt = c.getLong(16),
                    updatedAt = c.getLong(17)
                )
            }
        }
        return list
    }

    fun upsertSong(song: Song) {
        val cv = ContentValues().apply {
            put("id", song.id)
            put("title", song.title)
            put("artist", song.artist)
            put("body", song.body)
            if (song.folderId == null) putNull("folder_id") else put("folder_id", song.folderId)
            put("status", song.status.name)
            put("bpm", song.bpm)
            put("time_sig_num", song.timeSigNumerator)
            put("musical_key", song.musicalKey)
            put("target_syllables", song.targetSyllables)
            put("tags", song.tags.joinToString(","))
            if (song.beatUri == null) putNull("beat_uri") else put("beat_uri", song.beatUri)
            if (song.beatName == null) putNull("beat_name") else put("beat_name", song.beatName)
            put("loop_start_ms", song.loopStartMs)
            put("loop_end_ms", song.loopEndMs)
            put("pinned", if (song.pinned) 1 else 0)
            put("created_at", song.createdAt)
            put("updated_at", song.updatedAt)
        }
        writableDatabase.insertWithOnConflict("songs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteSong(id: String) {
        writableDatabase.delete("songs", "id = ?", arrayOf(id))
    }

    fun getAllAltBars(): List<AltBar> {
        val list = mutableListOf<AltBar>()
        readableDatabase.rawQuery(
            "SELECT id, song_id, text, note, created_at FROM alt_bars ORDER BY created_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += AltBar(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4))
            }
        }
        return list
    }

    fun getAltBarsForSong(songId: String): List<AltBar> {
        val list = mutableListOf<AltBar>()
        readableDatabase.rawQuery(
            "SELECT id, song_id, text, note, created_at FROM alt_bars WHERE song_id = ? ORDER BY created_at DESC",
            arrayOf(songId)
        ).use { c ->
            while (c.moveToNext()) {
                list += AltBar(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4))
            }
        }
        return list
    }

    fun upsertAltBar(bar: AltBar) {
        val cv = ContentValues().apply {
            put("id", bar.id)
            put("song_id", bar.songId)
            put("text", bar.text)
            put("note", bar.note)
            put("created_at", bar.createdAt)
        }
        writableDatabase.insertWithOnConflict("alt_bars", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteAltBar(id: String) {
        writableDatabase.delete("alt_bars", "id = ?", arrayOf(id))
    }

    fun getAllSnapshots(): List<SongSnapshot> {
        val list = mutableListOf<SongSnapshot>()
        readableDatabase.rawQuery(
            "SELECT id, song_id, label, title, body, is_auto, created_at FROM snapshots ORDER BY created_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += SongSnapshot(
                    id = c.getString(0),
                    songId = c.getString(1),
                    label = c.getString(2),
                    title = c.getString(3),
                    body = c.getString(4),
                    isAuto = c.getInt(5) == 1,
                    createdAt = c.getLong(6)
                )
            }
        }
        return list
    }

    fun getSnapshotsForSong(songId: String): List<SongSnapshot> {
        val list = mutableListOf<SongSnapshot>()
        readableDatabase.rawQuery(
            "SELECT id, song_id, label, title, body, is_auto, created_at FROM snapshots WHERE song_id = ? ORDER BY created_at DESC",
            arrayOf(songId)
        ).use { c ->
            while (c.moveToNext()) {
                list += SongSnapshot(
                    id = c.getString(0),
                    songId = c.getString(1),
                    label = c.getString(2),
                    title = c.getString(3),
                    body = c.getString(4),
                    isAuto = c.getInt(5) == 1,
                    createdAt = c.getLong(6)
                )
            }
        }
        return list
    }

    fun insertSnapshot(snapshot: SongSnapshot) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cv = ContentValues().apply {
                put("id", snapshot.id)
                put("song_id", snapshot.songId)
                put("label", snapshot.label)
                put("title", snapshot.title)
                put("body", snapshot.body)
                put("is_auto", if (snapshot.isAuto) 1 else 0)
                put("created_at", snapshot.createdAt)
            }
            db.insertWithOnConflict("snapshots", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            // Cap automatic snapshots at 18 per song to keep storage lean.
            if (snapshot.isAuto) {
                db.execSQL(
                    """
                    DELETE FROM snapshots WHERE id IN (
                        SELECT id FROM snapshots
                        WHERE song_id = ? AND is_auto = 1
                        ORDER BY created_at DESC
                        LIMIT -1 OFFSET 18
                    )
                    """.trimIndent(),
                    arrayOf(snapshot.songId)
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteSnapshot(id: String) {
        writableDatabase.delete("snapshots", "id = ?", arrayOf(id))
    }

    fun getVoiceMemosForSong(songId: String): List<VoiceMemo> {
        val list = mutableListOf<VoiceMemo>()
        readableDatabase.rawQuery(
            "SELECT id, song_id, label, file_path, duration_ms, created_at FROM voice_memos WHERE song_id = ? ORDER BY created_at DESC",
            arrayOf(songId)
        ).use { c ->
            while (c.moveToNext()) {
                list += VoiceMemo(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4), c.getLong(5))
            }
        }
        return list
    }

    fun insertVoiceMemo(memo: VoiceMemo) {
        val cv = ContentValues().apply {
            put("id", memo.id)
            put("song_id", memo.songId)
            put("label", memo.label)
            put("file_path", memo.filePath)
            put("duration_ms", memo.durationMs)
            put("created_at", memo.createdAt)
        }
        writableDatabase.insertWithOnConflict("voice_memos", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteVoiceMemo(id: String) {
        writableDatabase.delete("voice_memos", "id = ?", arrayOf(id))
    }

    fun getAllCustomPronunciations(): List<CustomPronunciation> {
        val list = mutableListOf<CustomPronunciation>()
        readableDatabase.rawQuery(
            "SELECT word, reference, phonemes FROM custom_prons ORDER BY word ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += CustomPronunciation(c.getString(0), c.getString(1), c.getString(2))
            }
        }
        return list
    }

    fun upsertCustomPronunciation(entry: CustomPronunciation) {
        val cv = ContentValues().apply {
            put("word", entry.word.lowercase())
            put("reference", entry.reference)
            put("phonemes", entry.phonemes)
        }
        writableDatabase.insertWithOnConflict("custom_prons", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteCustomPronunciation(word: String) {
        writableDatabase.delete("custom_prons", "word = ?", arrayOf(word.lowercase()))
    }

    companion object {
        private const val DB_NAME = "barbook.db"
        private const val DB_VERSION = 1
    }
}
