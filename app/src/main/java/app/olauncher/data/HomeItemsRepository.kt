package app.olauncher.data

import org.json.JSONArray
import org.json.JSONObject

class HomeItemsRepository(private val prefs: Prefs) {

    fun loadItems(): List<HomeItem> {
        if (!prefs.homeItemsMigrated) {
            val migrated = migrateFromLegacyPrefs()
            saveItems(migrated)
            prefs.homeItemsMigrated = true
            return migrated
        }
        return deserializeItems(prefs.homeItemsJson)
    }

    fun saveItems(items: List<HomeItem>) {
        prefs.homeItemsJson = serializeItems(items)
    }

    fun addApp(item: HomeItem.AppItem): List<HomeItem> {
        val current = loadItems().toMutableList()
        current.add(item)
        saveItems(current)
        return current
    }

    fun createFolder(name: String, iconKey: String?): List<HomeItem> {
        val current = loadItems().toMutableList()
        current.add(HomeItem.FolderItem(name = name.trim(), iconKey = iconKey))
        saveItems(current)
        return current
    }

    fun updateFolder(folderId: String, name: String, iconKey: String?): List<HomeItem> {
        val current = loadItems().map { item ->
            if (item is HomeItem.FolderItem && item.id == folderId) {
                item.copy(name = name.trim(), iconKey = iconKey)
            } else {
                item
            }
        }
        saveItems(current)
        return current
    }

    fun addAppToFolder(folderId: String, app: HomeItem.AppItem): List<HomeItem> {
        val current = loadItems().map { item ->
            if (item is HomeItem.FolderItem && item.id == folderId) {
                item.copy(apps = item.apps + app)
            } else {
                item
            }
        }
        saveItems(current)
        return current
    }

    fun renameItem(itemId: String, newLabel: String, folderId: String? = null): List<HomeItem> {
        val trimmed = newLabel.trim()
        if (trimmed.isEmpty()) return loadItems()
        val current = loadItems().map { item ->
            when {
                folderId == null && item.id == itemId && item is HomeItem.AppItem ->
                    item.copy(label = trimmed)

                folderId == null && item.id == itemId && item is HomeItem.FolderItem ->
                    item.copy(name = trimmed)

                folderId != null && item is HomeItem.FolderItem && item.id == folderId ->
                    item.copy(apps = item.apps.map { child ->
                        if (child.id == itemId) child.copy(label = trimmed) else child
                    })

                else -> item
            }
        }
        saveItems(current)
        return current
    }

    fun removeItem(itemId: String, folderId: String? = null): List<HomeItem> {
        val current = if (folderId == null) {
            loadItems().filterNot { it.id == itemId }
        } else {
            loadItems().map { item ->
                if (item is HomeItem.FolderItem && item.id == folderId) {
                    item.copy(apps = item.apps.filterNot { it.id == itemId })
                } else {
                    item
                }
            }
        }
        saveItems(current)
        return current
    }

    fun moveItem(itemId: String, delta: Int): List<HomeItem> {
        val list = loadItems().toMutableList()
        val index = list.indexOfFirst { it.id == itemId }
        if (index == -1) return list
        val target = (index + delta).coerceIn(0, list.lastIndex)
        if (target == index) return list
        val moved = list.removeAt(index)
        list.add(target, moved)
        saveItems(list)
        return list
    }

    fun reorderItems(orderedIds: List<String>): List<HomeItem> {
        val current = loadItems()
        val byId = current.associateBy { it.id }
        val reordered = orderedIds.mapNotNull { byId[it] }
        val missing = current.filter { item -> orderedIds.none { it == item.id } }
        val finalList = reordered + missing
        saveItems(finalList)
        return finalList
    }

    private fun migrateFromLegacyPrefs(): List<HomeItem> {
        val count = prefs.homeAppsNum.coerceIn(0, 8)
        val result = mutableListOf<HomeItem>()
        for (i in 1..count) {
            val name = prefs.getAppName(i)
            val pkg = prefs.getAppPackage(i)
            if (name.isNotBlank() && pkg.isNotBlank()) {
                result.add(
                    HomeItem.AppItem(
                        label = name,
                        packageName = pkg,
                        activityClassName = prefs.getAppActivityClassName(i),
                        userString = prefs.getAppUser(i),
                        isShortcut = prefs.getIsShortcut(i),
                        shortcutId = prefs.getShortcutId(i),
                    )
                )
            }
        }
        return result
    }

    companion object {
        fun serializeItems(items: List<HomeItem>): String {
            val array = JSONArray()
            items.forEach { item ->
                when (item) {
                    is HomeItem.AppItem -> array.put(serializeApp(item))
                    is HomeItem.FolderItem -> {
                        val obj = JSONObject().apply {
                            put("type", "folder")
                            put("id", item.id)
                            put("name", item.name)
                            if (item.iconKey != null) put("iconKey", item.iconKey)
                            val appsArr = JSONArray()
                            item.apps.forEach { appsArr.put(serializeApp(it)) }
                            put("apps", appsArr)
                        }
                        array.put(obj)
                    }
                }
            }
            return array.toString()
        }

        fun deserializeItems(raw: String): List<HomeItem> {
            if (raw.isBlank()) return emptyList()
            return try {
                val array = JSONArray(raw)
                val list = mutableListOf<HomeItem>()
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    when (obj.optString("type")) {
                        "app" -> deserializeApp(obj)?.let { list.add(it) }
                        "folder" -> {
                            val id = obj.optString("id")
                            val name = obj.optString("name")
                            if (id.isBlank() || name.isBlank()) continue
                            val iconKey = if (obj.has("iconKey") && !obj.isNull("iconKey")) {
                                obj.optString("iconKey").takeIf { it.isNotBlank() }
                            } else null
                            val appsArr = obj.optJSONArray("apps") ?: JSONArray()
                            val apps = mutableListOf<HomeItem.AppItem>()
                            for (j in 0 until appsArr.length()) {
                                appsArr.optJSONObject(j)?.let { appObj ->
                                    deserializeApp(appObj)?.let { apps.add(it) }
                                }
                            }
                            list.add(HomeItem.FolderItem(id = id, name = name, iconKey = iconKey, apps = apps))
                        }
                    }
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun serializeApp(item: HomeItem.AppItem): JSONObject {
            return JSONObject().apply {
                put("type", "app")
                put("id", item.id)
                put("label", item.label)
                put("packageName", item.packageName)
                if (item.activityClassName != null) put("activityClassName", item.activityClassName)
                put("userString", item.userString)
                put("isShortcut", item.isShortcut)
                put("shortcutId", item.shortcutId)
            }
        }

        private fun deserializeApp(obj: JSONObject): HomeItem.AppItem? {
            val id = obj.optString("id").ifBlank { return null }
            val label = obj.optString("label").ifBlank { return null }
            val pkg = obj.optString("packageName").ifBlank { return null }
            val activity = if (obj.has("activityClassName") && !obj.isNull("activityClassName")) {
                obj.optString("activityClassName").takeIf { it.isNotBlank() }
            } else null
            return HomeItem.AppItem(
                id = id,
                label = label,
                packageName = pkg,
                activityClassName = activity,
                userString = obj.optString("userString", ""),
                isShortcut = obj.optBoolean("isShortcut", false),
                shortcutId = obj.optString("shortcutId", "")
            )
        }
    }
}
