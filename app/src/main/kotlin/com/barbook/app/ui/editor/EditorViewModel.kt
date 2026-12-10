package com.barbook.app.ui.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.barbook.app.BarbookContainer
import com.barbook.app.model.AiAction
import com.barbook.app.model.AiProvider
import com.barbook.app.model.AiRequest
import com.barbook.app.model.AiResponse
import com.barbook.app.model.AltBar
import com.barbook.app.model.CustomPronunciation
import com.barbook.app.model.HighlightMode
import com.barbook.app.model.LyricAnalysis
import com.barbook.app.model.PhoneticWord
import com.barbook.app.model.RhymeCategory
import com.barbook.app.model.RhymeSuggestion
import com.barbook.app.model.Song
import com.barbook.app.model.SongSnapshot
import com.barbook.app.model.SongStatus
import com.barbook.app.model.TokenSpan
import com.barbook.app.model.VoiceMemo
import com.barbook.app.phonetics.PhonemeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

data class EditorUiState(
    val loaded: Boolean = false,
    val song: Song? = null,
    val title: String = "",
    val bodyValue: TextFieldValue = TextFieldValue(""),
    val analyzedText: String = "",
    val analysis: LyricAnalysis = LyricAnalysis(),
    val activeToken: TokenSpan? = null,
    val activeFamilyIndex: Int? = null,
    val ribbonCategory: RhymeCategory = RhymeCategory.NEAR,
    val ribbonSuggestions: List<RhymeSuggestion> = emptyList(),
    val inspectorQuery: String = "",
    val inspectorWord: PhoneticWord? = null,
    val inspectorCategory: RhymeCategory = RhymeCategory.NEAR,
    val inspectorSyllableFilter: Int? = null,
    val inspectorResults: List<RhymeSuggestion> = emptyList(),
    val altBars: List<AltBar> = emptyList(),
    val snapshots: List<SongSnapshot> = emptyList(),
    val voiceMemos: List<VoiceMemo> = emptyList(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val saveIndicator: String = "",
    val aiLoading: Boolean = false,
    val aiError: String? = null,
    val aiResponse: AiResponse? = null,
    val aiSelectedAction: AiAction = AiAction.PUNCH_UP,
    val aiCustomPrompt: String = "",
    val dictionaryReady: Boolean = false,
    val dictionaryCount: Int = 0
)

class EditorViewModel(
    private val songId: String,
    private val container: BarbookContainer
) : ViewModel() {

    private val songRepo = container.songRepository
    private val settingsRepo = container.settingsRepository
    private val phoneticEngine = container.phoneticEngine
    private val analyzer = container.lyricAnalyzer
    private val aiClient = container.aiStudioClient
    val audioEngine = container.audioEngine

    private val _ui = MutableStateFlow(EditorUiState())
    val ui: StateFlow<EditorUiState> = _ui.asStateFlow()

    val settings = settingsRepo.settings
    val providerConfigs = settingsRepo.providerConfigs
    val folders = songRepo.folders
    val audioState = audioEngine.state

    private val undoStack = ArrayDeque<TextFieldValue>()
    private val redoStack = ArrayDeque<TextFieldValue>()
    private var lastUndoPushMs = 0L
    private var lastAutoSnapshotBody = ""
    private var lastAutoSnapshotMs = 0L

    private var saveJob: Job? = null
    private var analysisJob: Job? = null
    private var ribbonJob: Job? = null
    private var inspectorJob: Job? = null

    private var isDirty = false

    init {
        viewModelScope.launch {
            if (songRepo.songs.value.isEmpty()) {
                songRepo.initialize()
            }
            val song = songRepo.songById(songId)
            if (song == null) {
                _ui.update { it.copy(loaded = true, song = null) }
                return@launch
            }
            val alts = songRepo.getAltBars(songId)
            val snaps = songRepo.getSnapshots(songId)
            val memos = songRepo.getVoiceMemos(songId)
            lastAutoSnapshotBody = song.body
            lastAutoSnapshotMs = System.currentTimeMillis()
            audioEngine.configureMeter(song.bpm, song.timeSigNumerator)
            audioEngine.loadBeat(song.beatUri, song.beatName, song.loopStartMs, song.loopEndMs)

            val initialVal = TextFieldValue(song.body, TextRange(0))
            val curSettings = settingsRepo.settings.value
            val initialAnalysis = withContext(Dispatchers.Default) {
                analyzer.analyze(song.body, curSettings.highlightMode, curSettings.rhymeSensitivity, song.targetSyllables)
            }
            _ui.update {
                it.copy(
                    loaded = true,
                    song = song,
                    title = song.title,
                    bodyValue = initialVal,
                    analyzedText = song.body,
                    analysis = initialAnalysis,
                    altBars = alts,
                    snapshots = snaps,
                    voiceMemos = memos,
                    dictionaryReady = phoneticEngine.isDictionaryLoaded,
                    dictionaryCount = phoneticEngine.dictionarySize
                )
            }
            refreshCursorContext(initialVal, initialAnalysis)
        }

        // Re-analyze automatically when phonetic dictionary finishes loading, custom overrides change, or highlight prefs change.
        viewModelScope.launch {
            combine(settingsRepo.settings, phoneticEngine.revision) { s, rev -> s to rev }
                .collect { (s, _) ->
                    val cur = _ui.value
                    _ui.update {
                        it.copy(
                            dictionaryReady = phoneticEngine.isDictionaryLoaded,
                            dictionaryCount = phoneticEngine.dictionarySize
                        )
                    }
                    if (cur.loaded && cur.song != null) {
                        scheduleAnalysis(cur.bodyValue.text, s.highlightMode, s.rhymeSensitivity, cur.song.targetSyllables, immediate = true)
                        if (cur.inspectorQuery.isNotBlank()) {
                            runInspectorLookup(cur.inspectorQuery, cur.inspectorCategory, cur.inspectorSyllableFilter)
                        }
                    }
                }
        }
    }

    fun onTitleChange(newTitle: String) {
        val current = _ui.value.song ?: return
        val updated = current.copy(title = newTitle)
        _ui.update { it.copy(title = newTitle, song = updated) }
        scheduleSave()
    }

    fun onBodyChange(newValue: TextFieldValue) {
        val prev = _ui.value.bodyValue
        val textChanged = newValue.text != prev.text
        if (textChanged) {
            val now = System.currentTimeMillis()
            val bigJump = abs(newValue.text.length - prev.text.length) > 12 || newValue.text.endsWith('\n')
            if (undoStack.isEmpty() || now - lastUndoPushMs > 650L || bigJump) {
                pushUndo(prev)
                lastUndoPushMs = now
            }
            redoStack.clear()
        }
        _ui.update {
            it.copy(
                bodyValue = newValue,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        val song = _ui.value.song ?: return
        if (textChanged) {
            val s = settingsRepo.settings.value
            val updatedSong = song.copy(body = newValue.text)
            _ui.update { it.copy(song = updatedSong) }
            scheduleAnalysis(newValue.text, s.highlightMode, s.rhymeSensitivity, song.targetSyllables, immediate = newValue.text.length <= 5_000)
            scheduleSave()
        } else {
            refreshCursorContext(newValue, _ui.value.analysis)
        }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _ui.value.bodyValue
        val previous = undoStack.removeLast()
        redoStack.addLast(current)
        applyProgrammaticText(previous, recordUndo = false)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _ui.value.bodyValue
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        applyProgrammaticText(next, recordUndo = false)
    }

    fun cycleHighlightMode() {
        settingsRepo.update { it.copy(highlightMode = it.highlightMode.next()) }
    }

    fun setHighlightMode(mode: HighlightMode) {
        settingsRepo.update { it.copy(highlightMode = mode) }
    }

    fun setRibbonCategory(category: RhymeCategory) {
        _ui.update { it.copy(ribbonCategory = category) }
        val token = _ui.value.activeToken ?: return
        loadRibbonRhymes(token.normalized, category)
    }

    fun applyRhymeWord(word: String) {
        val cur = _ui.value
        val tv = cur.bodyValue
        val token = cur.activeToken
        if (token != null && token.end <= tv.text.length) {
            val formatted = if (token.raw.firstOrNull()?.isUpperCase() == true) {
                word.replaceFirstChar { it.uppercaseChar() }
            } else {
                word
            }
            val nextText = tv.text.replaceRange(token.start, token.end, formatted)
            val nextCursor = token.start + formatted.length
            applyProgrammaticText(TextFieldValue(nextText, TextRange(nextCursor)))
        } else {
            insertAtCursor(word)
        }
    }

    fun insertStructureTag(tag: String) {
        val tv = _ui.value.bodyValue
        val start = tv.selection.min.coerceIn(0, tv.text.length)
        val end = tv.selection.max.coerceIn(start, tv.text.length)
        val snippet = if (tag == "/") {
            " / "
        } else {
            val needLeadingBreak = start > 0 && tv.text[start - 1] != '\n'
            val needBlankSpacer = start >= 2 && tv.text[start - 1] == '\n' && tv.text[start - 2] != '\n'
            buildString {
                if (needLeadingBreak) append("\n\n")
                else if (needBlankSpacer) append("\n")
                append(tag)
                append("\n")
            }
        }
        val nextText = tv.text.replaceRange(start, end, snippet)
        applyProgrammaticText(TextFieldValue(nextText, TextRange(start + snippet.length)))
    }

    fun insertAtCursor(snippet: String, asNewLine: Boolean = false) {
        val tv = _ui.value.bodyValue
        val pos = tv.selection.max.coerceIn(0, tv.text.length)
        val insertion = if (asNewLine) {
            val lineEnd = tv.text.indexOf('\n', pos).let { if (it == -1) tv.text.length else it }
            val nextText = tv.text.substring(0, lineEnd) + "\n" + snippet + tv.text.substring(lineEnd)
            applyProgrammaticText(TextFieldValue(nextText, TextRange(lineEnd + 1 + snippet.length)))
            return
        } else {
            val needsSpace = pos > 0 && !tv.text[pos - 1].isWhitespace()
            if (needsSpace) " $snippet" else snippet
        }
        val nextText = tv.text.substring(0, pos) + insertion + tv.text.substring(pos)
        applyProgrammaticText(TextFieldValue(nextText, TextRange(pos + insertion.length)))
    }

    fun replaceActiveFocus(replacement: String) {
        val tv = _ui.value.bodyValue
        val range = activeFocusRange(tv)
        val nextText = tv.text.replaceRange(range.first, range.second, replacement)
        applyProgrammaticText(TextFieldValue(nextText, TextRange(range.first + replacement.length)))
    }

    fun activeFocusSnippet(): Pair<String, Int?> {
        val tv = _ui.value.bodyValue
        val range = activeFocusRange(tv)
        val text = tv.text.substring(range.first, range.second).trim()
        val lineIdx = tv.text.substring(0, range.first).count { it == '\n' }
        val target = _ui.value.analysis.lines.getOrNull(lineIdx)?.sectionTargetSyllables?.takeIf { it > 0 }
            ?: _ui.value.song?.targetSyllables?.takeIf { it > 0 }
        return text to target
    }

    private fun activeFocusRange(tv: TextFieldValue): Pair<Int, Int> {
        val text = tv.text
        if (text.isEmpty()) return 0 to 0
        if (!tv.selection.collapsed) {
            return tv.selection.min.coerceIn(0, text.length) to tv.selection.max.coerceIn(0, text.length)
        }
        val cursor = tv.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it == -1 || cursor == 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', cursor).let { if (it == -1) text.length else it }
        return lineStart to lineEnd
    }

    // Word inspector & custom pronunciation override
    fun openInspectorForActiveWord() {
        val seed = _ui.value.activeToken?.normalized ?: _ui.value.inspectorQuery
        updateInspectorQuery(seed)
    }

    fun updateInspectorQuery(query: String) {
        _ui.update { it.copy(inspectorQuery = query) }
        runInspectorLookup(query, _ui.value.inspectorCategory, _ui.value.inspectorSyllableFilter)
    }

    fun setInspectorCategory(cat: RhymeCategory) {
        _ui.update { it.copy(inspectorCategory = cat) }
        runInspectorLookup(_ui.value.inspectorQuery, cat, _ui.value.inspectorSyllableFilter)
    }

    fun setInspectorSyllableFilter(syl: Int?) {
        _ui.update { it.copy(inspectorSyllableFilter = syl) }
        runInspectorLookup(_ui.value.inspectorQuery, _ui.value.inspectorCategory, syl)
    }

    fun savePronunciationOverride(word: String, soundsLikeOrArpabet: String): Boolean {
        val norm = PhonemeUtils.normalizeToken(word)
        if (norm.isEmpty()) return false
        val phones = phoneticEngine.resolveOverrideInput(soundsLikeOrArpabet) ?: return false
        viewModelScope.launch {
            songRepo.saveCustomPronunciation(
                CustomPronunciation(word = norm, reference = soundsLikeOrArpabet.trim(), phonemes = phones)
            )
        }
        return true
    }

    private fun runInspectorLookup(query: String, category: RhymeCategory, sylFilter: Int?) {
        inspectorJob?.cancel()
        val norm = PhonemeUtils.normalizeToken(query)
        if (norm.isEmpty()) {
            _ui.update { it.copy(inspectorWord = null, inspectorResults = emptyList()) }
            return
        }
        inspectorJob = viewModelScope.launch(Dispatchers.Default) {
            val analyzed = phoneticEngine.analyzeWord(norm)
            val results = phoneticEngine.findRhymes(norm, category, syllableFilter = sylFilter, limit = 60)
            _ui.update { it.copy(inspectorWord = analyzed, inspectorResults = results) }
        }
    }

    // Alt bars scratchpad
    fun addAltBar(text: String, note: String = "") {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val updated = songRepo.addAltBar(songId, clean, note)
            _ui.update { it.copy(altBars = updated) }
        }
    }

    fun stashActiveLineToAlts(): Boolean {
        val (snippet, _) = activeFocusSnippet()
        if (snippet.isBlank()) return false
        addAltBar(snippet, "Stashed from sheet")
        return true
    }

    fun deleteAltBar(id: String) {
        viewModelScope.launch {
            val updated = songRepo.deleteAltBar(songId, id)
            _ui.update { it.copy(altBars = updated) }
        }
    }

    // Snapshots
    fun saveManualSnapshot(label: String) {
        val cur = _ui.value
        viewModelScope.launch {
            val updated = songRepo.createSnapshot(songId, label, cur.title, cur.bodyValue.text, isAuto = false)
            _ui.update { it.copy(snapshots = updated, saveIndicator = "Snapshot saved") }
        }
    }

    fun restoreSnapshot(snapshot: SongSnapshot) {
        val cur = _ui.value
        viewModelScope.launch {
            songRepo.createSnapshot(songId, "Before restore", cur.title, cur.bodyValue.text, isAuto = true)
            val snaps = songRepo.getSnapshots(songId)
            _ui.update { it.copy(title = snapshot.title, snapshots = snaps, song = it.song?.copy(title = snapshot.title)) }
            applyProgrammaticText(TextFieldValue(snapshot.body, TextRange(0)))
            flushSave()
        }
    }

    fun deleteSnapshot(id: String) {
        viewModelScope.launch {
            val updated = songRepo.deleteSnapshot(songId, id)
            _ui.update { it.copy(snapshots = updated) }
        }
    }

    // Metadata
    fun updateMetadata(
        artist: String,
        status: SongStatus,
        folderId: String?,
        bpm: Int,
        timeSigNumerator: Int,
        musicalKey: String,
        targetSyllables: Int,
        tags: List<String>
    ) {
        val curSong = _ui.value.song ?: return
        val clampedBpm = bpm.coerceIn(30, 260)
        val validSig = timeSigNumerator.takeIf { it in listOf(3, 4, 6) } ?: 4
        val clampedTarget = targetSyllables.coerceIn(0, 48)
        val updated = curSong.copy(
            artist = artist.trim(),
            status = status,
            folderId = folderId,
            bpm = clampedBpm,
            timeSigNumerator = validSig,
            musicalKey = musicalKey.trim(),
            targetSyllables = clampedTarget,
            tags = tags
        )
        _ui.update { it.copy(song = updated) }
        audioEngine.configureMeter(clampedBpm, validSig)
        val s = settingsRepo.settings.value
        scheduleAnalysis(_ui.value.bodyValue.text, s.highlightMode, s.rhymeSensitivity, clampedTarget, immediate = true)
        scheduleSave()
    }

    fun setTempo(bpm: Int, timeSigNumerator: Int = _ui.value.song?.timeSigNumerator ?: 4) {
        val cur = _ui.value.song ?: return
        val clamped = bpm.coerceIn(30, 260)
        val validSig = timeSigNumerator.takeIf { it in listOf(3, 4, 6) } ?: 4
        _ui.update { it.copy(song = cur.copy(bpm = clamped, timeSigNumerator = validSig)) }
        audioEngine.configureMeter(clamped, validSig)
        scheduleSave()
    }

    fun tapTempo() {
        audioEngine.recordTapTempo()?.let { bpm -> setTempo(bpm) }
    }

    fun attachBeat(uri: String?, name: String?) {
        val cur = _ui.value.song ?: return
        val updated = cur.copy(beatUri = uri, beatName = name, loopStartMs = 0L, loopEndMs = 0L)
        _ui.update { it.copy(song = updated) }
        audioEngine.loadBeat(uri, name, 0L, 0L)
        scheduleSave()
    }

    fun persistLoopPoints(startMs: Long, endMs: Long) {
        val cur = _ui.value.song ?: return
        _ui.update { it.copy(song = cur.copy(loopStartMs = startMs, loopEndMs = endMs)) }
        scheduleSave()
    }

    fun startRecordingMemo(): Result<Unit> = audioEngine.startRecordingMemo(songId)

    fun stopAndSaveMemo() {
        val count = _ui.value.voiceMemos.size + 1
        val memo = audioEngine.stopRecordingMemo(save = true, label = "Take $count") ?: return
        viewModelScope.launch {
            val updated = songRepo.addVoiceMemo(memo)
            _ui.update { it.copy(voiceMemos = updated) }
        }
    }

    fun deleteVoiceMemo(memo: VoiceMemo) {
        if (audioState.value.playingMemoId == memo.id) {
            audioEngine.stopMemoPlayback()
        }
        viewModelScope.launch {
            val updated = songRepo.deleteVoiceMemo(songId, memo)
            _ui.update { it.copy(voiceMemos = updated) }
        }
    }

    // AI Studio Co-Writer
    fun selectAiAction(action: AiAction) {
        _ui.update { it.copy(aiSelectedAction = action, aiError = null) }
    }

    fun updateAiCustomPrompt(prompt: String) {
        _ui.update { it.copy(aiCustomPrompt = prompt) }
    }

    fun selectActiveProvider(provider: AiProvider) {
        settingsRepo.update { it.copy(activeProvider = provider) }
        _ui.update { it.copy(aiError = null) }
    }

    fun runAiAssist(actionOverride: AiAction? = null) {
        val cur = _ui.value
        val song = cur.song ?: return
        val action = actionOverride ?: cur.aiSelectedAction
        val s = settingsRepo.settings.value
        val provider = s.activeProvider
        val config = settingsRepo.getProviderConfig(provider)
        val apiKey = settingsRepo.getApiKey(provider)
        val (focus, targetSyl) = activeFocusSnippet()
        val contextText = extractContextText(cur.bodyValue, fullSong = s.sendFullSongContext)
        val cursorLine = cur.bodyValue.text.substring(0, cur.bodyValue.selection.start.coerceAtMost(cur.bodyValue.text.length)).count { it == '\n' }
        val nearbyEndWords = cur.analysis.lines
            .filter { !it.isBlank && !it.isSectionHeader && abs(it.lineIndex - cursorLine) <= 4 }
            .mapNotNull { it.tokens.lastOrNull()?.raw }
            .distinct()
            .take(6)

        val request = AiRequest(
            action = action,
            songTitle = cur.title,
            bpm = song.bpm,
            musicalKey = song.musicalKey,
            targetSyllables = targetSyl,
            focusText = focus,
            contextText = contextText,
            activeRhymeEndWords = nearbyEndWords,
            customInstruction = cur.aiCustomPrompt,
            artistVoice = s.artistVoice,
            bannedCliches = if (s.enforceClicheFilter) s.bannedCliches else emptyList()
        )

        _ui.update { it.copy(aiSelectedAction = action, aiLoading = true, aiError = null) }
        viewModelScope.launch {
            val result = aiClient.runAssist(config, apiKey, s.temperature, request)
            result.fold(
                onSuccess = { resp ->
                    _ui.update { it.copy(aiLoading = false, aiResponse = resp, aiError = null) }
                },
                onFailure = { err ->
                    _ui.update { it.copy(aiLoading = false, aiError = err.message ?: "Request failed.") }
                }
            )
        }
    }

    private fun extractContextText(tv: TextFieldValue, fullSong: Boolean): String {
        val text = tv.text.trim()
        if (fullSong || text.length <= 1_400) return text
        val lines = tv.text.split('\n')
        val cursorLine = tv.text.substring(0, tv.selection.start.coerceAtMost(tv.text.length)).count { it == '\n' }
        var start = cursorLine
        while (start > 0 && !(lines[start].trim().startsWith("[") && lines[start].trim().endsWith("]"))) {
            start--
        }
        var end = cursorLine
        while (end < lines.lastIndex) {
            val next = lines[end + 1].trim()
            if (next.startsWith("[") && next.endsWith("]")) break
            end++
        }
        return lines.subList(start.coerceAtLeast(0), (end + 1).coerceAtMost(lines.size)).joinToString("\n")
    }

    fun countSyllables(text: String): Int = phoneticEngine.countLineSyllables(text)

    fun flushSave() {
        saveJob?.cancel()
        val cur = _ui.value
        val song = cur.song ?: return
        if (!isDirty) return
        isDirty = false
        val toPersist = song.copy(title = cur.title, body = cur.bodyValue.text)
        container.appScope.launch {
            songRepo.saveSong(toPersist)
            if (abs(toPersist.body.length - lastAutoSnapshotBody.length) >= 24) {
                songRepo.createSnapshot(songId, "Auto checkpoint", toPersist.title, toPersist.body, isAuto = true)
                lastAutoSnapshotBody = toPersist.body
            }
        }
    }

    private fun applyProgrammaticText(next: TextFieldValue, recordUndo: Boolean = true) {
        val prev = _ui.value.bodyValue
        if (recordUndo && next.text != prev.text) {
            pushUndo(prev)
            redoStack.clear()
        }
        val curSong = _ui.value.song?.copy(body = next.text)
        _ui.update {
            it.copy(
                bodyValue = next,
                song = curSong,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        val s = settingsRepo.settings.value
        scheduleAnalysis(next.text, s.highlightMode, s.rhymeSensitivity, curSong?.targetSyllables ?: 0, immediate = true)
        scheduleSave()
    }

    private fun pushUndo(value: TextFieldValue) {
        if (undoStack.lastOrNull()?.text == value.text) return
        undoStack.addLast(value)
        while (undoStack.size > 80) undoStack.removeFirst()
    }

    private fun scheduleAnalysis(
        text: String,
        mode: HighlightMode,
        sensitivity: com.barbook.app.model.RhymeSensitivity,
        targetSyllables: Int,
        immediate: Boolean
    ) {
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            if (!immediate) delay(45L)
            val result = withContext(Dispatchers.Default) {
                analyzer.analyze(text, mode, sensitivity, targetSyllables)
            }
            _ui.update { it.copy(analyzedText = text, analysis = result) }
            refreshCursorContext(_ui.value.bodyValue, result)
        }
    }

    private fun refreshCursorContext(tv: TextFieldValue, analysis: LyricAnalysis) {
        val cursor = tv.selection.start
        val token = analysis.tokenAt(cursor)
        val fam = analysis.familyAt(cursor)
        val prevWord = _ui.value.activeToken?.normalized
        _ui.update { it.copy(activeToken = token, activeFamilyIndex = fam) }
        if (token == null) {
            _ui.update { it.copy(ribbonSuggestions = emptyList()) }
        } else if (token.normalized != prevWord || _ui.value.ribbonSuggestions.isEmpty()) {
            loadRibbonRhymes(token.normalized, _ui.value.ribbonCategory)
        }
    }

    private fun loadRibbonRhymes(normalized: String, category: RhymeCategory) {
        ribbonJob?.cancel()
        ribbonJob = viewModelScope.launch(Dispatchers.Default) {
            val matches = phoneticEngine.findRhymes(normalized, category, limit = 26)
            _ui.update { it.copy(ribbonSuggestions = matches) }
        }
    }

    private fun scheduleSave() {
        isDirty = true
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(350L)
            val cur = _ui.value
            val song = cur.song ?: return@launch
            val toPersist = song.copy(title = cur.title, body = cur.bodyValue.text)
            songRepo.saveSong(toPersist)
            isDirty = false

            val now = System.currentTimeMillis()
            if (now - lastAutoSnapshotMs > 90_000L && abs(toPersist.body.length - lastAutoSnapshotBody.length) >= 30) {
                val snaps = songRepo.createSnapshot(songId, "Auto checkpoint", toPersist.title, toPersist.body, isAuto = true)
                lastAutoSnapshotBody = toPersist.body
                lastAutoSnapshotMs = now
                _ui.update { it.copy(snapshots = snaps) }
            }
        }
    }

    override fun onCleared() {
        flushSave()
        super.onCleared()
    }

    companion object {
        fun factory(songId: String, container: BarbookContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    EditorViewModel(songId, container) as T
            }
    }
}
