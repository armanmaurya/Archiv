package com.armanmaurya.archiv.feature.viewer.csv

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.armanmaurya.archiv.feature.viewer.components.TopBar
import com.armanmaurya.archiv.feature.viewer.core.ViewerActions
import com.armanmaurya.archiv.feature.viewer.text.TextViewerViewModel
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CsvTableViewerScreen(
    uri: Uri,
    title: String,
    mimeType: String,
    isExternal: Boolean,
    onBackClick: () -> Unit,
    viewModel: TextViewerViewModel = koinViewModel()
) {
    val context = LocalContext.current
    var showRaw by remember { mutableStateOf(false) }
    val horizontalScroll = rememberScrollState()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(uri, title, isExternal) {
        viewModel.load(uri = uri, title = title, isExternal = isExternal)
    }

    LaunchedEffect(viewModel.isSearchActive) {
        if (viewModel.isSearchActive) {
            delay(100)
            focusRequester.requestFocus()
        }
    }

    val isTsv = remember(title, mimeType) {
        mimeType.contains("tab-separated", ignoreCase = true) || title.endsWith(".tsv", ignoreCase = true)
    }

    val tableData = remember(viewModel.content, isTsv) {
        CsvParser.parse(viewModel.content, isTsv = isTsv)
    }

    val filteredRows = remember(tableData, viewModel.searchQuery) {
        val query = viewModel.searchQuery.trim()
        if (query.isBlank()) {
            tableData.rows
        } else {
            tableData.rows.filter { row ->
                row.any { cell -> cell.contains(query, ignoreCase = true) }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopBar(
                title = title,
                onBackClick = onBackClick,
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
                        checked = showRaw,
                        onCheckedChange = { showRaw = it },
                        shapes = IconButtonDefaults.toggleableShapes()
                    ) {
                        Icon(
                            imageVector = if (showRaw) Icons.Default.TableChart else Icons.Default.Code,
                            contentDescription = if (showRaw) "Show table view" else "Show raw CSV"
                        )
                    }
                    FilledTonalIconToggleButton(
                        checked = viewModel.isSearchActive,
                        onCheckedChange = { active ->
                            if (active) viewModel.openSearch() else viewModel.closeSearch()
                        },
                        shapes = IconButtonDefaults.toggleableShapes()
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Filter rows")
                    }
                    IconButton(
                        onClick = { ViewerActions.shareDocument(context, uri, mimeType, "Share CSV") },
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
                    Text(
                        text = "Unable to read table file",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                showRaw -> {
                    SelectionContainer {
                        Text(
                            text = viewModel.content,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp)
                        )
                    }
                }
                tableData.headers.isEmpty() -> {
                    Text(
                        text = "Table is empty",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                else -> {
                    val borderColor = MaterialTheme.colorScheme.outlineVariant
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (viewModel.isTruncated) {
                            Text(
                                text = "Showing first 1.5 MB of this file.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(horizontalScroll)
                        ) {
                            // Sticky Header Row
                            Row(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            ) {
                                Text(
                                    text = "#",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .width(48.dp)
                                        .border(0.5.dp, borderColor)
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                )
                                tableData.headers.forEach { header ->
                                    Text(
                                        text = header.ifBlank { "—" },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .width(156.dp)
                                            .border(0.5.dp, borderColor)
                                            .padding(horizontal = 10.dp, vertical = 10.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = borderColor)

                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                itemsIndexed(filteredRows) { rowIndex, row ->
                                    val rowBg = if (rowIndex % 2 == 0) {
                                        MaterialTheme.colorScheme.surface
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                    Row(modifier = Modifier.background(rowBg)) {
                                        Text(
                                            text = "${rowIndex + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .width(48.dp)
                                                .border(0.5.dp, borderColor)
                                                .padding(horizontal = 8.dp, vertical = 9.dp)
                                        )
                                        row.forEach { cell ->
                                            val isMatch = viewModel.searchQuery.isNotBlank() &&
                                                cell.contains(viewModel.searchQuery, ignoreCase = true)
                                            Text(
                                                text = cell,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .width(156.dp)
                                                    .background(
                                                        if (isMatch) Color(0xFFFF9800).copy(alpha = 0.25f) else Color.Transparent
                                                    )
                                                    .border(0.5.dp, borderColor)
                                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextField(
                            value = viewModel.searchQuery,
                            onValueChange = { viewModel.onSearchQueryChanged(it) },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester),
                            placeholder = { Text("Filter rows...") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
                        )
                        Text(
                            text = "${filteredRows.size}/${tableData.rows.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(onClick = { viewModel.closeSearch() }) {
                            Icon(Icons.Default.Close, contentDescription = "Close filter", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
