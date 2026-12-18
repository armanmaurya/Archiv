package com.armanmaurya.archiv.feature.viewer.archive

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.armanmaurya.archiv.core.format.DocumentFormat
import com.armanmaurya.archiv.feature.viewer.components.TopBar
import com.armanmaurya.archiv.feature.viewer.core.ViewerActions
import com.armanmaurya.archiv.feature.viewer.core.ViewerHostScreen
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import kotlin.math.ln
import kotlin.math.pow

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ArchiveViewerScreen(
    uri: Uri,
    title: String,
    mimeType: String,
    isExternal: Boolean,
    onBackClick: () -> Unit,
    viewModel: ArchiveViewerViewModel = koinViewModel()
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(uri, title, isExternal) {
        viewModel.load(uri = uri, title = title, isExternal = isExternal)
    }

    LaunchedEffect(viewModel.infoMessage) {
        val msg = viewModel.infoMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeInfoMessage()
    }

    LaunchedEffect(viewModel.isSearchActive) {
        if (viewModel.isSearchActive) {
            delay(100)
            focusRequester.requestFocus()
        }
    }

    BackHandler(enabled = viewModel.previewTarget != null || viewModel.currentPath.isNotEmpty()) {
        if (!viewModel.navigateUp()) {
            onBackClick()
        }
    }

    val activePreview = viewModel.previewTarget
    if (activePreview != null) {
        val previewOwner = remember(activePreview.uri) {
            object : ViewModelStoreOwner {
                override val viewModelStore: ViewModelStore = ViewModelStore()
            }
        }
        DisposableEffect(previewOwner) {
            onDispose { previewOwner.viewModelStore.clear() }
        }
        CompositionLocalProvider(LocalViewModelStoreOwner provides previewOwner) {
            ViewerHostScreen(
                uri = activePreview.uri,
                title = activePreview.title,
                isExternal = false,
                onBackClick = { viewModel.closePreview() }
            )
        }
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopBar(
                title = title,
                onBackClick = {
                    if (!viewModel.navigateUp()) {
                        onBackClick()
                    }
                },
                actions = {
                    if (viewModel.isExternalDocument && !viewModel.isAlreadySaved) {
                        if (viewModel.isSaving) {
                            LoadingIndicator(
                                modifier = Modifier
                                    .size(24.dp)
                                    .padding(4.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            IconButton(
                                onClick = {
                                    viewModel.saveExternalDocument(uri) {
                                        Toast.makeText(context, "Saved to Archiv", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shapes = IconButtonDefaults.shapes()
                            ) {
                                Icon(Icons.Default.Save, contentDescription = "Save to Archiv", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    FilledTonalIconToggleButton(
                        checked = viewModel.isSearchActive,
                        onCheckedChange = { active ->
                            if (active) viewModel.openSearch() else viewModel.closeSearch()
                        },
                        shapes = IconButtonDefaults.toggleableShapes()
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Search archive")
                    }
                    IconButton(
                        onClick = { ViewerActions.shareDocument(context, uri, mimeType, "Share archive") },
                        shapes = IconButtonDefaults.shapes()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                viewModel.isLoading -> {
                    LoadingIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                viewModel.isError -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = viewModel.errorMessage ?: "Unable to inspect archive.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        ArchiveHeaderBar(
                            kind = viewModel.containerKind,
                            totalFiles = viewModel.totalFilesCount,
                            totalBytes = viewModel.totalUncompressedBytes,
                            currentPath = viewModel.currentPath,
                            onNavigateBreadcrumb = { viewModel.navigateToBreadcrumb(it) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        if (viewModel.visibleNodes.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (viewModel.searchQuery.isNotBlank()) {
                                        "No matching entries"
                                    } else {
                                        "This folder is empty"
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = if (viewModel.isSearchActive) 88.dp else 24.dp)
                            ) {
                                items(
                                    items = viewModel.visibleNodes,
                                    key = { it.fullPath }
                                ) { node ->
                                    ArchiveEntryRow(
                                        node = node,
                                        showFullPath = viewModel.searchQuery.isNotBlank(),
                                        onClick = {
                                            if (node.isDirectory) {
                                                viewModel.navigateInto(node.fullPath)
                                            } else {
                                                viewModel.previewEntry(node)
                                            }
                                        },
                                        onImport = { viewModel.importEntryToArchiv(node) },
                                        onShare = {
                                            viewModel.extractForShare(node) { extractedUri, extractedMime ->
                                                ViewerActions.shareDocument(context, extractedUri, extractedMime, "Share ${node.name}")
                                            }
                                        }
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }
            }

            if (viewModel.isExtracting) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator()
                    }
                }
            }

            AnimatedVisibility(
                visible = viewModel.isSearchActive,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextField(
                            value = viewModel.searchQuery,
                            onValueChange = { viewModel.onSearchQueryChanged(it) },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester),
                            placeholder = { Text("Search archive entries...") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
                        )
                        IconButton(onClick = { viewModel.closeSearch() }) {
                            Icon(Icons.Default.Close, contentDescription = "Close search", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    if (viewModel.isPasswordPromptVisible) {
        val passwordState = rememberTextFieldState()
        AlertDialog(
            onDismissRequest = { viewModel.dismissPasswordPrompt() },
            title = { Text("Encrypted Archive") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter the password to inspect this ${viewModel.containerKind?.label ?: "archive"}.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedSecureTextField(
                        state = passwordState,
                        label = { Text("Password") },
                        isError = viewModel.wrongPasswordError,
                        supportingText = if (viewModel.wrongPasswordError) {
                            { Text("Incorrect password. Please try again.") }
                        } else null
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.submitPassword(passwordState.text.toString()) },
                    enabled = passwordState.text.isNotEmpty(),
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text("Unlock")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissPasswordPrompt() },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ArchiveHeaderBar(
    kind: ArchiveContainerKind?,
    totalFiles: Int,
    totalBytes: Long,
    currentPath: String,
    onNavigateBreadcrumb: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (kind != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = kind.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = "$totalFiles files • ${formatArchiveSize(totalBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val segments = remember(currentPath) {
            if (currentPath.isEmpty()) emptyList() else currentPath.split('/')
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = currentPath.isEmpty(),
                onClick = { onNavigateBreadcrumb("") },
                label = { Text("Root") }
            )
            var accumulated = ""
            segments.forEachIndexed { idx, segment ->
                accumulated = if (accumulated.isEmpty()) segment else "$accumulated/$segment"
                val target = accumulated
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                FilterChip(
                    selected = idx == segments.lastIndex,
                    onClick = { onNavigateBreadcrumb(target) },
                    label = { Text(segment) }
                )
            }
        }
    }
}

@Composable
private fun ArchiveEntryRow(
    node: ArchiveBrowserNode,
    showFullPath: Boolean,
    onClick: () -> Unit,
    onImport: () -> Unit,
    onShare: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val icon = if (node.isDirectory) {
        Icons.Default.Folder
    } else {
        when (DocumentFormat.fromExtension(node.name.substringAfterLast('.', ""))) {
            DocumentFormat.PDF -> Icons.Outlined.PictureAsPdf
            DocumentFormat.IMAGE -> Icons.Outlined.Image
            DocumentFormat.TEXT -> Icons.Outlined.Description
            DocumentFormat.AUDIO -> Icons.Outlined.AudioFile
            DocumentFormat.ARCHIVE -> Icons.Outlined.FolderZip
            DocumentFormat.OTHER -> Icons.AutoMirrored.Outlined.InsertDriveFile
        }
    }

    ListItem(
        onClick = onClick,
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (node.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        supportingContent = {
            val subtitle = when {
                node.isDirectory -> "Folder"
                showFullPath -> "${node.fullPath} • ${formatArchiveSize(node.sizeBytes)}"
                else -> formatArchiveSize(node.sizeBytes)
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailingContent = if (!node.isDirectory) {
            {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        shapes = IconButtonDefaults.shapes()
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Entry actions")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                            text = { Text("Import to Archiv") },
                            onClick = {
                                menuExpanded = false
                                onImport()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            text = { Text("Share") },
                            onClick = {
                                menuExpanded = false
                                onShare()
                            }
                        )
                    }
                }
            }
        } else null
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = node.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (node.isEncrypted) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Encrypted",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

private fun formatArchiveSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroup = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroup.toDouble())
    return String.format("%.1f %s", value, units[digitGroup])
}
