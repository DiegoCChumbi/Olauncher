package app.olauncher.data

import org.json.JSONArray
import org.json.JSONObject

class WidgetRepository(private val prefs: Prefs) {

    fun loadWidgets(): List<WidgetItem> = deserialize(prefs.widgetsJson)

    fun saveWidgets(items: List<WidgetItem>) {
        prefs.widgetsJson = serialize(items)
    }

    fun addWidget(appWidgetId: Int, heightDp: Int = 220): List<WidgetItem> {
        val current = loadWidgets().toMutableList()
        if (current.none { it.appWidgetId == appWidgetId }) {
            current.add(WidgetItem(appWidgetId, heightDp.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP)))
            saveWidgets(current)
        }
        return current
    }

    fun removeWidget(appWidgetId: Int): List<WidgetItem> {
        val current = loadWidgets().filterNot { it.appWidgetId == appWidgetId }
        saveWidgets(current)
        return current
    }

    fun adjustHeight(appWidgetId: Int, deltaDp: Int): List<WidgetItem> {
        val current = loadWidgets().map {
            if (it.appWidgetId == appWidgetId) {
                it.copy(heightDp = (it.heightDp + deltaDp).coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP))
            } else {
                it
            }
        }
        saveWidgets(current)
        return current
    }

    fun moveWidget(appWidgetId: Int, delta: Int): List<WidgetItem> {
        val list = loadWidgets().toMutableList()
        val index = list.indexOfFirst { it.appWidgetId == appWidgetId }
        if (index == -1) return list
        val target = (index + delta).coerceIn(0, list.lastIndex)
        if (target == index) return list
        val moved = list.removeAt(index)
        list.add(target, moved)
        saveWidgets(list)
        return list
    }

    companion object {
        const val MIN_HEIGHT_DP = 100
        const val MAX_HEIGHT_DP = 560

        fun serialize(items: List<WidgetItem>): String {
            val array = JSONArray()
            items.forEach { item ->
                array.put(
                    JSONObject().apply {
                        put("appWidgetId", item.appWidgetId)
                        put("heightDp", item.heightDp)
                    }
                )
            }
            return array.toString()
        }

        fun deserialize(raw: String): List<WidgetItem> {
            if (raw.isBlank()) return emptyList()
            return try {
                val array = JSONArray(raw)
                val list = mutableListOf<WidgetItem>()
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optInt("appWidgetId", -1)
                    if (id <= 0) continue
                    val height = obj.optInt("heightDp", 220).coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP)
                    list.add(WidgetItem(appWidgetId = id, heightDp = height))
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
