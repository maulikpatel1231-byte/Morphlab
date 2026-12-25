package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.ui.screens.FullScreenBlendEditor
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.LiveCameraScreen
import com.example.ui.screens.PhotoSwapScreen
import com.example.ui.screens.VideoSwapScreen
import com.example.ui.theme.ElectricIris
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.MorphLabTheme
import com.example.ui.theme.ObsidianBg
import com.example.viewmodel.MorphLabViewModel
import com.example.viewmodel.UiEvent

const val ROUTE_PHOTO = "photo_studio"
const val ROUTE_VIDEO = "video_studio"
const val ROUTE_LIVE = "live_camera"
const val ROUTE_GALLERY = "creations_gallery"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val studioDestinations = listOf(
    NavDestination(
        route = ROUTE_PHOTO,
        label = "Photo",
        selectedIcon = Icons.Rounded.AutoFixHigh,
        unselectedIcon = Icons.Outlined.AutoFixHigh,
        testTag = "nav_photo"
    ),
    NavDestination(
        route = ROUTE_VIDEO,
        label = "Video",
        selectedIcon = Icons.Rounded.MovieCreation,
        unselectedIcon = Icons.Outlined.MovieCreation,
        testTag = "nav_video"
    ),
    NavDestination(
        route = ROUTE_LIVE,
        label = "Live",
        selectedIcon = Icons.Rounded.CameraAlt,
        unselectedIcon = Icons.Outlined.CameraAlt,
        testTag = "nav_live"
    ),
    NavDestination(
        route = ROUTE_GALLERY,
        label = "Gallery",
        selectedIcon = Icons.Rounded.Collections,
        unselectedIcon = Icons.Outlined.Collections,
        testTag = "nav_gallery"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or ViewModel creation.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(GraphiteSurface.toArgb())
        )

        setContent {
            MorphLabTheme {
                MorphLabApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MorphLabApp(
    viewModel: MorphLabViewModel = viewModel()
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val photoState by viewModel.photoState.collectAsStateWithLifecycle()
    val videoState by viewModel.videoState.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val allSwaps by viewModel.allSwaps.collectAsStateWithLifecycle()
    val galleryFilter by viewModel.galleryFilter.collectAsStateWithLifecycle()
    val aiWatermarkEnabled by viewModel.aiWatermarkEnabled.collectAsStateWithLifecycle()

    var showConsentInfo by remember { mutableStateOf(false) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_PHOTO

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.LaunchShare -> {
                    context.startActivity(Intent.createChooser(event.intent, "Share MorphLab Swap"))
                }
            }
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = GraphiteSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        studioDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    NavItemIcon(
                                        dest = dest,
                                        selected = selected,
                                        galleryCount = allSwaps.size
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = LuminousCyan,
                                    selectedTextColor = LuminousCyan,
                                    indicatorColor = ElectricIris.copy(alpha = 0.24f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = ObsidianBg,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = ObsidianBg.copy(alpha = 0.94f),
                                titleContentColor = Color.White
                            ),
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(
                                                Brush.linearGradient(listOf(ElectricIris, LuminousCyan)),
                                                RoundedCornerShape(8.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoFixHigh,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White
                                    )
                                    Surface(
                                        color = GraphiteElevated,
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.border(
                                            1.dp,
                                            HairlineBorder,
                                            RoundedCornerShape(50)
                                        )
                                    ) {
                                        Text(
                                            text = "AI",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LuminousCyan,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { showConsentInfo = true },
                                    modifier = Modifier.testTag("safety_info_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = "Responsible editing info",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = GraphiteSurface,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                studioDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTab(dest.route) },
                                        icon = {
                                            NavItemIcon(
                                                dest = dest,
                                                selected = selected,
                                                galleryCount = allSwaps.size
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.label,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = LuminousCyan,
                                            selectedTextColor = LuminousCyan,
                                            indicatorColor = ElectricIris.copy(alpha = 0.25f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_PHOTO,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(ROUTE_PHOTO) {
                            PhotoSwapScreen(
                                state = photoState,
                                aiWatermarkEnabled = aiWatermarkEnabled,
                                onPickSource = viewModel::selectSourceFromUri,
                                onPickTarget = viewModel::selectTargetFromUri,
                                onSelectSample = viewModel::applySample,
                                onSwapSlots = viewModel::swapSourceAndTarget,
                                onFidelityChange = viewModel::setFidelity,
                                onLightingMatchChange = viewModel::setLightingMatch,
                                onExpressionLockChange = viewModel::setExpressionLock,
                                onWatermarkToggle = viewModel::setAiWatermarkEnabled,
                                onAnalyzeMatch = viewModel::analyzeMatch,
                                onRunSwap = viewModel::runPhotoFaceSwap,
                                onBlendChange = viewModel::updateBlendSettings,
                                onPresetSelect = viewModel::applyBlendPreset,
                                onResetResult = viewModel::resetPhotoResult,
                                onSaveExport = { viewModel.exportPhotoSwap(share = false) },
                                onShareExport = { viewModel.exportPhotoSwap(share = true) },
                                onOpenLiveCamera = { navigateToTab(ROUTE_LIVE) },
                                contentPadding = innerPadding
                            )
                        }

                        composable(ROUTE_VIDEO) {
                            VideoSwapScreen(
                                sourceBitmap = photoState.sourceBitmap,
                                sourceLabel = photoState.sourceLabel,
                                state = videoState,
                                aiWatermarkEnabled = aiWatermarkEnabled,
                                onPickSource = viewModel::selectSourceFromUri,
                                onPickVideo = viewModel::selectVideoUri,
                                onSelectFrame = viewModel::selectVideoFrame,
                                onTogglePlayPreview = viewModel::setVideoPlayingPreview,
                                onSwapSingleFrame = viewModel::swapSingleVideoFrame,
                                onSwapAllKeyframes = viewModel::swapAllVideoKeyframes,
                                onBlendChange = viewModel::updateVideoBlendSettings,
                                onPresetSelect = viewModel::applyVideoBlendPreset,
                                onExportFrame = { share ->
                                    viewModel.exportVideoSelection(exportSheet = false, share = share)
                                },
                                onExportReelSheet = { share ->
                                    viewModel.exportVideoSelection(exportSheet = true, share = share)
                                },
                                contentPadding = innerPadding
                            )
                        }

                        composable(ROUTE_LIVE) {
                            LiveCameraScreen(
                                sourceBitmap = photoState.sourceBitmap,
                                onPhotoCaptured = { bitmap, asSource ->
                                    viewModel.applyCapturedPhoto(bitmap, asSource)
                                    navigateToTab(ROUTE_PHOTO)
                                },
                                onError = { msg ->
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                                contentPadding = innerPadding
                            )
                        }

                        composable(ROUTE_GALLERY) {
                            GalleryScreen(
                                items = allSwaps,
                                filter = galleryFilter,
                                onFilterChange = viewModel::setGalleryFilter,
                                onOpenItem = viewModel::openEditorForRecord,
                                onDeleteItem = viewModel::deleteHistoryRecord,
                                contentPadding = innerPadding
                            )
                        }
                    }
                }
            }
        }

        // Full-Screen Saved Swap Compare & Edit Overlay
        if (editorState.record != null && editorState.resultBitmap != null) {
            FullScreenBlendEditor(
                editorState = editorState,
                aiWatermarkEnabled = aiWatermarkEnabled,
                onClose = viewModel::closeEditor,
                onBlendChange = viewModel::updateEditorBlend,
                onPresetSelect = viewModel::applyEditorPreset,
                onSave = { viewModel.exportEditorImage(share = false) },
                onShare = { viewModel.exportEditorImage(share = true) },
                onDelete = viewModel::deleteHistoryRecord
            )
        }

        // Responsible Editing Dialog
        if (showConsentInfo) {
            AlertDialog(
                onDismissRequest = { showConsentInfo = false },
                containerColor = GraphiteElevated,
                title = {
                    Text(
                        text = stringResource(R.string.consent_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.consent_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.acceptConsent()
                            showConsentInfo = false
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.consent_accept),
                            color = LuminousCyan
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun NavItemIcon(
    dest: NavDestination,
    selected: Boolean,
    galleryCount: Int
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest.route == ROUTE_GALLERY && galleryCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = ElectricIris,
                    contentColor = Color.White
                ) {
                    Text(galleryCount.coerceAtMost(99).toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = dest.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = dest.label)
    }
}
