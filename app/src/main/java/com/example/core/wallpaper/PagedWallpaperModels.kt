package com.example.core.wallpaper

import kotlinx.serialization.Serializable

@Serializable
enum class BuiltinWallpaper(val displayName: String) {
    NEBULA("Cosmic Nebula"),
    HORIZON("Basalt Horizon"),
    PRISM("Obsidian Prism")
}

@Serializable
enum class WallpaperSourceType {
    BUILTIN,
    LOCAL_FILE
}

@Serializable
enum class WallpaperBlendMode(val label: String) {
    PARALLAX_SLIDE("Parallax Slide"),
    CROSSFADE_BLEND("Crossfade Blend"),
    DEPTH_ZOOM("Depth Zoom")
}

@Serializable
data class PageWallpaperConfig(
    val pageIndex: Int,
    val sourceType: WallpaperSourceType = WallpaperSourceType.BUILTIN,
    val builtin: BuiltinWallpaper = BuiltinWallpaper.NEBULA,
    val localFileName: String? = null,
    val scale: Float = 1.08f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val parallaxFactor: Float = 0.65f,
    val scrimAlpha: Float = 0.24f
)

@Serializable
data class PagedWallpaperState(
    val schemaVersion: Int = 1,
    val blendMode: WallpaperBlendMode = WallpaperBlendMode.PARALLAX_SLIDE,
    val ambientVignette: Boolean = true,
    val pages: List<PageWallpaperConfig> = defaultPages()
) {
    fun configForPage(pageIndex: Int): PageWallpaperConfig {
        return pages.firstOrNull { it.pageIndex == pageIndex }
            ?: PageWallpaperConfig(
                pageIndex = pageIndex,
                builtin = BuiltinWallpaper.entries[pageIndex % BuiltinWallpaper.entries.size]
            )
    }

    companion object {
        fun defaultPages(): List<PageWallpaperConfig> = listOf(
            PageWallpaperConfig(
                pageIndex = 0,
                builtin = BuiltinWallpaper.NEBULA,
                scale = 1.10f,
                parallaxFactor = 0.65f,
                scrimAlpha = 0.22f
            ),
            PageWallpaperConfig(
                pageIndex = 1,
                builtin = BuiltinWallpaper.HORIZON,
                scale = 1.12f,
                parallaxFactor = 0.72f,
                scrimAlpha = 0.26f
            ),
            PageWallpaperConfig(
                pageIndex = 2,
                builtin = BuiltinWallpaper.PRISM,
                scale = 1.10f,
                parallaxFactor = 0.68f,
                scrimAlpha = 0.22f
            )
        )
    }
}
