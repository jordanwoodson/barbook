package com.barbook.app.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barbook.app.audio.StudioAudioState
import com.barbook.app.data.SongRepository
import com.barbook.app.model.AiAction
import com.barbook.app.model.AiOption
import com.barbook.app.model.AiProvider
import com.barbook.app.model.AltBar
import com.barbook.app.model.Folder
import com.barbook.app.model.ProviderConfig
import com.barbook.app.model.RhymeCategory
import com.barbook.app.model.Song
import com.barbook.app.model.SongSnapshot
import com.barbook.app.model.SongStatus
import com.barbook.app.model.VoiceMemo
import com.barbook.app.ui.components.AiProviderPickerSheet
import com.barbook.app.ui.components.HairlineDivider
import com.barbook.app.ui.components.MonoSectionHeading
import com.barbook.app.ui.components.SmallMonoBadge
import com.barbook.app.ui.components.StudioChip
import com.barbook.app.ui.components.formatClockMs
import com.barbook.app.ui.components.formatRelativeTime
import com.barbook.app.ui.theme.BarbookTheme
import com.barbook.app.ui.theme.DmSansFamily
import com.barbook.app.ui.theme.JetBrainsMonoFamily
import com.barbook.app.ui.theme.SourceSerifFamily

@Composable
private fun sheetFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = BarbookTheme.colors.accent,
    unfocusedBorderColor = BarbookTheme.colors.borderStrong,
    focusedContainerColor = BarbookTheme.colors.surfaceRaised,
    unfocusedContainerColor = BarbookTheme.colors.surfaceRaised,
    focusedTextColor = BarbookTheme.colors.ink,
    unfocusedTextColor = BarbookTheme.colors.ink,
    cursorColor = BarbookTheme.colors.accent
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WordInspectorSheet(
    ui: EditorUiState,
    onDismiss: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (RhymeCategory) -> Unit,
    onSyllableFilterChange: (Int?) -> Unit,
    onPickWord: (String) -> Unit,
    onSaveOverride: (String, String) -> Unit
) {
    val colors = BarbookTheme.colors
    var overrideOpen by remember { mutableStateOf(false) }
    var overrideText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Rhyme finder",
                fontFamily = SourceSerifFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 21.sp,
                color = colors.ink
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = ui.inspectorQuery,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("Type any word or slang…", color = colors.inkDim, fontSize = 14.sp) },
                trailingIcon = {
                    if (ui.inspectorQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Outlined.Close, "Clear", tint = colors.inkMuted)
                        }
                    }
                },
                colors = sheetFieldColors(),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            )

            ui.inspectorWord?.let { info ->
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = info.displayPhones,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    SmallMonoBadge(text = "${info.syllableCount} syl")
                    SmallMonoBadge(text = info.source.label)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (overrideOpen) "Hide pronunciation override" else "Fix pronunciation (sounds like / ARPAbet)",
                    fontFamily = DmSansFamily,
                    fontSize = 12.sp,
                    color = colors.accent,
                    modifier = Modifier.clickable {
                        overrideOpen = !overrideOpen
                        overrideText = ""
                    }
                )
                if (overrideOpen) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = overrideText,
                            onValueChange = { overrideText = it },
                            singleLine = true,
                            placeholder = { Text("e.g. dinner or F IH1 N AH0", color = colors.inkDim, fontSize = 13.sp) },
                            colors = sheetFieldColors(),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onSaveOverride(info.word, overrideText)
                                overrideOpen = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Save")
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                for (cat in RhymeCategory.entries) {
                    StudioChip(
                        label = cat.label,
                        selected = ui.inspectorCategory == cat,
                        onClick = { onCategoryChange(cat) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonoSectionHeading(text = "SYL")
                Spacer(Modifier.width(2.dp))
                listOf(null to "Any", 1 to "1", 2 to "2", 3 to "3", 4 to "4+").forEach { (value, label) ->
                    StudioChip(
                        label = label,
                        selected = ui.inspectorSyllableFilter == value,
                        useAccent = true,
                        onClick = { onSyllableFilterChange(value) }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HairlineDivider()
            Spacer(Modifier.height(14.dp))

            if (ui.inspectorQuery.isBlank()) {
                Text(
                    text = "Offline phonetic index across CMUdict (${ui.dictionaryCount / 1000}k words). Tap a result to replace the word at your cursor.",
                    fontFamily = DmSansFamily,
                    fontSize = 13.sp,
                    color = colors.inkMuted
                )
            } else if (ui.inspectorResults.isEmpty()) {
                Text(
                    text = "No ${ui.inspectorCategory.label.lowercase()} matches with that filter. Try Near rhymes or clear the syllable cap.",
                    fontFamily = DmSansFamily,
                    fontSize = 13.sp,
                    color = colors.inkMuted
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    for (item in ui.inspectorResults) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(colors.surfaceRaised)
                                .border(1.dp, colors.border, RoundedCornerShape(7.dp))
                                .clickable { onPickWord(item.word) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.word,
                                fontFamily = DmSansFamily,
                                fontSize = 14.sp,
                                color = colors.ink
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "${item.syllableCount}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = colors.inkDim
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistSheet(
    ui: EditorUiState,
    activeProvider: AiProvider,
    providerConfigs: Map<AiProvider, ProviderConfig>,
    focusSnippet: String,
    targetSyllables: Int?,
    clicheFilterEnabled: Boolean,
    clicheCount: Int,
    onDismiss: () -> Unit,
    onSelectProvider: (AiProvider) -> Unit,
    onSelectAction: (AiAction) -> Unit,
    onCustomPromptChange: (String) -> Unit,
    onRun: () -> Unit,
    onReplace: (String) -> Unit,
    onInsertBelow: (String) -> Unit,
    onStashAlt: (String, String) -> Unit,
    onCopyCritique: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = BarbookTheme.colors
    val config = providerConfigs[activeProvider] ?: ProviderConfig(activeProvider)
    val needsKey = activeProvider.requiresApiKey && !config.hasApiKey
    val quickProviders = remember(activeProvider, providerConfigs) {
        AiProvider.quickSwitchList(activeProvider, providerConfigs)
    }
    var showProviderPicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Line editor",
                        fontFamily = SourceSerifFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 21.sp,
                        color = colors.ink
                    )
                    Text(
                        text = "${config.model} · ${if (clicheFilterEnabled) "$clicheCount clichés guarded" else "filter off"}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.5.sp,
                        color = colors.inkDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Outlined.Tune, "Configure AI providers", tint = colors.inkMuted)
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                for (provider in quickProviders) {
                    val configured = providerConfigs[provider]?.hasApiKey == true || !provider.requiresApiKey
                    StudioChip(
                        label = provider.label,
                        selected = provider == activeProvider,
                        dotColor = if (configured) colors.positive else colors.borderStrong,
                        onClick = { onSelectProvider(provider) }
                    )
                }
                StudioChip(
                    label = "All ${AiProvider.entries.size}…",
                    selected = false,
                    useAccent = true,
                    onClick = { showProviderPicker = true }
                )
            }

            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colors.canvas,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonoSectionHeading(text = "Active target")
                        if (targetSyllables != null) {
                            SmallMonoBadge(text = "target ~$targetSyllables syl")
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = focusSnippet.ifBlank { "(Cursor on blank line — uses surrounding stanza as context)" },
                        fontFamily = DmSansFamily,
                        fontSize = 13.5.sp,
                        color = if (focusSnippet.isBlank()) colors.inkDim else colors.ink,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (needsKey) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.accentWash,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Add a ${activeProvider.label} API key in Settings to enable line editing. Offline rhymes work everywhere.",
                            fontFamily = DmSansFamily,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            color = colors.ink,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = onOpenSettings) {
                            Text("Keys", color = colors.accent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                for (action in AiAction.entries) {
                    StudioChip(
                        label = action.label,
                        selected = ui.aiSelectedAction == action,
                        useAccent = true,
                        onClick = { onSelectAction(action) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = ui.aiSelectedAction.shortDescription,
                fontFamily = DmSansFamily,
                fontSize = 12.sp,
                color = colors.inkMuted
            )

            if (ui.aiSelectedAction == AiAction.CUSTOM) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = ui.aiCustomPrompt,
                    onValueChange = onCustomPromptChange,
                    placeholder = { Text("e.g. Swap the bus metaphor for a late train, keep internal AY vowels", color = colors.inkDim, fontSize = 13.sp) },
                    colors = sheetFieldColors(),
                    shape = RoundedCornerShape(8.dp),
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onRun,
                enabled = !ui.aiLoading && !needsKey,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.accentInk,
                    disabledContainerColor = colors.surfaceRaised,
                    disabledContentColor = colors.inkDim
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                if (ui.aiLoading) {
                    CircularProgressIndicator(
                        color = colors.accentInk,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(9.dp))
                    Text("Drafting with ${activeProvider.label}…", fontFamily = DmSansFamily, fontWeight = FontWeight.SemiBold)
                } else {
                    Text("Run ${ui.aiSelectedAction.label.lowercase()}", fontFamily = DmSansFamily, fontWeight = FontWeight.SemiBold)
                }
            }

            ui.aiError?.let { error ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error,
                    fontFamily = DmSansFamily,
                    fontSize = 12.5.sp,
                    color = colors.accent
                )
            }

            ui.aiResponse?.let { resp ->
                Spacer(Modifier.height(16.dp))
                HairlineDivider()
                Spacer(Modifier.height(12.dp))
                MonoSectionHeading(text = "${resp.provider.label} · ${resp.model} · verified offline")
                Spacer(Modifier.height(10.dp))

                if (resp.critiqueMarkdown.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.surfaceRaised,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = resp.critiqueMarkdown,
                                fontFamily = DmSansFamily,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                color = colors.ink
                            )
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                onClick = { onCopyCritique(resp.critiqueMarkdown) },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(Icons.Outlined.ContentCopy, null, tint = colors.accent, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Copy notes", color = colors.accent)
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (option in resp.options) {
                            AiOptionCard(
                                option = option,
                                targetSyllables = resp.targetSyllables,
                                onReplace = { onReplace(option.text) },
                                onInsertBelow = { onInsertBelow(option.text) },
                                onStashAlt = { onStashAlt(option.text, option.tag) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showProviderPicker) {
        AiProviderPickerSheet(
            activeProvider = activeProvider,
            providerConfigs = providerConfigs,
            onSelect = onSelectProvider,
            onDismiss = { showProviderPicker = false }
        )
    }
}

@Composable
private fun AiOptionCard(
    option: AiOption,
    targetSyllables: Int?,
    onReplace: () -> Unit,
    onInsertBelow: () -> Unit,
    onStashAlt: () -> Unit
) {
    val colors = BarbookTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.surfaceRaised,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SmallMonoBadge(
                    text = option.tag.lowercase(),
                    bgColor = colors.canvas,
                    textColor = colors.inkMuted
                )
                if (option.lineAudits.isNotEmpty()) {
                    val counts = option.lineAudits.joinToString("/") { it.syllableCount.toString() }
                    val targetNote = if (targetSyllables != null) " · tgt $targetSyllables" else ""
                    val offMeter = targetSyllables != null && option.lineAudits.any { kotlin.math.abs(it.syllableCount - targetSyllables) >= 3 }
                    SmallMonoBadge(
                        text = "$counts syl$targetNote",
                        bgColor = if (offMeter) colors.warnWash else colors.positiveWash,
                        textColor = if (offMeter) colors.warn else colors.positive,
                        borderColor = if (offMeter) colors.warn.copy(alpha = 0.4f) else colors.positive.copy(alpha = 0.35f)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = option.text,
                fontFamily = DmSansFamily,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = colors.ink
            )
            if (option.note.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = option.note,
                    fontFamily = DmSansFamily,
                    fontSize = 12.sp,
                    color = colors.inkDim
                )
            }
            val cliches = option.totalCliches
            if (cliches.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                SmallMonoBadge(
                    text = "cliché: ${cliches.joinToString(", ")}",
                    bgColor = colors.warnWash,
                    textColor = colors.warn,
                    borderColor = colors.warn.copy(alpha = 0.45f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Replace",
                    fontFamily = DmSansFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.accentWash)
                        .clickable(onClick = onReplace)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                Text(
                    text = "Insert below",
                    fontFamily = DmSansFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.ink,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.canvas)
                        .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                        .clickable(onClick = onInsertBelow)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                Text(
                    text = "Stash",
                    fontFamily = DmSansFamily,
                    fontSize = 12.5.sp,
                    color = colors.inkMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onStashAlt)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AltBarsSheet(
    altBars: List<AltBar>,
    countSyllables: (String) -> Int,
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit,
    onStashActiveLine: () -> Unit,
    onInsert: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = BarbookTheme.colors
    var draft by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Alt bars",
                    fontFamily = SourceSerifFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 21.sp,
                    color = colors.ink
                )
                TextButton(onClick = onStashActiveLine) {
                    Text("Stash active line", color = colors.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Park an extra couplet or punchline…", color = colors.inkDim, fontSize = 14.sp) },
                colors = sheetFieldColors(),
                shape = RoundedCornerShape(8.dp),
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    singleLine = true,
                    placeholder = { Text("Note (optional)", color = colors.inkDim, fontSize = 13.sp) },
                    colors = sheetFieldColors(),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onAdd(draft, note)
                            draft = ""
                            note = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Keep")
                }
            }

            Spacer(Modifier.height(16.dp))
            HairlineDivider()

            if (altBars.isEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "No cut lines stashed on this sheet yet.",
                    fontFamily = DmSansFamily,
                    fontSize = 13.5.sp,
                    color = colors.inkDim
                )
            } else {
                for (bar in altBars) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bar.text,
                                fontFamily = DmSansFamily,
                                fontSize = 14.5.sp,
                                lineHeight = 20.sp,
                                color = colors.ink
                            )
                            Spacer(Modifier.height(5.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SmallMonoBadge(text = "${countSyllables(bar.text)} syl")
                                if (bar.note.isNotBlank()) {
                                    Text(
                                        text = bar.note,
                                        fontFamily = DmSansFamily,
                                        fontSize = 11.5.sp,
                                        color = colors.inkDim
                                    )
                                }
                            }
                        }
                        TextButton(onClick = { onInsert(bar.text) }) {
                            Text("Insert", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(onClick = { onDelete(bar.id) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, "Remove alt bar", tint = colors.inkDim, modifier = Modifier.size(17.dp))
                        }
                    }
                    HairlineDivider()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioStudioSheet(
    audio: StudioAudioState,
    memos: List<VoiceMemo>,
    onDismiss: () -> Unit,
    onChangeTempo: (Int, Int) -> Unit,
    onTapTempo: () -> Unit,
    onToggleMetronome: () -> Unit,
    onPickBeat: () -> Unit,
    onRemoveBeat: () -> Unit,
    onToggleBeatPlay: () -> Unit,
    onSeekBeat: (Long) -> Unit,
    onToggleWholeLoop: () -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onToggleAbLoop: () -> Unit,
    onClearAbLoop: () -> Unit,
    onToggleRecordMemo: () -> Unit,
    onTogglePlayMemo: (VoiceMemo) -> Unit,
    onDeleteMemo: (VoiceMemo) -> Unit
) {
    val colors = BarbookTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Tempo & audio",
                fontFamily = SourceSerifFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 21.sp,
                color = colors.ink
            )

            audio.errorMessage?.let { err ->
                Spacer(Modifier.height(8.dp))
                Text(err, color = colors.accent, fontSize = 12.sp)
            }

            // Metronome
            Spacer(Modifier.height(14.dp))
            MonoSectionHeading(text = "Metronome")
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TempoStepButton("−5") { onChangeTempo(audio.bpm - 5, audio.timeSigNumerator) }
                    TempoStepButton("−1") { onChangeTempo(audio.bpm - 1, audio.timeSigNumerator) }
                    Text(
                        text = "${audio.bpm}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 24.sp,
                        color = colors.ink,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    TempoStepButton("+1") { onChangeTempo(audio.bpm + 1, audio.timeSigNumerator) }
                    TempoStepButton("+5") { onChangeTempo(audio.bpm + 5, audio.timeSigNumerator) }
                }
                StudioChip(label = "Tap", selected = false, onClick = onTapTempo)
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(4, 3, 6).forEach { sig ->
                        StudioChip(
                            label = "$sig/4",
                            selected = audio.timeSigNumerator == sig,
                            onClick = { onChangeTempo(audio.bpm, sig) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(audio.timeSigNumerator) { idx ->
                        val lit = audio.metronomeRunning && idx == audio.activeBeatIndex
                        Box(
                            modifier = Modifier
                                .size(if (idx == 0) 9.dp else 7.dp)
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
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = onToggleMetronome,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (audio.metronomeRunning) colors.accentWash else colors.ink,
                            contentColor = if (audio.metronomeRunning) colors.accent else colors.canvas
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(if (audio.metronomeRunning) "Stop click" else "Start click", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            HairlineDivider()
            Spacer(Modifier.height(16.dp))

            // Instrumental Beat Player + A-B loop
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonoSectionHeading(text = "Instrumental beat")
                TextButton(onClick = onPickBeat) {
                    Icon(Icons.Outlined.AudioFile, null, tint = colors.accent, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (audio.beatUri == null) "Attach file" else "Change", color = colors.accent, fontSize = 12.5.sp)
                }
            }

            if (audio.beatUri == null) {
                Text(
                    text = "Load a local MP3, WAV, M4A, or FLAC to loop bars without leaving the sheet.",
                    fontFamily = DmSansFamily,
                    fontSize = 13.sp,
                    color = colors.inkDim
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleBeatPlay) {
                        Icon(
                            imageVector = if (audio.beatPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = "Play or pause beat",
                            tint = colors.accent
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = audio.beatName ?: "Instrumental",
                            fontFamily = DmSansFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatClockMs(audio.beatPositionMs)} / ${formatClockMs(audio.beatDurationMs)}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = colors.inkDim
                        )
                    }
                    IconButton(onClick = onToggleWholeLoop) {
                        Icon(
                            imageVector = Icons.Outlined.Repeat,
                            contentDescription = "Loop beat",
                            tint = if (audio.beatLoopWhole) colors.accent else colors.inkDim,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onRemoveBeat) {
                        Icon(Icons.Outlined.Close, "Detach beat", tint = colors.inkDim, modifier = Modifier.size(18.dp))
                    }
                }
                if (audio.beatDurationMs > 0L) {
                    Slider(
                        value = audio.beatPositionMs.toFloat().coerceIn(0f, audio.beatDurationMs.toFloat()),
                        onValueChange = { onSeekBeat(it.toLong()) },
                        valueRange = 0f..audio.beatDurationMs.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accent,
                            activeTrackColor = colors.accent,
                            inactiveTrackColor = colors.borderStrong
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        StudioChip(
                            label = if (audio.loopStartMs > 0L) "A ${formatClockMs(audio.loopStartMs)}" else "Set A",
                            selected = audio.loopStartMs > 0L,
                            onClick = onSetLoopA
                        )
                        StudioChip(
                            label = if (audio.loopEndMs > 0L) "B ${formatClockMs(audio.loopEndMs)}" else "Set B",
                            selected = audio.loopEndMs > 0L,
                            onClick = onSetLoopB
                        )
                        if (audio.loopEndMs > audio.loopStartMs + 250L) {
                            StudioChip(
                                label = "Loop A–B",
                                selected = audio.abLoopEnabled,
                                useAccent = true,
                                onClick = onToggleAbLoop
                            )
                            StudioChip(label = "Clear", selected = false, onClick = onClearAbLoop)
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            HairlineDivider()
            Spacer(Modifier.height(16.dp))

            // Voice scratch memos
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonoSectionHeading(text = "Scratch vocal memos (${memos.size})")
                Button(
                    onClick = onToggleRecordMemo,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (audio.recordingMemo) colors.accent else colors.surfaceRaised,
                        contentColor = if (audio.recordingMemo) colors.accentInk else colors.ink
                    ),
                    border = if (audio.recordingMemo) null else BorderStroke(1.dp, colors.borderStrong),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = if (audio.recordingMemo) Icons.Outlined.Stop else Icons.Outlined.FiberManualRecord,
                        contentDescription = null,
                        tint = if (audio.recordingMemo) colors.accentInk else colors.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (audio.recordingMemo) "Stop · ${formatClockMs(audio.recordingElapsedMs)}" else "Record take",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            if (memos.isEmpty()) {
                Text(
                    text = "Hum a cadence or test a flow pattern right beside this sheet. Saved locally as M4A.",
                    fontFamily = DmSansFamily,
                    fontSize = 13.sp,
                    color = colors.inkDim
                )
            } else {
                for (memo in memos) {
                    val isPlaying = audio.playingMemoId == memo.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onTogglePlayMemo(memo) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = "Play take",
                                tint = if (isPlaying) colors.accent else colors.ink
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(memo.label, fontFamily = DmSansFamily, fontSize = 14.sp, color = colors.ink)
                            Text(
                                "${formatClockMs(memo.durationMs)} · ${formatRelativeTime(memo.createdAt)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.5.sp,
                                color = colors.inkDim
                            )
                        }
                        IconButton(onClick = { onDeleteMemo(memo) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, "Delete take", tint = colors.inkDim, modifier = Modifier.size(17.dp))
                        }
                    }
                    HairlineDivider()
                }
            }
        }
    }
}

@Composable
private fun TempoStepButton(label: String, onClick: () -> Unit) {
    val colors = BarbookTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.surfaceRaised)
            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.5.sp,
            color = colors.inkMuted
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnapshotsSheet(
    currentBody: String,
    snapshots: List<SongSnapshot>,
    onDismiss: () -> Unit,
    onSaveSnapshot: (String) -> Unit,
    onRestore: (SongSnapshot) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = BarbookTheme.colors
    var label by remember { mutableStateOf("") }
    var selectedId by remember(snapshots) { mutableStateOf(snapshots.firstOrNull()?.id) }
    val selected = snapshots.firstOrNull { it.id == selectedId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
        ) {
            Text(
                text = "Snapshots",
                fontFamily = SourceSerifFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 21.sp,
                color = colors.ink
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    singleLine = true,
                    placeholder = { Text("Bookmark label (e.g. Pre-bridge cut)", color = colors.inkDim, fontSize = 13.sp) },
                    colors = sheetFieldColors(),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onSaveSnapshot(label)
                        label = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Save")
                }
            }

            Spacer(Modifier.height(14.dp))
            if (snapshots.isEmpty()) {
                Text(
                    text = "Checkpoints are stored locally before restores and during heavy edits.",
                    fontSize = 13.sp,
                    color = colors.inkDim
                )
            } else {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    for (snap in snapshots) {
                        StudioChip(
                            label = "${snap.label} · ${formatRelativeTime(snap.createdAt)}",
                            selected = snap.id == selectedId,
                            onClick = { selectedId = snap.id }
                        )
                    }
                }
                if (selected != null) {
                    Spacer(Modifier.height(12.dp))
                    val diffRows = remember(selected.body, currentBody) {
                        SongRepository.computeSimpleDiff(selected.body, currentBody)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.canvas,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            MonoSectionHeading(text = "Diff: snapshot (−) vs current (+)")
                            Spacer(Modifier.height(6.dp))
                            for (row in diffRows) {
                                val bg = when (row.prefix) {
                                    '-' -> colors.accentWash.copy(alpha = 0.7f)
                                    '+' -> colors.positiveWash.copy(alpha = 0.7f)
                                    else -> colors.canvas
                                }
                                val fg = when (row.prefix) {
                                    '-' -> colors.accent
                                    '+' -> colors.positive
                                    else -> colors.inkMuted
                                }
                                Text(
                                    text = "${row.prefix} ${row.text}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    color = fg,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(bg)
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { onDelete(selected.id) }) {
                            Text("Delete", color = colors.inkMuted)
                        }
                        OutlinedButton(
                            onClick = { onRestore(selected) },
                            border = BorderStroke(1.dp, colors.accent),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Outlined.Restore, null, tint = colors.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore snapshot", color = colors.accent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MetadataSheet(
    song: Song,
    folders: List<Folder>,
    onDismiss: () -> Unit,
    onSave: (String, SongStatus, String?, Int, Int, String, Int, List<String>) -> Unit
) {
    val colors = BarbookTheme.colors
    var artist by remember(song.id) { mutableStateOf(song.artist) }
    var status by remember(song.id) { mutableStateOf(song.status) }
    var folderId by remember(song.id) { mutableStateOf(song.folderId) }
    var bpmText by remember(song.id) { mutableStateOf(song.bpm.toString()) }
    var timeSig by remember(song.id) { mutableIntStateOf(song.timeSigNumerator) }
    var keyText by remember(song.id) { mutableStateOf(song.musicalKey) }
    var targetSylText by remember(song.id) { mutableStateOf(if (song.targetSyllables == 0) "" else song.targetSyllables.toString()) }
    var tagsText by remember(song.id) { mutableStateOf(song.tags.joinToString(", ")) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Sheet details",
                fontFamily = SourceSerifFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 21.sp,
                color = colors.ink
            )

            OutlinedTextField(
                value = artist,
                onValueChange = { artist = it },
                singleLine = true,
                label = { Text("Artist / project") },
                colors = sheetFieldColors(),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            )

            MonoSectionHeading(text = "Status")
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                for (st in SongStatus.entries) {
                    StudioChip(label = st.label, selected = status == st, useAccent = true, onClick = { status = st })
                }
            }

            if (folders.isNotEmpty()) {
                MonoSectionHeading(text = "Folder")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    StudioChip(label = "Unfiled", selected = folderId == null, onClick = { folderId = null })
                    for (folder in folders) {
                        StudioChip(label = "/ ${folder.name}", selected = folderId == folder.id, onClick = { folderId = folder.id })
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = bpmText,
                    onValueChange = { bpmText = it.filter(Char::isDigit).take(3) },
                    singleLine = true,
                    label = { Text("BPM") },
                    colors = sheetFieldColors(),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = keyText,
                    onValueChange = { keyText = it.take(10) },
                    singleLine = true,
                    label = { Text("Key") },
                    placeholder = { Text("Dm, F#m…", color = colors.inkDim) },
                    colors = sheetFieldColors(),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = targetSylText,
                    onValueChange = { targetSylText = it.filter(Char::isDigit).take(2) },
                    singleLine = true,
                    label = { Text("Target syl") },
                    placeholder = { Text("Auto", color = colors.inkDim) },
                    colors = sheetFieldColors(),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                MonoSectionHeading(text = "Meter")
                listOf(4, 3, 6).forEach { sig ->
                    StudioChip(label = "$sig/4", selected = timeSig == sig, onClick = { timeSig = sig })
                }
            }

            OutlinedTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                singleLine = true,
                label = { Text("Tags") },
                placeholder = { Text("boom-bap, hook, collab", color = colors.inkDim) },
                colors = sheetFieldColors(),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val bpm = bpmText.toIntOrNull() ?: song.bpm
                    val targetSyl = targetSylText.toIntOrNull() ?: 0
                    val tags = tagsText.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(artist, status, folderId, bpm, timeSig, keyText, targetSyl, tags)
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text("Apply changes", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
