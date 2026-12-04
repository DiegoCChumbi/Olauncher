package app.olauncher.data

import java.util.UUID

sealed class HomeItem {
    abstract val id: String

    data class AppItem(
        override val id: String = UUID.randomUUID().toString(),
        val label: String,
        val packageName: String,
        val activityClassName: String? = null,
        val userString: String = "",
        val isShortcut: Boolean = false,
        val shortcutId: String = "",
    ) : HomeItem()

    data class FolderItem(
        override val id: String = UUID.randomUUID().toString(),
        val name: String,
        val iconKey: String? = null,
        val apps: List<AppItem> = emptyList(),
    ) : HomeItem()
}
