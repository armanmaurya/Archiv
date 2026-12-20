package com.armanmaurya.archiv.feature.documents

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.armanmaurya.archiv.R
import com.armanmaurya.archiv.SharedIntent
import com.armanmaurya.archiv.domain.model.Document
import com.armanmaurya.archiv.domain.model.DocumentSort
import com.armanmaurya.archiv.feature.documents.components.ArchivSearchBar
import com.armanmaurya.archiv.feature.documents.components.DocumentItem
import com.armanmaurya.archiv.feature.documents.components.RenameSheet
import com.armanmaurya.archiv.feature.documents.components.TagEditorDialog
import com.armanmaurya.archiv.feature.documents.components.TagStrip

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class,
    ExperimentalLayoutApi::class
)
@Composable
fun DocumentsScreen(
    viewModel: DocumentViewModel,
    sharedIntent: SharedIntent = SharedIntent.None,
    onSharedIntentProcessed: () -> Unit = {},
    onOpenScanner: (List<Uri>) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenExternalDocument: (Uri) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val searchQuery by viewModel.searchQueryState.collectAsState()
    val isSearchExpanded by viewModel.isSearchExpandedState.collectAsState()
    val context = LocalContext.current
    val documents by viewModel.documents.collectAsState()
    val sortOption by viewModel.sortOptionState.collectAsState()
    val sortAscending by viewModel.sortAscendingState.collectAsState()
    val isGridView by viewModel.isDocumentListGridView.collectAsState()
    val hasStorageFolder by viewModel.hasStorageFolder.collectAsState()
    val availableTags by viewModel.availableTags.collectAsState()
    val selectedTags by viewModel.selectedTagsState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDeleteDocumentId by remember { mutableStateOf<String?>(null) }
    var pendingExportDocumentId by remember { mutableStateOf<String?>(null) }
    var pendingTagDocument by remember { mutableStateOf<Document?>(null) }
    var pendingRenameDocument by remember { mutableStateOf<Document?>(null) }

    val openWithExternal: (String) -> Unit = { documentId ->
        val openIntent = viewModel.createOpenIntent(documentId)
        if (openIntent != null) {
            try {
                context.startActivity(
                    Intent.createChooser(
                        openIntent,
                        "Open scan"
                    )
                )
            } catch (_: ActivityNotFoundException) {
                viewModel.onOpenAppUnavailable()
            }
        }
    }

    val exportPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val documentId = pendingExportDocumentId
        pendingExportDocumentId = null
        if (granted && documentId != null) {
            viewModel.exportDocument(documentId)
        } else if (documentId != null) {
            viewModel.onExportPermissionDenied()
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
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

    LaunchedEffect(hasStorageFolder) {
        if (hasStorageFolder == true) {
            viewModel.syncStorageFolder()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (hasStorageFolder == true) {
            viewModel.syncStorageFolder()
        }
    }

    LaunchedEffect(sharedIntent, hasStorageFolder) {
        if (hasStorageFolder != true) return@LaunchedEffect
        when (sharedIntent) {
            is SharedIntent.Documents -> {
                viewModel.importDocuments(sharedIntent.uris)
                onSharedIntentProcessed()
            }
            is SharedIntent.Images -> {
                onOpenScanner(sharedIntent.uris)
                onSharedIntentProcessed()
            }
            is SharedIntent.Viewer -> {
                onOpenExternalDocument(sharedIntent.uri)
                onSharedIntentProcessed()
            }
            SharedIntent.None -> {}
        }
    }

    LaunchedEffect(viewModel.errorMessage) {
        val message = viewModel.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeErrorMessage()
    }

    LaunchedEffect(viewModel.infoMessage) {
        val message = viewModel.infoMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeInfoMessage()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0)
    ) { innerPadding ->
        val density = LocalDensity.current
        val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        var headerHeightPx by rememberSaveable { mutableIntStateOf(0) }
        val headerTopPadding = if (headerHeightPx > 0) {
            with(density) { headerHeightPx.toDp() } + 2.dp
        } else {
            statusBarHeight + 64.dp
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                viewModel.isLoading && documents.isEmpty() -> {
                    LoadingIndicator(modifier = Modifier.align(Alignment.Center))
                }

                isGridView == null -> {
                    LoadingIndicator(modifier = Modifier.align(Alignment.Center))
                }

                documents.isEmpty() -> {
                    Text(
                        text = "No scans yet. Scan now?",
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }

                else -> {
                    val columns = if (isGridView == true) StaggeredGridCells.Adaptive(minSize = 168.dp) else StaggeredGridCells.Fixed(1)
                    LazyVerticalStaggeredGrid(
                        columns = columns,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = headerTopPadding,
                            bottom = 132.dp
                        ),
                        verticalItemSpacing = 10.dp,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(
                            key = "grid_sort_header",
                            span = StaggeredGridItemSpan.FullLine
                        ) {
                            GridSortHeader(
                                sortOption = sortOption,
                                sortAscending = sortAscending,
                                isGridView = isGridView == true,
                                onViewChange = { viewModel.setDocumentListGridView(isGridView != true) },
                                onSortChange = { viewModel.setSortOption(it) },
                                onToggleDirection = { viewModel.toggleSortDirection() }
                            )
                        }
                        items(
                            count = documents.size,
                            key = { index -> documents[index].id }
                        ) { index ->
                            val document = documents[index]
                            DocumentItem(
                                document = document,
                                actionEnabled = !viewModel.isLoading,
                                compact = isGridView == true,
                                onOpen = {
                                    viewModel.onDocumentOpened(document.id)
                                    onOpenDocument(document.id)
                                },
                                onOpenWith = {
                                    viewModel.onDocumentOpened(document.id)
                                    openWithExternal(document.id)
                                },
                                onShare = {
                                    val shareIntent = viewModel.createShareIntent(document.id)
                                    if (shareIntent != null) {
                                        context.startActivity(Intent.createChooser(shareIntent, "Share document"))
                                    }
                                },
                                onExport = {
                                    if (requiresLegacyWritePermission() && !hasLegacyWritePermission(context)) {
                                        pendingExportDocumentId = document.id
                                        exportPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                    } else {
                                        viewModel.exportDocument(document.id)
                                    }
                                },
                                onDelete = { pendingDeleteDocumentId = document.id },
                                onEditTags = { pendingTagDocument = document },
                                onRename = { pendingRenameDocument = document },
                                onTagClick = { tag -> viewModel.toggleTagFilter(tag) },
                                selectedTags = selectedTags,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem()
                            )
                        }
                    }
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

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { headerHeightPx = it.height }
            ) {
                ArchivSearchBar(
                    query = searchQuery,
                    onQueryChange = { viewModel.setSearchQuery(it) },
                    isExpanded = isSearchExpanded,
                    onExpandedChange = { viewModel.setSearchExpanded(it) },
                )
                TagStrip(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    availableTags = availableTags,
                    selectedTags = selectedTags,
                    documents = documents,
                    onToggleTag = { viewModel.toggleTagFilter(it) }
                )
            }
        }
    }

    pendingDeleteDocumentId?.let { documentId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteDocumentId = null },
            title = { Text(stringResource(R.string.document_delete_title)) },
            text = { Text(stringResource(R.string.document_delete_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteDocument(documentId)
                        pendingDeleteDocumentId = null
                    }
                ) {
                    Text(stringResource(R.string.document_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteDocumentId = null }) {
                    Text(stringResource(R.string.document_delete_cancel))
                }
            }
        )
    }

    pendingTagDocument?.let { document ->
        TagEditorDialog(
            initialTags = document.tags,
            availableTags = availableTags,
            onDismissRequest = { pendingTagDocument = null },
            onSaveTags = { tags ->
                viewModel.updateDocumentTags(document.id, tags)
                pendingTagDocument = null
            }
        )
    }

    pendingRenameDocument?.let { document ->
        RenameSheet(
            initialName = document.fileName.substringBeforeLast('.', document.fileName),
            onDismissRequest = { pendingRenameDocument = null },
            onRename = { desired ->
                viewModel.renameDocument(document.id, desired)
                pendingRenameDocument = null
            }
        )
    }

    if (hasStorageFolder == false) {
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            ),
            icon = {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Choose a storage folder") },
            text = {
                Text(
                    "Pick a folder where Archiv will save your files. You can't import or save new files until a folder is selected."
                )
            },
            confirmButton = {
                Button(
                    onClick = { folderPickerLauncher.launch(null) },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text("Choose folder")
                }
            }
        )
    }
}

