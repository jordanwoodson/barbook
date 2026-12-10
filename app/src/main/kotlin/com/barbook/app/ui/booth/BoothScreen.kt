package com.barbook.app.ui.booth

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barbook.app.BarbookContainer
import com.barbook.app.model.HighlightMode
import com.barbook.app.ui.components.HairlineDivider
import com.barbook.app.ui.components.SmallMonoBadge
import com.barbook.app.ui.components.buildHighlightedLyrics
import com.barbook.app.ui.theme.BarbookTheme
import com.barbook.app.ui.theme.DmSansFamily
import com.barbook.app.ui.theme.JetBrainsMonoFamily
import com.barbook.app.ui.theme.SourceSerifFamily
import com.barbook.app.ui.theme.toFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BoothScreen(
    songId: String,
    container: BarbookContainer,
    onBack: () -> Unit
) {
    val colors = BarbookTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val songs by container.songRepository.songs.collectAsState()
    val settings by container.settingsRepository.settings.collectAsState()
    val audio by container.audioEngine.state.collectAsState()
    val song = remember(songs, songId) { songs.firstOrNull { it.id == songId } }

    var fontSizeSp by remember { mutableIntStateOf((settings.fontSizeSp + 7).coerceIn(20, 32)) }
    var showColors by remember { mutableStateOf(settings.highlightMode != HighlightMode.OFF) }
    var autoScrolling by remember { mutableStateOf(false) }
    var speedMultiplier by remember { mutableFloatStateOf(1.0f) }

    val scrollState = rememberScrollState()

    // Keep the phone screen lit while recording in the booth.
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val analysis = remember(song?.body, showColors, settings.highlightMode, settings.rhymeSensitivity) {
        if (song == null) null
        else container.lyricAnalyzer.analyze(
            text = song.body,
            mode = if (showColors) {
                if (settings.highlightMode == HighlightMode.OFF) HighlightMode.FAMILIES else settings.highlightMode
            } else {
                HighlightMode.OFF
            },
            sensitivity = settings.rhymeSensitivity,
            explicitTargetSyllables = song.targetSyllables
        )
    }

    val bpm = song?.bpm ?: 92
    val baseDpPerSec = remember(bpm) { (bpm / 92f) * 24f }
    val pxPerSec = with(density) { (baseDpPerSec * speedMultiplier).dp.toPx() }

    LaunchedEffect(autoScrolling, pxPerSec) {
        if (!autoScrolling) return@LaunchedEffect
        var lastNanos = 0L
        var fractional = 0f
        while (autoScrolling) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    fractional += dt * pxPerSec
                    val step = fractional.toInt()
                    if (step > 0) {
                        fractional -= step
                        val target = (scrollState.value + step).coerceAtMost(scrollState.maxValue)
                        scrollState.dispatchRawDelta((target - scrollState.value).toFloat())
                        if (target >= scrollState.maxValue) {
                            autoScrolling = false
                        }
                    }
                }
                lastNanos = now
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Exit booth mode", tint = colors.inkMuted)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song?.title?.ifBlank { "Untitled sheet" } ?: "Booth",
                    fontFamily = SourceSerifFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "BOOTH · $bpm BPM · screen awake",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = colors.inkDim
                )
            }
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { showColors = !showColors },
                color = if (showColors) colors.surfaceRaised else colors.canvas,
                border = BorderStroke(1.dp, if (showColors) colors.borderStrong else colors.border),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = if (showColors) "Ink on" else "Plain",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.5.sp,
                    color = if (showColors) colors.ink else colors.inkDim,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "A−",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                color = colors.inkMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { fontSizeSp = (fontSizeSp - 2).coerceAtLeast(16) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Text(
                text = "A+",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                color = colors.inkMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { fontSizeSp = (fontSizeSp + 2).coerceAtMost(36) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }

        HairlineDivider()

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable { autoScrolling = !autoScrolling }
                .verticalScroll(scrollState),
            contentAlignment = Alignment.TopCenter
        ) {
            if (song != null && analysis != null) {
                val styled = remember(song.body, analysis, showColors, fontSizeSp, colors) {
                    buildHighlightedLyrics(
                        rawText = song.body,
                        analysis = analysis,
                        mode = if (showColors) {
                            if (settings.highlightMode == HighlightMode.OFF) HighlightMode.FAMILIES else settings.highlightMode
                        } else {
                            HighlightMode.OFF
                        },
                        activeFamilyIndex = null,
                        showBeatTicks = settings.showBeatTicks,
                        headerFontSize = (fontSizeSp - 8).coerceAtLeast(12).sp,
                        colors = colors
                    )
                }
                Text(
                    text = styled,
                    fontFamily = settings.editorFont.toFontFamily(),
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * 1.55f).roundToInt().sp,
                    color = colors.ink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .padding(horizontal = 24.dp, vertical = 30.dp)
                        .padding(bottom = 260.dp)
                )
            }
        }

        HairlineDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { autoScrolling = !autoScrolling },
                color = if (autoScrolling) colors.accent else colors.ink,
                contentColor = if (autoScrolling) colors.accentInk else colors.canvas,
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (autoScrolling) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = "Toggle auto-scroll",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (autoScrolling) "Pause" else "Scroll",
                        fontFamily = DmSansFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            IconButton(
                onClick = {
                    autoScrolling = false
                    scope.launch { scrollState.animateScrollTo(0) }
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Outlined.RestartAlt, "Back to top", tint = colors.inkMuted)
            }

            Slider(
                value = speedMultiplier,
                onValueChange = { speedMultiplier = it },
                valueRange = 0.4f..2.2f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = colors.borderStrong
                ),
                modifier = Modifier.weight(1f)
            )

            SmallMonoBadge(text = String.format(Locale.US, "%.1fx", speedMultiplier))

            IconButton(
                onClick = {
                    if (audio.beatUri != null) {
                        container.audioEngine.toggleBeatPlayback()
                    } else {
                        container.audioEngine.toggleMetronome()
                    }
                },
                modifier = Modifier.size(36.dp)
            ) {
                val active = if (audio.beatUri != null) audio.beatPlaying else audio.metronomeRunning
                Icon(
                    imageVector = Icons.Outlined.GraphicEq,
                    contentDescription = "Toggle beat or click",
                    tint = if (active) colors.accent else colors.inkMuted
                )
            }
        }
    }
}
