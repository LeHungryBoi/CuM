package com.example.core.wallpaper

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

class PagedWallpaperRepository(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val mutex = Mutex()
    private val configFile: File get() = File(context.filesDir, "paged_wallpaper.json")
    private val assetsDir: File get() = File(context.filesDir, "wallpapers").apply { mkdirs() }

    private val _state = MutableStateFlow(PagedWallpaperState())
    val state: StateFlow<PagedWallpaperState> = _state.asStateFlow()

    suspend fun initialize() = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (configFile.exists()) {
                val loaded = runCatching {
                    json.decodeFromString<PagedWallpaperState>(configFile.readText())
                }.getOrNull()
                if (loaded != null) {
                    _state.value = loaded
                    return@withLock
                }
            }
            val initial = PagedWallpaperState()
            _state.value = initial
            persistLocked(initial)
        }
    }

    fun resolveLocalImageFile(fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val file = File(assetsDir, fileName)
        return file.takeIf { it.exists() }
    }

    suspend fun ensurePagesCount(pageCount: Int) = updateState { current ->
        val existingMap = current.pages.associateBy { it.pageIndex }
        val normalized = (0 until pageCount.coerceAtLeast(1)).map { idx ->
            existingMap[idx] ?: PageWallpaperConfig(
                pageIndex = idx,
                builtin = BuiltinWallpaper.entries[idx % BuiltinWallpaper.entries.size]
            )
        }
        current.copy(pages = normalized)
    }

    suspend fun setBuiltinWallpaper(pageIndex: Int, builtin: BuiltinWallpaper) =
        updatePageConfig(pageIndex) { config ->
            config.copy(
                sourceType = WallpaperSourceType.BUILTIN,
                builtin = builtin
            )
        }

    suspend fun importPhotoForPage(pageIndex: Int, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "page_${pageIndex}_${System.currentTimeMillis()}.jpg"
            val destination = File(assetsDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to read selected image")

            updatePageConfig(pageIndex) { config ->
                config.copy(
                    sourceType = WallpaperSourceType.LOCAL_FILE,
                    localFileName = fileName
                )
            }
        }
    }

    suspend fun updatePageFraming(
        pageIndex: Int,
        scale: Float? = null,
        offsetX: Float? = null,
        offsetY: Float? = null,
        parallaxFactor: Float? = null,
        scrimAlpha: Float? = null
    ) = updatePageConfig(pageIndex) { config ->
        config.copy(
            scale = (scale ?: config.scale).coerceIn(1.0f, 2.2f),
            offsetX = (offsetX ?: config.offsetX).coerceIn(-1.0f, 1.0f),
            offsetY = (offsetY ?: config.offsetY).coerceIn(-1.0f, 1.0f),
            parallaxFactor = (parallaxFactor ?: config.parallaxFactor).coerceIn(0.0f, 1.5f),
            scrimAlpha = (scrimAlpha ?: config.scrimAlpha).coerceIn(0.0f, 0.75f)
        )
    }

    suspend fun setBlendMode(mode: WallpaperBlendMode) = updateState { current ->
        current.copy(blendMode = mode)
    }

    suspend fun setAmbientVignette(enabled: Boolean) = updateState { current ->
        current.copy(ambientVignette = enabled)
    }

    fun exportJson(): String = json.encodeToString(_state.value)

    suspend fun importJson(rawJson: String): Result<PagedWallpaperState> = runCatching {
        val parsed = json.decodeFromString<PagedWallpaperState>(rawJson)
        updateState { parsed }
        parsed
    }

    private suspend fun updatePageConfig(
        pageIndex: Int,
        transform: (PageWallpaperConfig) -> PageWallpaperConfig
    ) = updateState { current ->
        val list = current.pages.toMutableList()
        val idx = list.indexOfFirst { it.pageIndex == pageIndex }
        if (idx >= 0) {
            list[idx] = transform(list[idx])
        } else {
            list.add(transform(current.configForPage(pageIndex)))
        }
        current.copy(pages = list.sortedBy { it.pageIndex })
    }

    private suspend fun updateState(
        transform: (PagedWallpaperState) -> PagedWallpaperState
    ) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val next = transform(_state.value)
            _state.value = next
            persistLocked(next)
        }
    }

    private fun persistLocked(value: PagedWallpaperState) {
        configFile.writeText(json.encodeToString(value))
    }
}
