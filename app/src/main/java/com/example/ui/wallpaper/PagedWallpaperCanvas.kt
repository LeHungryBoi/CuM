package com.example.ui.wallpaper

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.example.R
import com.example.core.wallpaper.BuiltinWallpaper
import com.example.core.wallpaper.PageWallpaperConfig
import com.example.core.wallpaper.PagedWallpaperState
import com.example.core.wallpaper.WallpaperBlendMode
import com.example.core.wallpaper.WallpaperSourceType
import java.io.File
import kotlin.math.abs

@Composable
fun PagedWallpaperCanvas(
    currentPage: Int,
    pageOffsetFraction: Float,
    totalPages: Int,
    wallpaperState: PagedWallpaperState,
    resolveLocalFile: (String?) -> File?,
    modifier: Modifier = Modifier
) {
    val continuousPosition = (currentPage + pageOffsetFraction).coerceIn(0f, (totalPages - 1).coerceAtLeast(0).toFloat())

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(Color(0xFF070910))) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val baseIndex = continuousPosition.toInt().coerceIn(0, (totalPages - 1).coerceAtLeast(0))
        val nextIndex = (baseIndex + 1).coerceAtMost((totalPages - 1).coerceAtLeast(0))
        val fraction = (continuousPosition - baseIndex).coerceIn(0f, 1f)

        val currentConfig = wallpaperState.configForPage(baseIndex)
        val nextConfig = wallpaperState.configForPage(nextIndex)

        if (baseIndex == nextIndex || fraction <= 0.001f) {
            RenderWallpaperLayer(
                config = currentConfig,
                pageDelta = 0f,
                alpha = 1f,
                blendMode = wallpaperState.blendMode,
                viewportWidthPx = widthPx,
                viewportHeightPx = heightPx,
                resolveLocalFile = resolveLocalFile
            )
        } else {
            val currentAlpha = when (wallpaperState.blendMode) {
                WallpaperBlendMode.PARALLAX_SLIDE -> 1f - (fraction * 0.85f)
                WallpaperBlendMode.CROSSFADE_BLEND -> 1f - fraction
                WallpaperBlendMode.DEPTH_ZOOM -> 1f - fraction
            }
            val nextAlpha = when (wallpaperState.blendMode) {
                WallpaperBlendMode.PARALLAX_SLIDE -> (fraction * 1.1f).coerceIn(0f, 1f)
                WallpaperBlendMode.CROSSFADE_BLEND -> fraction
                WallpaperBlendMode.DEPTH_ZOOM -> fraction
            }

            RenderWallpaperLayer(
                config = currentConfig,
                pageDelta = -fraction,
                alpha = currentAlpha,
                blendMode = wallpaperState.blendMode,
                viewportWidthPx = widthPx,
                viewportHeightPx = heightPx,
                resolveLocalFile = resolveLocalFile
            )

            RenderWallpaperLayer(
                config = nextConfig,
                pageDelta = 1f - fraction,
                alpha = nextAlpha,
                blendMode = wallpaperState.blendMode,
                viewportWidthPx = widthPx,
                viewportHeightPx = heightPx,
                resolveLocalFile = resolveLocalFile
            )
        }

        if (wallpaperState.ambientVignette) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.34f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.56f)
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun RenderWallpaperLayer(
    config: PageWallpaperConfig,
    pageDelta: Float,
    alpha: Float,
    blendMode: WallpaperBlendMode,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    resolveLocalFile: (String?) -> File?
) {
    val distance = abs(pageDelta).coerceIn(0f, 1f)
    val parallaxShiftX = when (blendMode) {
        WallpaperBlendMode.PARALLAX_SLIDE -> pageDelta * viewportWidthPx * 0.36f * config.parallaxFactor
        WallpaperBlendMode.CROSSFADE_BLEND -> pageDelta * viewportWidthPx * 0.10f * config.parallaxFactor
        WallpaperBlendMode.DEPTH_ZOOM -> pageDelta * viewportWidthPx * 0.16f * config.parallaxFactor
    }
    val depthScaleBoost = when (blendMode) {
        WallpaperBlendMode.DEPTH_ZOOM -> (1f - distance) * 0.08f
        else -> 0f
    }
    val effectiveScale = config.scale + depthScaleBoost

    val layerModifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            this.alpha = alpha.coerceIn(0f, 1f)
            scaleX = effectiveScale
            scaleY = effectiveScale
            translationX = parallaxShiftX + (config.offsetX * viewportWidthPx * 0.18f)
            translationY = config.offsetY * viewportHeightPx * 0.18f
        }

    Box(modifier = Modifier.fillMaxSize()) {
        val localFile = if (config.sourceType == WallpaperSourceType.LOCAL_FILE) {
            resolveLocalFile(config.localFileName)
        } else null

        if (localFile != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(localFile)
                    .build(),
                contentDescription = "Page ${config.pageIndex + 1} custom wallpaper",
                contentScale = ContentScale.Crop,
                modifier = layerModifier
            )
        } else {
            val resId = when (config.builtin) {
                BuiltinWallpaper.NEBULA -> R.drawable.img_wallpaper_nebula
                BuiltinWallpaper.HORIZON -> R.drawable.img_wallpaper_horizon
                BuiltinWallpaper.PRISM -> R.drawable.img_wallpaper_prism
            }
            Image(
                painter = painterResource(id = resId),
                contentDescription = "Page ${config.pageIndex + 1} ${config.builtin.displayName} wallpaper",
                contentScale = ContentScale.Crop,
                modifier = layerModifier
            )
        }

        if (config.scrimAlpha > 0.01f && alpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (config.scrimAlpha * alpha).coerceIn(0f, 0.8f)))
            )
        }
    }
}
