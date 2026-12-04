package app.olauncher.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class NotesTodoRepository(private val file: File) {

    fun load(): NotesTodoState {
        if (!file.exists()) return NotesTodoState()
        return try {
            deserialize(file.readText())
        } catch (_: Exception) {
            NotesTodoState()
        }
    }

    fun save(state: NotesTodoState) {
        file.parentFile?.mkdirs()
        file.writeText(serialize(state))
    }

    fun addTodo(text: String): NotesTodoState {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return load()
        val current = load()
        val updated = current.copy(todos = listOf(TodoItem(text = trimmed)) + current.todos)
        save(updated)
        return sortTodos(updated)
    }

    fun toggleTodo(id: String): NotesTodoState {
        val current = load()
        val updated = current.copy(
            todos = current.todos.map {
                if (it.id == id) it.copy(isDone = !it.isDone) else it
            }
        )
        val sorted = sortTodos(updated)
        save(sorted)
        return sorted
    }

    fun updateTodo(id: String, newText: String): NotesTodoState {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return load()
        val current = load()
        val updated = current.copy(
            todos = current.todos.map {
                if (it.id == id) it.copy(text = trimmed) else it
            }
        )
        save(updated)
        return sortTodos(updated)
    }

    fun deleteTodo(id: String): NotesTodoState {
        val current = load()
        val updated = current.copy(todos = current.todos.filterNot { it.id == id })
        save(updated)
        return updated
    }

    fun clearCompletedTodos(): NotesTodoState {
        val current = load()
        val updated = current.copy(todos = current.todos.filterNot { it.isDone })
        save(updated)
        return updated
    }

    fun reorderTodos(orderedIds: List<String>): NotesTodoState {
        val current = load()
        val byId = current.todos.associateBy { it.id }
        val reordered = orderedIds.mapNotNull { byId[it] }
        val missing = current.todos.filter { todo -> orderedIds.none { it == todo.id } }
        val updated = sortTodos(current.copy(todos = reordered + missing))
        save(updated)
        return updated
    }

    fun upsertNote(id: String?, title: String, body: String): NotesTodoState {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.isEmpty() && cleanBody.isEmpty()) return load()
        val current = load()
        val now = System.currentTimeMillis()
        val existingIndex = if (id != null) current.notes.indexOfFirst { it.id == id } else -1
        val newList = current.notes.toMutableList()
        if (existingIndex >= 0) {
            newList[existingIndex] = newList[existingIndex].copy(
                title = cleanTitle,
                body = cleanBody,
                updatedAt = now
            )
        } else {
            newList.add(0, NoteItem(title = cleanTitle, body = cleanBody, updatedAt = now))
        }
        val sorted = current.copy(notes = newList.sortedByDescending { it.updatedAt })
        save(sorted)
        return sorted
    }

    fun deleteNote(id: String): NotesTodoState {
        val current = load()
        val updated = current.copy(notes = current.notes.filterNot { it.id == id })
        save(updated)
        return updated
    }

    private fun sortTodos(state: NotesTodoState): NotesTodoState {
        return state.copy(
            todos = state.todos.sortedBy { it.isDone }
        )
    }

    companion object {
        fun serialize(state: NotesTodoState): String {
            val root = JSONObject()
            val todosArr = JSONArray()
            state.todos.forEach { todo ->
                todosArr.put(
                    JSONObject().apply {
                        put("id", todo.id)
                        put("text", todo.text)
                        put("isDone", todo.isDone)
                        put("createdAt", todo.createdAt)
                    }
                )
            }
            val notesArr = JSONArray()
            state.notes.forEach { note ->
                notesArr.put(
                    JSONObject().apply {
                        put("id", note.id)
                        put("title", note.title)
                        put("body", note.body)
                        put("updatedAt", note.updatedAt)
                    }
                )
            }
            root.put("todos", todosArr)
            root.put("notes", notesArr)
            return root.toString()
        }

        fun deserialize(raw: String): NotesTodoState {
            if (raw.isBlank()) return NotesTodoState()
            return try {
                val root = JSONObject(raw)
                val todosArr = root.optJSONArray("todos") ?: JSONArray()
                val todos = mutableListOf<TodoItem>()
                for (i in 0 until todosArr.length()) {
                    val obj = todosArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val text = obj.optString("text")
                    if (id.isBlank() || text.isBlank()) continue
                    todos.add(
                        TodoItem(
                            id = id,
                            text = text,
                            isDone = obj.optBoolean("isDone", false),
                            createdAt = obj.optLong("createdAt", 0L)
                        )
                    )
                }

                val notesArr = root.optJSONArray("notes") ?: JSONArray()
                val notes = mutableListOf<NoteItem>()
                for (i in 0 until notesArr.length()) {
                    val obj = notesArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (id.isBlank()) continue
                    val title = obj.optString("title", "")
                    val body = obj.optString("body", "")
                    notes.add(
                        NoteItem(
                            id = id,
                            title = title,
                            body = body,
                            updatedAt = obj.optLong("updatedAt", 0L)
                        )
                    )
                }
                NotesTodoState(
                    todos = todos.sortedBy { it.isDone },
                    notes = notes.sortedByDescending { it.updatedAt }
                )
            } catch (_: Exception) {
                NotesTodoState()
            }
        }
    }
}
