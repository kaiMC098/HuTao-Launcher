package com.hutao.launcher.ui

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.hutao.launcher.BuildConfig
import com.hutao.launcher.LauncherActivity
import com.hutao.launcher.R
import com.hutao.launcher.Tools
import com.hutao.launcher.databinding.FragmentAboutBinding
import com.hutao.launcher.updater.GitHubReleaseInfo
import com.hutao.launcher.updater.GitHubUpdateManager
import com.hutao.launcher.updater.UpdateCheckResult
import com.hutao.launcher.updater.UpdateDialogHelper
import kotlinx.coroutines.launch
import java.util.Locale

class AboutFragment : Fragment() {

    companion object {
        const val TAG = "AboutFragment"
    }

    private var _binding: FragmentAboutBinding? = null
    private val binding get() = _binding!!
    private var latestRelease: GitHubReleaseInfo? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAboutBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val ctx = requireContext()
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "aarch64"
        binding.aboutVersionText.text = String.format(
            Locale.US,
            "Version: %s  •  %s  •  Android %s (API %d)",
            GitHubUpdateManager.getCurrentDisplayVersion(),
            abi,
            Build.VERSION.RELEASE ?: "?",
            Build.VERSION.SDK_INT
        )
        binding.aboutPackageText.text = String.format(
            Locale.US,
            "Package: %s  |  Build #%d",
            BuildConfig.APPLICATION_ID,
            BuildConfig.VERSION_CODE
        )
        binding.aboutRepoChip.text = GitHubUpdateManager.getRepoSlug()

        applyTheme(ctx)
        loadHardwareTelemetry(ctx)
        bindCachedReleaseIfPresent()

        binding.aboutCheckUpdateBtn.setOnClickListener {
            triggerUpdateCheck(force = true)
        }

        binding.aboutDownloadUpdateBtn.setOnClickListener {
            val release = latestRelease ?: GitHubUpdateManager.cachedAvailableRelease
            if (release != null) {
                UpdateDialogHelper.showUpdateDialog(requireActivity(), release)
            } else {
                triggerUpdateCheck(force = true)
            }
        }

        binding.aboutGithubBtn.setOnClickListener {
            Tools.openURL(
                requireActivity(),
                "https://github.com/" + GitHubUpdateManager.getRepoSlug()
            )
        }

        binding.aboutDiscordBtn.setOnClickListener {
            Tools.openURL(requireActivity(), getString(R.string.discord_invite))
        }
    }

    override fun onResume() {
        super.onResume()
        context?.let { applyTheme(it) }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun applyTheme(ctx: Context) {
        val b = _binding ?: return
        val palette = HuTaoThemeManager.getPalette(ctx)
        b.aboutBrandCard.background = HuTaoThemeManager.createGlassCardDrawable(ctx, false)
        b.aboutUpdateCard.background = HuTaoThemeManager.createGlassCardDrawable(ctx, false)
        b.aboutTelemetryCard.background = HuTaoThemeManager.createGlassCardDrawable(ctx, false)
        b.aboutCreditsCard.background = HuTaoThemeManager.createGlassCardDrawable(ctx, false)

        b.aboutCheckUpdateBtn.background = HuTaoThemeManager.createGlassCardDrawable(ctx, true)
        b.aboutDownloadUpdateBtn.background = HuTaoThemeManager.createPrimaryButtonDrawable(ctx)
        b.aboutGithubBtn.background = HuTaoThemeManager.createGlassCardDrawable(ctx, true)
        b.aboutDiscordBtn.background = HuTaoThemeManager.createGlassCardDrawable(ctx, true)
        b.aboutRepoChip.background = HuTaoThemeManager.createStatusChipDrawable(ctx)
        b.aboutStackBadge.background = HuTaoThemeManager.createBadgeDrawable(ctx)
        b.aboutVersionText.setTextColor(palette.accent)
    }

    private fun loadHardwareTelemetry(ctx: Context) {
        viewLifecycleOwner.lifecycleScope.launch {
            val snap = SystemDiagnosticsHelper.collect(ctx)
            val b = _binding ?: return@launch
            b.aboutTelemetryBody.text = buildString {
                appendLine("Language Stack : Kotlin + Native Rust (hutao_*)")
                appendLine("SoC & ABI      : ${snap.socVendor} (${snap.abi}) • ${snap.cpuCores} Cores")
                appendLine("Big-Core Sched : >= ${snap.bigCoreThresholdPct}% peak frequency")
                appendLine("GPU Family     : ${snap.gpuFamily}${if (snap.turnipEnabled) " • Turnip Ready" else ""}")
                appendLine("GLES Renderer  : ${snap.gpuRenderer}")
                appendLine(
                    String.format(
                        Locale.US,
                        "Memory Load    : %.2f / %.2f GB (%d%%)",
                        snap.usedRamGb,
                        snap.totalRamGb,
                        snap.ramUsagePct
                    )
                )
                appendLine("JRE Runtimes   : ${snap.validJreCount} installed")
                append("Rust Engine    : ${if (snap.rustBridgeReady) "ACTIVE (JNI Ready)" else "STANDBY"}")
            }
        }
    }

    private fun bindCachedReleaseIfPresent() {
        val cached = GitHubUpdateManager.cachedAvailableRelease ?: return
        latestRelease = cached
        val b = _binding ?: return
        b.aboutUpdateStatusText.text = getString(R.string.about_update_found, cached.tagName)
        b.aboutDownloadUpdateBtn.visibility = View.VISIBLE
    }

    private fun triggerUpdateCheck(force: Boolean) {
        val b = _binding ?: return
        b.aboutCheckUpdateBtn.isEnabled = false
        b.aboutUpdateStatusText.text = getString(R.string.about_checking_updates)

        viewLifecycleOwner.lifecycleScope.launch {
            val result = GitHubUpdateManager.checkForUpdates(requireContext(), force = force)
            val currentBinding = _binding ?: return@launch
            currentBinding.aboutCheckUpdateBtn.isEnabled = true

            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    latestRelease = result.release
                    currentBinding.aboutUpdateStatusText.text =
                        getString(R.string.about_update_found, result.release.tagName)
                    currentBinding.aboutDownloadUpdateBtn.visibility = View.VISIBLE
                    (activity as? LauncherActivity)?.onGitHubUpdateDetected(result.release, openDialog = false)
                }

                is UpdateCheckResult.UpToDate -> {
                    latestRelease = null
                    currentBinding.aboutDownloadUpdateBtn.visibility = View.GONE
                    currentBinding.aboutUpdateStatusText.text = getString(
                        R.string.about_up_to_date,
                        result.latestTag ?: result.currentVersion
                    )
                }

                is UpdateCheckResult.Error -> {
                    currentBinding.aboutUpdateStatusText.text =
                        getString(R.string.about_update_error, result.message)
                }
            }
        }
    }
}
