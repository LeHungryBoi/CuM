package com.example.ui.workspace

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.apps.InstalledAppInfo
import com.example.core.events.CumEventBus
import com.example.core.events.CumEventRecord
import com.example.core.events.CumEventType
import com.example.core.events.GestureLabConfig
import com.example.core.events.SourceBounds
import com.example.core.launcher.LauncherWorkspaceState
import com.example.core.launcher.PinnedShortcut
import com.example.core.wallpaper.PagedWallpaperState
import com.example.ui.components.AppShortcutTile
import com.example.ui.wallpaper.PagedWallpaperCanvas
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WorkspaceScreen(
    workspaceState: LauncherWorkspaceState,
    wallpaperState: PagedWallpaperState,
    installedApps: List<InstalledAppInfo>,
    gestureConfig: GestureLabConfig,
    latestEvent: CumEventRecord?,
    eventBus: CumEventBus,
    resolveLocalWallpaper: (String?) -> File?,
    loadAppIcon: suspend (String, String) -> ImageBitmap?,
    onLaunchShortcut: (PinnedShortcut, String, SourceBounds?) -> Unit,
    onLaunchInstalledApp: (InstalledAppInfo, String, SourceBounds?) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onPinToPage: (Int, InstalledAppInfo) -> Unit,
    onRemoveFromPage: (Int, String) -> Unit,
    onPinToDock: (InstalledAppInfo) -> Unit,
    onRemoveFromDock: (String) -> Unit,
    onAddPage: (String) -> Unit,
    onRenamePage: (Int, String) -> Unit,
    onRemovePage: (Int) -> Unit,
    onOpenWallpapers: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenGestureLab: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pages = workspaceState.pages
    val pageCount = pages.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })
    val coroutineScope = rememberCoroutineScope()
    val view = LocalView.current

    var showAppDrawer by remember { mutableStateOf(false) }
    var showPageManager by remember { mutableStateOf(false) }
    var selectedShortcutMenu by remember { mutableStateOf<Pair<Int, PinnedShortcut>?>(null) }
    var selectedDockMenu by remember { mutableStateOf<PinnedShortcut?>(null) }

    var clockMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            clockMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    // Listen for HOME_REQUESTED to return to page 0 and close drawer
    LaunchedEffect(eventBus) {
        eventBus.events.collect { event ->
            if (event.type == CumEventType.HOME_REQUESTED) {
                showAppDrawer = false
                showPageManager = false
                pagerState.animateScrollToPage(0)
            }
        }
    }

    var verticalSwipeAccumulator by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(gestureConfig.commitThreshold, showAppDrawer) {
                if (!showAppDrawer) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            verticalSwipeAccumulator = 0f
                            eventBus.emit(
                                type = CumEventType.GESTURE_STARTED,
                                source = "WorkspaceSurface",
                                progress = 0f,
                                detail = "Vertical workspace gesture"
                            )
                        },
                        onDragCancel = {
                            verticalSwipeAccumulator = 0f
                            eventBus.emit(
                                type = CumEventType.GESTURE_CANCELLED,
                                source = "WorkspaceSurface",
                                progress = 0f
                            )
                        },
                        onDragEnd = {
                            val normalized = (-verticalSwipeAccumulator / 360f).coerceIn(-1f, 1f)
                            if (normalized >= gestureConfig.commitThreshold) {
                                eventBus.emit(
                                    type = CumEventType.GESTURE_FINISHED,
                                    source = "WorkspaceSurface",
                                    progress = normalized,
                                    detail = "Open App Drawer"
                                )
                                showAppDrawer = true
                            } else if (normalized <= -gestureConfig.commitThreshold) {
                                eventBus.emit(
                                    type = CumEventType.RECENTS_REQUESTED,
                                    source = "WorkspaceSurface",
                                    progress = -normalized,
                                    detail = "Swipe down -> Vertical Recents"
                                )
                                onOpenRecents()
                            } else {
                                eventBus.emit(
                                    type = CumEventType.GESTURE_CANCELLED,
                                    source = "WorkspaceSurface",
                                    progress = normalized
                                )
                            }
                            verticalSwipeAccumulator = 0f
                        },
                        onVerticalDrag = { _, dragAmount ->
                            verticalSwipeAccumulator += dragAmount
                            val normalized = (-verticalSwipeAccumulator / 360f).coerceIn(-1f, 1f)
                            eventBus.emit(
                                type = CumEventType.GESTURE_PROGRESS,
                                source = "WorkspaceSurface",
                                progress = normalized
                            )
                        }
                    )
                }
            }
    ) {
        // Integrated Paged-Wallpaper driven directly by Workspace scroll progress
        PagedWallpaperCanvas(
            currentPage = pagerState.currentPage,
            pageOffsetFraction = pagerState.currentPageOffsetFraction,
            totalPages = pageCount,
            wallpaperState = wallpaperState,
            resolveLocalFile = resolveLocalWallpaper
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top MultiVerse Header & Clock Widget
            WorkspaceTopBar(
                clockMillis = clockMillis,
                currentPageTitle = pages.getOrNull(pagerState.currentPage)?.title ?: "Core",
                pageIndex = pagerState.currentPage,
                totalPages = pageCount,
                onManagePages = { showPageManager = true },
                onOpenWallpapers = onOpenWallpapers,
                onOpenRecents = {
                    eventBus.emit(CumEventType.RECENTS_REQUESTED, source = "WorkspaceChip")
                    onOpenRecents()
                },
                onOpenGestureLab = onOpenGestureLab,
                onOpenSettings = onOpenSettings
            )

            if (gestureConfig.showTelemetryHud) {
                Spacer(modifier = Modifier.height(6.dp))
                TelemetryHudStrip(
                    page = pagerState.currentPage,
                    offset = pagerState.currentPageOffsetFraction,
                    latestEvent = latestEvent
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Multi-page Workspace Pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) { pageIndex ->
                val page = pages.getOrNull(pageIndex)
                val shortcuts = page?.shortcuts.orEmpty()

                if (shortcuts.isEmpty()) {
                    EmptyWorkspacePageCard(
                        pageTitle = page?.title ?: "Page ${pageIndex + 1}",
                        onOpenDrawer = { showAppDrawer = true },
                        onOpenWallpapers = onOpenWallpapers
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(workspaceState.settings.gridColumns.coerceIn(3, 5)),
                        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(shortcuts, key = { it.id }) { shortcut ->
                            Box {
                                AppShortcutTile(
                                    label = shortcut.label,
                                    packageName = shortcut.packageName,
                                    activityName = shortcut.activityName,
                                    showLabel = workspaceState.settings.showIconLabels,
                                    loadIcon = loadAppIcon,
                                    onClick = { bounds ->
                                        if (workspaceState.settings.hapticFeedback) {
                                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        }
                                        onLaunchShortcut(shortcut, page?.title ?: "Page", bounds)
                                    },
                                    onLongClick = {
                                        if (workspaceState.settings.hapticFeedback) {
                                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                        }
                                        selectedShortcutMenu = pageIndex to shortcut
                                    }
                                )

                                DropdownMenu(
                                    expanded = selectedShortcutMenu?.second?.id == shortcut.id &&
                                        selectedShortcutMenu?.first == pageIndex,
                                    onDismissRequest = { selectedShortcutMenu = null }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Remove from page") },
                                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) },
                                        onClick = {
                                            onRemoveFromPage(pageIndex, shortcut.id)
                                            selectedShortcutMenu = null
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("App info") },
                                        leadingIcon = { Icon(Icons.Outlined.Info, null) },
                                        onClick = {
                                            onOpenAppInfo(shortcut.packageName)
                                            selectedShortcutMenu = null
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Page Indicator Dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                repeat(pageCount) { idx ->
                    val selected = idx == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                            }
                            .size(width = if (selected) 22.dp else 8.dp, height = 8.dp)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else Color.White.copy(alpha = 0.35f)
                            )
                    )
                }
            }

            // Floating Glass Dock + App Drawer & Recents triggers
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(26.dp)
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    workspaceState.dockShortcuts.take(4).forEach { dockItem ->
                        Box {
                            AppShortcutTile(
                                label = dockItem.label,
                                packageName = dockItem.packageName,
                                activityName = dockItem.activityName,
                                iconSize = 48.dp,
                                showLabel = false,
                                loadIcon = loadAppIcon,
                                onClick = { bounds ->
                                    if (workspaceState.settings.hapticFeedback) {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    }
                                    onLaunchShortcut(dockItem, "Dock", bounds)
                                },
                                onLongClick = { selectedDockMenu = dockItem }
                            )
                            DropdownMenu(
                                expanded = selectedDockMenu?.id == dockItem.id,
                                onDismissRequest = { selectedDockMenu = null }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Remove from dock") },
                                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) },
                                    onClick = {
                                        onRemoveFromDock(dockItem.id)
                                        selectedDockMenu = null
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("App info") },
                                    leadingIcon = { Icon(Icons.Outlined.Info, null) },
                                    onClick = {
                                        onOpenAppInfo(dockItem.packageName)
                                        selectedDockMenu = null
                                    }
                                )
                            }
                        }
                    }

                    FilledTonalIconButton(
                        onClick = { showAppDrawer = true },
                        modifier = Modifier
                            .size(50.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("open_app_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Apps,
                            contentDescription = stringResource(R.string.drawer_title)
                        )
                    }
                }
            }
        }

        // App Drawer Overlay
        AnimatedVisibility(
            visible = showAppDrawer,
            enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 3 }) + fadeOut()
        ) {
            AppDrawerOverlay(
                installedApps = installedApps,
                currentPageIndex = pagerState.currentPage,
                currentPageTitle = pages.getOrNull(pagerState.currentPage)?.title ?: "Page 1",
                loadAppIcon = loadAppIcon,
                onLaunchApp = { app, bounds ->
                    showAppDrawer = false
                    onLaunchInstalledApp(app, "AppDrawer", bounds)
                },
                onPinToPage = { app -> onPinToPage(pagerState.currentPage, app) },
                onPinToDock = onPinToDock,
                onOpenAppInfo = onOpenAppInfo,
                onClose = { showAppDrawer = false }
            )
        }

        if (showPageManager) {
            PageManagerDialog(
                pages = pages.map { it.title },
                currentPageIndex = pagerState.currentPage,
                onSelectPage = { idx ->
                    showPageManager = false
                    coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                },
                onAddPage = onAddPage,
                onRenamePage = onRenamePage,
                onRemovePage = onRemovePage,
                onDismiss = { showPageManager = false }
            )
        }
    }
}

