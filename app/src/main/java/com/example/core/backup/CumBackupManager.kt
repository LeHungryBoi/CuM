package com.example.core.backup

import android.content.Context
import android.net.Uri
import com.example.core.events.GestureLabConfig
import com.example.core.launcher.LauncherWorkspaceRepository
import com.example.core.launcher.LauncherWorkspaceState
import com.example.core.wallpaper.PagedWallpaperRepository
import com.example.core.wallpaper.PagedWallpaperState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CumUnifiedBackupBundle(
    val bundleVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val launcherWorkspace: LauncherWorkspaceState,
    val pagedWallpaper: PagedWallpaperState,
    val gestureLab: GestureLabConfig? = null
)

class CumBackupManager(
    private val context: Context,
    private val launcherRepo: LauncherWorkspaceRepository,
    private val wallpaperRepo: PagedWallpaperRepository
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportUnifiedBundle(uri: Uri, gestureConfig: GestureLabConfig): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bundle = CumUnifiedBackupBundle(
                    launcherWorkspace = launcherRepo.state.value,
                    pagedWallpaper = wallpaperRepo.state.value,
                    gestureLab = gestureConfig
                )
                writeTextToUri(uri, json.encodeToString(bundle))
            }
        }

    suspend fun exportLauncherOnly(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            writeTextToUri(uri, launcherRepo.exportJson())
        }
    }

    suspend fun exportWallpaperOnly(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            writeTextToUri(uri, wallpaperRepo.exportJson())
        }
    }

    suspend fun importFromUri(
        uri: Uri,
        onGestureConfigRestored: (GestureLabConfig) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = readTextFromUri(uri)
            if (raw.contains("\"launcherWorkspace\"") && raw.contains("\"pagedWallpaper\"")) {
                val bundle = json.decodeFromString<CumUnifiedBackupBundle>(raw)
                launcherRepo.importJson(json.encodeToString(bundle.launcherWorkspace)).getOrThrow()
                wallpaperRepo.importJson(json.encodeToString(bundle.pagedWallpaper)).getOrThrow()
                bundle.gestureLab?.let(onGestureConfigRestored)
                "Restored full CuM bundle (Launcher + Paged-Wallpaper)"
            } else if (raw.contains("\"pages\"") && raw.contains("\"dockShortcuts\"")) {
                launcherRepo.importJson(raw).getOrThrow()
                "Restored Launcher workspace config"
            } else if (raw.contains("\"blendMode\"") && raw.contains("\"pages\"")) {
                wallpaperRepo.importJson(raw).getOrThrow()
                "Restored Paged-Wallpaper config"
            } else {
                error("Unrecognized CuM backup file format")
            }
        }
    }

    private fun writeTextToUri(uri: Uri, content: String) {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.bufferedWriter().use { it.write(content) }
        } ?: error("Cannot open destination URI for writing")
    }

    private fun readTextFromUri(uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader().readText()
        } ?: error("Cannot open backup URI for reading")
    }
}
