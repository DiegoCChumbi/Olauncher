package app.olauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class NotesTodoRepositoryTest {

    @Test
    fun todoCrud_togglesSortsAndClearsCompleted() {
        val tempFile = Files.createTempFile("notes_todo_test", ".json").toFile()
        tempFile.deleteOnExit()
        val repo = NotesTodoRepository(tempFile)

        repo.addTodo("First")
        repo.addTodo("Second")
        val afterAdd = repo.load()
        assertEquals(2, afterAdd.todos.size)

        val firstId = afterAdd.todos.first { it.text == "First" }.id
        val afterToggle = repo.toggleTodo(firstId)
        assertTrue(afterToggle.todos.last().isDone)
        assertFalse(afterToggle.todos.first().isDone)

        val afterClear = repo.clearCompletedTodos()
        assertEquals(1, afterClear.todos.size)
        assertEquals("Second", afterClear.todos[0].text)
    }

    @Test
    fun noteCrud_createsUpdatesAndDeletes() {
        val tempFile = Files.createTempFile("notes_test", ".json").toFile()
        tempFile.deleteOnExit()
        val repo = NotesTodoRepository(tempFile)

        val created = repo.upsertNote(null, "Ideas", "Build multi-screen launcher")
        assertEquals(1, created.notes.size)
        val noteId = created.notes[0].id

        val updated = repo.upsertNote(noteId, "Ideas v2", "Updated body")
        assertEquals(1, updated.notes.size)
        assertEquals("Ideas v2", updated.notes[0].title)
        assertEquals("Updated body", updated.notes[0].body)

        val afterDelete = repo.deleteNote(noteId)
        assertTrue(afterDelete.notes.isEmpty())
    }

    @Test
    fun reorderTodos_persistsManualOrderOfPendingItems() {
        val tempFile = Files.createTempFile("notes_reorder_test", ".json").toFile()
        tempFile.deleteOnExit()
        val repo = NotesTodoRepository(tempFile)

        repo.addTodo("A")
        repo.addTodo("B")
        repo.addTodo("C")
        val initial = repo.load().todos
        val reversedIds = initial.reversed().map { it.id }

        val reordered = repo.reorderTodos(reversedIds)
        assertEquals(reversedIds, reordered.todos.map { it.id })
        assertEquals(reversedIds, repo.load().todos.map { it.id })
    }
}
