package com.barbook.app.ui.settings

import android.annotation.SuppressLint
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barbook.app.BarbookContainer
import com.barbook.app.BuildConfig
import com.barbook.app.ai.AiStudioClient
import com.barbook.app.model.AiProvider
import com.barbook.app.model.AppSettings
import com.barbook.app.model.CustomPronunciation
import com.barbook.app.model.EditorFont
import com.barbook.app.model.LineSpacingMode
import com.barbook.app.model.ProviderConfig
import com.barbook.app.model.RhymeSensitivity
import com.barbook.app.model.ThemeMode
import com.barbook.app.phonetics.PhonemeUtils
import com.barbook.app.ui.components.AiProviderPickerSheet
import com.barbook.app.ui.components.HairlineDivider
import com.barbook.app.ui.components.MonoSectionHeading
import com.barbook.app.ui.components.SmallMonoBadge
import com.barbook.app.ui.components.StudioChip
import com.barbook.app.ui.theme.BarbookTheme
import com.barbook.app.ui.theme.DmSansFamily
import com.barbook.app.ui.theme.JetBrainsMonoFamily
import com.barbook.app.ui.theme.SourceSerifFamily
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

// The screen pads for the system bars itself, so it ignores the Scaffold's padding on purpose.
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    container: BarbookContainer,
    onBack: () -> Unit,
    onExportVault: () -> Unit,
    onImportVault: () -> Unit,
    onImportMarkdown: () -> Unit
) {
    val colors = BarbookTheme.colors
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val settingsRepo = container.settingsRepository
    val songRepo = container.songRepository
    val settings by settingsRepo.settings.collectAsState()
    val providerConfigs by settingsRepo.providerConfigs.collectAsState()
    val customProns by songRepo.customPronunciations.collectAsState()

    val activeProvider = settings.activeProvider
    val currentConfig = providerConfigs[activeProvider] ?: ProviderConfig(activeProvider)

    var baseUrl by remember(activeProvider, currentConfig.baseUrl) { mutableStateOf(currentConfig.baseUrl) }
    var model by remember(activeProvider, currentConfig.model) { mutableStateOf(currentConfig.model) }
    var apiKeyInput by remember(activeProvider) { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var fetchingModels by remember { mutableStateOf(false) }
    var fetchedModels by remember(activeProvider) { mutableStateOf<List<String>>(emptyList()) }
    var modelFilter by remember(activeProvider) { mutableStateOf("") }
    var showAllModels by remember(activeProvider) { mutableStateOf(false) }
    var showProviderPicker by remember { mutableStateOf(false) }
    var providerStatus by remember(activeProvider) { mutableStateOf<String?>(null) }
    val quickProviders = remember(activeProvider, providerConfigs) {
        AiProvider.quickSwitchList(activeProvider, providerConfigs)
    }

    var newCliche by remember { mutableStateOf("") }
    var newSlangWord by remember { mutableStateOf("") }
    var newSlangRef by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.borderStrong,
        focusedContainerColor = colors.surfaceRaised,
        unfocusedContainerColor = colors.surfaceRaised,
        focusedTextColor = colors.ink,
        unfocusedTextColor = colors.ink,
        cursorColor = colors.accent
    )

    Scaffold(
        containerColor = colors.canvas,
        snackbarHost = { SnackbarHost(snackbar) }
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = colors.inkMuted)
                    }
                    Text(
                        text = "Studio settings",
                        fontFamily = SourceSerifFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                        color = colors.ink
                    )
                }
                HairlineDivider()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // 1. External AI providers (BYOK)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MonoSectionHeading(text = "External AI (BYOK)")
                            SmallMonoBadge(
                                text = if (currentConfig.hasApiKey) "key encrypted" else if (!activeProvider.requiresApiKey) "optional key" else "no key saved",
                                bgColor = if (currentConfig.hasApiKey) colors.positiveWash else colors.surfaceRaised,
                                textColor = if (currentConfig.hasApiKey) colors.positive else colors.inkDim
                            )
                        }
                        Text(
                            text = "Keys are encrypted locally with Android Keystore (AES-256-GCM) and sent only to the endpoint you configure.",
                            fontFamily = DmSansFamily,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            color = colors.inkMuted
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surfaceRaised)
                                .border(1.dp, colors.borderStrong, RoundedCornerShape(8.dp))
                                .clickable { showProviderPicker = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (currentConfig.hasApiKey) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(colors.positive)
                                        )
                                    }
                                    Text(
                                        text = activeProvider.label,
                                        fontFamily = DmSansFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        color = colors.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    SmallMonoBadge(text = activeProvider.tier.label)
                                }
                                Text(
                                    text = activeProvider.tagline,
                                    fontFamily = DmSansFamily,
                                    fontSize = 12.sp,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "All ${AiProvider.entries.size}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.accent
                                )
                                Icon(
                                    imageVector = Icons.Outlined.UnfoldMore,
                                    contentDescription = "Browse all AI provider presets",
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            for (provider in quickProviders) {
                                StudioChip(
                                    label = provider.label,
                                    selected = provider == activeProvider,
                                    dotColor = if (providerConfigs[provider]?.hasApiKey == true) colors.positive else null,
                                    onClick = { settingsRepo.update { it.copy(activeProvider = provider) } }
                                )
                            }
                            StudioChip(
                                label = "More…",
                                selected = false,
                                useAccent = true,
                                onClick = { showProviderPicker = true }
                            )
                        }

                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            singleLine = true,
                            label = { Text("Base URL") },
                            colors = fieldColors,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (activeProvider.urlTemplateNote != null || baseUrl.trim() != activeProvider.defaultBaseUrl) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = activeProvider.urlTemplateNote.orEmpty(),
                                    fontFamily = DmSansFamily,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.5.sp,
                                    color = colors.inkDim,
                                    modifier = Modifier.weight(1f)
                                )
                                if (baseUrl.trim() != activeProvider.defaultBaseUrl) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Reset URL",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.5.sp,
                                        color = colors.accent,
                                        modifier = Modifier.clickable { baseUrl = activeProvider.defaultBaseUrl }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = { apiKeyInput = it },
                            singleLine = true,
                            label = {
                                Text(if (currentConfig.hasApiKey) "Replace API key (saved)" else "API key")
                            },
                            placeholder = { Text(activeProvider.keyHint, color = colors.inkDim) },
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Toggle API key visibility",
                                        tint = colors.inkMuted
                                    )
                                }
                            },
                            colors = fieldColors,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = model,
                            onValueChange = { model = it },
                            singleLine = true,
                            label = { Text("Model ID") },
                            colors = fieldColors,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        val allCandidates = remember(fetchedModels, activeProvider) {
                            (fetchedModels + activeProvider.suggestedModels).distinct()
                        }
                        if (fetchedModels.size > 8) {
                            OutlinedTextField(
                                value = modelFilter,
                                onValueChange = {
                                    modelFilter = it
                                    showAllModels = false
                                },
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        text = "Filter ${allCandidates.size} models…",
                                        color = colors.inkDim,
                                        fontSize = 12.5.sp
                                    )
                                },
                                trailingIcon = {
                                    if (modelFilter.isNotEmpty()) {
                                        IconButton(onClick = { modelFilter = "" }) {
                                            Icon(Icons.Outlined.Close, "Clear model filter", tint = colors.inkMuted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                },
                                colors = fieldColors,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        val matchingCandidates = remember(allCandidates, modelFilter) {
                            val q = modelFilter.trim().lowercase()
                            if (q.isEmpty()) allCandidates else allCandidates.filter { it.lowercase().contains(q) }
                        }
                        val visibleChips = if (showAllModels) matchingCandidates else matchingCandidates.take(12)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (candidate in visibleChips) {
                                StudioChip(
                                    label = candidate,
                                    selected = model.trim() == candidate,
                                    useAccent = true,
                                    onClick = { model = candidate }
                                )
                            }
                            if (matchingCandidates.size > 12) {
                                StudioChip(
                                    label = if (showAllModels) "Show fewer" else "+${matchingCandidates.size - 12} more",
                                    selected = false,
                                    onClick = { showAllModels = !showAllModels }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    settingsRepo.updateProvider(
                                        provider = activeProvider,
                                        baseUrl = baseUrl,
                                        model = model,
                                        newApiKey = apiKeyInput.takeIf { it.isNotBlank() }
                                    )
                                    apiKeyInput = ""
                                    providerStatus = "Saved ${activeProvider.label} settings."
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save provider", fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                enabled = !fetchingModels,
                                onClick = {
                                    val keyToUse = apiKeyInput.trim().ifEmpty { settingsRepo.getApiKey(activeProvider) }
                                    val tempCfg = ProviderConfig(
                                        provider = activeProvider,
                                        baseUrl = baseUrl.trim().ifEmpty { activeProvider.defaultBaseUrl },
                                        model = model.trim().ifEmpty { activeProvider.defaultModel },
                                        hasApiKey = keyToUse.isNotEmpty()
                                    )
                                    fetchingModels = true
                                    providerStatus = null
                                    scope.launch {
                                        val res = container.aiStudioClient.fetchModels(tempCfg, keyToUse)
                                        fetchingModels = false
                                        res.fold(
                                            onSuccess = { ids ->
                                                fetchedModels = ids
                                                providerStatus = "Connected — fetched ${ids.size} models."
                                            },
                                            onFailure = { err ->
                                                providerStatus = err.message ?: "Connection failed."
                                            }
                                        )
                                    }
                                },
                                border = BorderStroke(1.dp, colors.borderStrong),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                if (fetchingModels) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, color = colors.accent, modifier = Modifier.size(14.dp))
                                } else {
                                    Icon(Icons.Outlined.Refresh, null, tint = colors.inkMuted, modifier = Modifier.size(15.dp))
                                }
                                Spacer(Modifier.width(5.dp))
                                Text("Fetch models", color = colors.ink, fontSize = 12.5.sp)
                            }
                        }

                        if (currentConfig.hasApiKey) {
                            Text(
                                text = "Remove stored ${activeProvider.label} key",
                                fontFamily = DmSansFamily,
                                fontSize = 12.sp,
                                color = colors.inkDim,
                                modifier = Modifier.clickable {
                                    settingsRepo.clearApiKey(activeProvider)
                                    providerStatus = "Cleared ${activeProvider.label} key."
                                }
                            )
                        }
                        providerStatus?.let { statusMsg ->
                            Text(statusMsg, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = colors.accent)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Temperature", fontFamily = DmSansFamily, fontSize = 14.sp, color = colors.ink)
                            SmallMonoBadge(text = String.format(Locale.US, "%.2f", settings.temperature))
                        }
                        Slider(
                            value = settings.temperature,
                            onValueChange = { v -> settingsRepo.update { it.copy(temperature = v) } },
                            valueRange = 0f..1.2f,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent,
                                inactiveTrackColor = colors.borderStrong
                            )
                        )
                        if (!AiStudioClient.supportsTemperature(activeProvider, model)) {
                            Text(
                                text = "Omitted automatically for ${model.trim()} reasoning requests.",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.5.sp,
                                color = colors.inkDim
                            )
                        }
                        ToggleSettingRow(
                            title = "Send full song context",
                            subtitle = "Off sends only the active stanza to save tokens and keep replies focused.",
                            checked = settings.sendFullSongContext,
                            onCheckedChange = { v -> settingsRepo.update { it.copy(sendFullSongContext = v) } }
                        )
                    }

                    HairlineDivider()

                    // 2. Writing Voice & Cliché Guardrail
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        MonoSectionHeading(text = "Voice & cliché guardrail")
                        OutlinedTextField(
                            value = settings.artistVoice,
                            onValueChange = { v -> settingsRepo.update { it.copy(artistVoice = v) } },
                            label = { Text("Artist voice instruction") },
                            colors = fieldColors,
                            shape = RoundedCornerShape(8.dp),
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ToggleSettingRow(
                            title = "Block & flag banned clichés",
                            subtitle = "Injected into prompts and audited locally on every AI suggestion card.",
                            checked = settings.enforceClicheFilter,
                            onCheckedChange = { v -> settingsRepo.update { it.copy(enforceClicheFilter = v) } }
                        )
                        if (settings.enforceClicheFilter) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newCliche,
                                    onValueChange = { newCliche = it },
                                    singleLine = true,
                                    placeholder = { Text("Add banned word or phrase…", color = colors.inkDim, fontSize = 13.sp) },
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        val clean = newCliche.trim().lowercase()
                                        if (clean.isNotEmpty() && clean !in settings.bannedCliches) {
                                            settingsRepo.update { it.copy(bannedCliches = it.bannedCliches + clean) }
                                            newCliche = ""
                                        }
                                    },
                                    border = BorderStroke(1.dp, colors.borderStrong),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Add", color = colors.ink)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (word in settings.bannedCliches) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.surfaceRaised)
                                            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                                            .clickable {
                                                settingsRepo.update { it.copy(bannedCliches = it.bannedCliches - word) }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(word, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = colors.inkMuted)
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.Outlined.Close, "Remove $word", tint = colors.inkDim, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                            TextButton(onClick = {
                                settingsRepo.update { it.copy(bannedCliches = AppSettings.DEFAULT_BANNED_CLICHES) }
                            }) {
                                Text("Reset default list", color = colors.inkDim, fontSize = 12.sp)
                            }
                        }
                    }

                    HairlineDivider()

                    // 3. Editor & Appearance
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        MonoSectionHeading(text = "Sheet & appearance")
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            for (mode in ThemeMode.entries) {
                                StudioChip(
                                    label = mode.label,
                                    selected = settings.themeMode == mode,
                                    onClick = { settingsRepo.update { it.copy(themeMode = mode) } }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Type", fontSize = 13.sp, color = colors.inkMuted, modifier = Modifier.width(44.dp))
                            for (font in EditorFont.entries) {
                                StudioChip(
                                    label = font.label,
                                    selected = settings.editorFont == font,
                                    useAccent = true,
                                    onClick = { settingsRepo.update { it.copy(editorFont = font) } }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Lead", fontSize = 13.sp, color = colors.inkMuted, modifier = Modifier.width(44.dp))
                            for (lead in LineSpacingMode.entries) {
                                StudioChip(
                                    label = lead.label,
                                    selected = settings.lineSpacing == lead,
                                    useAccent = true,
                                    onClick = { settingsRepo.update { it.copy(lineSpacing = lead) } }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Lyric size", fontSize = 14.sp, color = colors.ink)
                            SmallMonoBadge(text = "${settings.fontSizeSp} sp")
                        }
                        Slider(
                            value = settings.fontSizeSp.toFloat(),
                            onValueChange = { v -> settingsRepo.update { it.copy(fontSizeSp = v.roundToInt().coerceIn(14, 22)) } },
                            valueRange = 14f..22f,
                            steps = 7,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent,
                                inactiveTrackColor = colors.borderStrong
                            )
                        )
                        MonoSectionHeading(text = "Rhyme sensitivity")
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            for (sens in RhymeSensitivity.entries) {
                                StudioChip(
                                    label = sens.label,
                                    selected = settings.rhymeSensitivity == sens,
                                    onClick = { settingsRepo.update { it.copy(rhymeSensitivity = sens) } }
                                )
                            }
                        }
                        Text(settings.rhymeSensitivity.description, fontSize = 12.sp, color = colors.inkDim)

                        ToggleSettingRow(
                            title = "Syllable margin counts",
                            subtitle = "Show exact phonetic syllables aligned with each bar.",
                            checked = settings.showSyllables,
                            onCheckedChange = { v -> settingsRepo.update { it.copy(showSyllables = v) } }
                        )
                        ToggleSettingRow(
                            title = "End-rhyme scheme letters",
                            subtitle = "Label matching line endings A, B, C per section.",
                            checked = settings.showSchemeLetters,
                            onCheckedChange = { v -> settingsRepo.update { it.copy(showSchemeLetters = v) } }
                        )
                        ToggleSettingRow(
                            title = "Dim / beat-tick markers",
                            subtitle = "Style forward slashes as quiet cadence guides.",
                            checked = settings.showBeatTicks,
                            onCheckedChange = { v -> settingsRepo.update { it.copy(showBeatTicks = v) } }
                        )
                    }

                    HairlineDivider()

                    // 4. Custom slang & phonetic dictionary
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        MonoSectionHeading(text = "Custom pronunciations (${customProns.size})")
                        Text(
                            text = "Teach slang, names, or dialect once so rhyme washes and syllable counts match your delivery.",
                            fontSize = 12.5.sp,
                            color = colors.inkMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newSlangWord,
                                onValueChange = { newSlangWord = it },
                                singleLine = true,
                                placeholder = { Text("Word", color = colors.inkDim, fontSize = 13.sp) },
                                colors = fieldColors,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(0.9f)
                            )
                            OutlinedTextField(
                                value = newSlangRef,
                                onValueChange = { newSlangRef = it },
                                singleLine = true,
                                placeholder = { Text("Sounds like…", color = colors.inkDim, fontSize = 13.sp) },
                                colors = fieldColors,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val word = PhonemeUtils.normalizeToken(newSlangWord)
                                val phones = container.phoneticEngine.resolveOverrideInput(newSlangRef)
                                if (word.isNotEmpty() && phones != null) {
                                    scope.launch {
                                        songRepo.saveCustomPronunciation(CustomPronunciation(word, newSlangRef.trim(), phones))
                                        snackbar.showSnackbar("Saved \"$word\" → $phones")
                                    }
                                    newSlangWord = ""
                                    newSlangRef = ""
                                } else {
                                    scope.launch { snackbar.showSnackbar("Enter both a word and a reference or ARPAbet phones.") }
                                }
                            },
                            border = BorderStroke(1.dp, colors.borderStrong),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Save pronunciation", color = colors.ink, fontSize = 12.5.sp)
                        }
                        for (entry in customProns) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.word, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.ink)
                                    Text(
                                        "≈ ${entry.reference}  (${entry.phonemes})",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.5.sp,
                                        color = colors.inkDim
                                    )
                                }
                                IconButton(onClick = { scope.launch { songRepo.deleteCustomPronunciation(entry.word) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, "Delete override", tint = colors.inkDim, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    HairlineDivider()

                    // 5. Data & open portability
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        MonoSectionHeading(text = "Backup & portability")
                        Text(
                            text = "No cloud lock-in or accounts. Back up your entire vault as JSON or import plain Markdown / text files anytime. API keys are never included in exports.",
                            fontSize = 12.5.sp,
                            color = colors.inkMuted
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onExportVault,
                                border = BorderStroke(1.dp, colors.borderStrong),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Export vault (.json)", color = colors.ink, fontSize = 12.5.sp)
                            }
                            OutlinedButton(
                                onClick = onImportVault,
                                border = BorderStroke(1.dp, colors.borderStrong),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Import vault (.json)", color = colors.ink, fontSize = 12.5.sp)
                            }
                            OutlinedButton(
                                onClick = onImportMarkdown,
                                border = BorderStroke(1.dp, colors.borderStrong),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Import .md / .txt", color = colors.ink, fontSize = 12.5.sp)
                            }
                        }
                    }

                    HairlineDivider()
                    Text(
                        text = "Barbook v${BuildConfig.VERSION_NAME} · Phonetic index derived from CMU Pronouncing Dictionary (BSD-2-Clause). Zero telemetry.",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.5.sp,
                        lineHeight = 16.sp,
                        color = colors.inkDim,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }
            }
        }

        if (showProviderPicker) {
            AiProviderPickerSheet(
                activeProvider = activeProvider,
                providerConfigs = providerConfigs,
                onSelect = { provider ->
                    settingsRepo.update { it.copy(activeProvider = provider) }
                },
                onDismiss = { showProviderPicker = false }
            )
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = BarbookTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontFamily = DmSansFamily, fontSize = 14.sp, color = colors.ink)
            Text(subtitle, fontFamily = DmSansFamily, fontSize = 12.sp, lineHeight = 16.sp, color = colors.inkDim)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.accentInk,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.inkMuted,
                uncheckedTrackColor = colors.surfaceRaised,
                uncheckedBorderColor = colors.borderStrong
            )
        )
    }
}
