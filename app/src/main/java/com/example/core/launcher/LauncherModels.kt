package com.example.core.launcher

import com.example.core.apps.InstalledAppInfo
import kotlinx.serialization.Serializable

@Serializable
data class PinnedShortcut(
    val id: String,
    val packageName: String,
    val activityName: String,
    val label: String
)

@Serializable
data class WorkspacePage(
    val id: String,
    val title: String,
    val shortcuts: List<PinnedShortcut> = emptyList()
)

@Serializable
data class LauncherSettings(
    val gridColumns: Int = 4,
    val showIconLabels: Boolean = true,
    val useDynamicColor: Boolean = false,
    val hapticFeedback: Boolean = true
)

@Serializable
data class LauncherWorkspaceState(
    val schemaVersion: Int = 1,
    val pages: List<WorkspacePage> = emptyList(),
    val dockShortcuts: List<PinnedShortcut> = emptyList(),
    val settings: LauncherSettings = LauncherSettings()
) {
    companion object {
        fun seededFromInstalledApps(apps: List<InstalledAppInfo>): LauncherWorkspaceState {
            val dock = apps.take(4).mapIndexed { index, app ->
                PinnedShortcut(
                    id = "dock_${index}_${app.packageName}",
                    packageName = app.packageName,
                    activityName = app.activityName,
                    label = app.label
                )
            }
            val remaining = apps.drop(4)
            val page1Apps = remaining.take(12).mapIndexed { idx, app ->
                PinnedShortcut("p1_${idx}_${app.packageName}", app.packageName, app.activityName, app.label)
            }
            val page2Apps = remaining.drop(12).take(12).mapIndexed { idx, app ->
                PinnedShortcut("p2_${idx}_${app.packageName}", app.packageName, app.activityName, app.label)
            }
            val page3Apps = remaining.drop(24).take(8).mapIndexed { idx, app ->
                PinnedShortcut("p3_${idx}_${app.packageName}", app.packageName, app.activityName, app.label)
            }

            val pages = listOf(
                WorkspacePage(id = "page_1", title = "Core", shortcuts = page1Apps),
                WorkspacePage(id = "page_2", title = "Horizon", shortcuts = page2Apps),
                WorkspacePage(id = "page_3", title = "Prism", shortcuts = page3Apps)
            )
            return LauncherWorkspaceState(
                pages = pages,
                dockShortcuts = dock,
                settings = LauncherSettings()
            )
        }
    }
}