private fun requiresLegacyWritePermission(): Boolean {
    return Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.P
}

private fun hasLegacyWritePermission(context: android.content.Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.WRITE_EXTERNAL_STORAGE
    ) == PackageManager.PERMISSION_GRANTED
}

@Composable
private fun GridSortHeader(
    sortOption: DocumentSort,
    sortAscending: Boolean,
    isGridView: Boolean,
    onViewChange: () -> Unit,
    onSortChange: (DocumentSort) -> Unit,
    onToggleDirection: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (sortAscending) 0f else 180f,
        label = "sortArrowRotation"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val controlShape = RoundedCornerShape(10.dp)
        val controlColor = MaterialTheme.colorScheme.surfaceContainerHigh

        val viewToggleRotation by animateFloatAsState(
            targetValue = if (isGridView) 180f else 0f,
            animationSpec = tween(300),
            label = "viewToggleRotation"
        )
        Surface(
            shape = controlShape,
            color = controlColor
        ) {
            IconButton(
                onClick = onViewChange,
                modifier = Modifier.size(36.dp)
            ) {
                AnimatedContent(
                    targetState = isGridView,
                    modifier = Modifier.graphicsLayer { rotationZ = viewToggleRotation },
                    transitionSpec = {
                        (fadeIn(tween(220)) + scaleIn(initialScale = 0.8f, animationSpec = tween(220)))
                            .togetherWith(fadeOut(tween(220)) + scaleOut(targetScale = 0.8f, animationSpec = tween(220)))
                    },
                    label = "viewMode"
                ) { grid ->
                    Icon(
                        imageVector = if (grid) Icons.Filled.ViewAgenda else Icons.Filled.Dashboard,
                        contentDescription = if (grid) "Switch to list view" else "Switch to grid view",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Surface(
            shape = controlShape,
            color = controlColor
        ) {
            Row(
                modifier = Modifier.height(36.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    TextButton(
                        onClick = { expanded = true },
                        modifier = Modifier.height(36.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                            contentDescription = "Sort by",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = sortOption.displayLabel(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        DocumentSort.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.displayLabel()) },
                                onClick = {
                                    onSortChange(option)
                                    expanded = false
                                },
                                enabled = option != sortOption
                            )
                        }
                    }
                }
                VerticalDivider(
                    modifier = Modifier.height(20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                IconButton(
                    onClick = onToggleDirection,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = if (sortAscending) "Sort ascending" else "Sort descending",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(arrowRotation)
                    )
                }
            }
        }
    }
}

private fun DocumentSort.displayLabel() = when (this) {
    DocumentSort.RECENT -> "Recent"
    DocumentSort.NAME_ASC -> "Name"
    DocumentSort.SIZE_DESC -> "Size"
}

