package io.github.snowyen0909.adbinstaller

import androidx.compose.ui.graphics.ImageBitmap

enum class Connection { NotInstalled, NotRunning, Outdated, NeedsPermission, Connecting, Ready }

sealed interface Status {
    data object Waiting : Status
    data class Installing(val progress: Float) : Status
    data object Done : Status
    data class Failed(val reason: String, val detail: String?, val canRetry: Boolean = true) : Status
}

data class Item(
    val id: Long,
    val label: String,
    val packageName: String? = null,
    val version: String? = null,
    val installedVersion: String? = null,
    val isDowngrade: Boolean = false,
    val size: Long = 0,
    val splitCount: Int = 1,
    val hasObb: Boolean = false,
    val icon: ImageBitmap? = null,
    val status: Status = Status.Waiting,
)

data class UiState(
    val connection: Connection = Connection.NotRunning,
    val identity: String = "adb",
    val connectionError: String? = null,
    val items: List<Item> = emptyList(),
    val reading: Int = 0,
    val installing: Boolean = false,
    val allowDowngrade: Boolean = false,
    val allowTest: Boolean = false,
) {
    val waiting get() = items.count { it.status == Status.Waiting }
}

interface Actions {
    fun connect() {}
    fun pick() {}
    fun install() {}
    fun remove(id: Long) {}
    fun retry(id: Long) {}
    fun open(packageName: String) {}
    fun clearFinished() {}
    fun setDowngrade(value: Boolean) {}
    fun setTest(value: Boolean) {}
}
