package com.armanmaurya.archiv.feature.settings

import android.content.Intent
import com.armanmaurya.archiv.core.theme.AppTheme
import com.armanmaurya.archiv.core.theme.toAppTheme
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MergeType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.armanmaurya.archiv.R
import com.armanmaurya.archiv.feature.settings.components.ExpandableItem
import com.armanmaurya.archiv.feature.settings.components.Item
import com.armanmaurya.archiv.feature.settings.components.OptionItem
import com.armanmaurya.archiv.feature.settings.components.Section
import com.armanmaurya.archiv.feature.settings.components.ToggleItem

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    backupViewModel: BackupViewModel,
    onAboutClick: () -> Unit,
    onCheckForUpdates: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // UI-only state for expand/collapse
    var themeExpanded by remember { mutableStateOf(false) }
    var languageExpanded by remember { mutableStateOf(false) }
    var conflictExpanded by remember { mutableStateOf(false) }

    // File picker for export (system save dialog)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        uri?.let { backupViewModel.exportBackup(it) }
    }

    // File picker for import
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { backupViewModel.importBackup(it) }
    }

    // Folder picker for user-owned SAF storage
    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        uri?.let { treeUri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.setStorageFolderUri(treeUri.toString())
        }
    }

    // Handle export events
    val exportEvent = backupViewModel.exportEvent
    LaunchedEffect(exportEvent) {
        exportEvent?.let { event ->
            when (event) {
                is BackupExportEvent.Success ->
                    snackbarHostState.showSnackbar("Backup saved (${event.documentCount} docs).")
                is BackupExportEvent.Error ->
                    snackbarHostState.showSnackbar(event.message)
            }
            backupViewModel.consumeExportEvent()
        }
    }

    // Handle import events
    val importEvent = backupViewModel.importEvent
    LaunchedEffect(importEvent) {
        importEvent?.let { event ->
            when (event) {
                is BackupImportEvent.Success -> {
                    val msg = buildString {
                        append("Imported ${event.imported}")
                        if (event.skipped > 0) append(", skipped ${event.skipped}")
                        if (event.failed > 0) append(", failed ${event.failed}")
                        append(".")
                    }
                    snackbarHostState.showSnackbar(msg)
                }
                is BackupImportEvent.Error ->
                    snackbarHostState.showSnackbar(event.message)
            }
            backupViewModel.consumeImportEvent()
        }
    }

    if (backupViewModel.isExporting || backupViewModel.isImporting) {
        ProgressDialog(
            isExporting = backupViewModel.isExporting,
            onCancel = { backupViewModel.cancelOperation() }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0)
    ) { innerPadding ->
        val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.statusBarsPadding())
                LargeTopAppBar(
                    title = { Text(stringResource(R.string.settings_title)) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    windowInsets = WindowInsets(0)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                AppearanceSection(
                    uiState = uiState,
                    availableThemes = listOf(AppTheme.LIGHT, AppTheme.DARK, AppTheme.SYSTEM),
                    themeExpanded = themeExpanded,
                    onToggleThemeExpanded = { themeExpanded = !themeExpanded },
                    onSetDynamicTheme = viewModel::setDynamicTheme,
                    onSetTheme = { viewModel.setAppTheme(it.toPreferenceValue()) },
                    onSetPureBlack = viewModel::setPureBlack
                )
                GeneralSection(
                    uiState = uiState,
                    languages = availableLanguages,
                    languageExpanded = languageExpanded,
                    onToggleLanguageExpanded = { languageExpanded = !languageExpanded },
                    onSetLanguage = viewModel::setAppLanguage
                )
                DataBackupSection(
                    uiState = uiState,
                    isExporting = backupViewModel.isExporting,
                    isImporting = backupViewModel.isImporting,
                    conflictExpanded = conflictExpanded,
                    onToggleConflictExpanded = { conflictExpanded = !conflictExpanded },
                    onPickStorageFolder = { folderLauncher.launch(null) },
                    onExport = {
                        val suggestedName = "archiv-backup-${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())}.archiv"
                        exportLauncher.launch(suggestedName)
                    },
                    onImport = {
                        importLauncher.launch(
                            arrayOf("application/octet-stream", "application/zip", "*/*")
                        )
                    },
                    onSetConflictStrategy = viewModel::setImportConflictStrategy
                )
                AboutSection(
                    uiState = uiState,
                    onToggleAutoUpdate = { enabled -> viewModel.setDisableUpdateCheck(!enabled) },
                    onCheckForUpdates = onCheckForUpdates,
                    onAboutClick = onAboutClick
                )
                Spacer(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .height(96.dp)
                )
            }
        }

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusBarHeight + 12.dp)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to MaterialTheme.colorScheme.background.copy(alpha = 0.98f),
                                0.6f to MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                                1.0f to Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun AppearanceSection(
    uiState: SettingsUiState,
    availableThemes: List<AppTheme>,
    themeExpanded: Boolean,
    onToggleThemeExpanded: () -> Unit,
    onSetDynamicTheme: (Boolean) -> Unit,
    onSetTheme: (AppTheme) -> Unit,
    onSetPureBlack: (Boolean) -> Unit
) {
    Section(title = stringResource(R.string.settings_appearance_section)) {
        ToggleItem(
            title = stringResource(R.string.settings_dynamic_theme_title),
            subtitle = stringResource(R.string.settings_dynamic_theme_subtitle),
            isEnabled = uiState.dynamicTheme,
            onToggle = onSetDynamicTheme,
            icon = Icons.Default.AutoAwesome
        )

        ExpandableItem(
            title = stringResource(R.string.settings_theme_title),
            subtitle = uiState.appTheme.toAppTheme().toDisplayString(),
            isExpanded = themeExpanded,
            onToggle = onToggleThemeExpanded,
            icon = Icons.Default.Brightness4
        ) {
            availableThemes.forEach { theme ->
                OptionItem(
                    label = theme.toDisplayString(),
                    isSelected = uiState.appTheme.toAppTheme() == theme,
                    onClick = { onSetTheme(theme) }
                )
            }
        }

        ToggleItem(
            title = stringResource(R.string.settings_pure_black_title),
            subtitle = stringResource(R.string.settings_pure_black_subtitle),
            isEnabled = uiState.pureBlack,
            onToggle = onSetPureBlack,
            icon = Icons.Default.Contrast
        )
    }
}

