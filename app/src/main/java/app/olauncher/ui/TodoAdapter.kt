package app.olauncher.ui

import android.annotation.SuppressLint
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.data.TodoItem
import app.olauncher.databinding.ItemTodoBinding
import java.util.Collections

class TodoAdapter(
    private val onToggle: (TodoItem) -> Unit,
    private val onLongClick: (View, TodoItem) -> Unit,
    private val onStartDrag: (RecyclerView.ViewHolder) -> Unit,
) : RecyclerView.Adapter<TodoAdapter.Holder>() {

    private var items: MutableList<TodoItem> = mutableListOf()

    fun submit(list: List<TodoItem>) {
        items = list.toMutableList()
        notifyDataSetChanged()
    }

    fun onItemMove(fromPosition: Int, toPosition: Int): Boolean {
        if (fromPosition !in items.indices || toPosition !in items.indices) return false
        if (items[fromPosition].isDone || items[toPosition].isDone) return false
        Collections.swap(items, fromPosition, toPosition)
        notifyItemMoved(fromPosition, toPosition)
        return true
    }

    fun currentTodoIds(): List<String> = items.map { it.id }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemTodoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position])
    }

    inner class Holder(private val binding: ItemTodoBinding) : RecyclerView.ViewHolder(binding.root) {
        @SuppressLint("ClickableViewAccessibility")
        fun bind(item: TodoItem) {
            binding.tvTodoCheck.text = if (item.isDone) "✓" else "○"
            binding.tvTodoText.text = item.text
            binding.tvTodoText.paintFlags = if (item.isDone) {
                binding.tvTodoText.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                binding.tvTodoText.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
            binding.root.alpha = if (item.isDone) 0.5f else 1.0f
            binding.ivTodoDragHandle.isVisible = !item.isDone
            binding.ivTodoDragHandle.setOnTouchListener { _, event ->
                if (!item.isDone && event.actionMasked == MotionEvent.ACTION_DOWN) {
                    onStartDrag(this)
                }
                false
            }
            binding.root.setOnClickListener { onToggle(item) }
            binding.root.setOnLongClickListener {
                onLongClick(it, item)
                true
            }
        }
    }
}
