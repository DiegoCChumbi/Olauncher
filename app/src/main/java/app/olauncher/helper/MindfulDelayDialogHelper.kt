package app.olauncher.helper

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.AppModel
import app.olauncher.data.Prefs
import app.olauncher.databinding.DialogMindfulDelayBinding

fun Context.showMindfulDelayDialog(viewModel: MainViewModel, prefs: Prefs) {
    val apps = viewModel.appList.value
        ?.filterIsInstance<AppModel.App>()
        ?.distinctBy { it.appPackage }
        ?: emptyList()
    if (apps.isEmpty()) viewModel.getAppList()

    val selected = prefs.mindfulDelayApps
    var duration = prefs.mindfulDelaySeconds

    createDialog(
        title = R.string.mindful_delay,
        action = R.string.done,
        content = { parent ->
            val b = DialogMindfulDelayBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            b.tvDurationValue.text = "${duration}s"
            val durations = listOf(3, 5, 10)
            b.rowDuration.setOnClickListener {
                val idx = durations.indexOf(duration).takeIf { it >= 0 } ?: 1
                duration = durations[(idx + 1) % durations.size]
                prefs.mindfulDelaySeconds = duration
                b.tvDurationValue.text = "${duration}s"
            }

            val adapter = MindfulAppsAdapter(apps, selected) { pkg ->
                val added = viewModel.toggleMindfulDelayApp(pkg)
                if (added) selected.add(pkg) else selected.remove(pkg)
            }
            b.rvMindfulApps.layoutManager = LinearLayoutManager(parent.context)
            b.rvMindfulApps.adapter = adapter

            b.etSearchApps.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    adapter.filter(s?.toString().orEmpty())
                }
            })
            b.root
        }
    ).showRespectingStatusBar()
}

private class MindfulAppsAdapter(
    private val allApps: List<AppModel.App>,
    private val selectedPackages: MutableSet<String>,
    private val onToggle: (String) -> Unit,
) : RecyclerView.Adapter<MindfulAppsAdapter.Holder>() {

    private var visibleApps: List<AppModel.App> = allApps

    fun filter(query: String) {
        val q = query.trim().lowercase()
        visibleApps = if (q.isEmpty()) allApps else allApps.filter {
            it.appLabel.lowercase().contains(q)
        }
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = visibleApps.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val row = LinearLayout(parent.context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = RecyclerView.LayoutParams(
                RecyclerView.LayoutParams.MATCH_PARENT,
                RecyclerView.LayoutParams.WRAP_CONTENT
            )
            setPadding(8.dpToPx(), 10.dpToPx(), 8.dpToPx(), 10.dpToPx())
        }
        val label = TextView(parent.context).apply {
            textSize = 16f
            setTextColor(parent.context.getColorFromAttr(R.attr.primaryColor))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val mark = TextView(parent.context).apply {
            textSize = 16f
            setTextColor(parent.context.getColorFromAttr(R.attr.primaryColor))
        }
        row.addView(label)
        row.addView(mark)
        return Holder(row, label, mark)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val app = visibleApps[position]
        val checked = selectedPackages.contains(app.appPackage)
        holder.label.text = app.appLabel
        holder.mark.text = if (checked) "✓" else "○"
        holder.mark.alpha = if (checked) 1.0f else 0.4f
        holder.row.setOnClickListener {
            onToggle(app.appPackage)
            notifyItemChanged(holder.bindingAdapterPosition)
        }
    }

    class Holder(
        val row: LinearLayout,
        val label: TextView,
        val mark: TextView,
    ) : RecyclerView.ViewHolder(row)
}
