package app.olauncher.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.R
import app.olauncher.data.NoteItem
import app.olauncher.databinding.ItemNoteBinding

class NotesAdapter(
    private val onClick: (NoteItem) -> Unit,
    private val onLongClick: (View, NoteItem) -> Unit,
) : RecyclerView.Adapter<NotesAdapter.Holder>() {

    private var items: List<NoteItem> = emptyList()

    fun submit(list: List<NoteItem>) {
        items = list
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemNoteBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position])
    }

    inner class Holder(private val binding: ItemNoteBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: NoteItem) {
            binding.tvNoteTitle.text = item.title.ifBlank {
                binding.root.context.getString(R.string.untitled_note)
            }
            binding.tvNotePreview.isVisible = item.body.isNotBlank()
            binding.tvNotePreview.text = item.body
            binding.root.setOnClickListener { onClick(item) }
            binding.root.setOnLongClickListener {
                onLongClick(it, item)
                true
            }
        }
    }
}
