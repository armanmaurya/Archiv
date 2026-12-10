package com.armanmaurya.archiv.navigation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navigation
import androidx.navigation.navArgument
import com.armanmaurya.archiv.SharedIntent
import com.armanmaurya.archiv.ui.scanner.ScannerScreen
import com.armanmaurya.archiv.ui.scanner.ScannerViewModel
import com.armanmaurya.archiv.ui.scanner.EditorScreen
import com.armanmaurya.archiv.ui.document.DocumentsScreen
import com.armanmaurya.archiv.ui.document.DocumentViewModel
import com.armanmaurya.archiv.ui.document.components.BottomBarWithFab
import com.armanmaurya.archiv.ui.document.components.NavDestination
import com.armanmaurya.archiv.ui.recent.RecentsScreen
import com.armanmaurya.archiv.ui.recent.RecentsViewModel
import com.armanmaurya.archiv.ui.settings.AboutScreen
import com.armanmaurya.archiv.ui.settings.BackupViewModel
import com.armanmaurya.archiv.ui.settings.SettingsScreen
import com.armanmaurya.archiv.ui.settings.SettingsViewModel
import com.armanmaurya.archiv.ui.viewer.PdfViewerScreen

@Composable
inline fun <reified T : ViewModel> NavBackStackEntry.sharedViewModel(
    navController: NavController
): T {
    val navGraphRoute = destination.parent?.route ?: return viewModel()
    val parentEntry = remember(this) {
        navController.getBackStackEntry(navGraphRoute)
    }
    return viewModel(parentEntry)
}

// Order of bottom-nav destinations — used to pick slide direction
private val navOrder = mapOf(
    Screen.DOCUMENTS to 0,
    Screen.RECENTS to 1,
    Screen.SETTINGS to 2,
)

