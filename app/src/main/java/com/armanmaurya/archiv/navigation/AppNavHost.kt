package com.armanmaurya.archiv.navigation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import com.armanmaurya.archiv.core.format.DocumentFormat
import com.armanmaurya.archiv.core.format.MimeTypeResolver
import com.armanmaurya.archiv.core.storage.AppStorageManager
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navigation
import androidx.navigation.navArgument
import com.armanmaurya.archiv.SharedIntent
import com.armanmaurya.archiv.feature.scanner.ScannerScreen
import com.armanmaurya.archiv.feature.scanner.ScannerViewModel
import com.armanmaurya.archiv.feature.scanner.EditorScreen
import com.armanmaurya.archiv.feature.documents.DocumentsScreen
import com.armanmaurya.archiv.feature.documents.DocumentViewModel
import com.armanmaurya.archiv.feature.update.UpdateBottomSheet
import com.armanmaurya.archiv.feature.update.UpdateViewModel
import com.armanmaurya.archiv.feature.documents.components.BottomBarWithFab
import com.armanmaurya.archiv.feature.documents.components.NavDestination
import com.armanmaurya.archiv.feature.recents.RecentsScreen
import com.armanmaurya.archiv.feature.recents.RecentsViewModel
import com.armanmaurya.archiv.feature.viewer.core.LocalAnimatedVisibilityScope
import com.armanmaurya.archiv.feature.viewer.core.LocalImageHeroSource
import com.armanmaurya.archiv.feature.viewer.core.LocalSharedTransitionScope
import com.armanmaurya.archiv.feature.viewer.core.ViewerHostScreen
import com.armanmaurya.archiv.feature.settings.AboutScreen
import com.armanmaurya.archiv.feature.settings.BackupViewModel
import com.armanmaurya.archiv.feature.settings.SettingsScreen
import com.armanmaurya.archiv.feature.settings.SettingsViewModel

