package app.olauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.AppModel
import app.olauncher.data.Prefs
import app.olauncher.databinding.FragmentMindfulDelayBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MindfulDelayFragment : BaseFragment() {

    private val viewModel: MainViewModel by activityViewModels()
    private var _binding: FragmentMindfulDelayBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentMindfulDelayBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val appModel: AppModel.App? = viewModel.pendingMindfulApp
        if (appModel == null) {
            findNavController().popBackStack()
            return
        }

        val prefs = Prefs(requireContext())
        val seconds = prefs.mindfulDelaySeconds.coerceIn(1, 30)

        binding.tvAppLabel.text = appModel.appLabel
        binding.tvMindfulPrompt.text = getString(R.string.mindful_delay_prompt, appModel.appLabel)

        binding.btnGoBack.setOnClickListener {
            viewModel.pendingMindfulApp = null
            findNavController().popBackStack(R.id.mainFragment, false)
        }

        binding.btnOpenAnyway.setOnClickListener {
            findNavController().popBackStack(R.id.mainFragment, false)
            viewModel.launchAppBypassingDelay(appModel)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            for (remaining in seconds downTo 1) {
                binding.tvCountdown.text = remaining.toString()
                delay(1000L)
            }
            binding.tvCountdown.text = "0"
            binding.btnOpenAnyway.isEnabled = true
            binding.btnOpenAnyway.alpha = 1.0f
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
