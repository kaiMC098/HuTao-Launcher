package com.hutao.launcher

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.hutao.launcher.contracts.OpenDocumentWithExtension
import com.hutao.launcher.extra.ExtraConstants
import com.hutao.launcher.extra.ExtraCore
import com.hutao.launcher.extra.ExtraListener
import com.hutao.launcher.fragments.BTAInstallFragment
import com.hutao.launcher.fragments.FabricInstallFragment
import com.hutao.launcher.fragments.ForgeInstallFragment
import com.hutao.launcher.fragments.GamepadMapperFragment
import com.hutao.launcher.fragments.LocalLoginFragment
import com.hutao.launcher.fragments.MainMenuFragment
import com.hutao.launcher.fragments.MicrosoftLoginFragment
import com.hutao.launcher.fragments.ModVersionListFragment
import com.hutao.launcher.fragments.OptiFineInstallFragment
import com.hutao.launcher.fragments.ProfileEditorFragment
import com.hutao.launcher.fragments.ProfileTypeSelectFragment
import com.hutao.launcher.fragments.QuiltInstallFragment
import com.hutao.launcher.fragments.SearchModFragment
import com.hutao.launcher.fragments.SelectAuthFragment
import com.hutao.launcher.lifecycle.ContextAwareDoneListener
import com.hutao.launcher.lifecycle.ContextExecutor
import com.hutao.launcher.modloaders.modpacks.ModloaderInstallTracker
import com.hutao.launcher.modloaders.modpacks.imagecache.IconCacheJanitor
import com.hutao.launcher.prefs.LauncherPreferences
import com.hutao.launcher.prefs.screens.LauncherPreferenceAppearanceFragment
import com.hutao.launcher.prefs.screens.LauncherPreferenceFragment
import com.hutao.launcher.progresskeeper.ProgressKeeper
import com.hutao.launcher.progresskeeper.TaskCountListener
import com.hutao.launcher.services.ProgressServiceKeeper
import com.hutao.launcher.tasks.AsyncMinecraftDownloader
import com.hutao.launcher.tasks.AsyncVersionList
import com.hutao.launcher.tasks.MinecraftDownloader
import com.hutao.launcher.ui.AboutFragment
import com.hutao.launcher.ui.HuTaoAmbientView
import com.hutao.launcher.ui.HuTaoThemeManager
import com.hutao.launcher.updater.GitHubReleaseInfo
import com.hutao.launcher.updater.GitHubUpdateManager
import com.hutao.launcher.updater.UpdateCheckResult
import com.hutao.launcher.updater.UpdateDialogHelper
import com.hutao.launcher.utils.DateUtils
import com.hutao.launcher.utils.NotificationUtils
import com.hutao.launcher.value.launcherprofiles.LauncherProfiles
import com.hutao.launcher.widgets.mcgui.ProgressLayout
import com.hutao.launcher.widgets.mcgui.mcAccountSpinner
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.text.ParseException

class LauncherActivity : BaseActivity(), PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {

    companion object {
        const val SETTING_FRAGMENT_TAG = "SETTINGS_FRAGMENT"

        private enum class SidebarTab {
            HOME,
            PROFILES,
            MODS,
            CONTROLS,
            SETTINGS,
            ABOUT
        }
    }

    @JvmField
    val modInstallerLauncher: ActivityResultLauncher<Any?> =
        registerForActivityResult(OpenDocumentWithExtension("jar")) { data ->
            if (data != null) Tools.launchModInstaller(this, data)
        }

    private lateinit var mAccountSpinner: mcAccountSpinner
    private lateinit var mFragmentView: FragmentContainerView
    private lateinit var mSettingsButton: ImageButton
    private lateinit var mProgressLayout: ProgressLayout
    private lateinit var mProgressServiceKeeper: ProgressServiceKeeper
    private lateinit var mInstallTracker: ModloaderInstallTracker
    private lateinit var mNotificationManager: NotificationManager