@Composable
inline fun <reified T : ViewModel> NavBackStackEntry.sharedViewModel(
    navController: NavController
): T {
    val navGraphRoute = destination.parent?.route ?: return koinViewModel()
    val parentEntry = remember(this) {
        navController.getBackStackEntry(navGraphRoute)
    }
    return koinViewModel(viewModelStoreOwner = parentEntry)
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
    var lastImageHeroSource by remember { mutableStateOf("documents") }
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route

    val documentViewModel: DocumentViewModel = koinViewModel()
    val recentsViewModel: RecentsViewModel = koinViewModel()
    val updateViewModel: UpdateViewModel = koinViewModel()
    val storageManager: AppStorageManager = koinInject()
    val mimeTypeResolver: MimeTypeResolver = koinInject()
    val isImageViewerEntry: (NavBackStackEntry) -> Boolean = { entry ->
        if (entry.destination.route != Screen.VIEWER_ROUTE) {
            false
        } else {
            val documentId = entry.arguments?.getString(Screen.VIEWER_DOCUMENT_ID)
            if (documentId == null) {
                false
            } else {
                val doc = documentViewModel.documents.value.find { it.id == documentId }
                if (doc != null) {
                    doc.format == DocumentFormat.IMAGE
                } else {
                    val uri = documentViewModel.getDocumentFileUri(documentId)
                    if (uri == null) {
                        false
                    } else {
                        val displayName = storageManager.getUriDisplayName(uri) ?: documentId
                        val mimeType = mimeTypeResolver.resolveMimeType(uri, fallbackName = displayName)
                        mimeTypeResolver.resolveFormat(fileName = displayName, mimeType = mimeType) == DocumentFormat.IMAGE
                    }
                }
            }
        }
    }
    val updateContext = androidx.compose.ui.platform.LocalContext.current
    val updateAvailable by updateViewModel.updateAvailable.collectAsState()
    val currentVersionName = remember(updateContext) {
        runCatching {
            updateContext.packageManager.getPackageInfo(updateContext.packageName, 0).versionName
        }.getOrNull() ?: "0.0.0"
    }

    LaunchedEffect(Unit) {
        updateViewModel.checkForUpdates(currentVersion = currentVersionName)
    }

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
                CompositionLocalProvider(
                    LocalSharedTransitionScope provides this@SharedTransitionLayout,
                    LocalAnimatedVisibilityScope provides this,
                    LocalImageHeroSource provides "documents"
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
                            lastImageHeroSource = "documents"
                            navController.navigate(Screen.viewerRoute(documentId)) {
                                launchSingleTop = true
                            }
                        },
                        onOpenExternalDocument = { uri ->
                            navController.navigate(Screen.externalViewerRoute(uri)) {
                                popUpTo(Screen.DOCUMENTS) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this
                    )
                }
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
                CompositionLocalProvider(
                    LocalSharedTransitionScope provides this@SharedTransitionLayout,
                    LocalAnimatedVisibilityScope provides this,
                    LocalImageHeroSource provides "recents"
                ) {
                    RecentsScreen(
                        viewModel = recentsViewModel,
                        onOpenDocument = { documentId ->
                            lastImageHeroSource = "recents"
                            navController.navigate(Screen.viewerRoute(documentId)) {
                                launchSingleTop = true
                            }
                        },
                        onOpenExternalDocument = { uri ->
                            navController.navigate(Screen.externalViewerRoute(uri)) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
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
                val settingsViewModel: SettingsViewModel = koinViewModel()
                val backupViewModel: BackupViewModel = koinViewModel()

                SettingsScreen(
                    viewModel = settingsViewModel,
                    backupViewModel = backupViewModel,
                    onAboutClick = {
                        navController.navigate(Screen.ABOUT)
                    },
                    onCheckForUpdates = {
                        android.widget.Toast.makeText(
                            updateContext,
                            "Checking for updates…",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                        updateViewModel.checkForUpdates(
                            currentVersion = currentVersionName,
                            force = true
                        ) { hasUpdate ->
                            if (!hasUpdate) {
                                android.widget.Toast.makeText(
                                    updateContext,
                                    "You're on the latest version.",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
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
                route = Screen.VIEWER_ROUTE,
                arguments = listOf(
                    navArgument(Screen.VIEWER_DOCUMENT_ID) {
                        type = NavType.StringType
                    }
                ),
                enterTransition = {
                    if (isImageViewerEntry(targetState)) fadeIn(tween(220))
                    else slideInHorizontally(initialOffsetX = { it })
                },
                exitTransition = {
                    if (isImageViewerEntry(initialState)) fadeOut(tween(180))
                    else slideOutHorizontally(targetOffsetX = { -it })
                },
                popEnterTransition = {
                    if (isImageViewerEntry(targetState)) fadeIn(tween(220))
                    else slideInHorizontally(initialOffsetX = { -it })
                },
                popExitTransition = {
                    if (isImageViewerEntry(initialState)) fadeOut(tween(180))
                    else slideOutHorizontally(targetOffsetX = { it })
                }
            ) { backStackEntry ->
                val documentId = backStackEntry.arguments
                    ?.getString(Screen.VIEWER_DOCUMENT_ID)
                    ?: return@composable

                val uri = documentViewModel.getDocumentFileUri(documentId) ?: return@composable
                documentViewModel.onDocumentOpened(documentId)
                val title = storageManager.getUriDisplayName(uri)
                    ?: documentId.substringAfterLast('/').substringAfterLast(':')

                CompositionLocalProvider(
                    LocalSharedTransitionScope provides this@SharedTransitionLayout,
                    LocalAnimatedVisibilityScope provides this,
                    LocalImageHeroSource provides lastImageHeroSource
                ) {
                    ViewerHostScreen(
                        uri = uri,
                        title = title,
                        isExternal = false,
                        onBackClick = {
                            navController.popBackStack()
                        }
                    )
                }
            }

            composable(
                route = Screen.EXTERNAL_VIEWER_ROUTE,
                arguments = listOf(
                    navArgument(Screen.EXTERNAL_VIEWER_URI) {
                        type = NavType.StringType
                    }
                ),
                enterTransition = { slideInHorizontally(initialOffsetX = { it }) },
                exitTransition = { slideOutHorizontally(targetOffsetX = { -it }) },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it }) },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) }
            ) { backStackEntry ->
                val rawUri = backStackEntry.arguments
                    ?.getString(Screen.EXTERNAL_VIEWER_URI)
                val uri = rawUri?.let { Uri.parse(it) } ?: return@composable

                val title = storageManager.getUriDisplayName(uri) ?: "Document"

                ViewerHostScreen(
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
                        if (documentViewModel.hasStorageFolder.value == true) {
                            navController.navigate(Screen.SCANNER_FLOW) {
                                launchSingleTop = true
                            }
                        } else {
                            navController.navigate(Screen.DOCUMENTS) {
                                launchSingleTop = true
                            }
                        }
                    },
                    onImportPdf = {
                        if (documentViewModel.hasStorageFolder.value == true) {
                            importPdfLauncher.launch(arrayOf("*/*"))
                        } else {
                            navController.navigate(Screen.DOCUMENTS) {
                                launchSingleTop = true
                            }
                        }
                    },
                    onClearRecents = {
                        recentsViewModel.clearHistory()
                    },
                )
            }
        }

        updateAvailable?.let { release ->
            UpdateBottomSheet(
                release = release,
                onDismiss = { updateViewModel.dismissUpdate() },
                onConfirm = {
                    val intent = android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        Uri.parse(release.html_url)
                    )
                    runCatching { updateContext.startActivity(intent) }
                }
            )
        }
    }
}
