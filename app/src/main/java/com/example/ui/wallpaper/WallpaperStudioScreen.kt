package com.example.ui.wallpaper

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.launcher.WorkspacePage
import com.example.core.wallpaper.BuiltinWallpaper
import com.example.core.wallpaper.PagedWallpaperState
import com.example.core.wallpaper.WallpaperBlendMode
import com.example.core.wallpaper.WallpaperSourceType
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WallpaperStudioScreen(
    pages: List<WorkspacePage>,
    wallpaperState: PagedWallpaperState,
    resolveLocalFile: (String?) -> File?,
    onSelectBuiltin: (Int, BuiltinWallpaper) -> Unit,
    onPickPhoto: (Int, android.net.Uri) -> Unit,
    onUpdateFraming: (Int, Float?, Float?, Float?, Float?, Float?) -> Unit,
    onSetBlendMode: (WallpaperBlendMode) -> Unit,
    onSetAmbientVignette: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pageCount = pages.size.coerceAtLeast(1)
    var selectedPage by remember { mutableIntStateOf(0) }
    val previewPagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })
    val scope = rememberCoroutineScope()

    LaunchedEffect(previewPagerState.currentPage) {
        selectedPage = previewPagerState.currentPage
    }

    val safePage = selectedPage.coerceIn(0, pageCount - 1)
    val config = wallpaperState.configForPage(safePage)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickPhoto(safePage, uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("wallpaper_back_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = stringResource(R.string.wallpaper_studio_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.wallpaper_studio_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live Interactive Multi-Page Wallpaper Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .height(210.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
        ) {
            PagedWallpaperCanvas(
                currentPage = previewPagerState.currentPage,
                pageOffsetFraction = previewPagerState.currentPageOffsetFraction,
                totalPages = pageCount,
                wallpaperState = wallpaperState,
                resolveLocalFile = resolveLocalFile
            )

            HorizontalPager(
                state = previewPagerState,
                modifier = Modifier.fillMaxSize()
            ) { pIdx ->
                Box(
                    contentAlignment = Alignment.BottomStart,
                    modifier = Modifier.fillMaxSize().padding(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.56f)
                    ) {
                        Text(
                            text = "Swipe preview • Page ${pIdx + 1}: ${pages.getOrNull(pIdx)?.title ?: "Page"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Page Selector Chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
        ) {
            pages.forEachIndexed { idx, page ->
                FilterChip(
                    selected = idx == safePage,
                    onClick = {
                        selectedPage = idx
                        scope.launch { previewPagerState.animateScrollToPage(idx) }
                    },
                    label = { Text("${idx + 1}. ${page.title}") },
                    modifier = Modifier.testTag("wallpaper_page_chip_$idx")
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Source Selection Card (Built-in + Photo Picker)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Page ${safePage + 1} Artwork",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("pick_wallpaper_photo_button")
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BuiltinWallpaper.entries.forEach { builtin ->
                        val isSelected = config.sourceType == WallpaperSourceType.BUILTIN &&
                            config.builtin == builtin
                        val resId = when (builtin) {
                            BuiltinWallpaper.NEBULA -> R.drawable.img_wallpaper_nebula
                            BuiltinWallpaper.HORIZON -> R.drawable.img_wallpaper_horizon
                            BuiltinWallpaper.PRISM -> R.drawable.img_wallpaper_prism
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { onSelectBuiltin(safePage, builtin) }
                                .padding(6.dp)
                                .testTag("builtin_wallpaper_${builtin.name.lowercase()}")
                        ) {
                            Image(
                                painter = painterResource(id = resId),
                                contentDescription = builtin.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(78.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = builtin.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Per-Page Framing Sliders
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Per-Page Framing & Parallax",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(
                        onClick = {
                            onUpdateFraming(safePage, 1.10f, 0f, 0f, 0.65f, 0.24f)
                        },
                        modifier = Modifier.testTag("reset_framing_button")
                    ) {
                        Icon(Icons.Outlined.RestartAlt, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }

                FramingSliderRow(
                    label = "Zoom Scale",
                    valueText = "${String.format(Locale.US, "%.2f", config.scale)}x",
                    value = config.scale,
                    range = 1.0f..2.2f,
                    onValueChange = { onUpdateFraming(safePage, it, null, null, null, null) }
                )
                FramingSliderRow(
                    label = "Parallax Strength",
                    valueText = "${String.format(Locale.US, "%.2f", config.parallaxFactor)}x",
                    value = config.parallaxFactor,
                    range = 0.0f..1.5f,
                    onValueChange = { onUpdateFraming(safePage, null, null, null, it, null) }
                )
                FramingSliderRow(
                    label = "Horizontal Offset",
                    valueText = String.format(Locale.US, "%+.2f", config.offsetX),
                    value = config.offsetX,
                    range = -1.0f..1.0f,
                    onValueChange = { onUpdateFraming(safePage, null, it, null, null, null) }
                )
                FramingSliderRow(
                    label = "Vertical Offset",
                    valueText = String.format(Locale.US, "%+.2f", config.offsetY),
                    value = config.offsetY,
                    range = -1.0f..1.0f,
                    onValueChange = { onUpdateFraming(safePage, null, null, it, null, null) }
                )
                FramingSliderRow(
                    label = "Icon Contrast Scrim",
                    valueText = "${(config.scrimAlpha * 100).toInt()}%",
                    value = config.scrimAlpha,
                    range = 0.0f..0.75f,
                    onValueChange = { onUpdateFraming(safePage, null, null, null, null, it) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Global Transition Blend Mode
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Workspace Blend Curve",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    WallpaperBlendMode.entries.forEach { mode ->
                        FilterChip(
                            selected = wallpaperState.blendMode == mode,
                            onClick = { onSetBlendMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("blend_mode_${mode.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ambient Edge Vignette", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Softens top status bar and bottom dock readability",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = wallpaperState.ambientVignette,
                        onCheckedChange = onSetAmbientVignette,
                        modifier = Modifier.testTag("ambient_vignette_switch")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun FramingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}
