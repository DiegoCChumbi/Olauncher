package app.olauncher.ui

import android.annotation.SuppressLint
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.R
import app.olauncher.data.HomeItem
import app.olauncher.databinding.ItemHomeAppBinding
import app.olauncher.databinding.ItemHomeFolderAppBinding
import app.olauncher.databinding.ItemHomeFolderBinding
import app.olauncher.helper.FolderIcons
import app.olauncher.helper.dpToPx
import java.util.Collections

class HomeItemsAdapter(
    private val onAppClick: (HomeItem.AppItem) -> Unit,
    private val onAppLongClick: (View, HomeItem.AppItem, folderId: String?) -> Unit,
    private val onFolderLongClick: (View, HomeItem.FolderItem) -> Unit,
    private val onBeforeFolderToggle: () -> Unit,
    private val onStartDrag: (RecyclerView.ViewHolder) -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    sealed class DisplayRow {
        data class AppRow(val item: HomeItem.AppItem) : DisplayRow()
        data class FolderRow(val item: HomeItem.FolderItem, val expanded: Boolean) : DisplayRow()
        data class FolderAppRow(val folderId: String, val app: HomeItem.AppItem) : DisplayRow()
    }

    private var sourceItems: MutableList<HomeItem> = mutableListOf()
    private val expandedFolderIds = mutableSetOf<String>()
    private var rows: MutableList<DisplayRow> = mutableListOf()
    private var horizontalGravity: Int = Gravity.START
    var isReorderMode: Boolean = false
        private set

    fun submitItems(items: List<HomeItem>, gravity: Int) {
        sourceItems = items.toMutableList()
        horizontalGravity = gravity
        val validFolderIds = items.filterIsInstance<HomeItem.FolderItem>().map { it.id }.toSet()
        expandedFolderIds.retainAll(validFolderIds)
        rebuildRows()
    }

    fun updateAlignment(gravity: Int) {
        if (horizontalGravity != gravity) {
            horizontalGravity = gravity
            notifyDataSetChanged()
        }
    }

    fun setReorderMode(enabled: Boolean) {
        if (isReorderMode == enabled) return
        isReorderMode = enabled
        if (enabled) {
            expandedFolderIds.clear()
            rebuildRows()
        } else {
            notifyDataSetChanged()
        }
    }

    fun onItemMove(fromPosition: Int, toPosition: Int): Boolean {
        if (!isReorderMode) return false
        if (fromPosition !in rows.indices || toPosition !in rows.indices) return false
        Collections.swap(rows, fromPosition, toPosition)
        if (fromPosition in sourceItems.indices && toPosition in sourceItems.indices) {
            Collections.swap(sourceItems, fromPosition, toPosition)
        }
        notifyItemMoved(fromPosition, toPosition)
        return true
    }

    fun currentRootOrder(): List<String> = sourceItems.map { it.id }

    private fun toggleFolder(folderId: String) {
        if (isReorderMode) return
        if (!expandedFolderIds.add(folderId)) {
            expandedFolderIds.remove(folderId)
        }
        onBeforeFolderToggle()
        rebuildRows()
    }

    private fun rebuildRows() {
        val oldRows = rows.toList()
        val built = mutableListOf<DisplayRow>()
        for (item in sourceItems) {
            when (item) {
                is HomeItem.AppItem -> built.add(DisplayRow.AppRow(item))
                is HomeItem.FolderItem -> {
                    val expanded = !isReorderMode && expandedFolderIds.contains(item.id)
                    built.add(DisplayRow.FolderRow(item, expanded))
                    if (expanded) {
                        item.apps.forEach { child ->
                            built.add(DisplayRow.FolderAppRow(item.id, child))
                        }
                    }
                }
            }
        }
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = oldRows.size
            override fun getNewListSize(): Int = built.size

            override fun areItemsTheSame(oldPos: Int, newPos: Int): Boolean {
                val a = oldRows[oldPos]
                val b = built[newPos]
                return when {
                    a is DisplayRow.AppRow && b is DisplayRow.AppRow -> a.item.id == b.item.id
                    a is DisplayRow.FolderRow && b is DisplayRow.FolderRow -> a.item.id == b.item.id
                    a is DisplayRow.FolderAppRow && b is DisplayRow.FolderAppRow ->
                        a.folderId == b.folderId && a.app.id == b.app.id
                    else -> false
                }
            }

            override fun areContentsTheSame(oldPos: Int, newPos: Int): Boolean =
                oldRows[oldPos] == built[newPos]
        })
        rows = built
        diff.dispatchUpdatesTo(this)
    }

    override fun getItemCount(): Int = rows.size

    override fun getItemViewType(position: Int): Int = when (rows[position]) {
        is DisplayRow.AppRow -> TYPE_APP
        is DisplayRow.FolderRow -> TYPE_FOLDER
        is DisplayRow.FolderAppRow -> TYPE_FOLDER_APP
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_APP -> AppViewHolder(ItemHomeAppBinding.inflate(inflater, parent, false))
            TYPE_FOLDER -> FolderViewHolder(ItemHomeFolderBinding.inflate(inflater, parent, false))
            else -> FolderAppViewHolder(ItemHomeFolderAppBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is DisplayRow.AppRow -> (holder as AppViewHolder).bind(row.item)
            is DisplayRow.FolderRow -> (holder as FolderViewHolder).bind(row.item, row.expanded)
            is DisplayRow.FolderAppRow -> (holder as FolderAppViewHolder).bind(row.folderId, row.app)
        }
    }

    inner class AppViewHolder(private val binding: ItemHomeAppBinding) :
        RecyclerView.ViewHolder(binding.root) {
        @SuppressLint("ClickableViewAccessibility")
        fun bind(item: HomeItem.AppItem) {
            binding.appRow.gravity = horizontalGravity or Gravity.CENTER_VERTICAL
            binding.tvAppName.text = item.label
            binding.tvAppName.gravity = horizontalGravity or Gravity.CENTER_VERTICAL
            binding.ivDragHandle.isVisible = isReorderMode
            binding.ivDragHandle.setOnTouchListener { _, event ->
                if (isReorderMode && event.actionMasked == MotionEvent.ACTION_DOWN) {
                    onStartDrag(this)
                }
                false
            }
            binding.appRow.setOnClickListener {
                if (!isReorderMode) onAppClick(item)
            }
            binding.appRow.setOnLongClickListener {
                if (!isReorderMode) onAppLongClick(it, item, null)
                true
            }
        }
    }

    inner class FolderViewHolder(private val binding: ItemHomeFolderBinding) :
        RecyclerView.ViewHolder(binding.root) {
        @SuppressLint("ClickableViewAccessibility")
        fun bind(item: HomeItem.FolderItem, expanded: Boolean) {
            binding.folderRow.gravity = horizontalGravity or Gravity.CENTER_VERTICAL
            binding.tvFolderName.text = item.name

            val iconRes = FolderIcons.resolve(item.iconKey)
            binding.ivFolderIcon.isVisible = iconRes != null
            if (iconRes != null) {
                binding.ivFolderIcon.setImageResource(iconRes)
            }

            binding.ivFolderChevron.isVisible = !isReorderMode
            binding.ivFolderChevron.setImageResource(R.drawable.ic_chevron_right)
            val targetRotation = if (expanded) 90f else 0f
            if (binding.ivFolderChevron.rotation != targetRotation) {
                binding.ivFolderChevron.animate()
                    .rotation(targetRotation)
                    .setDuration(180L)
                    .start()
            }

            binding.ivDragHandle.isVisible = isReorderMode
            binding.ivDragHandle.setOnTouchListener { _, event ->
                if (isReorderMode && event.actionMasked == MotionEvent.ACTION_DOWN) {
                    onStartDrag(this)
                }
                false
            }

            binding.folderRow.setOnClickListener { toggleFolder(item.id) }
            binding.folderRow.setOnLongClickListener {
                if (!isReorderMode) onFolderLongClick(it, item)
                true
            }
        }
    }

    inner class FolderAppViewHolder(private val binding: ItemHomeFolderAppBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(folderId: String, app: HomeItem.AppItem) {
            binding.tvFolderAppName.text = app.label
            binding.tvFolderAppName.gravity = horizontalGravity or Gravity.CENTER_VERTICAL
            val indent = 20.dpToPx()
            when (horizontalGravity) {
                Gravity.END -> binding.tvFolderAppName.setPadding(0, 8.dpToPx(), indent, 8.dpToPx())
                Gravity.CENTER_HORIZONTAL, Gravity.CENTER ->
                    binding.tvFolderAppName.setPadding(0, 8.dpToPx(), 0, 8.dpToPx())
                else -> binding.tvFolderAppName.setPadding(indent, 8.dpToPx(), 0, 8.dpToPx())
            }
            binding.tvFolderAppName.setOnClickListener { onAppClick(app) }
            binding.tvFolderAppName.setOnLongClickListener {
                onAppLongClick(it, app, folderId)
                true
            }
        }
    }

    companion object {
        private const val TYPE_APP = 0
        private const val TYPE_FOLDER = 1
        private const val TYPE_FOLDER_APP = 2
    }
}
