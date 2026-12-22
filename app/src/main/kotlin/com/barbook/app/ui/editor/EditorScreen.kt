package com.barbook.app.ui.editor

import android.annotation.SuppressLint
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.barbook.app.BarbookContainer
import com.barbook.app.model.HighlightMode
import com.barbook.app.model.MeterStatus
import com.barbook.app.model.RhymeCategory
import com.barbook.app.ui.components.HairlineDivider
import com.barbook.app.ui.components.LyricHighlightTransformation
import com.barbook.app.ui.components.formatClockMs
import com.barbook.app.ui.theme.BarbookTheme
import com.barbook.app.ui.theme.DmSansFamily
import com.barbook.app.ui.theme.JetBrainsMonoFamily
import com.barbook.app.ui.theme.SourceSerifFamily
import com.barbook.app.ui.theme.toFontFamily
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class ActiveStudioSheet {
    NONE,
    WORD_INSPECTOR,
    ALT_BARS,
    AUDIO,
    AI_ASSIST,
    SNAPSHOTS,
    METADATA
}

// The screen pads for the system bars itself, so it ignores the Scaffold's padding on purpose.
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun EditorScreen(
    songId: String,
    container: BarbookContainer,
    onBack: () -> Unit,
    onOpenBooth: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onShareMarkdown: (String) -> Unit,
    onSharePlainText: (String) -> Unit,
    onSongDeleted: () -> Unit
) {
    val vm: EditorViewModel = viewModel(
        key = "editor-$songId",
        factory = EditorViewModel.factory(songId, container)
    )
    val colors = BarbookTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }

    val ui by vm.ui.collectAsState()
    val settings by vm.settings.collectAsState()
    val providerConfigs by vm.providerConfigs.collectAsState()
    val folders by vm.folders.collectAsState()
    val audio by vm.audioState.collectAsState()

    var activeSheet by remember { mutableStateOf(ActiveStudioSheet.NONE) }
    var overflowOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

    val beatPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val displayName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: "Instrumental"
            vm.attachBeat(uri.toString(), displayName)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            vm.startRecordingMemo().onFailure { err ->
                scope.launch { snackbarHost.showSnackbar(err.message ?: "Unable to start recording.") }
            }
        } else {
            scope.launch { snackbarHost.showSnackbar("Microphone permission is required for scratch takes.") }
        }
    }

    DisposableEffect(Unit) {
        onDispose { vm.flushSave() }
    }

    val song = ui.song
    if (ui.loaded && song == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Sheet not found.", color = colors.ink, fontFamily = SourceSerifFamily, fontSize = 20.sp)
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = onBack) { Text("Back to ledger", color = colors.accent) }
            }
        }
        return
    }

    val lyricFontSize = settings.fontSizeSp.coerceIn(14, 22).sp
    val lyricLineHeight = (settings.fontSizeSp * settings.lineSpacing.multiplier).roundToInt().sp
    val headerFontSize = (settings.fontSizeSp - 4).coerceAtLeast(11).sp

    val highlightTransformation = remember(
        ui.analyzedText,
        ui.analysis,
        settings.highlightMode,
        ui.activeFamilyIndex,
        settings.showBeatTicks,
        headerFontSize,
        colors
    ) {
        LyricHighlightTransformation(
            analyzedText = ui.analyzedText,
            analysis = ui.analysis,
            mode = settings.highlightMode,
            activeFamilyIndex = ui.activeFamilyIndex,
            showBeatTicks = settings.showBeatTicks,
            headerFontSize = headerFontSize,
            colors = colors
        )
    }

    val gutterVisible = settings.showSyllables || settings.showSchemeLetters
    val density = LocalDensity.current

    Scaffold(
        containerColor = colors.canvas,
        snackbarHost = { SnackbarHost(snackbarHost) }
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top quiet studio bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    vm.flushSave()
                    onBack()
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back to notebook",
                        tint = colors.inkMuted
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 4.dp)
                ) {
                    BasicTextField(
                        value = ui.title,
                        onValueChange = vm::onTitleChange,
                        singleLine = true,
                        cursorBrush = SolidColor(colors.accent),
                        textStyle = TextStyle(
                            fontFamily = SourceSerifFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 19.sp,
                            color = colors.ink
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (ui.title.isEmpty()) {
                                Text(
                                    text = "Untitled sheet",
                                    fontFamily = SourceSerifFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 19.sp,
                                    color = colors.inkDim
                                )
                            }
                            inner()
                        }
                    )
                    if (song != null) {
                        val subtitle = buildList {
                            add("${song.bpm} BPM")
                            if (song.timeSigNumerator != 4) add("${song.timeSigNumerator}/4")
                            if (song.musicalKey.isNotBlank()) add(song.musicalKey)
                            add("${ui.analysis.totalBars}b")
                            add(song.status.label.lowercase())
                        }.joinToString(" · ")
                        Text(
                            text = subtitle,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.5.sp,
                            color = colors.inkDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { activeSheet = ActiveStudioSheet.METADATA }
                                .padding(vertical = 1.dp)
                        )
                    }
                }

                // Highlight mode pill toggle (Fam / End / Multi / Off)
                val highlightActive = settings.highlightMode != HighlightMode.OFF
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = vm::cycleHighlightMode),
                    color = if (highlightActive) colors.surfaceRaised else colors.canvas,
                    border = BorderStroke(
                        1.dp,
                        if (highlightActive) colors.borderStrong else colors.border
                    ),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (highlightActive) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(colors.rhyme(0).dot)
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = settings.highlightMode.shortLabel,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (highlightActive) colors.ink else colors.inkDim
                        )
                    }
                }

                IconButton(onClick = {
                    vm.flushSave()
                    onOpenBooth(songId)
                }) {
                    Icon(
                        imageVector = Icons.Outlined.RecordVoiceOver,
                        contentDescription = "Open Booth teleprompter",
                        tint = colors.inkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box {
                    IconButton(onClick = { overflowOpen = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "More editor actions",
                            tint = colors.inkMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = overflowOpen,
                        onDismissRequest = { overflowOpen = false },
                        containerColor = colors.surface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Sheet metadata & tempo", color = colors.ink) },
                            leadingIcon = { Icon(Icons.Outlined.Tune, null, tint = colors.inkMuted) },
                            onClick = { overflowOpen = false; activeSheet = ActiveStudioSheet.METADATA }
                        )
                        DropdownMenuItem(
                            text = { Text("Version snapshots (${ui.snapshots.size})", color = colors.ink) },
                            leadingIcon = { Icon(Icons.Outlined.History, null, tint = colors.inkMuted) },
                            onClick = { overflowOpen = false; activeSheet = ActiveStudioSheet.SNAPSHOTS }
                        )
                        DropdownMenuItem(
                            text = { Text("Stash active line to Alts", color = colors.ink) },
                            leadingIcon = { Icon(Icons.Outlined.Bookmarks, null, tint = colors.inkMuted) },
                            onClick = {
                                overflowOpen = false
                                val saved = vm.stashActiveLineToAlts()
                                scope.launch {
                                    snackbarHost.showSnackbar(if (saved) "Stashed to Alt bars." else "Place cursor on a bar first.")
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Copy clean lyrics", color = colors.ink) },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, tint = colors.inkMuted) },
                            onClick = {
                                overflowOpen = false
                                val clean = ui.bodyValue.text.replace(Regex("\\s*/\\s*"), " ").replace(Regex(" {2,}"), " ")
                                clipboard.setText(AnnotatedString(clean))
                                scope.launch { snackbarHost.showSnackbar("Copied lyrics to clipboard.") }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export Markdown (.md)", color = colors.ink) },
                            leadingIcon = { Icon(Icons.Outlined.IosShare, null, tint = colors.inkMuted) },
                            onClick = {
                                overflowOpen = false
                                vm.flushSave()
                                onShareMarkdown(songId)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export plain text (.txt)", color = colors.ink) },
                            leadingIcon = { Icon(Icons.Outlined.IosShare, null, tint = colors.inkMuted) },
                            onClick = {
                                overflowOpen = false
                                vm.flushSave()
                                onSharePlainText(songId)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Studio settings & AI", color = colors.ink) },
                            leadingIcon = { Icon(Icons.Outlined.Tune, null, tint = colors.inkMuted) },
                            onClick = {
                                overflowOpen = false
                                vm.flushSave()
                                onOpenSettings()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete sheet", color = colors.accent) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = colors.accent) },
                            onClick = { overflowOpen = false; confirmDelete = true }
                        )
                    }
                }
            }

            HairlineDivider()

            // Slim live audio strip when beat is attached or metronome/recording is active
            AnimatedVisibility(visible = audio.isAnyActive) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .clickable { activeSheet = ActiveStudioSheet.AUDIO }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (audio.recordingMemo) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                            )
                            Text(
                                text = "REC ${formatClockMs(audio.recordingElapsedMs)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accent
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "Stop & save",
                                fontFamily = DmSansFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.ink,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors.accentWash)
                                    .clickable { vm.stopAndSaveMemo() }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        } else {
                            if (audio.beatUri != null) {
                                Icon(
                                    imageVector = if (audio.beatPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = if (audio.beatPlaying) "Pause beat" else "Play beat",
                                    tint = colors.accent,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { vm.audioEngine.toggleBeatPlayback() }
                                )
                                Text(
                                    text = audio.beatName ?: "Beat",
                                    fontFamily = DmSansFamily,
                                    fontSize = 12.sp,
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${formatClockMs(audio.beatPositionMs)} / ${formatClockMs(audio.beatDurationMs)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.5.sp,
                                    color = colors.inkMuted
                                )
                            } else {
                                Text(
                                    text = "CLICK · ${audio.bpm} BPM",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = colors.inkMuted,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (audio.metronomeRunning) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    repeat(audio.timeSigNumerator) { idx ->
                                        val lit = idx == audio.activeBeatIndex
                                        Box(
                                            modifier = Modifier
                                                .size(if (idx == 0) 7.dp else 5.5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        lit && idx == 0 -> colors.accent
                                                        lit -> colors.ink
                                                        else -> colors.borderStrong
                                                    }
                                                )
                                        )
                                    }
                                }
                                Text(
                                    text = "Stop",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.5.sp,
                                    color = colors.accent,
                                    modifier = Modifier
                                        .clickable { vm.audioEngine.stopMetronome() }
                                        .padding(start = 4.dp)
                                )
                            }
                        }
                    }
                    HairlineDivider()
                }
            }

            // Full-bleed unified scrolling lyric ledger + aligned trailing phonetic gutter
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .padding(top = 18.dp, bottom = 140.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = if (gutterVisible) 10.dp else 20.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = if (gutterVisible) 10.dp else 0.dp)
                        ) {
                            BasicTextField(
                                value = ui.bodyValue,
                                onValueChange = vm::onBodyChange,
                                visualTransformation = highlightTransformation,
                                onTextLayout = { textLayout = it },
                                cursorBrush = SolidColor(colors.accent),
                                textStyle = TextStyle(
                                    fontFamily = settings.editorFont.toFontFamily(),
                                    fontSize = lyricFontSize,
                                    lineHeight = lyricLineHeight,
                                    color = colors.ink
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    if (ui.bodyValue.text.isEmpty()) {
                                        Text(
                                            text = "Write a bar. Wrap sections like [Verse 1]. Use / for beat ticks.",
                                            fontFamily = settings.editorFont.toFontFamily(),
                                            fontSize = lyricFontSize,
                                            lineHeight = lyricLineHeight,
                                            color = colors.inkDim
                                        )
                                    }
                                    inner()
                                }
                            )
                        }

                        if (gutterVisible) {
                            val layout = textLayout
                            val gutterHeightDp = if (layout != null) {
                                with(density) { layout.size.height.toDp() }
                            } else {
                                0.dp
                            }
                            Row(
                                modifier = Modifier
                                    .width(50.dp)
                                    .height(gutterHeightDp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(colors.border.copy(alpha = 0.6f))
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 6.dp)
                                ) {
                                    if (layout != null && layout.layoutInput.text.length == ui.bodyValue.text.length) {
                                        for (line in ui.analysis.lines) {
                                            if (line.isBlank || line.isSectionHeader || line.syllableCount == 0) continue
                                            val safeOffset = line.startOffset.coerceIn(0, layout.layoutInput.text.length)
                                            val visualLine = layout.getLineForOffset(safeOffset)
                                            val topPx = layout.getLineTop(visualLine)
                                            val bottomPx = layout.getLineBottom(visualLine)
                                            val heightPx = (bottomPx - topPx).roundToInt().coerceAtLeast(1)
                                            val sylColor = when (line.meterStatus) {
                                                MeterStatus.LONG, MeterStatus.SHORT -> colors.warn
                                                MeterStatus.TIGHT -> colors.inkMuted
                                                MeterStatus.NEUTRAL -> colors.inkDim
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .offset { IntOffset(0, topPx.roundToInt()) }
                                                    .height(with(density) { heightPx.toDp() })
                                                    .clickable {
                                                        line.tokens.lastOrNull()?.let { tok ->
                                                            vm.updateInspectorQuery(tok.normalized)
                                                            activeSheet = ActiveStudioSheet.WORD_INSPECTOR
                                                        }
                                                    },
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.End
                                            ) {
                                                if (settings.showSyllables) {
                                                    Text(
                                                        text = line.syllableCount.toString(),
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = sylColor
                                                    )
                                                }
                                                if (settings.showSchemeLetters) {
                                                    Spacer(Modifier.width(5.dp))
                                                    val fam = line.endFamilyIndex
                                                    val letter = line.schemeLetter
                                                    Text(
                                                        text = letter ?: "·",
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = if (letter != null) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = if (fam != null && letter != null) {
                                                            colors.rhyme(fam).dot
                                                        } else {
                                                            colors.borderStrong
                                                        },
                                                        modifier = Modifier.width(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(32.dp))
                    val dictLabel = if (ui.dictionaryReady) {
                        "CMUdict ${ui.dictionaryCount / 1000}k offline"
                    } else {
                        "loading dictionary…"
                    }
                    Text(
                        text = "${ui.analysis.totalBars} bars · ${ui.analysis.totalWords} words · ${ui.analysis.totalSyllables} syl · $dictLabel",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.5.sp,
                        color = colors.inkDim,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            // Docked two-tier Studio Tray pinned cleanly above keyboard / nav bar
            HairlineDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
            ) {
                // Tier 1: Contextual live phonetic rhyme ribbon OR quick structure tag row
                val activeToken = ui.activeToken
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (activeToken != null && activeToken.normalized.length >= 2) {
                        val activeSwatch = ui.activeFamilyIndex?.let { colors.rhyme(it) }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(activeSwatch?.background ?: colors.surfaceRaised)
                                .border(
                                    1.dp,
                                    activeSwatch?.dot?.copy(alpha = 0.5f) ?: colors.borderStrong,
                                    RoundedCornerShape(6.dp)
                                )
                                .clickable {
                                    vm.openInspectorForActiveWord()
                                    activeSheet = ActiveStudioSheet.WORD_INSPECTOR
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activeToken.normalized,
                                fontFamily = DmSansFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = activeSwatch?.ink ?: colors.ink,
                                maxLines = 1
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${activeToken.phonetic.syllableCount}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = (activeSwatch?.ink ?: colors.inkMuted).copy(alpha = 0.78f)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        val nextCat = when (ui.ribbonCategory) {
                            RhymeCategory.NEAR -> RhymeCategory.EXACT
                            RhymeCategory.EXACT -> RhymeCategory.MULTI
                            RhymeCategory.MULTI -> RhymeCategory.CONSONANCE
                            RhymeCategory.CONSONANCE -> RhymeCategory.NEAR
                        }
                        Text(
                            text = ui.ribbonCategory.label.lowercase(),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = colors.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { vm.setRibbonCategory(nextCat) }
                                .padding(horizontal = 5.dp, vertical = 4.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(colors.border)
                        )
                        Spacer(Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (ui.ribbonSuggestions.isEmpty()) {
                                Text(
                                    text = if (ui.dictionaryReady) "Tap word to edit pronunciation" else "Indexing rhymes…",
                                    fontFamily = DmSansFamily,
                                    fontSize = 12.sp,
                                    color = colors.inkDim
                                )
                            } else {
                                for (item in ui.ribbonSuggestions) {
                                    Text(
                                        text = item.word,
                                        fontFamily = DmSansFamily,
                                        fontSize = 13.sp,
                                        color = colors.ink,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.surfaceRaised)
                                            .clickable { vm.applyRhymeWord(item.word) }
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("[Verse]", "[Pre-Chorus]", "[Chorus]", "[Bridge]", "[Hook]", "[Outro]", "/").forEach { tag ->
                                Text(
                                    text = if (tag == "/") "/ tick" else tag,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = colors.inkMuted,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(colors.surfaceRaised)
                                        .border(1.dp, colors.border, RoundedCornerShape(5.dp))
                                        .clickable { vm.insertStructureTag(tag) }
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                HairlineDivider(color = colors.border.copy(alpha = 0.65f))

                // Tier 2: Compact studio action rail
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StudioRailButton(
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        label = "Rhymes",
                        onClick = {
                            vm.openInspectorForActiveWord()
                            activeSheet = ActiveStudioSheet.WORD_INSPECTOR
                        }
                    )
                    StudioRailButton(
                        icon = Icons.Outlined.Bookmarks,
                        label = if (ui.altBars.isEmpty()) "Alts" else "Alts ${ui.altBars.size}",
                        onClick = { activeSheet = ActiveStudioSheet.ALT_BARS }
                    )
                    StudioRailButton(
                        icon = Icons.Outlined.GraphicEq,
                        label = "Audio",
                        activeDot = audio.metronomeRunning || audio.beatPlaying || audio.recordingMemo,
                        onClick = { activeSheet = ActiveStudioSheet.AUDIO }
                    )
                    StudioRailButton(
                        icon = Icons.Outlined.EditNote,
                        label = "Assist",
                        accent = true,
                        onClick = { activeSheet = ActiveStudioSheet.AI_ASSIST }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = vm::undo,
                            enabled = ui.canUndo,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Undo,
                                contentDescription = "Undo",
                                tint = if (ui.canUndo) colors.inkMuted else colors.borderStrong,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = vm::redo,
                            enabled = ui.canRedo,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Redo,
                                contentDescription = "Redo",
                                tint = if (ui.canRedo) colors.inkMuted else colors.borderStrong,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Bottom sheets
    when (activeSheet) {
        ActiveStudioSheet.NONE -> Unit
        ActiveStudioSheet.WORD_INSPECTOR -> WordInspectorSheet(
            ui = ui,
            onDismiss = { activeSheet = ActiveStudioSheet.NONE },
            onQueryChange = vm::updateInspectorQuery,
            onCategoryChange = vm::setInspectorCategory,
            onSyllableFilterChange = vm::setInspectorSyllableFilter,
            onPickWord = { chosen ->
                vm.applyRhymeWord(chosen)
                activeSheet = ActiveStudioSheet.NONE
            },
            onSaveOverride = { word, ref ->
                val ok = vm.savePronunciationOverride(word, ref)
                scope.launch {
                    snackbarHost.showSnackbar(
                        if (ok) "Saved pronunciation for \"$word\"." else "Enter a reference word or ARPAbet phones."
                    )
                }
            }
        )
        ActiveStudioSheet.ALT_BARS -> AltBarsSheet(
            altBars = ui.altBars,
            countSyllables = vm::countSyllables,
            onDismiss = { activeSheet = ActiveStudioSheet.NONE },
            onAdd = vm::addAltBar,
            onStashActiveLine = {
                val ok = vm.stashActiveLineToAlts()
                if (!ok) {
                    scope.launch { snackbarHost.showSnackbar("Place cursor on a bar with text first.") }
                }
            },
            onInsert = { text ->
                vm.insertAtCursor(text, asNewLine = true)
                activeSheet = ActiveStudioSheet.NONE
            },
            onDelete = vm::deleteAltBar
        )
        ActiveStudioSheet.AUDIO -> AudioStudioSheet(
            audio = audio,
            memos = ui.voiceMemos,
            onDismiss = { activeSheet = ActiveStudioSheet.NONE },
            onChangeTempo = vm::setTempo,
            onTapTempo = vm::tapTempo,
            onToggleMetronome = vm.audioEngine::toggleMetronome,
            onPickBeat = { beatPicker.launch(arrayOf("audio/*")) },
            onRemoveBeat = { vm.attachBeat(null, null) },
            onToggleBeatPlay = vm.audioEngine::toggleBeatPlayback,
            onSeekBeat = vm.audioEngine::seekBeat,
            onToggleWholeLoop = vm.audioEngine::toggleWholeLoop,
            onSetLoopA = {
                val a = vm.audioEngine.setLoopPointA()
                vm.persistLoopPoints(a, vm.audioState.value.loopEndMs)
            },
            onSetLoopB = {
                val (a, b) = vm.audioEngine.setLoopPointB()
                vm.persistLoopPoints(a, b)
            },
            onToggleAbLoop = vm.audioEngine::toggleAbLoop,
            onClearAbLoop = {
                vm.audioEngine.clearAbLoop()
                vm.persistLoopPoints(0L, 0L)
            },
            onToggleRecordMemo = {
                if (audio.recordingMemo) {
                    vm.stopAndSaveMemo()
                } else {
                    val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (hasPerm) {
                        vm.startRecordingMemo().onFailure { err ->
                            scope.launch { snackbarHost.showSnackbar(err.message ?: "Unable to record.") }
                        }
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            onTogglePlayMemo = vm.audioEngine::toggleMemoPlayback,
            onDeleteMemo = vm::deleteVoiceMemo
        )
        ActiveStudioSheet.AI_ASSIST -> {
            val (focusSnippet, targetSyl) = vm.activeFocusSnippet()
            AiAssistSheet(
                ui = ui,
                activeProvider = settings.activeProvider,
                providerConfigs = providerConfigs,
                focusSnippet = focusSnippet,
                targetSyllables = targetSyl,
                clicheFilterEnabled = settings.enforceClicheFilter,
                clicheCount = settings.bannedCliches.size,
                onDismiss = { activeSheet = ActiveStudioSheet.NONE },
                onSelectProvider = vm::selectActiveProvider,
                onSelectAction = vm::selectAiAction,
                onCustomPromptChange = vm::updateAiCustomPrompt,
                onRun = { vm.runAiAssist() },
                onReplace = { text ->
                    vm.replaceActiveFocus(text)
                    activeSheet = ActiveStudioSheet.NONE
                },
                onInsertBelow = { text ->
                    vm.insertAtCursor(text, asNewLine = true)
                    activeSheet = ActiveStudioSheet.NONE
                },
                onStashAlt = { text, tag ->
                    vm.addAltBar(text, "AI · $tag")
                    scope.launch { snackbarHost.showSnackbar("Saved take to Alt bars.") }
                },
                onCopyCritique = { text ->
                    clipboard.setText(AnnotatedString(text))
                    scope.launch { snackbarHost.showSnackbar("Copied critique notes.") }
                },
                onOpenSettings = {
                    activeSheet = ActiveStudioSheet.NONE
                    vm.flushSave()
                    onOpenSettings()
                }
            )
        }
        ActiveStudioSheet.SNAPSHOTS -> SnapshotsSheet(
            currentBody = ui.bodyValue.text,
            snapshots = ui.snapshots,
            onDismiss = { activeSheet = ActiveStudioSheet.NONE },
            onSaveSnapshot = vm::saveManualSnapshot,
            onRestore = { snap ->
                vm.restoreSnapshot(snap)
                activeSheet = ActiveStudioSheet.NONE
                scope.launch { snackbarHost.showSnackbar("Restored \"${snap.label}\".") }
            },
            onDelete = vm::deleteSnapshot
        )
        ActiveStudioSheet.METADATA -> if (song != null) {
            MetadataSheet(
                song = song,
                folders = folders,
                onDismiss = { activeSheet = ActiveStudioSheet.NONE },
                onSave = { artist, status, folderId, bpm, sig, key, targetSyl, tags ->
                    vm.updateMetadata(artist, status, folderId, bpm, sig, key, targetSyl, tags)
                    activeSheet = ActiveStudioSheet.NONE
                }
            )
        }
    }

    if (confirmDelete && song != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.surface,
            title = { Text("Delete sheet?", color = colors.ink, fontFamily = SourceSerifFamily) },
            text = {
                Text(
                    "Remove \"${ui.title.ifBlank { "Untitled" }}\" permanently from this device?",
                    color = colors.inkMuted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        vm.audioEngine.stopAll()
                        container.songRepository.deleteSong(song.id)
                        onSongDeleted()
                    }
                }) {
                    Text("Delete", color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", color = colors.inkMuted)
                }
            }
        )
    }
}

@Composable
private fun StudioRailButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    accent: Boolean = false,
    activeDot: Boolean = false
) {
    val colors = BarbookTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (accent) colors.accentWash else colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (accent) colors.accent else colors.inkMuted,
                modifier = Modifier.size(16.dp)
            )
            if (activeDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(colors.accent)
                )
            }
        }
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            fontFamily = DmSansFamily,
            fontSize = 12.sp,
            fontWeight = if (accent) FontWeight.SemiBold else FontWeight.Medium,
            color = if (accent) colors.accent else colors.ink,
            maxLines = 1
        )
    }
}
