package com.barbook.app

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.serialization.Serializable
import com.barbook.app.model.ThemeMode
import com.barbook.app.ui.booth.BoothScreen
import com.barbook.app.ui.editor.EditorScreen
import com.barbook.app.ui.library.LibraryScreen
import com.barbook.app.ui.settings.SettingsScreen
import com.barbook.app.ui.theme.BarbookTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable
internal sealed interface BarbookRoute : NavKey {
    @Serializable
    data object Library : BarbookRoute

    @Serializable
    data class Editor(val songId: String) : BarbookRoute

    @Serializable
    data class Booth(val songId: String) : BarbookRoute

    @Serializable
    data object Settings : BarbookRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as BarbookApp).container
        setContent {
            val settings by container.settingsRepository.settings.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }
            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            BarbookTheme(themeMode = settings.themeMode) {
                BarbookRoot(
                    activity = this,
                    container = container
                )
            }
        }
    }

    fun shareTextFile(filename: String, mimeType: String, content: String) {
        val dir = File(cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, filename)
        file.writeText(content, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, filename.substringBeforeLast('.'))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(sendIntent, "Export $filename"))
    }
}

@Composable
private fun BarbookRoot(
    activity: MainActivity,
    container: BarbookContainer
) {
    val backStack = rememberNavBackStack(BarbookRoute.Library)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun pop() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    val importMarkdownLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val displayName = activity.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                } ?: "imported.md"
                val raw = withContext(Dispatchers.IO) {
                    activity.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Could not read file.")
                }
                container.songRepository.importMarkdownOrText(raw, displayName)
            }.onSuccess { imported ->
                snackbarHostState.showSnackbar("Imported \"${imported.title}\".")
                backStack.add(BarbookRoute.Editor(imported.id))
            }.onFailure { err ->
                snackbarHostState.showSnackbar(err.message ?: "Import failed.")
            }
        }
    }

    val exportVaultLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val payload = container.songRepository.exportVaultJson()
                withContext(Dispatchers.IO) {
                    activity.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(payload) }
                        ?: error("Could not write backup.")
                }
            }.onSuccess {
                snackbarHostState.showSnackbar("Vault backup exported.")
            }.onFailure { err ->
                snackbarHostState.showSnackbar(err.message ?: "Backup export failed.")
            }
        }
    }

    val importVaultLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val raw = withContext(Dispatchers.IO) {
                    activity.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Could not read backup.")
                }
                container.songRepository.importVaultJson(raw)
            }.onSuccess { count ->
                snackbarHostState.showSnackbar("Imported $count ${if (count == 1) "sheet" else "sheets"} from vault.")
            }.onFailure { err ->
                snackbarHostState.showSnackbar(err.message ?: "Invalid vault JSON.")
            }
        }
    }

    fun exportSong(songId: String, markdown: Boolean) {
        scope.launch {
            val pair = if (markdown) {
                container.songRepository.exportMarkdown(songId)
            } else {
                container.songRepository.exportPlainText(songId)
            }
            if (pair != null) {
                activity.shareTextFile(
                    filename = pair.first,
                    mimeType = if (markdown) "text/markdown" else "text/plain",
                    content = pair.second
                )
            }
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = { pop() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = { route ->
            when (route) {
                BarbookRoute.Library -> NavEntry(route) {
                    LibraryScreen(
                        repository = container.songRepository,
                        snackbarHostState = snackbarHostState,
                        onOpenSong = { id -> backStack.add(BarbookRoute.Editor(id)) },
                        onOpenSettings = { backStack.add(BarbookRoute.Settings) },
                        onImportFile = { importMarkdownLauncher.launch(arrayOf("text/*", "application/octet-stream")) },
                        onShareMarkdown = { id -> exportSong(id, markdown = true) },
                        onSharePlainText = { id -> exportSong(id, markdown = false) }
                    )
                }
                is BarbookRoute.Editor -> NavEntry(route) {
                    EditorScreen(
                        songId = route.songId,
                        container = container,
                        onBack = { pop() },
                        onOpenBooth = { id -> backStack.add(BarbookRoute.Booth(id)) },
                        onOpenSettings = { backStack.add(BarbookRoute.Settings) },
                        onShareMarkdown = { id -> exportSong(id, markdown = true) },
                        onSharePlainText = { id -> exportSong(id, markdown = false) },
                        onSongDeleted = { pop() }
                    )
                }
                is BarbookRoute.Booth -> NavEntry(route) {
                    BoothScreen(
                        songId = route.songId,
                        container = container,
                        onBack = { pop() }
                    )
                }
                BarbookRoute.Settings -> NavEntry(route) {
                    SettingsScreen(
                        container = container,
                        onBack = { pop() },
                        onExportVault = {
                            val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            exportVaultLauncher.launch("barbook-vault-$stamp.json")
                        },
                        onImportVault = { importVaultLauncher.launch(arrayOf("application/json", "text/*")) },
                        onImportMarkdown = { importMarkdownLauncher.launch(arrayOf("text/*", "application/octet-stream")) }
                    )
                }
                else -> NavEntry(route) {}
            }
        }
    )
}
