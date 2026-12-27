package com.sweepclean.app

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sweepclean.app.data.util.FormatUtils
import com.sweepclean.app.ui.MainViewModel
import com.sweepclean.app.ui.UiEvent
import com.sweepclean.app.ui.screens.BinScreen
import com.sweepclean.app.ui.screens.CategorySorterScreen
import com.sweepclean.app.ui.screens.DashboardScreen
import com.sweepclean.app.ui.screens.DuplicatesScreen
import com.sweepclean.app.ui.screens.SizeMapScreen
import com.sweepclean.app.ui.screens.SwipeCleanerScreen
import com.sweepclean.app.ui.screens.TreeExplorerScreen
import com.sweepclean.app.ui.theme.SweepCleanTheme

private enum class AppDestination(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    TREE("Tree", Icons.Rounded.AccountTree),
    SWIPE("Swipe", Icons.Rounded.Swipe),
    FILES("Types", Icons.Rounded.FolderCopy),
    BIN("Bin", Icons.Rounded.DeleteOutline)
}

private enum class OverlayScreen { NONE, SIZE_MAP, DUPLICATES }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SweepCleanTheme {
                SweepCleanApp()
            }
        }
    }
}

@Composable
private fun SweepCleanApp(
    viewModel: MainViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(AppDestination.HOME) }
    var activeOverlay by remember { mutableStateOf(OverlayScreen.NONE) }

    // Smart Back navigation: overlays close first, non-Home tabs return to Home
    BackHandler(enabled = activeOverlay != OverlayScreen.NONE || activeTab != AppDestination.HOME) {
        when {
            activeOverlay != OverlayScreen.NONE -> activeOverlay = OverlayScreen.NONE
            activeTab != AppDestination.HOME -> activeTab = AppDestination.HOME
        }
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndScan()
    }

    val deleteConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onMediaDeleteResult(result.resultCode == Activity.RESULT_OK)
    }

    // Re-check permissions when user returns from All Files Access system settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndScan()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.RequestMediaDelete -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        runCatching {
                            val pendingIntent = MediaStore.createDeleteRequest(
                                context.contentResolver,
                                event.uris
                            )
                            deleteConsentLauncher.launch(
                                IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                            )
                        }.onFailure {
                            snackbarHostState.showSnackbar("Unable to launch delete confirmation dialog.")
                        }
                    } else {
                        snackbarHostState.showSnackbar("Grant storage access to delete these items.")
                    }
                }
            }
        }
    }

    val requestMedia = {
        mediaPermissionLauncher.launch(FormatUtils.requiredMediaPermissions())
    }
    val requestAllFiles = {
        runCatching {
            context.startActivity(FormatUtils.createAllFilesAccessIntent(context))
        }
        Unit
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                AppDestination.entries.forEach { dest ->
                    val isSelected = activeTab == dest && activeOverlay == OverlayScreen.NONE
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            activeOverlay = OverlayScreen.NONE
                            activeTab = dest
                        },
                        icon = {
                            if (dest == AppDestination.BIN && state.binItems.isNotEmpty()) {
                                BadgedBox(
                                    badge = {
                                        Badge {
                                            Text(
                                                text = if (state.binItems.size > 99) "99+" else "${state.binItems.size}"
                                            )
                                        }
                                    }
                                ) {
                                    Icon(dest.icon, contentDescription = dest.label)
                                }
                            } else {
                                Icon(dest.icon, contentDescription = dest.label)
                            }
                        },
                        label = { Text(dest.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeOverlay) {
                OverlayScreen.SIZE_MAP -> SizeMapScreen(
                    state = state,
                    onBack = { activeOverlay = OverlayScreen.NONE },
                    onMoveFileToBin = viewModel::moveNodeToBin,
                    onRequestScan = viewModel::scanStorage
                )

                OverlayScreen.DUPLICATES -> DuplicatesScreen(
                    state = state,
                    onBack = { activeOverlay = OverlayScreen.NONE },
                    onBinGroupExtras = viewModel::binDuplicateKeepNewest,
                    onBinAllExtras = viewModel::binAllDuplicatesKeepNewest,
                    onMoveSingleToBin = viewModel::moveFileToBin
                )

                OverlayScreen.NONE -> Crossfade(targetState = activeTab, label = "screenCrossfade") { tab ->
                    when (tab) {
                        AppDestination.HOME -> DashboardScreen(
                            state = state,
                            onRequestMedia = requestMedia,
                            onRequestAllFiles = requestAllFiles,
                            onRescan = viewModel::scanStorage,
                            onOpenSwipe = { activeTab = AppDestination.SWIPE },
                            onOpenTree = { activeTab = AppDestination.TREE },
                            onOpenSizeMap = { activeOverlay = OverlayScreen.SIZE_MAP },
                            onOpenDuplicates = { activeOverlay = OverlayScreen.DUPLICATES },
                            onCleanEmptyFolders = viewModel::cleanEmptyFolders,
                            onOpenCategory = { cat ->
                                viewModel.selectCategory(cat)
                                activeTab = AppDestination.FILES
                            },
                            onOpenBin = { activeTab = AppDestination.BIN }
                        )

                        AppDestination.TREE -> TreeExplorerScreen(
                            state = state,
                            onMoveFileToBin = viewModel::moveNodeToBin,
                            onOpenSizeMap = { activeOverlay = OverlayScreen.SIZE_MAP },
                            onRequestScan = viewModel::scanStorage
                        )

                        AppDestination.SWIPE -> SwipeCleanerScreen(
                            state = state,
                            onSelectType = viewModel::selectSwipeType,
                            onSelectFolder = viewModel::selectSwipeFolder,
                            onSelectSort = viewModel::selectSwipeSortOption,
                            onToggleAutoPlay = viewModel::toggleAutoPlay,
                            onToggleMute = viewModel::toggleVideoMute,
                            onSwipeRightKeep = viewModel::swipeRightKeep,
                            onSwipeLeftBin = viewModel::swipeLeftBin,
                            onUndo = viewModel::undoLastSwipe,
                            onResetSeenForType = viewModel::resetSeenForCurrentType,
                            onOpenBin = { activeTab = AppDestination.BIN },
                            onRequestMediaPermission = requestMedia
                        )

                        AppDestination.FILES -> CategorySorterScreen(
                            state = state,
                            onSelectCategory = viewModel::selectCategory,
                            onSelectSort = viewModel::selectSortOption,
                            onSearchChange = viewModel::updateSearchQuery,
                            onToggleSelect = viewModel::toggleFileSelection,
                            onSelectAll = viewModel::selectAllFilteredFiles,
                            onClearSelection = viewModel::clearFileSelection,
                            onMoveSelectedToBin = viewModel::moveSelectedFilesToBin,
                            onMoveSingleToBin = viewModel::moveFileToBin
                        )

                        AppDestination.BIN -> BinScreen(
                            state = state,
                            onRestoreItem = viewModel::restoreBinItem,
                            onRestoreAll = viewModel::restoreAllBinItems,
                            onEmptyBin = viewModel::emptyBin
                        )
                    }
                }
            }
        }
    }
}
