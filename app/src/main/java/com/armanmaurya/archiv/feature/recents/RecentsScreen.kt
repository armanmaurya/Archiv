package com.armanmaurya.archiv.feature.recents

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.armanmaurya.archiv.domain.model.Document
import com.armanmaurya.archiv.domain.model.RecentEntry
import com.armanmaurya.archiv.feature.documents.components.DocumentItem
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Maps a [RecentEntry] to the shared [Document] domain model so we can reuse
 * [DocumentItem] without any changes to that composable.
 *
 * For external documents, [Document.filePath] holds the external URI string
 * so the caller can reconstruct the URI when opening.
 */
private fun RecentEntry.toDisplayDocument() = Document(
    id = uri,
    fileName = displayName,
    filePath = this.filePath,
    fileSizeBytes = fileSizeBytes,
    modifiedAtMillis = accessedAtMillis
)

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun RecentsScreen(
    viewModel: RecentsViewModel,
    onOpenDocument: (String) -> Unit,
    onOpenExternalDocument: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val entries by viewModel.recentEntries.collectAsState()
    val isCompactView by viewModel.isCompactView.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0),
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(text = "Recent")
                },
                actions = {
                    androidx.compose.material3.FilledTonalIconButton(
                        onClick = { viewModel.toggleViewMode() },
                        shape = androidx.compose.foundation.shape.CircleShape
                    ) {
                        val rotation by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (isCompactView) 180f else 0f,
                            animationSpec = androidx.compose.animation.core.tween(300),
                            label = "rotateIcon"
                        )
                        androidx.compose.animation.AnimatedContent(
                            targetState = isCompactView,
                            modifier = Modifier.graphicsLayer { rotationZ = rotation },
                            transitionSpec = {
                                (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) +
                                        androidx.compose.animation.scaleIn(initialScale = 0.8f, animationSpec = androidx.compose.animation.core.tween(220)))
                                    .togetherWith(
                                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(220)) +
                                                androidx.compose.animation.scaleOut(targetScale = 0.8f, animationSpec = androidx.compose.animation.core.tween(220))
                                    )
                            },
                            label = "viewMode"
                        ) { compact ->
                            Icon(
                                imageVector = if (compact) androidx.compose.material.icons.Icons.Filled.ViewAgenda else androidx.compose.material.icons.Icons.Filled.Dashboard,
                                contentDescription = if (compact) "Switch to List View" else "Switch to Grid View"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding)
        ) {
            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No recent documents",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Open a document to see it here",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            } else {
                LazyVerticalStaggeredGrid(
                    columns = if (isCompactView) StaggeredGridCells.Adaptive(minSize = 168.dp) else StaggeredGridCells.Fixed(1),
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
                    itemsIndexed(
                        items = entries,
                        key = { _, entry -> entry.uri }
                    ) { _, entry ->
                        val document = entry.toDisplayDocument()
                        DocumentItem(
                            document = document,
                            actionEnabled = true,
                            compact = isCompactView,
                            onOpen = {
                                if (entry.isExternal) {
                                    val uri = runCatching { Uri.parse(entry.uri) }.getOrNull()
                                    if (uri != null) {
                                        onOpenExternalDocument(uri)
                                    } else {
                                        viewModel.removeFromHistory(entry.uri)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Document not found")
                                        }
                                    }
                                } else {
                                    onOpenDocument(entry.uri)
                                }
                            },
                            // External docs only support "open"; suppress all library actions
                            onOpenWith = { onOpenDocument(entry.uri) },
                            onShare = {},
                            onExport = {},
                            onDelete = {
                                viewModel.removeFromHistory(entry.uri)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Removed from recents")
                                }
                            },
                            onEditTags = {},
                            onRename = {},
                            onTagClick = {},
                            selectedTags = emptyList(),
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
