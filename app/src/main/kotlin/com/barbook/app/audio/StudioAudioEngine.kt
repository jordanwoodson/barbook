package com.barbook.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import com.barbook.app.model.VoiceMemo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

data class StudioAudioState(
    val metronomeRunning: Boolean = false,
    val bpm: Int = 92,
    val timeSigNumerator: Int = 4,
    val activeBeatIndex: Int = -1,
    val beatUri: String? = null,
    val beatName: String? = null,
    val beatPlaying: Boolean = false,
    val beatPositionMs: Long = 0L,
    val beatDurationMs: Long = 0L,
    val beatLoopWhole: Boolean = true,
    val loopStartMs: Long = 0L,
    val loopEndMs: Long = 0L,
    val abLoopEnabled: Boolean = false,
    val recordingMemo: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val playingMemoId: String? = null,
    val errorMessage: String? = null
) {
    val isAnyActive: Boolean
        get() = metronomeRunning || beatUri != null || recordingMemo || playingMemoId != null
}

class StudioAudioEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(StudioAudioState())
    val state: StateFlow<StudioAudioState> = _state.asStateFlow()

    private var metronomeJob: Job? = null
    private var accentPcm: ShortArray = synthesizeClick(freqHz = 1240.0, gain = 0.72)
    private var normalPcm: ShortArray = synthesizeClick(freqHz = 820.0, gain = 0.45)

    private var beatPlayer: MediaPlayer? = null
    private var beatPollJob: Job? = null

    private var memoRecorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var recordingStartMs: Long = 0L
    private var recordingSongId: String? = null
    private var recordingTimerJob: Job? = null

    private var memoPlayer: MediaPlayer? = null

    private val tapTimestamps = ArrayDeque<Long>()

    fun configureMeter(bpm: Int, timeSigNumerator: Int) {
        _state.update {
            it.copy(
                bpm = bpm.coerceIn(30, 260),
                timeSigNumerator = timeSigNumerator.takeIf { n -> n in listOf(3, 4, 6) } ?: 4
            )
        }
    }

    fun recordTapTempo(): Int? {
        val now = SystemClock.elapsedRealtime()
        if (tapTimestamps.isNotEmpty() && now - tapTimestamps.last() > 2_200L) {
            tapTimestamps.clear()
        }
        tapTimestamps.addLast(now)
        while (tapTimestamps.size > 6) tapTimestamps.removeFirst()
        if (tapTimestamps.size < 2) return null
        val intervals = tapTimestamps.zipWithNext { a, b -> b - a }.filter { it in 220L..2_000L }
        if (intervals.isEmpty()) return null
        val avgMs = intervals.average()
        val bpm = (60_000.0 / avgMs).toInt().coerceIn(30, 260)
        _state.update { it.copy(bpm = bpm) }
        return bpm
    }

    fun toggleMetronome() {
        if (_state.value.metronomeRunning) stopMetronome() else startMetronome()
    }

    fun startMetronome() {
        stopMetronome()
        _state.update { it.copy(metronomeRunning = true, activeBeatIndex = 0, errorMessage = null) }
        metronomeJob = scope.launch {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(accentPcm.size * 2)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrElse { err ->
                _state.update { it.copy(metronomeRunning = false, activeBeatIndex = -1, errorMessage = err.message) }
                return@launch
            }

            try {
                track.play()
                var beat = 0
                var nextTickMs = SystemClock.elapsedRealtime()
                while (isActive) {
                    val snapshot = _state.value
                    val sig = snapshot.timeSigNumerator.coerceAtLeast(1)
                    val intervalMs = (60_000.0 / snapshot.bpm.coerceIn(30, 260)).toLong()
                    val isAccent = (beat % sig) == 0
                    _state.update { it.copy(activeBeatIndex = beat % sig) }
                    val pcm = if (isAccent) accentPcm else normalPcm
                    track.write(pcm, 0, pcm.size)
                    beat++
                    nextTickMs += intervalMs
                    val waitMs = nextTickMs - SystemClock.elapsedRealtime()
                    if (waitMs > 0) {
                        delay(waitMs)
                    } else {
                        nextTickMs = SystemClock.elapsedRealtime()
                    }
                }
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
                _state.update { it.copy(metronomeRunning = false, activeBeatIndex = -1) }
            }
        }
    }

    fun stopMetronome() {
        metronomeJob?.cancel()
        metronomeJob = null
        _state.update { it.copy(metronomeRunning = false, activeBeatIndex = -1) }
    }

    fun loadBeat(uriString: String?, displayName: String?, loopStartMs: Long = 0L, loopEndMs: Long = 0L) {
        if (_state.value.beatUri == uriString && beatPlayer != null) {
            _state.update {
                it.copy(
                    beatName = displayName ?: it.beatName,
                    loopStartMs = loopStartMs,
                    loopEndMs = loopEndMs,
                    abLoopEnabled = loopEndMs > loopStartMs + 250L
                )
            }
            return
        }
        releaseBeat()
        if (uriString.isNullOrBlank()) {
            _state.update {
                it.copy(
                    beatUri = null,
                    beatName = null,
                    beatPlaying = false,
                    beatPositionMs = 0L,
                    beatDurationMs = 0L,
                    loopStartMs = 0L,
                    loopEndMs = 0L,
                    abLoopEnabled = false
                )
            }
            return
        }
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, Uri.parse(uriString))
                isLooping = true
                prepare()
            }
            beatPlayer = mp
            val dur = mp.duration.toLong().coerceAtLeast(0L)
            val validStart = loopStartMs.coerceIn(0L, dur)
            val validEnd = loopEndMs.coerceIn(0L, dur)
            _state.update {
                it.copy(
                    beatUri = uriString,
                    beatName = displayName ?: "Instrumental",
                    beatPlaying = false,
                    beatPositionMs = 0L,
                    beatDurationMs = dur,
                    loopStartMs = validStart,
                    loopEndMs = validEnd,
                    abLoopEnabled = validEnd > validStart + 250L,
                    errorMessage = null
                )
            }
        }.onFailure {
            _state.update { s ->
                s.copy(
                    beatUri = uriString,
                    beatName = displayName ?: "Instrumental",
                    beatPlaying = false,
                    errorMessage = "Could not open audio file. Re-attach it if it was moved."
                )
            }
        }
    }

    fun toggleBeatPlayback() {
        val mp = beatPlayer ?: run {
            val uri = _state.value.beatUri ?: return
            loadBeat(uri, _state.value.beatName, _state.value.loopStartMs, _state.value.loopEndMs)
            beatPlayer ?: return
        }
        if (mp.isPlaying) {
            mp.pause()
            beatPollJob?.cancel()
            _state.update { it.copy(beatPlaying = false, beatPositionMs = mp.currentPosition.toLong()) }
        } else {
            stopMemoPlayback()
            val s = _state.value
            if (s.abLoopEnabled && s.loopEndMs > s.loopStartMs + 250L && mp.currentPosition >= s.loopEndMs) {
                mp.seekTo(s.loopStartMs.toInt())
            }
            mp.isLooping = s.beatLoopWhole
            mp.start()
            _state.update { it.copy(beatPlaying = true, errorMessage = null) }
            startBeatPolling()
        }
    }

    fun seekBeat(positionMs: Long) {
        val mp = beatPlayer ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.beatDurationMs.coerceAtLeast(0L))
        mp.seekTo(clamped.toInt())
        _state.update { it.copy(beatPositionMs = clamped) }
    }

    fun setLoopPointA(): Long {
        val pos = beatPlayer?.currentPosition?.toLong() ?: _state.value.beatPositionMs
        _state.update { s ->
            val end = if (s.loopEndMs > pos + 250L) s.loopEndMs else 0L
            s.copy(loopStartMs = pos, loopEndMs = end, abLoopEnabled = end > pos + 250L)
        }
        return pos
    }

    fun setLoopPointB(): Pair<Long, Long> {
        val pos = beatPlayer?.currentPosition?.toLong() ?: _state.value.beatPositionMs
        val currentA = _state.value.loopStartMs
        val (a, b) = if (pos > currentA + 250L) currentA to pos else 0L to pos
        _state.update { it.copy(loopStartMs = a, loopEndMs = b, abLoopEnabled = b > a + 250L) }
        return a to b
    }

    fun clearAbLoop() {
        _state.update { it.copy(loopStartMs = 0L, loopEndMs = 0L, abLoopEnabled = false) }
    }

    fun toggleAbLoop() {
        _state.update { s ->
            val canEnable = s.loopEndMs > s.loopStartMs + 250L
            s.copy(abLoopEnabled = if (canEnable) !s.abLoopEnabled else false)
        }
    }

    fun toggleWholeLoop() {
        val next = !_state.value.beatLoopWhole
        beatPlayer?.isLooping = next
        _state.update { it.copy(beatLoopWhole = next) }
    }

    private fun startBeatPolling() {
        beatPollJob?.cancel()
        beatPollJob = scope.launch {
            while (isActive) {
                val mp = beatPlayer ?: break
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                if (!playing) {
                    _state.update { it.copy(beatPlaying = false) }
                    break
                }
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                val s = _state.value
                if (s.abLoopEnabled && s.loopEndMs > s.loopStartMs + 250L && pos >= s.loopEndMs) {
                    runCatching { mp.seekTo(s.loopStartMs.toInt()) }
                    _state.update { it.copy(beatPositionMs = s.loopStartMs) }
                } else {
                    _state.update { it.copy(beatPositionMs = pos) }
                }
                delay(80L)
            }
        }
    }

    fun startRecordingMemo(songId: String): Result<Unit> {
        stopRecordingMemo(save = false)
        stopMemoPlayback()
        return runCatching {
            val dir = File(context.filesDir, "memos").apply { mkdirs() }
            val outFile = File(dir, "memo_${UUID.randomUUID()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            memoRecorder = recorder
            recordingFile = outFile
            recordingSongId = songId
            recordingStartMs = SystemClock.elapsedRealtime()
            _state.update { it.copy(recordingMemo = true, recordingElapsedMs = 0L, errorMessage = null) }
            recordingTimerJob = scope.launch {
                while (isActive) {
                    _state.update { it.copy(recordingElapsedMs = SystemClock.elapsedRealtime() - recordingStartMs) }
                    delay(120L)
                }
            }
        }.onFailure { err ->
            _state.update { it.copy(recordingMemo = false, errorMessage = err.message ?: "Unable to start recording.") }
        }
    }

    fun stopRecordingMemo(save: Boolean, label: String = ""): VoiceMemo? {
        recordingTimerJob?.cancel()
        recordingTimerJob = null
        val recorder = memoRecorder ?: return null
        val file = recordingFile
        val songId = recordingSongId
        val duration = (SystemClock.elapsedRealtime() - recordingStartMs).coerceAtLeast(300L)
        memoRecorder = null
        recordingFile = null
        recordingSongId = null

        val stoppedCleanly = runCatching {
            recorder.stop()
            true
        }.getOrDefault(false)
        runCatching { recorder.release() }
        _state.update { it.copy(recordingMemo = false, recordingElapsedMs = 0L) }

        if (!save || !stoppedCleanly || file == null || songId == null || !file.exists() || file.length() == 0L) {
            runCatching { file?.delete() }
            return null
        }
        return VoiceMemo(
            id = UUID.randomUUID().toString(),
            songId = songId,
            label = label.ifBlank { "Scratch take" },
            filePath = file.absolutePath,
            durationMs = duration,
            createdAt = System.currentTimeMillis()
        )
    }

    fun toggleMemoPlayback(memo: VoiceMemo) {
        if (_state.value.playingMemoId == memo.id) {
            stopMemoPlayback()
            return
        }
        stopMemoPlayback()
        if (beatPlayer?.isPlaying == true) toggleBeatPlayback()
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(memo.filePath)
                setOnCompletionListener { stopMemoPlayback() }
                prepare()
                start()
            }
            memoPlayer = mp
            _state.update { it.copy(playingMemoId = memo.id, errorMessage = null) }
        }.onFailure {
            _state.update { it.copy(playingMemoId = null, errorMessage = "Unable to play scratch take.") }
        }
    }

    fun stopMemoPlayback() {
        memoPlayer?.let { mp ->
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
        memoPlayer = null
        _state.update { it.copy(playingMemoId = null) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun releaseBeat() {
        beatPollJob?.cancel()
        beatPollJob = null
        beatPlayer?.let { mp ->
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
        beatPlayer = null
    }

    fun stopAll() {
        stopMetronome()
        stopRecordingMemo(save = false)
        stopMemoPlayback()
        releaseBeat()
        _state.update { StudioAudioState(bpm = it.bpm, timeSigNumerator = it.timeSigNumerator) }
    }

    private fun synthesizeClick(freqHz: Double, gain: Double): ShortArray {
        val count = (SAMPLE_RATE * 0.028).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 145.0)
            val tone = sin(2.0 * PI * freqHz * t) + 0.32 * sin(2.0 * PI * freqHz * 2.13 * t)
            (tone * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44_100
    }
}