/** Returns true when navigating to a destination that is to the RIGHT in the nav bar. */
private fun isNavForward(from: String?, to: String?): Boolean {
    val fromIdx = navOrder[from] ?: -1
    val toIdx = navOrder[to] ?: -1
    
    // If both are bottom nav destinations, compare their indices
    if (fromIdx != -1 && toIdx != -1) {
        return toIdx > fromIdx
    }
    
    // If destination is a sub-screen (not in navOrder), treat as forward push
    // so the current screen slides out left (-it) and the new screen slides in from right (it)
    if (toIdx == -1) return true
    
    // If source is a sub-screen and we are going back to a bottom nav destination,
    // treat as backward pop so the bottom nav screen slides in from left (-it)
    return false
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ArchivNavHost(
    sharedIntent: SharedIntent,
    onSharedIntentProcessed: () -> Unit,
    onExit: () -> Unit
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    var scrollToIndexHint by remember { mutableStateOf<Int?>(null) }
    var sharedImages by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route

    val documentViewModel: DocumentViewModel = viewModel(
        factory = DocumentViewModel.factory(context)
    )

    val recentsViewModel: RecentsViewModel = viewModel(
        factory = RecentsViewModel.factory(context)
    )

    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            documentViewModel.importDocuments(uris)
        }
    }

    SharedTransitionLayout {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(navController = navController, startDestination = Screen.DOCUMENTS) {

                composable(
                route = Screen.DOCUMENTS,
                enterTransition = {
                    val from = initialState.destination.route
                    if (isNavForward(from, Screen.DOCUMENTS)) slideInHorizontally { it }
                    else slideInHorizontally { -it }
                },
                exitTransition = {
                    val to = targetState.destination.route
                    if (isNavForward(Screen.DOCUMENTS, to)) slideOutHorizontally { -it }
                    else slideOutHorizontally { it }
                },
                popEnterTransition = { slideInHorizontally { -it } },
                popExitTransition = { slideOutHorizontally { it } }
            ) {
                DocumentsScreen(
                    viewModel = documentViewModel,
                    sharedIntent = sharedIntent,
                    onSharedIntentProcessed = onSharedIntentProcessed,
                    onOpenScanner = { initialImages ->
                        if (initialImages.isNotEmpty()) {
                            sharedImages = initialImages
                        }
                        navController.navigate(Screen.SCANNER_FLOW) {
                            launchSingleTop = true
                        }
                    },
                    onOpenSettings = {
                        navController.navigate(Screen.SETTINGS) {
                            launchSingleTop = true
                        }
                    },
                    onOpenDocument = { documentId ->
                        navController.navigate(Screen.pdfViewerRoute(documentId)) {
                            launchSingleTop = true
                        }
                    },
                    onOpenExternalDocument = { uri ->
                        navController.navigate(Screen.pdfExternalViewerRoute(uri)) {
                            popUpTo(Screen.DOCUMENTS) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this
                )
            }

            composable(
                route = Screen.RECENTS,
                enterTransition = {
                    val from = initialState.destination.route
                    if (isNavForward(from, Screen.RECENTS)) slideInHorizontally { it }
                    else slideInHorizontally { -it }
                },
                exitTransition = {
                    val to = targetState.destination.route
                    if (isNavForward(Screen.RECENTS, to)) slideOutHorizontally { -it }
                    else slideOutHorizontally { it }
                },
                popEnterTransition = { slideInHorizontally { -it } },
                popExitTransition = { slideOutHorizontally { it } }
            ) {
                RecentsScreen(
                    viewModel = recentsViewModel,
                    onOpenDocument = { documentId ->
                        navController.navigate(Screen.pdfViewerRoute(documentId)) {
                            launchSingleTop = true
                        }
                    },
                    onOpenExternalDocument = { uri ->
                        navController.navigate(Screen.pdfExternalViewerRoute(uri)) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            navigation(
                startDestination = Screen.CAMERA,
                route = Screen.SCANNER_FLOW
            ) {
                composable(
                    route = Screen.CAMERA,
                    enterTransition = { slideInHorizontally(initialOffsetX = { it }) },
                    exitTransition = {
                        val targetRoute = targetState?.destination?.route
                        if (targetRoute == Screen.EDITOR_ROUTE) {
                            null
                        } else {
                            slideOutHorizontally(targetOffsetX = { -it })
                        }
                    },
                    popEnterTransition = {
                        val fromRoute = initialState?.destination?.route
                        if (fromRoute == Screen.EDITOR_ROUTE) {
                            null
                        } else {
                            slideInHorizontally(initialOffsetX = { -it })
                        }
                    },
                    popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) }
                ) { backStackEntry ->

                    val viewModel: ScannerViewModel = backStackEntry.sharedViewModel(navController)

                    ScannerScreen(
                        viewModel = viewModel,
                        sharedImages = sharedImages,
                        onSharedImagesProcessed = { sharedImages = emptyList() },
                        onOpenEditor = { startIndex ->
                            navController.navigate(Screen.editorRoute(startIndex))
                        },
                        onExitScanner = { navController.popBackStack() },
                        onOpenDocumentList = {
                            navController.navigate(Screen.DOCUMENTS) {
                                popUpTo(Screen.DOCUMENTS) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        scrollToIndexHint = scrollToIndexHint,
                        onScrollHintConsumed = { scrollToIndexHint = null },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this,
                        sharedElementKeyForUri = { uri -> "page-$uri" }
                    )
                }

                composable(
                    route = Screen.EDITOR_ROUTE,
                    arguments = listOf(
                        navArgument(Screen.EDITOR_START_ARG) {
                            type = NavType.IntType
                            defaultValue = 0
                        }
                    )
                ) { backStackEntry ->

                    val viewModel: ScannerViewModel = backStackEntry.sharedViewModel(navController)

                    val startIndex = backStackEntry.arguments?.getInt(Screen.EDITOR_START_ARG) ?: 0

                    EditorScreen(
                        viewModel = viewModel,
                        initialPage = startIndex,
                        onBack = { navController.popBackStack() },
                        onOpenDocumentList = {
                            navController.navigate(Screen.DOCUMENTS) {
                                popUpTo(Screen.DOCUMENTS) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this,
                        sharedElementKeyForUri = { uri -> "page-$uri" }
                    )
                }
            }

            composable(
                route = Screen.SETTINGS,
                enterTransition = {
                    val from = initialState.destination.route
                    if (isNavForward(from, Screen.SETTINGS)) slideInHorizontally { it }
                    else slideInHorizontally { -it }
                },
                exitTransition = {
                    val to = targetState.destination.route
                    if (isNavForward(Screen.SETTINGS, to)) slideOutHorizontally { -it }
                    else slideOutHorizontally { it }
                },
                popEnterTransition = { slideInHorizontally { -it } },
                popExitTransition = { slideOutHorizontally { it } }
            ) {
                val settingsViewModel: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.factory(context)
                )
                val backupViewModel: BackupViewModel = viewModel(
                    factory = BackupViewModel.factory(context)
                )

                SettingsScreen(
                    viewModel = settingsViewModel,
                    backupViewModel = backupViewModel,
                    onAboutClick = {
                        navController.navigate(Screen.ABOUT)
                    }
                )
            }

            composable(
                route = Screen.ABOUT,
                enterTransition = { slideInHorizontally(initialOffsetX = { it }) },
                exitTransition = { slideOutHorizontally(targetOffsetX = { -it }) },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it }) },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) }
            ) {
                AboutScreen(
                    onBackClick = {
                        navController.popBackStack()
                    }
                )
            }

            composable(
                route = Screen.PDF_VIEWER_ROUTE,
                arguments = listOf(
                    navArgument(Screen.PDF_VIEWER_DOCUMENT_ID) {
                        type = NavType.StringType
                    }
                ),
                enterTransition = { slideInHorizontally(initialOffsetX = { it }) },
                exitTransition = { slideOutHorizontally(targetOffsetX = { -it }) },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it }) },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) }
            ) { backStackEntry ->
                val rawDocumentId = backStackEntry.arguments
                    ?.getString(Screen.PDF_VIEWER_DOCUMENT_ID)
                val documentId = rawDocumentId?.let { Uri.decode(it) } ?: return@composable

                val uri = documentViewModel.getDocumentFileUri(documentId) ?: return@composable
                documentViewModel.onDocumentOpened(documentId)

                PdfViewerScreen(
                    uri = uri,
                    title = documentId,
                    onBackClick = {
                        navController.popBackStack()
                    }
                )
            }

            composable(
                route = Screen.PDF_EXTERNAL_VIEWER_ROUTE,
                arguments = listOf(
                    navArgument(Screen.PDF_EXTERNAL_URI) {
                        type = NavType.StringType
                    }
                ),
                enterTransition = { slideInHorizontally(initialOffsetX = { it }) },
                exitTransition = { slideOutHorizontally(targetOffsetX = { -it }) },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it }) },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) }
            ) { backStackEntry ->
                val rawUri = backStackEntry.arguments
                    ?.getString(Screen.PDF_EXTERNAL_URI)
                val uri = rawUri?.let { Uri.parse(Uri.decode(it)) } ?: return@composable

                val title = com.armanmaurya.archiv.ui.viewer.getFileName(context, uri) ?: "PDF Document"

                PdfViewerScreen(
                    uri = uri,
                    title = title,
                    isExternal = true,
                    onBackClick = {
                        if (!navController.popBackStack()) {
                            onExit()
                        }
                    }
                )
            }
        }

            val isNavVisible = currentRoute == Screen.DOCUMENTS || currentRoute == Screen.RECENTS || currentRoute == Screen.SETTINGS

            AnimatedVisibility(
                visible = isNavVisible,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                val currentDest = when (currentRoute) {
                    Screen.DOCUMENTS -> NavDestination.DOCUMENTS
                    Screen.RECENTS -> NavDestination.RECENTS
                    Screen.SETTINGS -> NavDestination.SETTINGS
                    else -> NavDestination.DOCUMENTS
                }
                BottomBarWithFab(
                    currentDestination = currentDest,
                    onNavigate = { dest ->
                        val targetRoute = when (dest) {
                            NavDestination.DOCUMENTS -> Screen.DOCUMENTS
                            NavDestination.RECENTS -> Screen.RECENTS
                            NavDestination.SETTINGS -> Screen.SETTINGS
                        }
                        navController.navigate(targetRoute) {
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenScanner = {
                        navController.navigate(Screen.SCANNER_FLOW) {
                            launchSingleTop = true
                        }
                    },
                    onImportPdf = {
                        importPdfLauncher.launch(arrayOf("application/pdf"))
                    },
                    onClearRecents = {
                        recentsViewModel.clearHistory()
                    },
                )
            }
        }
    }
}
