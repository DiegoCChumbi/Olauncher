package app.olauncher.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.data.WidgetItem
import app.olauncher.data.WidgetRepository
import app.olauncher.databinding.DialogWidgetPickerBinding
import app.olauncher.databinding.FragmentWidgetsBinding
import app.olauncher.databinding.ItemWidgetPickerBinding
import app.olauncher.helper.LauncherAppWidgetHost
import app.olauncher.helper.OlDialog
import app.olauncher.helper.createDialog
import app.olauncher.helper.dpToPx
import app.olauncher.helper.getColorFromAttr
import app.olauncher.helper.showToast

class WidgetsFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private lateinit var repo: WidgetRepository
    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: LauncherAppWidgetHost

    private var _binding: FragmentWidgetsBinding? = null
    private val binding get() = _binding!!

    private var isEditMode = false
    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingProvider: AppWidgetProviderInfo? = null
    private var pickerDialog: OlDialog? = null

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = pendingWidgetId
        val provider = pendingProvider
        if (result.resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && provider != null) {
            configureOrAddWidget(widgetId, provider)
        } else if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            appWidgetHost.deleteAppWidgetId(widgetId)
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            pendingProvider = null
        }
    }

    private val configureWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = pendingWidgetId
        val provider = pendingProvider
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingProvider = null
        if (result.resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            saveAndRenderWidget(widgetId, provider)
        } else if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            appWidgetHost.deleteAppWidgetId(widgetId)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentWidgetsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        repo = WidgetRepository(prefs)
        appWidgetManager = AppWidgetManager.getInstance(requireContext())
        appWidgetHost = LauncherAppWidgetHost.getInstance(requireContext())

        binding.tvAddWidget.setOnClickListener { showWidgetPickerDialog() }
        binding.tvEmptyWidgets.setOnClickListener { showWidgetPickerDialog() }
        binding.tvEditWidgets.setOnClickListener {
            isEditMode = !isEditMode
            binding.tvEditWidgets.text = getString(if (isEditMode) R.string.done else R.string.edit)
            renderWidgets()
        }

        renderWidgets()
    }

    override fun onResume() {
        super.onResume()
        renderWidgets()
    }

    private fun renderWidgets() {
        val items = repo.loadWidgets()
        binding.widgetsContainer.removeAllViews()
        binding.tvEmptyWidgets.isVisible = items.isEmpty()
        binding.tvEditWidgets.isVisible = items.isNotEmpty()
        if (items.isEmpty() && isEditMode) {
            isEditMode = false
            binding.tvEditWidgets.text = getString(R.string.edit)
        }

        items.forEachIndexed { index, item ->
            val info = appWidgetManager.getAppWidgetInfo(item.appWidgetId)
            if (info == null) {
                repo.removeWidget(item.appWidgetId)
                return@forEachIndexed
            }
            binding.widgetsContainer.addView(buildWidgetCard(item, info, index, items.size))
        }
    }

    private fun buildWidgetCard(
        item: WidgetItem,
        info: AppWidgetProviderInfo,
        index: Int,
        total: Int,
    ): View {
        val ctx = requireContext()
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 14.dpToPx()
            }
        }

        if (isEditMode) {
            val controls = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.rounded_rect_shade_color)
                setPadding(10.dpToPx(), 4.dpToPx(), 10.dpToPx(), 4.dpToPx())
            }

            fun actionButton(label: String, enabled: Boolean = true, onClick: () -> Unit): TextView {
                return TextView(ctx).apply {
                    text = label
                    textSize = 14f
                    alpha = if (enabled) 1f else 0.3f
                    isEnabled = enabled
                    setTextColor(ctx.getColorFromAttr(R.attr.primaryColor))
                    setPadding(10.dpToPx(), 6.dpToPx(), 10.dpToPx(), 6.dpToPx())
                    setOnClickListener { onClick() }
                }
            }

            val title = TextView(ctx).apply {
                text = info.loadLabel(ctx.packageManager)
                textSize = 13f
                alpha = 0.75f
                setTextColor(ctx.getColorFromAttr(R.attr.primaryColor))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            controls.addView(title)
            controls.addView(actionButton("−") {
                repo.adjustHeight(item.appWidgetId, -40)
                renderWidgets()
            })
            controls.addView(actionButton("+") {
                repo.adjustHeight(item.appWidgetId, 40)
                renderWidgets()
            })
            controls.addView(actionButton("↑", enabled = index > 0) {
                repo.moveWidget(item.appWidgetId, -1)
                renderWidgets()
            })
            controls.addView(actionButton("↓", enabled = index < total - 1) {
                repo.moveWidget(item.appWidgetId, 1)
                renderWidgets()
            })
            controls.addView(actionButton("×") {
                appWidgetHost.deleteAppWidgetId(item.appWidgetId)
                repo.removeWidget(item.appWidgetId)
                renderWidgets()
            })
            card.addView(controls)
        }

        val hostView = appWidgetHost.createView(ctx.applicationContext, item.appWidgetId, info).apply {
            setAppWidget(item.appWidgetId, info)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                item.heightDp.dpToPx()
            )
        }
        card.addView(hostView)
        return card
    }

    private fun showWidgetPickerDialog() {
        val pm = requireContext().packageManager
        val providers = appWidgetManager.installedProviders
            .map { info ->
                val appName = try {
                    val appInfo = pm.getApplicationInfo(info.provider.packageName, 0)
                    pm.getApplicationLabel(appInfo).toString()
                } catch (_: Exception) {
                    info.provider.packageName
                }
                val widgetLabel = info.loadLabel(pm).orEmpty().ifBlank { appName }
                Triple(info, widgetLabel, appName)
            }
            .sortedWith(compareBy({ it.third.lowercase() }, { it.second.lowercase() }))

        pickerDialog?.dismiss()
        pickerDialog = requireContext().createDialog(
            title = R.string.add_widget,
            action = R.string.close,
            content = { parent ->
                val b = DialogWidgetPickerBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                var filtered = providers
                lateinit var pickerAdapter: WidgetPickerAdapter

                pickerAdapter = WidgetPickerAdapter { info ->
                    pickerDialog?.dismiss()
                    startAddWidgetFlow(info)
                }
                b.rvWidgetPicker.layoutManager = LinearLayoutManager(parent.context)
                b.rvWidgetPicker.adapter = pickerAdapter
                pickerAdapter.submit(filtered)

                b.etWidgetSearch.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        val q = s?.toString()?.trim()?.lowercase().orEmpty()
                        filtered = if (q.isEmpty()) {
                            providers
                        } else {
                            providers.filter {
                                it.second.lowercase().contains(q) || it.third.lowercase().contains(q)
                            }
                        }
                        pickerAdapter.submit(filtered)
                    }
                })
                b.root
            }
        )
        pickerDialog?.showRespectingStatusBar()
    }

    private fun startAddWidgetFlow(info: AppWidgetProviderInfo) {
        val widgetId = appWidgetHost.allocateAppWidgetId()
        pendingWidgetId = widgetId
        pendingProvider = info

        val bound = appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.provider)
        if (bound) {
            configureOrAddWidget(widgetId, info)
        } else {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            }
            bindWidgetLauncher.launch(intent)
        }
    }

    private fun configureOrAddWidget(widgetId: Int, info: AppWidgetProviderInfo) {
        if (info.configure != null) {
            try {
                val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = info.configure
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                }
                configureWidgetLauncher.launch(intent)
            } catch (_: Exception) {
                requireContext().showToast(R.string.unable_to_configure_widget)
                saveAndRenderWidget(widgetId, info)
                pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                pendingProvider = null
            }
        } else {
            saveAndRenderWidget(widgetId, info)
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            pendingProvider = null
        }
    }

    private fun saveAndRenderWidget(widgetId: Int, info: AppWidgetProviderInfo?) {
        val defaultHeight = ((info?.minHeight ?: 0) / resources.displayMetrics.density).toInt()
            .coerceIn(160, 320)
        repo.addWidget(widgetId, defaultHeight)
        renderWidgets()
    }

    override fun onDestroyView() {
        pickerDialog?.dismiss()
        pickerDialog = null
        super.onDestroyView()
        _binding = null
    }

    private class WidgetPickerAdapter(
        private val onSelect: (AppWidgetProviderInfo) -> Unit,
    ) : RecyclerView.Adapter<WidgetPickerAdapter.Holder>() {

        private var items: List<Triple<AppWidgetProviderInfo, String, String>> = emptyList()
        private val previewCache = mutableMapOf<String, Drawable?>()
        private val iconCache = mutableMapOf<String, Drawable?>()

        fun submit(list: List<Triple<AppWidgetProviderInfo, String, String>>) {
            items = list
            notifyDataSetChanged()
        }

        override fun getItemCount(): Int = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val binding = ItemWidgetPickerBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return Holder(binding)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val (info, label, appName) = items[position]
            val ctx = holder.binding.root.context
            val key = info.provider.flattenToShortString()

            holder.binding.tvWidgetLabel.text = label
            holder.binding.tvWidgetApp.text = appName

            val desc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                info.loadDescription(ctx)?.toString()?.trim().orEmpty()
            } else {
                ""
            }
            holder.binding.tvWidgetDesc.isVisible = desc.isNotEmpty()
            holder.binding.tvWidgetDesc.text = desc

            val preview = previewCache.getOrPut(key) {
                try {
                    info.loadPreviewImage(ctx, 0)
                } catch (_: Exception) {
                    null
                }
            }
            if (preview != null) {
                holder.binding.ivWidgetPreview.setImageDrawable(preview)
                holder.binding.ivWidgetPreview.isVisible = true
                holder.binding.ivWidgetIconFallback.isVisible = false
            } else {
                holder.binding.ivWidgetPreview.isVisible = false
                val icon = iconCache.getOrPut(key) {
                    try {
                        info.loadIcon(ctx, 0)
                    } catch (_: Exception) {
                        null
                    }
                }
                holder.binding.ivWidgetIconFallback.setImageDrawable(icon)
                holder.binding.ivWidgetIconFallback.isVisible = icon != null
            }

            holder.binding.root.setOnClickListener { onSelect(info) }
        }

        class Holder(val binding: ItemWidgetPickerBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
