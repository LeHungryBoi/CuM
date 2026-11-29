package com.example.core.recents

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class RecentTaskSession(
    val packageName: String,
    val activityName: String,
    val label: String,
    val lastActiveMillis: Long,
    val launchCount: Int = 1,
    val isLocked: Boolean = false,
    val originPageName: String = "Workspace"
) {
    val key: String get() = "$packageName/$activityName"
}

@Serializable
private data class RecentTasksStore(
    val sessions: List<RecentTaskSession> = emptyList()
)

class RecentTasksRepository(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private val mutex = Mutex()
    private val storageFile: File get() = File(context.filesDir, "recent_tasks.json")

    private val _sessions = MutableStateFlow<List<RecentTaskSession>>(emptyList())
    val sessions: StateFlow<List<RecentTaskSession>> = _sessions.asStateFlow()

    suspend fun initialize() = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (storageFile.exists()) {
                val loaded = runCatching {
                    json.decodeFromString<RecentTasksStore>(storageFile.readText()).sessions
                }.getOrNull()
                if (loaded != null) {
                    _sessions.value = loaded.sortedByDescending { it.lastActiveMillis }
                }
            }
        }
    }

    suspend fun recordLaunch(
        packageName: String,
        activityName: String,
        label: String,
        originPageName: String
    ) = updateSessions { current ->
        val key = "$packageName/$activityName"
        val existing = current.firstOrNull { it.key == key }
        val updated = RecentTaskSession(
            packageName = packageName,
            activityName = activityName,
            label = label,
            lastActiveMillis = System.currentTimeMillis(),
            launchCount = (existing?.launchCount ?: 0) + 1,
            isLocked = existing?.isLocked ?: false,
            originPageName = originPageName
        )
        (listOf(updated) + current.filterNot { it.key == key }).take(24)
    }

    suspend fun toggleLock(sessionKey: String) = updateSessions { current ->
        current.map { session ->
            if (session.key == sessionKey) session.copy(isLocked = !session.isLocked) else session
        }
    }

    suspend fun dismissSession(sessionKey: String) = updateSessions { current ->
        current.filterNot { it.key == sessionKey }
    }

    suspend fun clearUnlocked() = updateSessions { current ->
        current.filter { it.isLocked }
    }

    private suspend fun updateSessions(
        transform: (List<RecentTaskSession>) -> List<RecentTaskSession>
    ) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val next = transform(_sessions.value)
            _sessions.value = next
            storageFile.writeText(json.encodeToString(RecentTasksStore(next)))
        }
    }
}
