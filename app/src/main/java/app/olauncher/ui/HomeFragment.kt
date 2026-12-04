package app.olauncher.ui

import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.view.setPadding
import androidx.fragment.app.activityViewModels
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.transition.ChangeBounds
import androidx.transition.TransitionManager
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.AppModel
import app.olauncher.data.Constants
import app.olauncher.data.HomeItem
import app.olauncher.data.Prefs
import app.olauncher.databinding.DialogClockCustomizeBinding
import app.olauncher.databinding.DialogFolderEditBinding
import app.olauncher.databinding.FragmentHomeBinding
import app.olauncher.helper.FolderIcons
import app.olauncher.helper.appUsagePermissionGranted
import app.olauncher.helper.createDialog
import app.olauncher.helper.dpToPx
import app.olauncher.helper.getColorFromAttr
import app.olauncher.helper.getUserHandleFromString
import app.olauncher.helper.openAlarmApp
import app.olauncher.helper.openCalendar
import app.olauncher.helper.showMindfulDelayDialog
import app.olauncher.helper.showPopupMenu
import app.olauncher.helper.showToast
import app.olauncher.listener.OnSwipeTouchListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HomeFragment : BaseFragment(), View.OnClickListener, View.OnLongClickListener {

    private lateinit var prefs: Prefs
    private lateinit var deviceManager: DevicePolicyManager
    private lateinit var adapter: HomeItemsAdapter
    private lateinit var itemTouchHelper: ItemTouchHelper
    private val viewModel: MainViewModel by activityViewModels()

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        deviceManager = requireContext().getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

        setupRecyclerView()
        initObservers()
        setHomeAlignment(prefs.homeAlignment)
        initTouchListeners()
        initClickListeners()
        viewModel.loadHomeItems()
    }

    override fun onResume() {
        super.onResume()
        populateDateTime()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            populateScreenTime()
        }
        viewModel.loadHomeItems()
        viewModel.isOlauncherDefault()
    }

    private fun setupRecyclerView() {
        adapter = HomeItemsAdapter(
            onAppClick = { launchHomeApp(it) },
            onAppLongClick = { anchor, app, folderId -> showAppContextMenu(anchor, app, folderId) },
            onFolderLongClick = { anchor, folder -> showFolderContextMenu(anchor, folder) },
            onBeforeFolderToggle = {
                TransitionManager.beginDelayedTransition(
                    binding.homeAppsLayout,
                    ChangeBounds().apply {
                        duration = 240L
                        interpolator = FastOutSlowInInterpolator()
                    }
                )
            },
            onStartDrag = { holder ->
                itemTouchHelper.startDrag(holder)
            }
        )
        binding.rvHomeItems.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHomeItems.itemAnimator = DefaultItemAnimator().apply {
            addDuration = 220L
            removeDuration = 180L
            moveDuration = 240L
            supportsChangeAnimations = false
        }
        binding.rvHomeItems.adapter = adapter

        itemTouchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN,
            0
        ) {
            override fun isLongPressDragEnabled(): Boolean = false

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder,
            ): Boolean = adapter.onItemMove(viewHolder.bindingAdapterPosition, target.bindingAdapterPosition)

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit

            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                viewModel.reorderHomeItems(adapter.currentRootOrder())
            }
        })
        itemTouchHelper.attachToRecyclerView(binding.rvHomeItems)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun initTouchListeners() {
        binding.mainLayout.setOnTouchListener(object : OnSwipeTouchListener(requireContext()) {
            override fun onLongClick(x: Float, y: Float) {
                super.onLongClick(x, y)
                val minX = 24.dpToPx().toFloat()
                val maxX = (binding.mainLayout.width - 220.dpToPx()).toFloat().coerceAtLeast(minX)
                val minY = 56.dpToPx().toFloat()
                val maxY = (binding.mainLayout.height - 240.dpToPx()).toFloat().coerceAtLeast(minY)
                binding.popupAnchor.x = x.coerceIn(minX, maxX)
                binding.popupAnchor.y = y.coerceIn(minY, maxY)
                showHomeQuickMenu(binding.popupAnchor)
            }

            override fun onDoubleClick() {
                super.onDoubleClick()
                if (!prefs.lockModeOn) return
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
                    binding.lock.performClick()
                else
                    lockPhone()
            }

            override fun onClick() {
                super.onClick()
                viewModel.checkForMessages.call()
            }
        })
    }

    private fun initClickListeners() {
        binding.lock.setOnClickListener(this)
        binding.clock.setOnClickListener(this)
        binding.date.setOnClickListener(this)
        binding.clock.setOnLongClickListener(this)
        binding.date.setOnLongClickListener(this)
        binding.setDefaultLauncher.setOnClickListener(this)
        binding.setDefaultLauncher.setOnLongClickListener(this)
        binding.tvScreenTime.setOnClickListener(this)
        binding.tvScreenTime.setOnLongClickListener(this)
        binding.tvEmptyHomeHint.setOnClickListener {
            showHomeQuickMenu(it)
        }
        binding.tvDoneReordering.setOnClickListener {
            setReorderMode(false)
        }
    }

    private fun setReorderMode(enabled: Boolean) {
        adapter.setReorderMode(enabled)
        binding.tvDoneReordering.isVisible = enabled
    }

    private fun initObservers() {
        if (prefs.firstSettingsOpen) {
            binding.firstRunTips.visibility = View.VISIBLE
            binding.setDefaultLauncher.visibility = View.GONE
        } else {
            binding.firstRunTips.visibility = View.GONE
        }

        viewModel.homeItems.observe(viewLifecycleOwner) { items ->
            adapter.submitItems(items, prefs.homeAlignment)
            binding.tvEmptyHomeHint.isVisible = items.isEmpty()
        }

        viewModel.refreshHome.observe(viewLifecycleOwner) {
            populateDateTime()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                populateScreenTime()
            }
            viewModel.loadHomeItems()
        }

        viewModel.clockConfigUpdated.observe(viewLifecycleOwner) {
            populateDateTime()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                populateScreenTime()
            }
        }

        viewModel.isOlauncherDefault.observe(viewLifecycleOwner) {
            if (it != true) {
                if (prefs.dailyWallpaper && prefs.appTheme == AppCompatDelegate.MODE_NIGHT_YES) {
                    prefs.dailyWallpaper = false
                    viewModel.cancelWallpaperWorker()
                }
                prefs.homeBottomAlignment = false
                setHomeAlignment()
            }
            if (binding.firstRunTips.isVisible) return@observe
            binding.setDefaultLauncher.isVisible = it.not() && prefs.hideSetDefaultLauncher.not()
        }

        viewModel.homeAppAlignment.observe(viewLifecycleOwner) {
            setHomeAlignment(it)
        }

        viewModel.toggleDateTime.observe(viewLifecycleOwner) {
            populateDateTime()
        }

        viewModel.screenTimeValue.observe(viewLifecycleOwner) {
            it?.let {
                if (prefs.showScreenTime) {
                    binding.tvScreenTime.text = it
                }
            }
        }
    }

    override fun onClick(view: View) {
        when (view.id) {
            R.id.lock -> {}
            R.id.clock -> openClockApp()
            R.id.date -> openCalendarApp()
            R.id.setDefaultLauncher -> viewModel.resetLauncherLiveData.call()
            R.id.tvScreenTime -> openScreenTimeDigitalWellbeing()
        }
    }

    override fun onLongClick(view: View): Boolean {
        when (view.id) {
            R.id.clock -> showClockOrAppMenu(view, Constants.FLAG_SET_CLOCK_APP)
            R.id.date -> showClockOrAppMenu(view, Constants.FLAG_SET_CALENDAR_APP)
            R.id.tvScreenTime -> {
                showAppList(Constants.FLAG_SET_SCREEN_TIME_APP)
                prefs.screenTimeAppPackage = ""
                prefs.screenTimeAppClassName = ""
                prefs.screenTimeAppUser = ""
            }

            R.id.setDefaultLauncher -> {
                prefs.hideSetDefaultLauncher = true
                binding.setDefaultLauncher.visibility = View.GONE
                if (viewModel.isOlauncherDefault.value != true) {
                    requireContext().showToast(R.string.set_as_default_launcher)
                    findNavController().navigate(R.id.action_mainFragment_to_settingsFragment)
                }
            }
        }
        return true
    }

    private fun menuGravityForAlignment(): Int =
        if (prefs.homeAlignment == Gravity.END) Gravity.END else Gravity.START

    private fun showClockOrAppMenu(anchor: View, appFlag: Int) {
        anchor.showPopupMenu(
            gravity = menuGravityForAlignment(),
            configure = { menu ->
                menu.add(0, 1, 0, R.string.customize_clock_info)
                menu.add(0, 2, 1, R.string.change_associated_app)
            },
            onItemClick = { item ->
                when (item.itemId) {
                    1 -> showClockCustomizeDialog()
                    2 -> {
                        if (appFlag == Constants.FLAG_SET_CLOCK_APP) {
                            prefs.clockAppPackage = ""
                            prefs.clockAppClassName = ""
                            prefs.clockAppUser = ""
                        } else {
                            prefs.calendarAppPackage = ""
                            prefs.calendarAppClassName = ""
                            prefs.calendarAppUser = ""
                        }
                        showAppList(appFlag)
                    }
                }
            }
        )
    }

    private fun showHomeQuickMenu(anchor: View) {
        anchor.showPopupMenu(
            gravity = Gravity.START,
            configure = { menu ->
                menu.add(0, 1, 0, R.string.add_app)
                menu.add(0, 2, 1, R.string.create_folder)
                if (adapter.itemCount > 1) {
                    menu.add(0, 5, 2, R.string.reorder)
                }
                menu.add(0, 3, 3, R.string.customize_clock_info)
                menu.add(0, 6, 4, R.string.mindful_delay)
                menu.add(0, 4, 5, R.string.settings_title)
            },
            onItemClick = { item ->
                when (item.itemId) {
                    1 -> showAppList(Constants.FLAG_ADD_HOME_APP)
                    2 -> showFolderEditDialog(null)
                    3 -> showClockCustomizeDialog()
                    4 -> {
                        try {
                            findNavController().navigate(R.id.action_mainFragment_to_settingsFragment)
                            viewModel.firstOpen(false)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                    5 -> setReorderMode(true)
                    6 -> requireContext().showMindfulDelayDialog(viewModel, prefs)
                }
            }
        )
    }

    private fun showAppContextMenu(anchor: View, app: HomeItem.AppItem, folderId: String?) {
        val hasDelay = !app.isShortcut && prefs.mindfulDelayApps.contains(app.packageName)
        anchor.showPopupMenu(
            gravity = menuGravityForAlignment(),
            configure = { menu ->
                menu.add(0, 1, 0, R.string.rename)
                if (folderId == null && adapter.itemCount > 1) {
                    menu.add(0, 5, 1, R.string.reorder)
                }
                if (!app.isShortcut) {
                    menu.add(
                        0,
                        6,
                        2,
                        if (hasDelay) R.string.disable_mindful_delay else R.string.enable_mindful_delay
                    )
                }
                menu.add(0, 4, 3, R.string.remove)
            },
            onItemClick = { item ->
                when (item.itemId) {
                    1 -> showRenameDialog(app.id, app.label, folderId)
                    4 -> viewModel.removeHomeItem(app.id, folderId)
                    5 -> setReorderMode(true)
                    6 -> {
                        val added = viewModel.toggleMindfulDelayApp(app.packageName)
                        requireContext().showToast(
                            if (added) R.string.mindful_delay_enabled else R.string.mindful_delay_disabled
                        )
                    }
                }
            }
        )
    }

    private fun showFolderContextMenu(anchor: View, folder: HomeItem.FolderItem) {
        anchor.showPopupMenu(
            gravity = menuGravityForAlignment(),
            configure = { menu ->
                menu.add(0, 1, 0, R.string.add_app_to_folder)
                menu.add(0, 2, 1, R.string.edit_folder)
                if (adapter.itemCount > 1) {
                    menu.add(0, 6, 2, R.string.reorder)
                }
                menu.add(0, 5, 3, R.string.delete_folder)
            },
            onItemClick = { item ->
                when (item.itemId) {
                    1 -> showAppList(Constants.FLAG_ADD_FOLDER_APP, folderId = folder.id)
                    2 -> showFolderEditDialog(folder)
                    5 -> viewModel.removeHomeItem(folder.id)
                    6 -> setReorderMode(true)
                }
            }
        )
    }

    private fun showRenameDialog(itemId: String, currentLabel: String, folderId: String?) {
        val input = android.widget.EditText(requireContext()).apply {
            setText(currentLabel)
            setSelection(currentLabel.length)
            setTextColor(requireContext().getColorFromAttr(R.attr.primaryColor))
            setPadding(20.dpToPx(), 12.dpToPx(), 20.dpToPx(), 12.dpToPx())
        }
        requireContext().createDialog(
            title = R.string.rename,
            action = R.string.save,
            onAction = {
                val label = input.text?.toString()?.trim().orEmpty()
                if (label.isNotEmpty()) {
                    viewModel.renameHomeItem(itemId, label, folderId)
                }
            },
            content = { input }
        ).showRespectingStatusBar()
    }

    private fun showFolderEditDialog(existing: HomeItem.FolderItem?) {
        var selectedIconKey: String? = existing?.iconKey
        lateinit var dialogBinding: DialogFolderEditBinding

        requireContext().createDialog(
            title = if (existing == null) R.string.create_folder else R.string.edit_folder,
            action = R.string.save,
            onAction = {
                val name = dialogBinding.etFolderName.text?.toString()?.trim().orEmpty()
                if (name.isEmpty()) {
                    requireContext().showToast(R.string.folder_name_required)
                } else if (existing == null) {
                    viewModel.createHomeFolder(name, selectedIconKey)
                } else {
                    viewModel.updateHomeFolder(existing.id, name, selectedIconKey)
                }
            },
            content = { parent ->
                dialogBinding = DialogFolderEditBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                dialogBinding.etFolderName.setText(existing?.name.orEmpty())

                val iconViews = mutableListOf<Pair<String?, View>>()
                val cellSize = 40.dpToPx()
                val pad = 8.dpToPx()

                fun refreshSelection() {
                    iconViews.forEach { (key, v) ->
                        val isSelected = key == selectedIconKey
                        v.alpha = if (isSelected) 1.0f else 0.4f
                        v.setBackgroundResource(
                            if (isSelected) R.drawable.rounded_rect_shade_color else 0
                        )
                    }
                }

                FolderIcons.options.forEach { option ->
                    val view: View = if (option.resId == null) {
                        android.widget.TextView(parent.context).apply {
                            text = "∅"
                            gravity = Gravity.CENTER
                            textSize = 16f
                            setTextColor(parent.context.getColorFromAttr(R.attr.primaryColor))
                        }
                    } else {
                        ImageView(parent.context).apply {
                            setImageResource(option.resId)
                            setColorFilter(parent.context.getColorFromAttr(R.attr.primaryColor))
                            setPadding(pad)
                        }
                    }
                    view.layoutParams = LinearLayout.LayoutParams(cellSize, cellSize)
                    view.setOnClickListener {
                        selectedIconKey = option.key
                        refreshSelection()
                    }
                    iconViews.add(option.key to view)
                    dialogBinding.iconGrid.addView(view)
                }
                refreshSelection()
                dialogBinding.root
            }
        ).showRespectingStatusBar()
    }

    fun showClockCustomizeDialog() {
        var format = prefs.clockFormat
        var sizeScale = prefs.clockSizeScale
        var weight = prefs.clockFontWeight
        var clockAlignment = prefs.clockAlignment
        lateinit var b: DialogClockCustomizeBinding

        fun formatLabel(value: Int) = when (value) {
            Constants.ClockFormat.H12 -> getString(R.string.clock_format_12h)
            Constants.ClockFormat.H24 -> getString(R.string.clock_format_24h)
            else -> getString(R.string.clock_format_system)
        }

        fun sizeLabel(scale: Float) = when {
            scale <= 0.85f -> getString(R.string.size_small)
            scale <= 1.05f -> getString(R.string.size_medium)
            scale <= 1.3f -> getString(R.string.size_large)
            else -> getString(R.string.size_extra_large)
        }

        fun weightLabel(w: Int) = when (w) {
            Constants.ClockWeight.THIN -> getString(R.string.weight_thin)
            Constants.ClockWeight.REGULAR -> getString(R.string.weight_regular)
            Constants.ClockWeight.MEDIUM -> getString(R.string.weight_medium)
            else -> getString(R.string.weight_light)
        }

        fun alignmentLabel(g: Int) = when (g) {
            Gravity.CENTER -> getString(R.string.center)
            Gravity.END -> getString(R.string.right)
            else -> getString(R.string.left)
        }

        requireContext().createDialog(
            title = R.string.customize_clock_info,
            action = R.string.save,
            onAction = {
                prefs.showClock = b.swShowClock.isChecked
                prefs.showDate = b.swShowDate.isChecked
                prefs.showBattery = b.swShowBattery.isChecked
                prefs.showScreenTime = b.swShowScreenTime.isChecked
                prefs.clockFormat = format
                prefs.clockSizeScale = sizeScale
                prefs.clockFontWeight = weight
                prefs.clockAlignment = clockAlignment
                prefs.dateTimeVisibility = when {
                    prefs.showClock && prefs.showDate -> Constants.DateTime.ON
                    !prefs.showClock && prefs.showDate -> Constants.DateTime.DATE_ONLY
                    prefs.showClock && !prefs.showDate -> Constants.DateTime.ON
                    else -> Constants.DateTime.OFF
                }
                viewModel.clockConfigUpdated.call()
            },
            content = { parent ->
                b = DialogClockCustomizeBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                b.swShowClock.isChecked = prefs.showClock
                b.swShowDate.isChecked = prefs.showDate
                b.swShowBattery.isChecked = prefs.showBattery
                b.swShowScreenTime.isChecked = prefs.showScreenTime
                b.tvClockFormatValue.text = formatLabel(format)
                b.tvClockSizeValue.text = sizeLabel(sizeScale)
                b.tvClockWeightValue.text = weightLabel(weight)
                b.tvClockAlignmentValue.text = alignmentLabel(clockAlignment)

                b.rowClockFormat.setOnClickListener {
                    format = (format + 1) % 3
                    b.tvClockFormatValue.text = formatLabel(format)
                }
                val sizes = listOf(0.8f, 1.0f, 1.25f, 1.5f)
                b.rowClockSize.setOnClickListener {
                    val idx = sizes.indexOfFirst { kotlin.math.abs(it - sizeScale) < 0.05f }
                    sizeScale = sizes[(idx + 1) % sizes.size]
                    b.tvClockSizeValue.text = sizeLabel(sizeScale)
                }
                b.rowClockWeight.setOnClickListener {
                    weight = (weight + 1) % 4
                    b.tvClockWeightValue.text = weightLabel(weight)
                }
                val alignments = listOf(Gravity.START, Gravity.CENTER, Gravity.END)
                b.rowClockAlignment.setOnClickListener {
                    val idx = alignments.indexOf(clockAlignment).takeIf { it >= 0 } ?: 0
                    clockAlignment = alignments[(idx + 1) % alignments.size]
                    b.tvClockAlignmentValue.text = alignmentLabel(clockAlignment)
                }
                b.root
            }
        ).showRespectingStatusBar()
    }

    private fun setHomeAlignment(horizontalGravity: Int = prefs.homeAlignment) {
        val verticalGravity = if (prefs.homeBottomAlignment) Gravity.BOTTOM else Gravity.CENTER_VERTICAL
        binding.homeAppsLayout.gravity = horizontalGravity or verticalGravity
        binding.dateTimeLayout.gravity = prefs.clockAlignment
        binding.tvEmptyHomeHint.gravity = horizontalGravity
        (binding.rvHomeItems.layoutParams as? LinearLayout.LayoutParams)?.let { params ->
            params.gravity = horizontalGravity
            binding.rvHomeItems.layoutParams = params
        }
        adapter.updateAlignment(horizontalGravity)
    }

    private fun populateDateTime() {
        val showClock = prefs.showClock && Constants.DateTime.isTimeVisible(prefs.dateTimeVisibility)
        val showDate = prefs.showDate && Constants.DateTime.isDateVisible(prefs.dateTimeVisibility)

        binding.dateTimeLayout.isVisible = showClock || showDate
        binding.dateTimeLayout.gravity = prefs.clockAlignment
        binding.clock.isVisible = showClock
        binding.date.isVisible = showDate

        // Apply clock format
        when (prefs.clockFormat) {
            Constants.ClockFormat.H12 -> {
                binding.clock.format12Hour = "h:mm"
                binding.clock.format24Hour = "h:mm"
            }

            Constants.ClockFormat.H24 -> {
                binding.clock.format12Hour = "HH:mm"
                binding.clock.format24Hour = "HH:mm"
            }

            else -> {
                binding.clock.format12Hour = "h:mm"
                binding.clock.format24Hour = "HH:mm"
            }
        }

        // Apply clock size and font weight
        val baseTimePx = resources.getDimension(R.dimen.time_size)
        binding.clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, baseTimePx * prefs.clockSizeScale)
        binding.clock.typeface = when (prefs.clockFontWeight) {
            Constants.ClockWeight.THIN -> Typeface.create("sans-serif-thin", Typeface.NORMAL)
            Constants.ClockWeight.REGULAR -> Typeface.create("sans-serif", Typeface.NORMAL)
            Constants.ClockWeight.MEDIUM -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            else -> Typeface.create("sans-serif-light", Typeface.NORMAL)
        }

        val dateFormat = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
        var dateText = dateFormat.format(Date())

        if (prefs.showBattery && !prefs.showStatusBar) {
            val battery = (requireContext().getSystemService(Context.BATTERY_SERVICE) as BatteryManager)
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (battery > 0)
                dateText = getString(R.string.day_battery, dateText, battery)
        }
        binding.date.text = dateText.replace(".,", ",")
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun populateScreenTime() {
        if (!prefs.showScreenTime || requireContext().appUsagePermissionGranted().not()) {
            binding.tvScreenTime.visibility = View.GONE
            return
        }

        viewModel.getTodaysScreenTime()
        binding.tvScreenTime.visibility = View.VISIBLE

        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val horizontalMargin = if (isLandscape) 64.dpToPx() else 10.dpToPx()
        val marginTop = if (isLandscape) {
            if (!prefs.showClock) 36.dpToPx() else 56.dpToPx()
        } else {
            if (!prefs.showClock) 45.dpToPx() else 72.dpToPx()
        }
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = marginTop
            marginStart = horizontalMargin
            marginEnd = horizontalMargin
            gravity = if (prefs.clockAlignment == Gravity.END) Gravity.START else Gravity.END
        }
        binding.tvScreenTime.layoutParams = params
        binding.tvScreenTime.setPadding(10.dpToPx())
    }

    private fun launchHomeApp(item: HomeItem.AppItem) {
        if (item.isShortcut && item.shortcutId.isNotEmpty()) {
            viewModel.selectedApp(
                AppModel.PinnedShortcut(
                    shortcutId = item.shortcutId,
                    appLabel = item.label,
                    user = getUserHandleFromString(requireContext(), item.userString),
                    key = null,
                    appPackage = item.packageName,
                    isNew = false,
                ),
                Constants.FLAG_LAUNCH_APP
            )
        } else {
            viewModel.selectedApp(
                AppModel.App(
                    appLabel = item.label,
                    key = null,
                    appPackage = item.packageName,
                    activityClassName = item.activityClassName,
                    isNew = false,
                    user = getUserHandleFromString(requireContext(), item.userString)
                ),
                Constants.FLAG_LAUNCH_APP
            )
        }
    }

    private fun openClockApp() {
        if (prefs.clockAppPackage.isBlank())
            openAlarmApp(requireContext())
        else
            launchApp("Clock", prefs.clockAppPackage, prefs.clockAppClassName, prefs.clockAppUser)
    }

    private fun openCalendarApp() {
        if (prefs.calendarAppPackage.isBlank())
            openCalendar(requireContext())
        else
            launchApp("Calendar", prefs.calendarAppPackage, prefs.calendarAppClassName, prefs.calendarAppUser)
    }

    private fun launchApp(appName: String, packageName: String, activityClassName: String?, userString: String) {
        viewModel.selectedApp(
            AppModel.App(
                appLabel = appName,
                key = null,
                appPackage = packageName,
                activityClassName = activityClassName,
                isNew = false,
                user = getUserHandleFromString(requireContext(), userString)
            ),
            Constants.FLAG_LAUNCH_APP
        )
    }

    private fun showAppList(
        flag: Int,
        rename: Boolean = false,
        includeHiddenApps: Boolean = false,
        folderId: String? = null,
    ) {
        viewModel.getAppList(includeHiddenApps)
        val args = bundleOf(
            Constants.Key.FLAG to flag,
            Constants.Key.RENAME to rename,
            Constants.Key.FOLDER_ID to folderId
        )
        try {
            findNavController().navigate(R.id.action_mainFragment_to_appListFragment, args)
        } catch (e: Exception) {
            findNavController().navigate(R.id.appListFragment, args)
            e.printStackTrace()
        }
    }

    private fun lockPhone() {
        requireActivity().runOnUiThread {
            try {
                deviceManager.lockNow()
            } catch (e: SecurityException) {
                requireContext().showToast(getString(R.string.please_turn_on_double_tap_to_unlock), Toast.LENGTH_LONG)
                findNavController().navigate(R.id.action_mainFragment_to_settingsFragment)
            } catch (e: Exception) {
                requireContext().showToast(getString(R.string.launcher_failed_to_lock_device), Toast.LENGTH_LONG)
                prefs.lockModeOn = false
            }
        }
    }

    private fun openScreenTimeDigitalWellbeing() {
        if (prefs.screenTimeAppPackage.isNotBlank()) {
            launchApp("Screen Time", prefs.screenTimeAppPackage, prefs.screenTimeAppClassName, prefs.screenTimeAppUser)
            return
        }
        val intent = Intent()
        try {
            intent.setClassName(Constants.DIGITAL_WELLBEING_PACKAGE_NAME, Constants.DIGITAL_WELLBEING_ACTIVITY)
            startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
            try {
                intent.setClassName(
                    Constants.DIGITAL_WELLBEING_SAMSUNG_PACKAGE_NAME,
                    Constants.DIGITAL_WELLBEING_SAMSUNG_ACTIVITY
                )
                startActivity(intent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
