package com.example.core.launcher

import android.content.Context
import com.example.core.apps.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class LauncherWorkspaceRepository(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val mutex = Mutex()
    private val storageFile: File get() = File(context.filesDir, "launcher_workspace.json")

    private val _state = MutableStateFlow(LauncherWorkspaceState())
    val state: StateFlow<LauncherWorkspaceState> = _state.asStateFlow()

    suspend fun initialize(installedApps: List<InstalledAppInfo>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (storageFile.exists()) {
                val loaded = runCatching {
                    json.decodeFromString<LauncherWorkspaceState>(storageFile.readText())
                }.getOrNull()
                if (loaded != null && loaded.pages.isNotEmpty()) {
                    _state.value = loaded
                    return@withLock
                }
            }
            val seeded = LauncherWorkspaceState.seededFromInstalledApps(installedApps)
            _state.value = seeded
            persistLocked(seeded)
        }
    }

    suspend fun addPage(title: String) = updateState { current ->
        val cleanTitle = title.trim().ifEmpty { "Verse ${current.pages.size + 1}" }
        val newPage = WorkspacePage(
            id = "page_${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle
        )
        current.copy(pages = current.pages + newPage)
    }

    suspend fun renamePage(pageIndex: Int, title: String) = updateState { current ->
        if (pageIndex !in current.pages.indices) return@updateState current
        val cleanTitle = title.trim().ifEmpty { return@updateState current }
        val updated = current.pages.toMutableList()
        updated[pageIndex] = updated[pageIndex].copy(title = cleanTitle)
        current.copy(pages = updated)
    }

    suspend fun removePage(pageIndex: Int) = updateState { current ->
        if (current.pages.size <= 1 || pageIndex !in current.pages.indices) return@updateState current
        val updated = current.pages.toMutableList().apply { removeAt(pageIndex) }
        current.copy(pages = updated)
    }

    suspend fun pinAppToPage(pageIndex: Int, app: InstalledAppInfo) = updateState { current ->
        if (pageIndex !in current.pages.indices) return@updateState current
        val updatedPages = current.pages.toMutableList()
        val page = updatedPages[pageIndex]
        if (page.shortcuts.any { it.packageName == app.packageName && it.activityName == app.activityName }) {
            return@updateState current
        }
        val shortcut = PinnedShortcut(
            id = "${page.id}_${UUID.randomUUID().toString().take(6)}",
            packageName = app.packageName,
            activityName = app.activityName,
            label = app.label
        )
        updatedPages[pageIndex] = page.copy(shortcuts = page.shortcuts + shortcut)
        current.copy(pages = updatedPages)
    }

    suspend fun removeShortcutFromPage(pageIndex: Int, shortcutId: String) = updateState { current ->
        if (pageIndex !in current.pages.indices) return@updateState current
        val updatedPages = current.pages.toMutableList()
        val page = updatedPages[pageIndex]
        updatedPages[pageIndex] = page.copy(
            shortcuts = page.shortcuts.filterNot { it.id == shortcutId }
        )
        current.copy(pages = updatedPages)
    }

    suspend fun pinAppToDock(app: InstalledAppInfo) = updateState { current ->
        if (current.dockShortcuts.any { it.packageName == app.packageName && it.activityName == app.activityName }) {
            return@updateState current
        }
        val next = if (current.dockShortcuts.size >= 5) {
            current.dockShortcuts.drop(1)
        } else {
            current.dockShortcuts
        }
        val shortcut = PinnedShortcut(
            id = "dock_${UUID.randomUUID().toString().take(6)}",
            packageName = app.packageName,
            activityName = app.activityName,
            label = app.label
        )
        current.copy(dockShortcuts = next + shortcut)
    }

    suspend fun removeDockShortcut(shortcutId: String) = updateState { current ->
        current.copy(dockShortcuts = current.dockShortcuts.filterNot { it.id == shortcutId })
    }

    suspend fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) = updateState { current ->
        current.copy(settings = transform(current.settings))
    }

    fun exportJson(): String = json.encodeToString(_state.value)

    suspend fun importJson(rawJson: String): Result<LauncherWorkspaceState> = runCatching {
        val parsed = json.decodeFromString<LauncherWorkspaceState>(rawJson)
        require(parsed.pages.isNotEmpty()) { "Workspace backup must contain at least one page." }
        updateState { parsed }
        parsed
    }

    private suspend fun updateState(
        transform: (LauncherWorkspaceState) -> LauncherWorkspaceState
    ) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val next = transform(_state.value)
            _state.value = next
            persistLocked(next)
        }
    }

    private fun persistLocked(value: LauncherWorkspaceState) {
        storageFile.writeText(json.encodeToString(value))
    }
}
