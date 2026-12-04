package app.olauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.R
import app.olauncher.data.NoteItem
import app.olauncher.data.NotesTodoRepository
import app.olauncher.data.NotesTodoState
import app.olauncher.data.TodoItem
import app.olauncher.databinding.FragmentNotesTodoBinding
import app.olauncher.helper.createDialog
import app.olauncher.helper.dpToPx
import app.olauncher.helper.getColorFromAttr
import app.olauncher.helper.showPopupMenu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class NotesTodoFragment : BaseFragment() {

    private lateinit var repo: NotesTodoRepository
    private lateinit var todoAdapter: TodoAdapter
    private lateinit var notesAdapter: NotesAdapter
    private lateinit var todoTouchHelper: ItemTouchHelper

    private var _binding: FragmentNotesTodoBinding? = null
    private val binding get() = _binding!!

    private var showingTodos = true
    private var hasCompletedTodos = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentNotesTodoBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = NotesTodoRepository(File(requireContext().filesDir, "notes_todo.json"))

        setupAdapters()
        setupListeners()
        updateTabState()
        loadData()
    }

    override fun onResume() {
        super.onResume()
        loadData()
    }

    private fun setupAdapters() {
        todoAdapter = TodoAdapter(
            onToggle = { item ->
                runRepo { repo.toggleTodo(item.id) }
            },
            onLongClick = { anchor, item ->
                showTodoMenu(anchor, item)
            },
            onStartDrag = { holder ->
                todoTouchHelper.startDrag(holder)
            }
        )
        binding.rvTodos.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTodos.adapter = todoAdapter

        todoTouchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN,
            0
        ) {
            override fun isLongPressDragEnabled(): Boolean = false

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder,
            ): Boolean = todoAdapter.onItemMove(
                viewHolder.bindingAdapterPosition,
                target.bindingAdapterPosition
            )

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit

            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                runRepo { repo.reorderTodos(todoAdapter.currentTodoIds()) }
            }
        })
        todoTouchHelper.attachToRecyclerView(binding.rvTodos)

        notesAdapter = NotesAdapter(
            onClick = { note -> openNoteEditor(note) },
            onLongClick = { anchor, note -> showNoteMenu(anchor, note) }
        )
        binding.rvNotes.layoutManager = LinearLayoutManager(requireContext())
        binding.rvNotes.adapter = notesAdapter
    }

    private fun setupListeners() {
        binding.tabTodos.setOnClickListener {
            showingTodos = true
            updateTabState()
        }
        binding.tabNotes.setOnClickListener {
            showingTodos = false
            updateTabState()
        }

        binding.btnAddTodo.setOnClickListener { submitNewTodo() }
        binding.etNewTodo.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitNewTodo()
                true
            } else {
                false
            }
        }
        binding.tvClearCompleted.setOnClickListener {
            runRepo { repo.clearCompletedTodos() }
        }
        binding.btnNewNote.setOnClickListener {
            openNoteEditor(null)
        }
    }

    private fun submitNewTodo() {
        val text = binding.etNewTodo.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return
        binding.etNewTodo.setText("")
        runRepo { repo.addTodo(text) }
    }

    private fun updateTabState() {
        binding.todosSection.isVisible = showingTodos
        binding.notesSection.isVisible = !showingTodos
        binding.tabTodos.alpha = if (showingTodos) 1.0f else 0.45f
        binding.tabNotes.alpha = if (!showingTodos) 1.0f else 0.45f
        updateClearButtonVisibility()
    }

    private fun updateClearButtonVisibility() {
        val show = showingTodos && hasCompletedTodos
        binding.tvClearCompleted.isEnabled = show
        binding.tvClearCompleted.animate().cancel()
        if (show) {
            binding.tvClearCompleted.visibility = View.VISIBLE
            binding.tvClearCompleted.animate()
                .alpha(0.75f)
                .setDuration(160L)
                .start()
        } else {
            binding.tvClearCompleted.animate()
                .alpha(0f)
                .setDuration(140L)
                .withEndAction {
                    _binding?.tvClearCompleted?.visibility = View.INVISIBLE
                }
                .start()
        }
    }

    private fun loadData() {
        runRepo { repo.load() }
    }

    private fun runRepo(block: () -> NotesTodoState) {
        viewLifecycleOwner.lifecycleScope.launch {
            val state = withContext(Dispatchers.IO) { block() }
            renderState(state)
        }
    }

    private fun renderState(state: NotesTodoState) {
        todoAdapter.submit(state.todos)
        binding.tvEmptyTodos.isVisible = state.todos.isEmpty()
        hasCompletedTodos = state.todos.any { it.isDone }
        updateClearButtonVisibility()

        notesAdapter.submit(state.notes)
        binding.tvEmptyNotes.isVisible = state.notes.isEmpty()
    }

    private fun showTodoMenu(anchor: View, item: TodoItem) {
        anchor.showPopupMenu(
            configure = { menu ->
                menu.add(0, 1, 0, R.string.edit)
                menu.add(0, 2, 1, R.string.delete_item)
            },
            onItemClick = { menuItem ->
                when (menuItem.itemId) {
                    1 -> showEditTodoDialog(item)
                    2 -> runRepo { repo.deleteTodo(item.id) }
                }
            }
        )
    }

    private fun showEditTodoDialog(item: TodoItem) {
        val input = EditText(requireContext()).apply {
            setText(item.text)
            setSelection(item.text.length)
            setTextColor(requireContext().getColorFromAttr(R.attr.primaryColor))
            setPadding(20.dpToPx(), 12.dpToPx(), 20.dpToPx(), 12.dpToPx())
        }
        requireContext().createDialog(
            title = R.string.edit,
            action = R.string.save,
            onAction = {
                val text = input.text?.toString()?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    runRepo { repo.updateTodo(item.id, text) }
                }
            },
            content = { input }
        ).showRespectingStatusBar()
    }

    private fun showNoteMenu(anchor: View, note: NoteItem) {
        anchor.showPopupMenu(
            configure = { menu ->
                menu.add(0, 1, 0, R.string.edit)
                menu.add(0, 2, 1, R.string.delete_item)
            },
            onItemClick = { menuItem ->
                when (menuItem.itemId) {
                    1 -> openNoteEditor(note)
                    2 -> runRepo { repo.deleteNote(note.id) }
                }
            }
        )
    }

    private fun openNoteEditor(existing: NoteItem?) {
        val args = bundleOf(NoteEditorFragment.ARG_NOTE_ID to existing?.id)
        try {
            findNavController().navigate(R.id.noteEditorFragment, args)
        } catch (_: Exception) {
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