    private var activeTab: SidebarTab = SidebarTab.HOME
    private var updateBannerDismissed = false
    private var currentUpdateRelease: GitHubReleaseInfo? = null

    private lateinit var mRequestNotificationPermissionLauncher: ActivityResultLauncher<String>
    private var mRequestNotificationPermissionRunnable: WeakReference<Runnable>? = null

    private val mFragmentCallbackListener = object : FragmentManager.FragmentLifecycleCallbacks() {
        override fun onFragmentResumed(fm: FragmentManager, f: Fragment) {
            if (!::mSettingsButton.isInitialized) return
            mSettingsButton.setImageDrawable(
                ContextCompat.getDrawable(
                    baseContext,
                    if (f is MainMenuFragment) R.drawable.ic_hutao_java_gear else R.drawable.ic_menu_home
                )
            )
            activeTab = resolveTabForFragment(f)
            updateSidebarSelectionVisuals(HuTaoThemeManager.getPalette(this@LauncherActivity))
        }
    }

    @Suppress("DEPRECATION")
    private val mBackPreferenceListener = ExtraListener<String> { _, value ->
        if (value == "true") onBackPressed()
        false
    }

    private val mSelectAuthMethod = ExtraListener<Boolean> { _, _ ->
        val fragment = supportFragmentManager.findFragmentById(mFragmentView.id)
        if (fragment !is MainMenuFragment) return@ExtraListener false
        Tools.swapFragment(this, SelectAuthFragment::class.java, SelectAuthFragment.TAG, null)
        false
    }

    private val mSettingButtonListener = View.OnClickListener {
        val fragment = supportFragmentManager.findFragmentById(mFragmentView.id)
        if (fragment is MainMenuFragment) {
            navigateFromSidebar(LauncherPreferenceFragment::class.java, SETTING_FRAGMENT_TAG)
        } else {
            Tools.backToMainMenu(this)
        }
    }

    private val mLaunchGameListener = ExtraListener<Boolean> { _, _ ->
        if (mProgressLayout.hasProcesses()) {
            Toast.makeText(this, R.string.tasks_ongoing, Toast.LENGTH_LONG).show()
            return@ExtraListener false
        }

        val selectedProfile = LauncherPreferences.DEFAULT_PREF
            ?.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, "") ?: ""
        val profiles = LauncherProfiles.mainProfileJson?.profiles
        if (profiles == null || !profiles.containsKey(selectedProfile)) {
            Toast.makeText(this, R.string.error_no_version, Toast.LENGTH_LONG).show()
            return@ExtraListener false
        }

        val prof = profiles[selectedProfile]
        if (prof == null || prof.lastVersionId == null || prof.lastVersionId == "Unknown") {
            Toast.makeText(this, R.string.error_no_version, Toast.LENGTH_LONG).show()
            return@ExtraListener false
        }

        val account = mAccountSpinner.selectedAccount
        if (account == null) {
            Toast.makeText(this, R.string.no_saved_accounts, Toast.LENGTH_LONG).show()
            ExtraCore.setValue(ExtraConstants.SELECT_AUTH_METHOD, true)
            return@ExtraListener false
        }

        val normalizedVersionId = AsyncMinecraftDownloader.normalizeVersionId(prof.lastVersionId)
        val mcVersion = AsyncMinecraftDownloader.getListedVersion(normalizedVersionId)

        if (account.isDemo) {
            var isOlderThan13 = true
            if (mcVersion != null) {
                try {
                    isOlderThan13 = DateUtils.dateBefore(
                        DateUtils.parseReleaseDate(mcVersion.releaseTime),
                        2012,
                        6,
                        22
                    )
                } catch (_: ParseException) {
                }
            }
            if (isOlderThan13) {
                Toast.makeText(this, R.string.toast_not_available_demo, Toast.LENGTH_LONG).show()
                return@ExtraListener false
            }
        }