@Composable
private fun WorkspaceTopBar(
    clockMillis: Long,
    currentPageTitle: String,
    pageIndex: Int,
    totalPages: Int,
    onManagePages: () -> Unit,
    onOpenWallpapers: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenGestureLab: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val timeText = remember(clockMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(clockMillis))
    }
    val dateText = remember(clockMillis) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(clockMillis))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White
                )
                Text(
                    text = "$dateText  •  $currentPageTitle (${pageIndex + 1}/$totalPages)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.80f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onManagePages,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("manage_pages_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Layers,
                        contentDescription = "Manage workspace pages",
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("open_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings and backup",
                        tint = Color.White
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            AssistChip(
                onClick = onOpenWallpapers,
                label = { Text("Wallpapers") },
                leadingIcon = {
                    Icon(Icons.Outlined.Wallpaper, null, modifier = Modifier.size(16.dp))
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                    labelColor = Color.White,
                    leadingIconContentColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("chip_wallpapers")
            )
            AssistChip(
                onClick = onOpenRecents,
                label = { Text("Recents") },
                leadingIcon = {
                    Icon(Icons.Outlined.ViewStream, null, modifier = Modifier.size(16.dp))
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                    labelColor = Color.White,
                    leadingIconContentColor = MaterialTheme.colorScheme.secondary
                ),
                modifier = Modifier.testTag("chip_recents")
            )
            AssistChip(
                onClick = onOpenGestureLab,
                label = { Text("Bridge Lab") },
                leadingIcon = {
                    Icon(Icons.Outlined.Tune, null, modifier = Modifier.size(16.dp))
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                    labelColor = Color.White,
                    leadingIconContentColor = MaterialTheme.colorScheme.tertiary
                ),
                modifier = Modifier.testTag("chip_gesture_lab")
            )
        }
    }
}

