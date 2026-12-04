package app.olauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import app.olauncher.data.NotesTodoRepository
import app.olauncher.databinding.FragmentNoteEditorBinding
import app.olauncher.helper.hideKeyboard
import app.olauncher.helper.showKeyboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class NoteEditorFragment : BaseFragment() {

    private lateinit var repo: NotesTodoRepository
    private var _binding: FragmentNoteEditorBinding? = null
    private val binding get() = _binding!!

    private var noteId: String? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentNoteEditorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = NotesTodoRepository(File(requireContext().filesDir, "notes_todo.json"))
        noteId = arguments?.getString(ARG_NOTE_ID)

        binding.btnDeleteNote.isVisible = noteId != null

        if (noteId != null) {
            viewLifecycleOwner.lifecycleScope.launch {
                val note = withContext(Dispatchers.IO) {
                    repo.load().notes.find { it.id == noteId }
                }
                if (note != null) {
                    binding.etNoteTitle.setText(note.title)
                    binding.etNoteBody.setText(note.body)
                    binding.etNoteBody.setSelection(note.body.length)
                }
            }
        } else {
            binding.etNoteTitle.requestFocus()
            binding.etNoteTitle.showKeyboard()
        }

        binding.btnCancelNote.setOnClickListener {
            binding.root.hideKeyboard()
            findNavController().popBackStack()
        }

        binding.btnSaveNote.setOnClickListener {
            val title = binding.etNoteTitle.text?.toString().orEmpty()
            val body = binding.etNoteBody.text?.toString().orEmpty()
            binding.root.hideKeyboard()
            viewLifecycleOwner.lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    repo.upsertNote(noteId, title, body)
                }
                findNavController().popBackStack()
            }
        }

        binding.btnDeleteNote.setOnClickListener {
            val targetId = noteId ?: return@setOnClickListener
            binding.root.hideKeyboard()
            viewLifecycleOwner.lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    repo.deleteNote(targetId)
                }
                findNavController().popBackStack()
            }
        }
    }

    override fun onStop() {
        binding.root.hideKeyboard()
        super.onStop()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_NOTE_ID = "note_id"
    }
}