        MinecraftDownloader().start(
            this,
            mcVersion,
            normalizedVersionId,
            ContextAwareDoneListener(this, normalizedVersionId)
        )
        false
    }

    private val mDoubleLaunchPreventionListener = TaskCountListener { taskCount ->
        if (taskCount > 0) {
            Tools.runOnUiThread {
                mNotificationManager.cancel(NotificationUtils.NOTIFICATION_ID_GAME_START)
            }
        }
    }

    override fun shouldIgnoreNotch(): Boolean = LauncherPreferences.PREF_IGNORE_NOTCH

    override fun setFullscreen(): Boolean = HuTaoThemeManager.isFullscreenEnabled(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_hutao_launcher)

        val fragmentManager = supportFragmentManager
        if (fragmentManager.backStackEntryCount < 1) {
            fragmentManager.beginTransaction()
                .setReorderingAllowed(true)
                .addToBackStack("ROOT")
                .add(R.id.container_fragment, MainMenuFragment::class.java, null, "ROOT")
                .commit()
        }

        IconCacheJanitor.runJanitor()
        mRequestNotificationPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isAllowed ->
            if (!isAllowed) {
                handleNoNotificationPermission()
            } else {
                Tools.getWeakReference(mRequestNotificationPermissionRunnable)?.run()
            }
        }

        window.setBackgroundDrawable(null)
        bindViews()
        checkNotificationPermission()

        mNotificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ProgressKeeper.addTaskCountListener(mDoubleLaunchPreventionListener)
        mProgressServiceKeeper = ProgressServiceKeeper(this)
        ProgressKeeper.addTaskCountListener(mProgressServiceKeeper)
        ProgressKeeper.addTaskCountListener(mProgressLayout)

        ExtraCore.addExtraListener(ExtraConstants.BACK_PREFERENCE, mBackPreferenceListener)
        ExtraCore.addExtraListener(ExtraConstants.SELECT_AUTH_METHOD, mSelectAuthMethod)
        ExtraCore.addExtraListener(ExtraConstants.LAUNCH_GAME, mLaunchGameListener)

        AsyncVersionList().getVersionList(
            { versions -> ExtraCore.setValue(ExtraConstants.RELEASE_TABLE, versions) },
            false
        )

        mInstallTracker = ModloaderInstallTracker(this)
        mProgressLayout.observe(ProgressLayout.DOWNLOAD_MINECRAFT)
        mProgressLayout.observe(ProgressLayout.UNPACK_RUNTIME)
        mProgressLayout.observe(ProgressLayout.INSTALL_MODPACK)
        mProgressLayout.observe(ProgressLayout.AUTHENTICATE_MICROSOFT)
        mProgressLayout.observe(ProgressLayout.DOWNLOAD_VERSION_LIST)

        handleUpdateIntentOrAutoCheck(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleUpdateIntentOrAutoCheck(intent)
    }

    override fun onResume() {
        super.onResume()
        ContextExecutor.setActivity(this)
        mInstallTracker.attach()
        refreshLauncherTheme()
        findViewById<HuTaoAmbientView?>(R.id.hutao_ambient_view)?.setPaused(false)
    }

    override fun onPause() {
        super.onPause()
        ContextExecutor.clearActivity()
        mInstallTracker.detach()
        findViewById<HuTaoAmbientView?>(R.id.hutao_ambient_view)?.setPaused(true)
    }

    override fun onStart() {
        super.onStart()
        supportFragmentManager.registerFragmentLifecycleCallbacks(mFragmentCallbackListener, true)
    }

    override fun onDestroy() {
        super.onDestroy()
        mProgressLayout.cleanUpObservers()
        ProgressKeeper.removeTaskCountListener(mProgressLayout)
        ProgressKeeper.removeTaskCountListener(mProgressServiceKeeper)
        ProgressKeeper.removeTaskCountListener(mDoubleLaunchPreventionListener)
        ExtraCore.removeExtraListenerFromValue(ExtraConstants.BACK_PREFERENCE, mBackPreferenceListener)
        ExtraCore.removeExtraListenerFromValue(ExtraConstants.SELECT_AUTH_METHOD, mSelectAuthMethod)
        ExtraCore.removeExtraListenerFromValue(ExtraConstants.LAUNCH_GAME, mLaunchGameListener)
        supportFragmentManager.unregisterFragmentLifecycleCallbacks(mFragmentCallbackListener)
    }

    override fun onPreferenceStartFragment(
        caller: PreferenceFragmentCompat,
        pref: Preference
    ): Boolean {
        val fragmentClassName = pref.fragment ?: return false
        val fragment = supportFragmentManager.fragmentFactory.instantiate(classLoader, fragmentClassName)
        fragment.arguments = pref.extras
        supportFragmentManager.beginTransaction().apply {
            setReorderingAllowed(true)
            if (HuTaoThemeManager.isSwapAnimEnabled(this@LauncherActivity)) {
                setCustomAnimations(
                    R.anim.zalith_fade_slide_in,
                    R.anim.zalith_fade_slide_out,
                    R.anim.zalith_pop_in,
                    R.anim.zalith_pop_out
                )
            }
            addToBackStack(fragmentClassName)
            replace(R.id.container_fragment, fragment, fragmentClassName)
            commit()
        }
        return true
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onBackPressed() {
        val msFragment = getVisibleFragment(MicrosoftLoginFragment.TAG) as? MicrosoftLoginFragment
        if (msFragment != null && msFragment.canGoBack()) {
            msFragment.goBack()
            return
        }
        if (getVisibleFragment("ROOT") != null) {
            finish()
            return
        }
        super.onBackPressed()
    }

    override fun onAttachedToWindow() {
        LauncherPreferences.computeNotchSize(this)
    }

    private fun getVisibleFragment(tag: String): Fragment? {
        val fragment = supportFragmentManager.findFragmentByTag(tag)
        return if (fragment != null && fragment.isVisible) fragment else null
    }

    private fun checkNotificationPermission() {
        if (LauncherPreferences.PREF_SKIP_NOTIFICATION_PERMISSION_CHECK || checkForNotificationPermission()) {
            return
        }
        if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.POST_NOTIFICATIONS)) {
            showNotificationPermissionReasoning()
            return
        }
        askForNotificationPermission(null)
    }

    private fun showNotificationPermissionReasoning() {
        AlertDialog.Builder(this)
            .setTitle(R.string.notification_permission_dialog_title)
            .setMessage(R.string.notification_permission_dialog_text)
            .setPositiveButton(android.R.string.ok) { _, _ -> askForNotificationPermission(null) }
            .setNegativeButton(android.R.string.cancel) { _, _ -> handleNoNotificationPermission() }
            .show()
    }

    private fun handleNoNotificationPermission() {
        LauncherPreferences.PREF_SKIP_NOTIFICATION_PERMISSION_CHECK = true
        LauncherPreferences.DEFAULT_PREF?.edit()
            ?.putBoolean(LauncherPreferences.PREF_KEY_SKIP_NOTIFICATION_CHECK, true)
            ?.apply()
        Toast.makeText(this, R.string.notification_permission_toast, Toast.LENGTH_LONG).show()
    }

    fun checkForNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_DENIED
    }

    fun askForNotificationPermission(onSuccessRunnable: Runnable?) {
        if (Build.VERSION.SDK_INT < 33) return
        if (onSuccessRunnable != null) {
            mRequestNotificationPermissionRunnable = WeakReference(onSuccessRunnable)
        }
        mRequestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun bindViews() {
        mFragmentView = findViewById(R.id.container_fragment)
        mSettingsButton = findViewById(R.id.setting_button)
        mAccountSpinner = findViewById(R.id.account_spinner)
        mProgressLayout = findViewById(R.id.progress_layout)
        mSettingsButton.setOnClickListener(mSettingButtonListener)

        val verSub = findViewById<TextView?>(R.id.hutao_version_subtitle)
        verSub?.let {
            val ver = GitHubUpdateManager.getCurrentDisplayVersion()
            it.text = "Kotlin + Rust • ${ver.take(18)}"
        }

        findViewById<View?>(R.id.nav_home)?.setOnClickListener {
            Tools.backToMainMenu(this)
        }
        findViewById<View?>(R.id.nav_profiles)?.setOnClickListener {
            navigateFromSidebar(ProfileTypeSelectFragment::class.java, ProfileTypeSelectFragment.TAG)
        }
        findViewById<View?>(R.id.nav_mods)?.setOnClickListener {
            navigateFromSidebar(SearchModFragment::class.java, SearchModFragment.TAG)
        }
        findViewById<View?>(R.id.nav_controls)?.apply {
            setOnClickListener {
                startActivity(Intent(this@LauncherActivity, CustomControlsActivity::class.java))
            }
            setOnLongClickListener {
                navigateFromSidebar(GamepadMapperFragment::class.java, GamepadMapperFragment.TAG)
                true
            }
        }
        findViewById<View?>(R.id.nav_settings)?.setOnClickListener {
            navigateFromSidebar(LauncherPreferenceFragment::class.java, SETTING_FRAGMENT_TAG)
        }
        findViewById<View?>(R.id.nav_about)?.setOnClickListener {
            navigateFromSidebar(AboutFragment::class.java, AboutFragment.TAG)
        }

        findViewById<View?>(R.id.github_top_button)?.setOnClickListener {
            Tools.openURL(this, "https://github.com/" + GitHubUpdateManager.getRepoSlug())
        }
        findViewById<View?>(R.id.discord_top_button)?.setOnClickListener {
            Tools.openURL(this, getString(R.string.discord_invite))
        }
        findViewById<View?>(R.id.theme_top_button)?.setOnClickListener {
            navigateFromSidebar(LauncherPreferenceAppearanceFragment::class.java, "APPEARANCE_SETTINGS")
        }

        val banner = findViewById<View?>(R.id.hutao_update_banner)
        val bannerAction = findViewById<View?>(R.id.hutao_update_banner_action)
        val bannerClose = findViewById<View?>(R.id.hutao_update_banner_close)
        val openUpdate = View.OnClickListener {
            currentUpdateRelease?.let { release ->
                UpdateDialogHelper.showUpdateDialog(this, release)
            }
        }
        banner?.setOnClickListener(openUpdate)
        bannerAction?.setOnClickListener(openUpdate)
        bannerClose?.setOnClickListener {
            updateBannerDismissed = true
            banner?.visibility = View.GONE
        }

        refreshLauncherTheme()
    }

    private fun navigateFromSidebar(fragmentClass: Class<out Fragment>, tag: String) {
        val current = supportFragmentManager.findFragmentById(R.id.container_fragment)
        if (current != null && current::class.java == fragmentClass) return
        supportFragmentManager.popBackStack("ROOT", 0)
        Tools.swapFragment(this, fragmentClass, tag, null)
    }

    private fun resolveTabForFragment(f: Fragment): SidebarTab {
        return when (f) {
            is MainMenuFragment -> SidebarTab.HOME
            is AboutFragment -> SidebarTab.ABOUT
            is LauncherPreferenceFragment -> SidebarTab.SETTINGS
            is SearchModFragment, is ModVersionListFragment<*> -> SidebarTab.MODS
            is GamepadMapperFragment -> SidebarTab.CONTROLS
            is ProfileTypeSelectFragment,
            is ProfileEditorFragment,
            is FabricInstallFragment,
            is QuiltInstallFragment,
            is ForgeInstallFragment,
            is OptiFineInstallFragment,
            is BTAInstallFragment,
            is SelectAuthFragment,
            is MicrosoftLoginFragment,
            is LocalLoginFragment -> SidebarTab.PROFILES
            else -> SidebarTab.HOME
        }
    }

    private fun updateSidebarSelectionVisuals(palette: HuTaoThemeManager.Palette) {
        val navItems = listOf(
            Triple(SidebarTab.HOME, R.id.nav_home, R.id.nav_home_label),
            Triple(SidebarTab.PROFILES, R.id.nav_profiles, R.id.nav_profiles_label),
            Triple(SidebarTab.MODS, R.id.nav_mods, R.id.nav_mods_label),
            Triple(SidebarTab.CONTROLS, R.id.nav_controls, R.id.nav_controls_label),
            Triple(SidebarTab.SETTINGS, R.id.nav_settings, R.id.nav_settings_label),
            Triple(SidebarTab.ABOUT, R.id.nav_about, R.id.nav_about_label)
        )
        for ((tab, containerId, labelId) in navItems) {
            val selected = tab == activeTab
            findViewById<View?>(containerId)?.background =
                HuTaoThemeManager.createNavItemDrawable(this, selected)
            findViewById<TextView?>(labelId)?.setTextColor(
                if (selected) palette.accent else Color.parseColor("#F7ECE6")
            )
        }
    }

    fun refreshLauncherTheme() {
        try {
            val palette = HuTaoThemeManager.getPalette(this)
            HuTaoThemeManager.applyRootBackground(
                this,
                findViewById(R.id.hutao_custom_bg_image),
                findViewById(R.id.hutao_bg_dim_overlay),
                findViewById(R.id.hutao_ambient_view)
            )
            findViewById<LinearLayout?>(R.id.hutao_left_sidebar)?.background =
                HuTaoThemeManager.createSidebarDrawable(this)
            findViewById<TextView?>(R.id.hutao_version_subtitle)?.setTextColor(palette.accent)
            updateSidebarSelectionVisuals(palette)

            for (id in intArrayOf(
                R.id.github_top_button,
                R.id.discord_top_button,
                R.id.theme_top_button,
                R.id.setting_button
            )) {
                findViewById<View?>(id)?.background = HuTaoThemeManager.createPillDrawable(this)
            }
            if (::mAccountSpinner.isInitialized) {
                mAccountSpinner.background = HuTaoThemeManager.createPillDrawable(this)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                window.statusBarColor = palette.topBarBase
                window.navigationBarColor = palette.bgEnd
            }

            (supportFragmentManager.findFragmentById(R.id.container_fragment) as? MainMenuFragment)
                ?.refreshAppearance()

            Tools.setFullscreen(this, setFullscreen())
        } catch (_: Throwable) {
        }
    }

    private fun handleUpdateIntentOrAutoCheck(incomingIntent: Intent?) {
        val openFromNotif = incomingIntent?.getBooleanExtra(GitHubUpdateManager.EXTRA_OPEN_UPDATE_DIALOG, false) == true
        if (openFromNotif) {
            incomingIntent?.removeExtra(GitHubUpdateManager.EXTRA_OPEN_UPDATE_DIALOG)
        }

        val cached = GitHubUpdateManager.cachedAvailableRelease
        if (cached != null) {
            onGitHubUpdateDetected(cached, openDialog = openFromNotif)
            if (!openFromNotif && !GitHubUpdateManager.shouldAutoCheck(this)) return
        } else if (!openFromNotif && !GitHubUpdateManager.shouldAutoCheck(this)) {
            return
        }

        lifecycleScope.launch {
            when (val result = GitHubUpdateManager.checkForUpdates(this@LauncherActivity, force = openFromNotif)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    onGitHubUpdateDetected(result.release, openDialog = openFromNotif)
                }
                else -> Unit
            }
        }
    }

    fun onGitHubUpdateDetected(release: GitHubReleaseInfo, openDialog: Boolean = false) {
        currentUpdateRelease = release
        findViewById<View?>(R.id.nav_about_update_dot)?.visibility = View.VISIBLE

        if (!updateBannerDismissed) {
            findViewById<TextView?>(R.id.hutao_update_banner_text)?.text =
                getString(R.string.update_banner_available, release.tagName)
            findViewById<View?>(R.id.hutao_update_banner)?.visibility = View.VISIBLE
        }

        GitHubUpdateManager.postUpdateNotificationIfNew(this, release)
        if (openDialog && !isFinishing && !isDestroyed) {
            UpdateDialogHelper.showUpdateDialog(this, release)
        }
    }
}
