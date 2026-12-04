package app.olauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.AppModel
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentHomePagerBinding
import app.olauncher.helper.expandNotificationDrawer
import app.olauncher.helper.getUserHandleFromString
import app.olauncher.helper.hideStatusBar
import app.olauncher.helper.openDialerApp
import app.olauncher.helper.showStatusBar

class HomePagerFragment : BaseFragment() {

    private lateinit var prefs: Prefs
    private val viewModel: MainViewModel by activityViewModels()

    private var _binding: FragmentHomePagerBinding? = null
    private val binding get() = _binding!!

    private var pageChangeCallback: ViewPager2.OnPageChangeCallback? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentHomePagerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())

        setupPager()
        setupGestures()
        initObservers()
    }

    override fun onResume() {
        super.onResume()
        if (prefs.showStatusBar) requireActivity().window.showStatusBar()
        else requireActivity().window.hideStatusBar()
    }

    private fun setupPager() {
        binding.viewPager.adapter = HomePagerAdapter(this)
        binding.viewPager.offscreenPageLimit = 2

        pageChangeCallback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                viewModel.currentHomePage.value = position
            }
        }
        binding.viewPager.registerOnPageChangeCallback(pageChangeCallback!!)
    }

    private fun setupGestures() {
        binding.gestureHost.onSwipeUp = {
            openAppDrawer()
        }
        binding.gestureHost.onSwipeDown = {
            expandNotificationDrawer(requireContext())
        }
        binding.gestureHost.canTriggerSwipeRight = {
            binding.viewPager.currentItem == 0
        }
        binding.gestureHost.onSwipeRight = {
            openSwipeRightApp()
        }
    }

    private fun openSwipeRightApp() {
        if (!prefs.swipeRightEnabled) return
        val appName = prefs.appNameSwipeRight
        val packageName = prefs.appPackageSwipeRight
        if (appName.isEmpty() || packageName.isEmpty()) {
            openDialerApp(requireContext())
            return
        }
        if (prefs.isShortcutSwipeRight && prefs.shortcutIdSwipeRight.isNotEmpty()) {
            viewModel.selectedApp(
                AppModel.PinnedShortcut(
                    shortcutId = prefs.shortcutIdSwipeRight,
                    appLabel = appName,
                    user = getUserHandleFromString(requireContext(), prefs.appUserSwipeRight),
                    key = null,
                    appPackage = packageName,
                    isNew = false,
                ),
                Constants.FLAG_LAUNCH_APP
            )
        } else {
            viewModel.selectedApp(
                AppModel.App(
                    appLabel = appName,
                    key = null,
                    appPackage = packageName,
                    activityClassName = prefs.appActivityClassNameRight,
                    isNew = false,
                    user = getUserHandleFromString(requireContext(), prefs.appUserSwipeRight),
                ),
                Constants.FLAG_LAUNCH_APP
            )
        }
    }

    private fun initObservers() {
        viewModel.returnToHomePage.observe(viewLifecycleOwner) {
            if (binding.viewPager.currentItem != 0) {
                binding.viewPager.setCurrentItem(0, true)
            }
        }
    }

    private fun openAppDrawer() {
        viewModel.getAppList(false)
        val args = bundleOf(
            Constants.Key.FLAG to Constants.FLAG_LAUNCH_APP,
            Constants.Key.RENAME to false
        )
        try {
            findNavController().navigate(R.id.action_mainFragment_to_appListFragment, args)
        } catch (_: Exception) {
            try {
                findNavController().navigate(R.id.appListFragment, args)
            } catch (_: Exception) {
            }
        }
    }

    override fun onDestroyView() {
        pageChangeCallback?.let { binding.viewPager.unregisterOnPageChangeCallback(it) }
        pageChangeCallback = null
        super.onDestroyView()
        _binding = null
    }

    private class HomePagerAdapter(fragment: Fragment) : FragmentStateAdapter(fragment) {
        override fun getItemCount(): Int = 3

        override fun createFragment(position: Int): Fragment {
            return when (position) {
                0 -> HomeFragment()
                1 -> WidgetsFragment()
                else -> NotesTodoFragment()
            }
        }
    }
}
