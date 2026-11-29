package com.hutao.launcher.fragments

import android.content.Context
import android.content.Intent
import android.graphics.Outline
import android.os.Build
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.hutao.launcher.CustomControlsActivity
import com.hutao.launcher.R
import com.hutao.launcher.Tools
import com.hutao.launcher.databinding.FragmentLauncherBinding
import com.hutao.launcher.extra.ExtraConstants
import com.hutao.launcher.extra.ExtraCore
import com.hutao.launcher.multirt.MultiRTUtils
import com.hutao.launcher.prefs.LauncherPreferences
import com.hutao.launcher.prefs.screens.LauncherPreferenceAppearanceFragment
import com.hutao.launcher.prefs.screens.LauncherPreferenceJavaFragment
import com.hutao.launcher.prefs.screens.LauncherPreferenceVideoFragment
import com.hutao.launcher.progresskeeper.ProgressKeeper
import com.hutao.launcher.ui.HuTaoThemeManager
import com.hutao.launcher.ui.SystemDiagnosticsHelper
import com.hutao.launcher.utils.LogViewerDialog
import com.hutao.launcher.value.launcherprofiles.LauncherProfiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class MainMenuFragment : Fragment(R.layout.fragment_launcher) {

    companion object {
        const val TAG = "MainMenuFragment"
    }

    private var _binding: FragmentLauncherBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentLauncherBinding.bind(view)

        binding.discordButton.setOnClickListener {
            Tools.openURL(requireActivity(), getString(R.string.discord_invite))
        }

        binding.customControlButton.setOnClickListener {
            startActivity(Intent(requireContext(), CustomControlsActivity::class.java))
        }
        binding.customControlButton.setOnLongClickListener {
            Tools.swapFragment(
                requireActivity(),
                GamepadMapperFragment::class.java,
                GamepadMapperFragment.TAG,
                null
            )
            true
        }

        binding.videoSettingsButton.setOnClickListener {
            Tools.swapFragment(
                requireActivity(),
                LauncherPreferenceVideoFragment::class.java,
                "VIDEO_SETTINGS",
                null
            )
        }

        binding.appearanceSettingsButton.setOnClickListener {
            Tools.swapFragment(
                requireActivity(),
                LauncherPreferenceAppearanceFragment::class.java,
                "APPEARANCE_SETTINGS",
                null
            )
        }

        binding.installJarButton.setOnClickListener { runInstallerWithConfirmation(false) }
        binding.installJarButton.setOnLongClickListener {
            runInstallerWithConfirmation(true)
            true
        }

        binding.editProfileButton.setOnClickListener {
            binding.mcVersionSpinner.openProfileEditor(requireActivity())
        }

        binding.javaSettingsButton.setOnClickListener {
            Tools.swapFragment(
                requireActivity(),
                LauncherPreferenceJavaFragment::class.java,
                "JAVA_SETTINGS",
                null
            )
        }

        binding.accountMenuButton.setOnClickListener {
            ExtraCore.setValue(ExtraConstants.SELECT_AUTH_METHOD, true)
        }

        binding.hutaoCleanCacheButton.setOnClickListener { btn ->
            cleanLauncherCache(btn)
        }

        binding.playButton.setOnClickListener {
            ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true)
        }

        binding.shareLogsButton.setOnClickListener {
            LogViewerDialog.show(requireActivity())
        }
        binding.shareLogsButton.setOnLongClickListener {
            Tools.shareLog(requireContext())
            true
        }

        binding.openFilesButton.setOnClickListener { v ->
            val ctx = v.context
            Tools.switchDemo(Tools.isDemoProfile(ctx))
            if (Tools.isDemoProfile(ctx)) {
                Toast.makeText(ctx, R.string.toast_not_available_demo, Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            Tools.openPath(ctx, getCurrentProfileDirectory(), false)
        }

        refreshAppearance()
        updatePlayButtonLabel()
        updateDashboardMetrics()
    }

    override fun onResume() {
        super.onResume()
        _binding?.mcVersionSpinner?.reloadProfiles()
        refreshAppearance()
        updatePlayButtonLabel()
        updateDashboardMetrics()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    fun refreshAppearance() {
        val ctx = context ?: return
        val b = _binding ?: return
        applyThemeToMenu(ctx, b)
    }

    private fun cleanLauncherCache(btn: View) {
        btn.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            val freedBytes = withContext(Dispatchers.IO) {
                try {
                    val cacheDir = Tools.DIR_CACHE
                    if (cacheDir != null && cacheDir.isDirectory) {
                        deleteDirectoryContents(cacheDir)
                    } else {
                        0L
                    }
                } catch (_: Throwable) {
                    0L
                }
            }
            btn.isEnabled = true
            if (!isAdded) return@launch
            val freedMb = freedBytes / (1024.0 * 1024.0)
            Toast.makeText(
                requireContext(),
                String.format(Locale.US, "%s (%.1f MB)", getString(R.string.dash_cache_cleaned), freedMb),
                Toast.LENGTH_SHORT
            ).show()
            updateDashboardMetrics()
        }
    }

    private fun deleteDirectoryContents(dir: File): Long {
        var freed = 0L
        val children = dir.listFiles() ?: return 0L
        for (child in children) {
            freed += if (child.isDirectory) {
                val sub = deleteDirectoryContents(child)
                child.delete()
                sub
            } else {
                val len = child.length()
                if (child.delete()) len else 0L
            }
        }
        return freed
    }

    private fun updatePlayButtonLabel() {
        val b = _binding ?: return
        var subtitle = "Minecraft: Java Edition"
        try {
            val currentProfile = LauncherPreferences.DEFAULT_PREF
                ?.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, null)
            if (Tools.isValidString(currentProfile)) {
                LauncherProfiles.load()
                val prof = LauncherProfiles.mainProfileJson?.profiles?.get(currentProfile)
                if (prof != null && Tools.isValidString(prof.lastVersionId)) {
                    subtitle = "Minecraft ${prof.lastVersionId}"
                }
            }
        } catch (_: Throwable) {
        }

        val title = getString(R.string.dash_play_now)
        val ssb = SpannableStringBuilder("$title\n$subtitle")
        ssb.setSpan(RelativeSizeSpan(1.06f), 0, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        ssb.setSpan(RelativeSizeSpan(0.70f), title.length + 1, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        ssb.setSpan(ForegroundColorSpan(0xFFFFE5DC.toInt()), title.length + 1, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        b.playButton.text = ssb
    }

    private fun getShortRendererLabel(id: String?): String {
        return when (id) {
            "opengles3_mobileglues" -> "MobileGlues 4.0"
            "opengles3_ng_gl4es" -> "Krypton NG-GL4ES"
            "opengles3_desktopgl_zink_kopper" -> "Kopper Zink"
            "vulkan_zink" -> "Zink Vulkan"
            "opengles3_ltw" -> "LTW ES3"
            else -> "Holy GL4ES"
        }
    }

    private fun updateDashboardMetrics() {
        val ctx = context ?: return
        val b = _binding ?: return

        b.hutaoRendererChip.text = getShortRendererLabel(LauncherPreferences.PREF_RENDERER)
        val validJres = MultiRTUtils.getValidRuntimeCount()
        b.hutaoJreChip.text = if (validJres > 0) "JRE Ready: $validJres" else "JRE: Unpacking…"

        viewLifecycleOwner.lifecycleScope.launch {
            val snap = SystemDiagnosticsHelper.collect(ctx)
            val current = _binding ?: return@launch

            current.hutaoJreChip.text = if (snap.validJreCount > 0) {
                "JRE Ready: ${snap.validJreCount}"
            } else {
                "JRE: Unpacking…"
            }

            current.hutaoHeroSocBadge.text =
                "${snap.abi.uppercase(Locale.US)} • ${snap.socVendor.uppercase(Locale.US)}"

            current.hutaoMemoryText.text = String.format(
                Locale.US,
                "%.1f / %.1f GB (%d%%)",
                snap.usedRamGb,
                snap.totalRamGb,
                snap.ramUsagePct
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                current.hutaoMemoryBar.setProgress(snap.ramUsagePct, true)
            } else {
                current.hutaoMemoryBar.progress = snap.ramUsagePct
            }

            current.hutaoSocInfoText.text = String.format(
                Locale.US,
                "SoC: %s • %s • %d Cores • Big-Core >= %d%%",
                snap.socVendor,
                snap.gpuFamily,
                snap.cpuCores,
                snap.bigCoreThresholdPct
            )

            current.hutaoRustStatusText.text = String.format(
                Locale.US,
                "Rust Core (%s) • %s • %s • %s",
                if (snap.rustBridgeReady) "JNI Ready" else "Standby",
                snap.socVendor,
                if (snap.turnipEnabled) "Turnip + Kotlin Coroutines" else snap.gpuFamily,
                snap.gpuRenderer
            )
        }
    }

    private fun applyThemeToMenu(ctx: Context, b: FragmentLauncherBinding) {
        val palette = HuTaoThemeManager.getPalette(ctx)
        val radiusPx = HuTaoThemeManager.getCornerRadiusPx(ctx)

        b.hutaoHeroContainer.clipToOutline = true
        b.hutaoHeroContainer.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, radiusPx)
            }
        }
        b.hutaoHeroScrim.background = HuTaoThemeManager.createHeroScrimDrawable(ctx)
        b.hutaoWelcomeText.text = HuTaoThemeManager.getWelcomeText(ctx)
        b.hutaoHeroSocBadge.background = HuTaoThemeManager.createBadgeDrawable(ctx)

        val chipVisibility = if (HuTaoThemeManager.showStatusChips(ctx)) View.VISIBLE else View.GONE
        b.hutaoRendererChip.visibility = chipVisibility
        b.hutaoJreChip.visibility = chipVisibility
        b.hutaoRendererChip.background = HuTaoThemeManager.createStatusChipDrawable(ctx)
        b.hutaoJreChip.background = HuTaoThemeManager.createStatusChipDrawable(ctx)

        b.hutaoMemoryCard.visibility = if (HuTaoThemeManager.showMemoryCard(ctx)) View.VISIBLE else View.GONE
        b.hutaoMemoryCard.background = HuTaoThemeManager.createGlassCardDrawable(ctx, false)
        b.hutaoCleanCacheButton.background = HuTaoThemeManager.createPrimaryButtonDrawable(ctx)

        b.hutaoRustStatusBar.visibility = if (HuTaoThemeManager.showRustBar(ctx)) View.VISIBLE else View.GONE
        b.hutaoRustStatusBar.background = HuTaoThemeManager.createGlassCardDrawable(ctx, false)

        b.hutaoRightLaunchDock.background = HuTaoThemeManager.createGlassCardDrawable(ctx, false)
        b.hutaoDockBadge.background = HuTaoThemeManager.createBadgeDrawable(ctx)
        b.hutaoVersionCard.background = HuTaoThemeManager.createGlassCardDrawable(ctx, false)

        val interactiveButtons = listOf(
            b.javaSettingsButton,
            b.installJarButton,
            b.accountMenuButton,
            b.openFilesButton,
            b.videoSettingsButton,
            b.appearanceSettingsButton,
            b.customControlButton,
            b.shareLogsButton,
            b.discordButton
        )
        val cardBgButtons = interactiveButtons
        cardBgButtons.forEach { btn ->
            btn.background = HuTaoThemeManager.createGlassCardDrawable(ctx, true)
        }
        b.editProfileButton.background = HuTaoThemeManager.createGlassCardDrawable(ctx, true)
        b.hutaoMemoryText.setTextColor(palette.accent)
        b.playButton.background = HuTaoThemeManager.createPlayButtonDrawable(ctx)
        b.playButton.refreshTheme()
    }

    private fun getCurrentProfileDirectory(): File {
        val currentProfile = LauncherPreferences.DEFAULT_PREF
            ?.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, null)
        if (!Tools.isValidString(currentProfile)) return File(Tools.DIR_GAME_NEW)
        LauncherProfiles.load()
        val profileObject = LauncherProfiles.mainProfileJson?.profiles?.get(currentProfile)
            ?: return File(Tools.DIR_GAME_NEW)
        return Tools.getGameDirPath(profileObject)
    }

    private fun runInstallerWithConfirmation(isCustomArgs: Boolean) {
        if (Tools.isDemoProfile(requireContext())) {
            Toast.makeText(requireContext(), R.string.toast_not_available_demo, Toast.LENGTH_LONG).show()
            return
        }
        if (ProgressKeeper.getTaskCount() == 0) {
            Tools.installMod(requireActivity(), isCustomArgs)
        } else {
            Toast.makeText(requireContext(), R.string.tasks_ongoing, Toast.LENGTH_LONG).show()
        }
    }
}
