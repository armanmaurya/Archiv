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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.armanmaurya.archiv.R
import com.armanmaurya.archiv.SharedIntent
import com.armanmaurya.archiv.domain.model.Document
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
        topBar = {
            WindowInsets(0)
            ArchivSearchBar(
                query = searchQuery,
                onQueryChange = { viewModel.setSearchQuery(it) },
                isExpanded = isSearchExpanded,
                onExpandedChange = { viewModel.setSearchExpanded(it) },
                isGridView = isGridView,
                onViewChange = {
                    viewModel.setDocumentListGridView(!isGridView!!)
                },
                sortOption = sortOption,
                onSortChange = { viewModel.setSortOption(it) },
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxWidth().padding(innerPadding).padding(top = 8.dp)) {
            TagStrip(
                modifier = Modifier
                    .fillMaxWidth(),
                availableTags = availableTags,
                selectedTags = selectedTags,
                documents = documents,
                onToggleTag = { viewModel.toggleTagFilter(it) }
            )
            when {
            viewModel.isLoading && documents.isEmpty() -> {
                LoadingIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }

            isGridView == null -> {
                LoadingIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }

            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (documents.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp)
                        ) {
                            Text(
                                text = "No scans yet. Scan now?",
                                modifier = Modifier.align(Alignment.Center),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    } else {
                        val columns = if (isGridView == true) StaggeredGridCells.Adaptive(minSize = 168.dp) else StaggeredGridCells.Fixed(1)
                        LazyVerticalStaggeredGrid(
                            columns = columns,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 8.dp,
                                bottom = 132.dp
                            ),
                            verticalItemSpacing = 10.dp,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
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
            }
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