@Composable
private fun TelemetryHudStrip(
    page: Int,
    offset: Float,
    latestEvent: CumEventRecord?
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = 0.62f),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
    ) {
        val eventLabel = latestEvent?.let {
            val prog = it.progress?.let { p -> " (${String.format(Locale.US, "%.2f", p)})" }.orEmpty()
            "${it.type.name}$prog"
        } ?: "IDLE"
        Text(
            text = "HUD  page=${page + 1}  scroll=${String.format(Locale.US, "%+.3f", offset)}  evt=$eventLabel",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun EmptyWorkspacePageCard(
    pageTitle: String,
    onOpenDrawer: () -> Unit,
    onOpenWallpapers: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().padding(24.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Apps,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "$pageTitle is clear",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pin apps from the App Drawer or enjoy this page's custom wallpaper.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("empty_page_add_apps")
                    ) {
                        Text("Open Drawer")
                    }
                    OutlinedButton(onClick = onOpenWallpapers) {
                        Text("Edit Wallpaper")
                    }
                }
            }
        }
    }
}

@Composable
private fun AppDrawerOverlay(
    installedApps: List<InstalledAppInfo>,
    currentPageIndex: Int,
    currentPageTitle: String,
    loadAppIcon: suspend (String, String) -> ImageBitmap?,
    onLaunchApp: (InstalledAppInfo, SourceBounds?) -> Unit,
    onPinToPage: (InstalledAppInfo) -> Unit,
    onPinToDock: (InstalledAppInfo) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var query by remember { mutableStateOf("") }
    var menuApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val filtered = remember(installedApps, query) {
        if (query.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.drawer_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${installedApps.size} installed apps • Long-press to pin",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_app_drawer_button")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close App Drawer")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.drawer_search_placeholder)) },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .testTag("drawer_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.drawer_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).widthIn(max = 640.dp)
                ) {
                    items(filtered, key = { it.componentKey }) { app ->
                        Box {
                            AppShortcutTile(
                                label = app.label,
                                packageName = app.packageName,
                                activityName = app.activityName,
                                loadIcon = loadAppIcon,
                                onClick = { bounds -> onLaunchApp(app, bounds) },
                                onLongClick = { menuApp = app }
                            )

                            DropdownMenu(
                                expanded = menuApp?.componentKey == app.componentKey,
                                onDismissRequest = { menuApp = null }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Pin to $currentPageTitle (${currentPageIndex + 1})") },
                                    leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
                                    onClick = {
                                        onPinToPage(app)
                                        menuApp = null
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Pin to Dock") },
                                    leadingIcon = { Icon(Icons.Outlined.Add, null) },
                                    onClick = {
                                        onPinToDock(app)
                                        menuApp = null
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("App info") },
                                    leadingIcon = { Icon(Icons.Outlined.Info, null) },
                                    onClick = {
                                        onOpenAppInfo(app.packageName)
                                        menuApp = null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageManagerDialog(
    pages: List<String>,
    currentPageIndex: Int,
    onSelectPage: (Int) -> Unit,
    onAddPage: (String) -> Unit,
    onRenamePage: (Int, String) -> Unit,
    onRemovePage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var newPageTitle by remember { mutableStateOf("") }
    var renameIndex by remember { mutableStateOf<Int?>(null) }
    var renameText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Workspace Pages") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pages.forEachIndexed { index, title ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (index == currentPageIndex)
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { onSelectPage(index) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${index + 1}. $title",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                renameIndex = index
                                renameText = title
                            }
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Rename page")
                        }
                        if (pages.size > 1) {
                            IconButton(onClick = { onRemovePage(index) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove page")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newPageTitle,
                        onValueChange = { newPageTitle = it },
                        label = { Text("New page name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onAddPage(newPageTitle)
                            newPageTitle = ""
                        },
                        modifier = Modifier.testTag("add_workspace_page_button")
                    ) {
                        Text("Add")
                    }
                }

                if (renameIndex != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = renameText,
                            onValueChange = { renameText = it },
                            label = { Text("Rename page ${renameIndex!! + 1}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                onRenamePage(renameIndex!!, renameText)
                                renameIndex = null
                            }
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