@Composable
private fun AppTheme.toDisplayString(): String = when (this) {
    AppTheme.LIGHT -> stringResource(R.string.settings_theme_light)
    AppTheme.DARK -> stringResource(R.string.settings_theme_dark)
    AppTheme.SYSTEM -> stringResource(R.string.settings_theme_system)
}

@Composable
private fun GeneralSection(
    uiState: SettingsUiState,
    languages: List<Pair<String, String>>,
    languageExpanded: Boolean,
    onToggleLanguageExpanded: () -> Unit,
    onSetLanguage: (String) -> Unit
) {
    Section(title = stringResource(R.string.settings_general_section)) {
        ExpandableItem(
            title = stringResource(R.string.settings_language_title),
            subtitle = uiState.appLanguage.getLanguageDisplayName(),
            isExpanded = languageExpanded,
            onToggle = onToggleLanguageExpanded,
            icon = Icons.Default.Translate
        ) {
            languages.forEach { (code, name) ->
                OptionItem(
                    label = name,
                    isSelected = uiState.appLanguage == code,
                    onClick = { onSetLanguage(code) }
                )
            }
        }
    }
}

@Composable
private fun AboutSection(
    uiState: SettingsUiState,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onAboutClick: () -> Unit
) {
    val context = LocalContext.current

    Section(title = stringResource(R.string.settings_about_section)) {
        ToggleItem(
            title = "Automatic update check",
            subtitle = "Check GitHub releases daily for new versions",
            isEnabled = !uiState.disableUpdateCheck,
            onToggle = onToggleAutoUpdate,
            icon = Icons.Default.SystemUpdate
        )
        Item(
            title = "Check for updates",
            subtitle = "Look for a newer GitHub release now",
            onClick = onCheckForUpdates,
            icon = Icons.Default.SystemUpdate
        )
        Item(
            title = stringResource(R.string.settings_rate_review),
            onClick = {
                try {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        data =
                            Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                    // Handle error silently
                }
            },
            icon = Icons.Default.StarRate
        )
        Item(
            title = stringResource(R.string.settings_about_us),
            onClick = onAboutClick,
            icon = Icons.Default.Info
        )
    }
}

@Composable
private fun DataBackupSection(
    uiState: SettingsUiState,
    isExporting: Boolean,
    isImporting: Boolean,
    conflictExpanded: Boolean,
    onToggleConflictExpanded: () -> Unit,
    onPickStorageFolder: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onSetConflictStrategy: (String) -> Unit
) {
    val conflictOptions = listOf(
        "SKIP" to "Skip — keep the existing entry",
        "RENAME" to "Rename — add a suffix (_1, _2…)",
        "OVERWRITE" to "Overwrite — replace the existing entry"
    )
    Section(title = "Data & Backup") {
        Item(
            title = "Storage folder",
            subtitle = formatTreeUriLabel(uiState.storageFolderUri),
            onClick = onPickStorageFolder,
            icon = Icons.Default.FolderOpen
        )
        Item(
            title = if (isExporting) "Exporting…" else "Export Backup",
            subtitle = "Back up document links, tags, and history to a .archiv file",
            onClick = { if (!isExporting) onExport() },
            icon = Icons.Default.FileUpload
        )
        Item(
            title = if (isImporting) "Importing…" else "Import Backup",
            subtitle = "Restore from a .archiv file",
            onClick = { if (!isImporting) onImport() },
            icon = Icons.Default.FileDownload
        )
        ExpandableItem(
            title = "On Conflict",
            subtitle = conflictOptions.find { it.first == uiState.importConflictStrategy }?.second
                ?: "Rename — add a suffix (_1, _2…)",
            isExpanded = conflictExpanded,
            onToggle = onToggleConflictExpanded,
            icon = Icons.AutoMirrored.Filled.MergeType
        ) {
            conflictOptions.forEach { (key, label) ->
                OptionItem(
                    label = label,
                    isSelected = uiState.importConflictStrategy == key,
                    onClick = {
                        onSetConflictStrategy(key)
                        onToggleConflictExpanded()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProgressDialog(
    isExporting: Boolean,
    onCancel: () -> Unit
) {
    Dialog(
        onDismissRequest = { /* Cannot dismiss by clicking outside */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Card(
            modifier = Modifier.padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LoadingIndicator()
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = if (isExporting) "Exporting Backup…" else "Importing Backup…")
                Spacer(modifier = Modifier.height(24.dp))
                TextButton(onClick = onCancel) {
                    Text("Cancel")
                }
            }
        }
    }
}

private val availableLanguages = listOf(
    "System" to "System Default",
    "en" to "English",
    "hi" to "हिन्दी"
)

private fun formatTreeUriLabel(rawUri: String?): String {
    if (rawUri.isNullOrBlank()) return "Not selected — tap to choose where saved files go"
    val decoded = runCatching { Uri.decode(rawUri) }.getOrDefault(rawUri)
    return decoded.substringAfterLast("primary:", missingDelimiterValue = decoded.substringAfterLast(':'))
        .ifBlank { decoded }
}

private fun String.getLanguageDisplayName(): String {
    return availableLanguages.find { it.first == this }?.second ?: "System Default"
}
