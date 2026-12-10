package com.barbook.app.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barbook.app.data.SongRepository
import com.barbook.app.model.Folder
import com.barbook.app.model.Song
import com.barbook.app.model.SongStatus
import com.barbook.app.ui.components.HairlineDivider
import com.barbook.app.ui.components.MonoSectionHeading
import com.barbook.app.ui.components.SmallMonoBadge
import com.barbook.app.ui.components.StudioChip
import com.barbook.app.ui.components.formatRelativeTime
import com.barbook.app.ui.theme.BarbookTheme
import com.barbook.app.ui.theme.DmSansFamily
import com.barbook.app.ui.theme.JetBrainsMonoFamily
import com.barbook.app.ui.theme.SourceSerifFamily
import kotlinx.coroutines.launch

private sealed interface LibraryFilter {
    data object All : LibraryFilter
    data object Pinned : LibraryFilter
    data class Status(val status: SongStatus) : LibraryFilter
    data class FolderFilter(val folderId: String) : LibraryFilter
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    repository: SongRepository,
    snackbarHostState: SnackbarHostState,
    onOpenSong: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onImportFile: () -> Unit,
    onShareMarkdown: (String) -> Unit,
    onSharePlainText: (String) -> Unit
) {
    val colors = BarbookTheme.colors
    val scope = rememberCoroutineScope()
    val songs by repository.songs.collectAsState()
    val folders by repository.folders.collectAsState()
    val folderNames = remember(folders) { folders.associate { it.id to it.name } }

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<LibraryFilter>(LibraryFilter.All) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var folderToDelete by remember { mutableStateOf<Folder?>(null) }
    var songToDelete by remember { mutableStateOf<Song?>(null) }
    var songToMove by remember { mutableStateOf<Song?>(null) }

    val visibleSongs = remember(songs, filter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        songs.filter { song ->
            val matchesFilter = when (val f = filter) {
                LibraryFilter.All -> true
                LibraryFilter.Pinned -> song.pinned
                is LibraryFilter.Status -> song.status == f.status
                is LibraryFilter.FolderFilter -> song.folderId == f.folderId
            }
            val matchesQuery = q.isEmpty() ||
                song.title.lowercase().contains(q) ||
                song.body.lowercase().contains(q) ||
                song.artist.lowercase().contains(q) ||
                song.tags.any { it.lowercase().contains(q) }
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        containerColor = colors.canvas,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            Surface(
                modifier = Modifier
                    .navigationBarsPadding()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        scope.launch {
                            val folderId = (filter as? LibraryFilter.FolderFilter)?.folderId
                            val status = (filter as? LibraryFilter.Status)?.status ?: SongStatus.DRAFT
                            val created = repository.createSong(folderId = folderId, status = status)
                            onOpenSong(created.id)
                        }
                    },
                color = colors.accent,
                contentColor = colors.accentInk,
                shape = RoundedCornerShape(10.dp),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "New sheet",
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .statusBarsPadding()
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Barbook",
                            fontFamily = SourceSerifFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 29.sp,
                            lineHeight = 32.sp,
                            letterSpacing = (-0.5).sp,
                            color = colors.ink
                        )
                        Text(
                            text = "${songs.size} ${if (songs.size == 1) "sheet" else "sheets"} · offline ledger",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = colors.inkDim
                        )
                    }
                    IconButton(onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                    }) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = "Search sheets",
                            tint = if (searchOpen) colors.accent else colors.inkMuted
                        )
                    }
                    IconButton(onClick = onImportFile) {
                        Icon(
                            imageVector = Icons.Outlined.FileOpen,
                            contentDescription = "Import Markdown or text file",
                            tint = colors.inkMuted
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Studio settings and AI keys",
                            tint = colors.inkMuted
                        )
                    }
                }

                // Expandable inline search field
                AnimatedVisibility(visible = searchOpen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceRaised)
                            .border(1.dp, colors.borderStrong, RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = colors.inkDim,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            cursorBrush = SolidColor(colors.accent),
                            textStyle = TextStyle(
                                fontFamily = DmSansFamily,
                                fontSize = 14.sp,
                                color = colors.ink
                            ),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search titles, lines, tags…",
                                        fontFamily = DmSansFamily,
                                        fontSize = 14.sp,
                                        color = colors.inkDim
                                    )
                                }
                                inner()
                            }
                        )
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear search",
                                tint = colors.inkMuted,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { searchQuery = "" }
                            )
                        }
                    }
                }

                // Filter rail: All, Pinned, statuses, folders
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioChip(
                        label = "All",
                        selected = filter == LibraryFilter.All,
                        onClick = { filter = LibraryFilter.All }
                    )
                    if (songs.any { it.pinned }) {
                        StudioChip(
                            label = "Pinned",
                            selected = filter == LibraryFilter.Pinned,
                            onClick = { filter = LibraryFilter.Pinned }
                        )
                    }
                    for (status in SongStatus.entries) {
                        StudioChip(
                            label = status.label,
                            selected = filter == LibraryFilter.Status(status),
                            onClick = {
                                filter = if (filter == LibraryFilter.Status(status)) {
                                    LibraryFilter.All
                                } else {
                                    LibraryFilter.Status(status)
                                }
                            }
                        )
                    }
                    for (folder in folders) {
                        val selected = filter == LibraryFilter.FolderFilter(folder.id)
                        val shape = RoundedCornerShape(6.dp)
                        Box(
                            modifier = Modifier
                                .clip(shape)
                                .background(if (selected) colors.accentWash else colors.surfaceRaised.copy(alpha = 0.6f))
                                .border(
                                    1.dp,
                                    if (selected) colors.accent.copy(alpha = 0.65f) else colors.border,
                                    shape
                                )
                                .combinedClickable(
                                    onClick = {
                                        filter = if (selected) LibraryFilter.All else LibraryFilter.FolderFilter(folder.id)
                                    },
                                    onLongClick = { folderToDelete = folder }
                                )
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "/ ${folder.name}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) colors.accent else colors.inkMuted
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showNewFolderDialog = true },
                        color = colors.canvas,
                        border = BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CreateNewFolder,
                                contentDescription = "New folder",
                                tint = colors.inkDim,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                HairlineDivider()

                if (visibleSongs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (songs.isEmpty()) "Quiet page." else "No matching sheets.",
                                fontFamily = SourceSerifFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 22.sp,
                                color = colors.ink
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (songs.isEmpty()) {
                                    "Start a sheet or import a Markdown lyric file to keep everything offline."
                                } else {
                                    "Clear the active filter or search term to view the full ledger."
                                },
                                fontFamily = DmSansFamily,
                                fontSize = 14.sp,
                                color = colors.inkMuted
                            )
                            if (songs.isNotEmpty()) {
                                Spacer(Modifier.height(14.dp))
                                StudioChip(
                                    label = "Reset filters",
                                    selected = true,
                                    onClick = {
                                        filter = LibraryFilter.All
                                        searchQuery = ""
                                    }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(visibleSongs, key = { it.id }) { song ->
                            SongLedgerRow(
                                song = song,
                                folderName = song.folderId?.let { folderNames[it] },
                                onClick = { onOpenSong(song.id) },
                                onTogglePin = { scope.launch { repository.togglePin(song.id) } },
                                onChangeStatus = { next -> scope.launch { repository.updateSongStatus(song.id, next) } },
                                onMoveFolder = { songToMove = song },
                                onDuplicate = {
                                    scope.launch {
                                        repository.duplicateSong(song.id)
                                        snackbarHostState.showSnackbar("Duplicated sheet.")
                                    }
                                },
                                onShareMarkdown = { onShareMarkdown(song.id) },
                                onSharePlainText = { onSharePlainText(song.id) },
                                onDelete = { songToDelete = song }
                            )
                            HairlineDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = colors.surface,
            title = {
                Text(
                    "New folder",
                    fontFamily = SourceSerifFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink
                )
            },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text("EP drafts, hooks, collabs…", color = colors.inkDim) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.borderStrong,
                        focusedTextColor = colors.ink,
                        unfocusedTextColor = colors.ink
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        scope.launch { repository.createFolder(trimmed) }
                        showNewFolderDialog = false
                    }
                }) {
                    Text("Create", color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text("Cancel", color = colors.inkMuted)
                }
            }
        )
    }

    folderToDelete?.let { folder ->
        AlertDialog(
            onDismissRequest = { folderToDelete = null },
            containerColor = colors.surface,
            title = { Text("Remove folder?", color = colors.ink, fontFamily = SourceSerifFamily) },
            text = {
                Text(
                    "Sheets inside \"${folder.name}\" stay in your ledger and are simply unfiled.",
                    color = colors.inkMuted,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (filter == LibraryFilter.FolderFilter(folder.id)) filter = LibraryFilter.All
                    scope.launch { repository.deleteFolder(folder.id) }
                    folderToDelete = null
                }) {
                    Text("Remove", color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { folderToDelete = null }) {
                    Text("Cancel", color = colors.inkMuted)
                }
            }
        )
    }

    songToDelete?.let { song ->
        AlertDialog(
            onDismissRequest = { songToDelete = null },
            containerColor = colors.surface,
            title = { Text("Delete sheet?", color = colors.ink, fontFamily = SourceSerifFamily) },
            text = {
                Text(
                    "\"${song.title.ifBlank { "Untitled" }}\", its alternate bars, snapshots, and scratch takes will be removed from this device.",
                    color = colors.inkMuted,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repository.deleteSong(song.id)
                        snackbarHostState.showSnackbar("Sheet deleted.")
                    }
                    songToDelete = null
                }) {
                    Text("Delete", color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { songToDelete = null }) {
                    Text("Cancel", color = colors.inkMuted)
                }
            }
        )
    }

    songToMove?.let { song ->
        AlertDialog(
            onDismissRequest = { songToMove = null },
            containerColor = colors.surface,
            title = { Text("Move to folder", color = colors.ink, fontFamily = SourceSerifFamily) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                scope.launch { repository.moveSongToFolder(song.id, null) }
                                songToMove = null
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Unfiled",
                            color = if (song.folderId == null) colors.accent else colors.ink,
                            fontWeight = if (song.folderId == null) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                    if (folders.isEmpty()) {
                        Text(
                            text = "Create a folder using the folder icon on the filter bar.",
                            fontSize = 12.sp,
                            color = colors.inkDim,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    } else {
                        for (folder in folders) {
                            val active = song.folderId == folder.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        scope.launch { repository.moveSongToFolder(song.id, folder.id) }
                                        songToMove = null
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "/ ${folder.name}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 13.sp,
                                    color = if (active) colors.accent else colors.ink
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { songToMove = null }) {
                    Text("Close", color = colors.inkMuted)
                }
            }
        )
    }
}

@Composable
private fun SongLedgerRow(
    song: Song,
    folderName: String?,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onChangeStatus: (SongStatus) -> Unit,
    onMoveFolder: () -> Unit,
    onDuplicate: () -> Unit,
    onShareMarkdown: () -> Unit,
    onSharePlainText: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = BarbookTheme.colors
    var menuOpen by remember { mutableStateOf(false) }

    val meta = remember(song, folderName) {
        buildList {
            add("${song.bpm} BPM")
            if (song.musicalKey.isNotBlank()) add(song.musicalKey)
            add("${song.barCount} ${if (song.barCount == 1) "bar" else "bars"}")
            if (!folderName.isNullOrBlank()) add("/$folderName")
            add(formatRelativeTime(song.updatedAt))
        }.joinToString(" · ")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 6.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (song.pinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = colors.accent,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = song.title.ifBlank { "Untitled sheet" },
                    fontFamily = SourceSerifFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp,
                    lineHeight = 24.sp,
                    color = if (song.title.isBlank()) colors.inkMuted else colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                val isStudio = song.status == SongStatus.STUDIO
                SmallMonoBadge(
                    text = song.status.label.lowercase(),
                    bgColor = if (isStudio) colors.accentWash else colors.surfaceRaised,
                    textColor = if (isStudio) colors.accent else colors.inkMuted,
                    borderColor = if (isStudio) colors.accent.copy(alpha = 0.45f) else colors.border
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = meta,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = colors.inkDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (song.excerpt.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = song.excerpt,
                    fontFamily = DmSansFamily,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    color = colors.inkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = "Sheet options",
                    tint = colors.inkDim,
                    modifier = Modifier.size(19.dp)
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = colors.surface
            ) {
                DropdownMenuItem(
                    text = { Text(if (song.pinned) "Unpin" else "Pin to top", color = colors.ink) },
                    leadingIcon = { Icon(Icons.Outlined.PushPin, null, tint = colors.inkMuted) },
                    onClick = { menuOpen = false; onTogglePin() }
                )
                val nextStatus = SongStatus.entries[(song.status.ordinal + 1) % SongStatus.entries.size]
                DropdownMenuItem(
                    text = { Text("Mark as ${nextStatus.label}", color = colors.ink) },
                    leadingIcon = {
                        MonoSectionHeading(text = "ST")
                    },
                    onClick = { menuOpen = false; onChangeStatus(nextStatus) }
                )
                DropdownMenuItem(
                    text = { Text("Move to folder", color = colors.ink) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.DriveFileMove, null, tint = colors.inkMuted) },
                    onClick = { menuOpen = false; onMoveFolder() }
                )
                DropdownMenuItem(
                    text = { Text("Duplicate", color = colors.ink) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, tint = colors.inkMuted) },
                    onClick = { menuOpen = false; onDuplicate() }
                )
                DropdownMenuItem(
                    text = { Text("Export Markdown (.md)", color = colors.ink) },
                    leadingIcon = { Icon(Icons.Outlined.IosShare, null, tint = colors.inkMuted) },
                    onClick = { menuOpen = false; onShareMarkdown() }
                )
                DropdownMenuItem(
                    text = { Text("Export plain text (.txt)", color = colors.ink) },
                    leadingIcon = { Icon(Icons.Outlined.IosShare, null, tint = colors.inkMuted) },
                    onClick = { menuOpen = false; onSharePlainText() }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = colors.accent) },
                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = colors.accent) },
                    onClick = { menuOpen = false; onDelete() }
                )
            }
        }
    }
}
