package com.barbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barbook.app.model.AiProvider
import com.barbook.app.model.AiProviderTier
import com.barbook.app.model.ProviderConfig
import com.barbook.app.ui.theme.BarbookTheme
import com.barbook.app.ui.theme.DmSansFamily
import com.barbook.app.ui.theme.JetBrainsMonoFamily
import com.barbook.app.ui.theme.SourceSerifFamily

private sealed interface ProviderFilter {
    data object All : ProviderFilter
    data object Saved : ProviderFilter
    data class Tier(val tier: AiProviderTier) : ProviderFilter
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiProviderPickerSheet(
    activeProvider: AiProvider,
    providerConfigs: Map<AiProvider, ProviderConfig>,
    onSelect: (AiProvider) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = BarbookTheme.colors
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<ProviderFilter>(ProviderFilter.All) }

    val savedCount = remember(providerConfigs) {
        AiProvider.entries.count { providerConfigs[it]?.hasApiKey == true }
    }

    val filtered = remember(query, filter, providerConfigs) {
        AiProvider.entries.filter { provider ->
            val matchesFilter = when (val f = filter) {
                ProviderFilter.All -> true
                ProviderFilter.Saved -> providerConfigs[provider]?.hasApiKey == true
                is ProviderFilter.Tier -> provider.tier == f.tier
            }
            matchesFilter && provider.matchesQuery(query)
        }
    }

    val grouped = remember(filtered) {
        AiProviderTier.entries.mapNotNull { tier ->
            val items = filtered.filter { it.tier == tier }
            if (items.isEmpty()) null else tier to items
        }
    }

    val searchColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.borderStrong,
        focusedContainerColor = colors.surfaceRaised,
        unfocusedContainerColor = colors.surfaceRaised,
        focusedTextColor = colors.ink,
        unfocusedTextColor = colors.ink,
        cursorColor = colors.accent
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI providers",
                            fontFamily = SourceSerifFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 21.sp,
                            color = colors.ink
                        )
                        Text(
                            text = "${AiProvider.entries.size} presets · $savedCount with saved keys",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.5.sp,
                            color = colors.inkDim
                        )
                    }
                    SmallMonoBadge(text = "${filtered.size} shown")
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "Search provider, host, or model…",
                            fontFamily = DmSansFamily,
                            fontSize = 13.sp,
                            color = colors.inkDim
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = colors.inkDim,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    colors = searchColors,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioChip(
                        label = "All",
                        selected = filter == ProviderFilter.All,
                        onClick = { filter = ProviderFilter.All }
                    )
                    if (savedCount > 0) {
                        StudioChip(
                            label = "Saved ($savedCount)",
                            selected = filter == ProviderFilter.Saved,
                            dotColor = colors.positive,
                            onClick = { filter = ProviderFilter.Saved }
                        )
                    }
                    for (tier in AiProviderTier.entries) {
                        StudioChip(
                            label = tier.label,
                            selected = filter == ProviderFilter.Tier(tier),
                            onClick = { filter = ProviderFilter.Tier(tier) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HairlineDivider()

            if (grouped.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "No matching presets.",
                        fontFamily = SourceSerifFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        color = colors.ink
                    )
                    Text(
                        text = "Use the Custom preset for any other OpenAI-compatible server.",
                        fontFamily = DmSansFamily,
                        fontSize = 12.5.sp,
                        color = colors.inkMuted
                    )
                    TextButton(
                        onClick = {
                            onSelect(AiProvider.CUSTOM)
                            onDismiss()
                        }
                    ) {
                        Text("Use Custom endpoint", color = colors.accent, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    for ((tier, providers) in grouped) {
                        item(key = "hdr_${tier.name}") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.canvas.copy(alpha = 0.55f))
                                    .padding(horizontal = 20.dp, vertical = 7.dp)
                            ) {
                                MonoSectionHeading(text = "${tier.label} · ${providers.size}")
                            }
                            HairlineDivider()
                        }
                        itemsIndexed(
                            items = providers,
                            key = { _, p -> p.name }
                        ) { index, provider ->
                            val config = providerConfigs[provider]
                            val isSelected = provider == activeProvider
                            val hasKey = config?.hasApiKey == true
                            val shownHost = config?.baseUrl
                                ?.substringAfter("://", config.baseUrl)
                                ?.substringBefore('/')
                                ?: provider.displayHost

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isSelected) colors.accentWash else Color.Transparent)
                                    .clickable {
                                        onSelect(provider)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 20.dp, vertical = 11.dp),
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
                                        if (hasKey) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.positive)
                                            )
                                        }
                                        Text(
                                            text = provider.label,
                                            fontFamily = DmSansFamily,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            fontSize = 14.5.sp,
                                            color = if (isSelected) colors.accent else colors.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = provider.tagline,
                                        fontFamily = DmSansFamily,
                                        fontSize = 12.sp,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = shownHost,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.5.sp,
                                        color = colors.inkDim,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    when {
                                        hasKey -> SmallMonoBadge(
                                            text = "saved",
                                            bgColor = colors.positiveWash,
                                            textColor = colors.positive
                                        )
                                        !provider.requiresApiKey -> SmallMonoBadge(
                                            text = if (provider == AiProvider.CUSTOM) "custom" else "local"
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Selected",
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            if (index < providers.lastIndex) {
                                HairlineDivider(modifier = Modifier.padding(start = 20.dp))
                            } else {
                                HairlineDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}
