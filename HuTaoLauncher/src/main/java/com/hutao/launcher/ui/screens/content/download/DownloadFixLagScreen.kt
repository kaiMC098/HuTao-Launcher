package com.hutao.launcher.ui.screens.content.download

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hutao.launcher.R
import com.hutao.launcher.game.addons.modloader.ModLoader
import com.hutao.launcher.game.download.game.GameInstaller
import com.hutao.launcher.game.download.modpack.fixlag.FixLagCatalog
import com.hutao.launcher.game.download.modpack.fixlag.FixLagPresetProfile
import com.hutao.launcher.game.download.modpack.fixlag.FixLagSynthesizer
import com.hutao.launcher.game.download.modpack.fixlag.ResolvedFixLagMod
import com.hutao.launcher.game.download.modpack.fixlag.SynthesizedFixLagPlan
import com.hutao.launcher.game.version.installed.Version
import com.hutao.launcher.game.version.installed.VersionsManager
import com.hutao.launcher.game.version.mod.diagnostics.DiagnosticIssueKind
import com.hutao.launcher.game.version.mod.diagnostics.DiagnosticSeverity
import com.hutao.launcher.ui.AndroidStringText
import com.hutao.launcher.ui.androidText
import com.hutao.launcher.ui.base.BaseScreen
import com.hutao.launcher.ui.components.MarqueeText
import com.hutao.launcher.ui.screens.NestedNavKey
import com.hutao.launcher.ui.screens.NormalNavKey
import com.hutao.launcher.ui.screens.TitledNavKey
import com.hutao.launcher.ui.screens.content.elements.TitleTaskFlowDialog
import com.hutao.launcher.ui.theme.cardColor
import com.hutao.launcher.ui.theme.itemColor
import com.hutao.launcher.ui.theme.onCardColor
import com.hutao.launcher.utils.file.formatFileSize
import com.hutao.launcher.viewmodel.ErrorViewModel
import com.hutao.launcher.viewmodel.EventViewModel
import com.hutao.launcher.viewmodel.sendKeepScreen
import com.hutao.launcher.viewmodel.sendToast
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private enum class FixLagInstallMode {
    NEW_MODPACK,
    EXISTING_VERSION
}

private class DownloadFixLagViewModel : ViewModel() {
    var selectedProfile by mutableStateOf(FixLagPresetProfile.ULTRA_FPS)
    var installMode by mutableStateOf(FixLagInstallMode.NEW_MODPACK)
    var selectedMcVersion by mutableStateOf("1.21.1")
    var selectedLoader by mutableStateOf(ModLoader.FABRIC)
    var customVersionName by mutableStateOf("HuTao FixLag 1.21.1 Fabric")
    var customNameEdited by mutableStateOf(false)
    var selectedExistingVersion by mutableStateOf<Version?>(null)
    var applyFpsOptions by mutableStateOf(true)

    var isSynthesizing by mutableStateOf(false)
    var synthError by mutableStateOf<String?>(null)
    var plan by mutableStateOf<SynthesizedFixLagPlan?>(null)

    var isResolvingLoader by mutableStateOf(false)
    var activeInstaller by mutableStateOf<GameInstaller?>(null)

    private var synthJob: Job? = null

    fun updateAutoNameIfPristine() {
        if (!customNameEdited) {
            customVersionName = "HuTao FixLag ${selectedMcVersion.trim()} ${selectedLoader.displayName}"
        }
    }

    fun selectExistingVersion(ver: Version?) {
        selectedExistingVersion = ver
        val info = ver?.getVersionInfo() ?: return
        selectedMcVersion = info.minecraftVersion
        val matchedLoader = info.loaderInfos.firstOrNull {
            it.loader in FixLagCatalog.SUPPORTED_LOADERS
        }?.loader
        if (matchedLoader != null) {
            selectedLoader = matchedLoader
        }
        plan = null
        synthError = null
    }

    fun synthesize() {
        synthJob?.cancel()
        val targetMc = selectedMcVersion.trim()
        if (targetMc.isEmpty()) return
        val existingTarget = if (installMode == FixLagInstallMode.EXISTING_VERSION) {
            selectedExistingVersion
        } else null

        synthJob = viewModelScope.launch {
            isSynthesizing = true
            synthError = null
            runCatching {
                FixLagSynthesizer.synthesizePlan(
                    mcVersion = targetMc,
                    loader = selectedLoader,
                    profile = selectedProfile,
                    existingVersion = existingTarget
                )
            }.onSuccess { result ->
                plan = result
            }.onFailure { err ->
                synthError = err.localizedMessage ?: err.message ?: err::class.simpleName
            }
            isSynthesizing = false
        }
    }

    fun toggleModSelection(projectId: String) {
        val current = plan ?: return
        val updatedMods = current.mods.map { mod ->
            if (mod.projectId == projectId) mod.copy(selected = !mod.selected) else mod
        }
        val diagnostics = FixLagSynthesizer.validateModSelectionDiagnostics(
            mcVersion = current.mcVersion,
            loader = current.loader,
            existingInstalledMods = current.existingInstalledMods,
            planMods = updatedMods
        )
        plan = current.copy(mods = updatedMods, diagnostics = diagnostics)
    }

    fun disableConflictingModFromPlan(modIdLower: String) {
        val current = plan ?: return
        val updatedMods = current.mods.map { mod ->
            if (mod.canonicalModId.equals(modIdLower, ignoreCase = true) ||
                mod.displayName.equals(modIdLower, ignoreCase = true)
            ) {
                mod.copy(selected = false)
            } else mod
        }
        val diagnostics = FixLagSynthesizer.validateModSelectionDiagnostics(
            mcVersion = current.mcVersion,
            loader = current.loader,
            existingInstalledMods = current.existingInstalledMods,
            planMods = updatedMods
        )
        plan = current.copy(mods = updatedMods, diagnostics = diagnostics)
    }

    fun installPlan(
        context: Context,
        eventViewModel: EventViewModel,
        submitError: (ErrorViewModel.ThrowableMessage) -> Unit
    ) {
        val currentPlan = plan ?: return
        val selectedMods = currentPlan.mods.filter { it.selected }
        if (selectedMods.isEmpty()) {
            eventViewModel.sendToast(androidText(R.string.fixlag_no_mods_selected))
            return
        }

        if (installMode == FixLagInstallMode.EXISTING_VERSION) {
            val existing = currentPlan.existingTargetVersion ?: selectedExistingVersion
            if (existing == null) {
                eventViewModel.sendToast(androidText(R.string.fixlag_pick_existing_version))
                return
            }
            FixLagSynthesizer.installModsIntoVersion(
                context = context,
                targetVersion = existing,
                selectedMods = selectedMods,
                applyFpsOptions = applyFpsOptions,
                submitError = submitError
            )
            eventViewModel.sendToast(
                androidText(R.string.fixlag_install_started, existing.getVersionName()),
                Toast.LENGTH_LONG
            )
            return
        }

        // Mode NEW_MODPACK: resolve modloader version, run GameInstaller, then inject all Fix-Lag mods + options.txt
        val newName = customVersionName.trim().ifBlank {
            "HuTao FixLag ${currentPlan.mcVersion} ${currentPlan.loader.displayName}"
        }
        if (VersionsManager.isVersionExists(newName, checkJson = true)) {
            submitError(
                ErrorViewModel.ThrowableMessage(
                    title = androidText(R.string.generic_warning),
                    message = androidText(R.string.fixlag_error_version_exists)
                )
            )
            return
        }

        viewModelScope.launch {
            isResolvingLoader = true
            val infoResult = FixLagSynthesizer.buildNewModpackGameInfo(
                mcVersion = currentPlan.mcVersion,
                loader = currentPlan.loader,
                customVersionName = newName
            )
            isResolvingLoader = false

            infoResult.onFailure { th ->
                submitError(
                    ErrorViewModel.ThrowableMessage(
                        title = androidText(R.string.download_install_error_title),
                        message = androidText(th.localizedMessage ?: th.message ?: "Failed to resolve loader")
                    )
                )
            }.onSuccess { info ->
                eventViewModel.sendKeepScreen(true)
                val installer = GameInstaller(context, info, viewModelScope)
                activeInstaller = installer
                installer.installGame(
                    onInstalled = { installedVerName ->
                        activeInstaller = null
                        VersionsManager.refresh("[FixLagModpack] GameInstaller.onInstalled", installedVerName)
                        viewModelScope.launch {
                            VersionsManager.waitForRefresh()
                            val installedVer = VersionsManager.versions.value.firstOrNull {
                                it.getVersionName() == installedVerName
                            }
                            eventViewModel.sendKeepScreen(false)
                            if (installedVer != null) {
                                FixLagSynthesizer.installModsIntoVersion(
                                    context = context,
                                    targetVersion = installedVer,
                                    selectedMods = selectedMods,
                                    applyFpsOptions = applyFpsOptions,
                                    submitError = submitError
                                )
                                eventViewModel.sendToast(
                                    androidText(R.string.fixlag_install_started, installedVerName),
                                    Toast.LENGTH_LONG
                                )
                            }
                        }
                    },
                    onError = { th ->
                        activeInstaller = null
                        eventViewModel.sendKeepScreen(false)
                        submitError(
                            ErrorViewModel.ThrowableMessage(
                                title = androidText(R.string.download_install_error_title),
                                message = androidText(th.localizedMessage ?: th.message ?: "Install error")
                            )
                        )
                    },
                    onGameAlreadyInstalled = {
                        activeInstaller = null
                        eventViewModel.sendKeepScreen(false)
                        submitError(
                            ErrorViewModel.ThrowableMessage(
                                title = androidText(R.string.generic_warning),
                                message = androidText(R.string.fixlag_error_version_exists)
                            )
                        )
                    }
                )
            }
        }
    }

    fun cancelInstall(eventViewModel: EventViewModel) {
        activeInstaller?.cancelInstall()
        activeInstaller = null
        eventViewModel.sendKeepScreen(false)
    }

    override fun onCleared() {
        synthJob?.cancel()
        activeInstaller?.cancelInstall()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadFixLagScreen(
    mainScreenKey: TitledNavKey?,
    downloadScreenKey: TitledNavKey?,
    eventViewModel: EventViewModel,
    submitError: (ErrorViewModel.ThrowableMessage) -> Unit
) {
    BaseScreen(
        levels1 = listOf(
            Pair(NestedNavKey.Download::class.java, mainScreenKey)
        ),
        Triple(NormalNavKey.FixLagModpack, downloadScreenKey, false)
    ) { _ ->
        val context = LocalContext.current
        val vm: DownloadFixLagViewModel = viewModel { DownloadFixLagViewModel() }
        val installedVersions by VersionsManager.versions.collectAsStateWithLifecycle()

        // Active GameInstaller flow dialog when installing a brand-new Fix-Lag profile
        vm.activeInstaller?.let { installer ->
            val tasks by installer.tasksFlow.collectAsStateWithLifecycle()
            val logOutput by installer.logOutput.collectAsStateWithLifecycle()
            if (tasks.isNotEmpty()) {
                TitleTaskFlowDialog(
                    title = stringResource(R.string.download_game_install_title),
                    tasks = tasks,
                    onCancel = { vm.cancelInstall(eventViewModel) },
                    logOutput = logOutput
                )
            }
        }

        LaunchedEffect(Unit) {
            if (vm.plan == null && !vm.isSynthesizing) {
                vm.synthesize()
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left Panel: Version, Loader, Preset Configuration
            Surface(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(18.dp),
                color = cardColor(),
                contentColor = onCardColor(),
                tonalElevation = 2.dp
            ) {
                val leftScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(leftScroll)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.fixlag_screen_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.fixlag_screen_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Target Mode Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            modifier = Modifier.weight(1f),
                            selected = vm.installMode == FixLagInstallMode.NEW_MODPACK,
                            onClick = {
                                vm.installMode = FixLagInstallMode.NEW_MODPACK
                                vm.plan = null
                            },
                            label = { MarqueeText(text = stringResource(R.string.fixlag_mode_new)) }
                        )
                        FilterChip(
                            modifier = Modifier.weight(1f),
                            selected = vm.installMode == FixLagInstallMode.EXISTING_VERSION,
                            onClick = {
                                vm.installMode = FixLagInstallMode.EXISTING_VERSION
                                if (vm.selectedExistingVersion == null && installedVersions.isNotEmpty()) {
                                    vm.selectExistingVersion(installedVersions.first())
                                } else {
                                    vm.plan = null
                                }
                            },
                            label = { MarqueeText(text = stringResource(R.string.fixlag_mode_existing)) }
                        )
                    }

                    // Optimization Profile
                    Text(
                        text = stringResource(R.string.fixlag_section_profile),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FixLagPresetProfile.entries.forEach { profile ->
                            val isSelected = vm.selectedProfile == profile
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        vm.selectedProfile = profile
                                        vm.plan = null
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else itemColor(),
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = stringResource(profile.titleRes),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(profile.subtitleRes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    if (vm.installMode == FixLagInstallMode.NEW_MODPACK) {
                        Text(
                            text = stringResource(R.string.fixlag_section_mc_version),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FixLagCatalog.POPULAR_VERSIONS.forEach { ver ->
                                FilterChip(
                                    selected = vm.selectedMcVersion == ver,
                                    onClick = {
                                        vm.selectedMcVersion = ver
                                        vm.updateAutoNameIfPristine()
                                        vm.plan = null
                                    },
                                    label = { Text(ver) }
                                )
                            }
                        }
                        OutlinedTextField(
                            modifier = Modifier.fillMaxWidth(),
                            value = vm.selectedMcVersion,
                            onValueChange = {
                                vm.selectedMcVersion = it
                                vm.updateAutoNameIfPristine()
                            },
                            singleLine = true,
                            label = { Text(stringResource(R.string.fixlag_custom_mc_hint)) }
                        )

                        Text(
                            text = stringResource(R.string.fixlag_section_loader),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FixLagCatalog.SUPPORTED_LOADERS.forEach { loader ->
                                FilterChip(
                                    selected = vm.selectedLoader == loader,
                                    onClick = {
                                        vm.selectedLoader = loader
                                        vm.updateAutoNameIfPristine()
                                        vm.plan = null
                                    },
                                    label = { Text(loader.displayName) }
                                )
                            }
                        }

                        OutlinedTextField(
                            modifier = Modifier.fillMaxWidth(),
                            value = vm.customVersionName,
                            onValueChange = {
                                vm.customNameEdited = true
                                vm.customVersionName = it
                            },
                            singleLine = true,
                            label = { Text(stringResource(R.string.fixlag_profile_name_label)) }
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.fixlag_pick_existing_version),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (installedVersions.isEmpty()) {
                            Text(
                                text = stringResource(R.string.fixlag_no_installed_versions),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                installedVersions.forEach { ver ->
                                    val selected = vm.selectedExistingVersion?.getVersionName() == ver.getVersionName()
                                    val verInfo = remember(ver) { ver.getVersionInfo() }
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { vm.selectExistingVersion(ver) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else itemColor(),
                                        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                MarqueeText(
                                                    text = ver.getVersionName(),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = verInfo?.getInfoString() ?: "",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            modifier = Modifier.weight(1f),
                            text = stringResource(R.string.fixlag_apply_options_txt),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Switch(
                            checked = vm.applyFpsOptions,
                            onCheckedChange = { vm.applyFpsOptions = it }
                        )
                    }

                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !vm.isSynthesizing && vm.selectedMcVersion.isNotBlank(),
                        onClick = { vm.synthesize() }
                    ) {
                        if (vm.isSynthesizing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(text = stringResource(R.string.fixlag_action_synthesize))
                    }
                }
            }

            // Right Panel: Synthesized Modpack Contents + Rust Dependency/Conflict Report
            Surface(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(18.dp),
                color = cardColor(),
                contentColor = onCardColor(),
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val currentPlan = vm.plan

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentPlan?.let {
                                    stringResource(
                                        R.string.fixlag_pack_header,
                                        it.mcVersion,
                                        it.loader.displayName,
                                        it.mods.count { m -> m.selected }
                                    )
                                } ?: stringResource(R.string.fixlag_pack_preview_placeholder),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (currentPlan != null) {
                                val totalBytes = currentPlan.mods.filter { it.selected }.sumOf { it.fileSizeBytes }
                                Text(
                                    text = stringResource(
                                        R.string.fixlag_pack_meta_summary,
                                        formatFileSize(totalBytes),
                                        currentPlan.skippedMods.size
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (currentPlan != null) {
                            val selectedCount = currentPlan.mods.count { it.selected }
                            // Real conflicts (not missing dependencies, which the installer resolves)
                            // must be fixed before installing: they are exactly what crashes renderers.
                            val hasBlockingConflict = currentPlan.diagnostics.issues.any { issue ->
                                issue.severity == DiagnosticSeverity.ERROR &&
                                    (issue.kind == DiagnosticIssueKind.MOD_CONFLICT ||
                                        issue.kind == DiagnosticIssueKind.DUPLICATE_MOD)
                            }
                            Button(
                                enabled = !vm.isSynthesizing && !vm.isResolvingLoader &&
                                    vm.activeInstaller == null && selectedCount > 0 && !hasBlockingConflict,
                                onClick = { vm.installPlan(context, eventViewModel, submitError) }
                            ) {
                                if (vm.isResolvingLoader) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(6.dp))
                                } else {
                                    Icon(
                                        modifier = Modifier.size(16.dp),
                                        painter = painterResource(R.drawable.ic_rocket_launch_filled),
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(text = stringResource(R.string.fixlag_action_install, selectedCount))
                            }
                        }
                    }

                    // Rust Dependency & Conflict Validation Banner
                    if (currentPlan != null) {
                        val diag = currentPlan.diagnostics
                        val clean = diag.errorCount == 0 && diag.warningCount == 0
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = if (clean) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        modifier = Modifier.size(16.dp),
                                        painter = painterResource(if (clean) R.drawable.ic_check else R.drawable.ic_warning_filled),
                                        contentDescription = null,
                                        tint = if (clean) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = if (clean) {
                                            stringResource(R.string.fixlag_diag_clean, diag.engine)
                                        } else {
                                            stringResource(R.string.fixlag_diag_issues, diag.errorCount, diag.warningCount)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (clean) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }

                                diag.issues.take(4).forEach { issue ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            modifier = Modifier.weight(1f),
                                            text = "• ${issue.sourceModId} ↔ ${issue.targetModId} (${issue.detailCode})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        if (issue.kind == DiagnosticIssueKind.MOD_CONFLICT) {
                                            OutlinedButton(
                                                onClick = { vm.disableConflictingModFromPlan(issue.targetModId) }
                                            ) {
                                                Text(text = stringResource(R.string.fixlag_uncheck_conflict, issue.targetModId))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when {
                            vm.isSynthesizing -> {
                                Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator()
                                    Text(
                                        text = stringResource(R.string.fixlag_synthesizing_progress, vm.selectedMcVersion, vm.selectedLoader.displayName),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            vm.synthError != null -> {
                                Text(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(16.dp),
                                    text = vm.synthError.orEmpty(),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            currentPlan == null || currentPlan.mods.isEmpty() -> {
                                Text(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(16.dp),
                                    text = stringResource(R.string.fixlag_empty_result),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            else -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(vertical = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(
                                        items = currentPlan.mods,
                                        key = { "${it.projectId}@${it.fileName}" }
                                    ) { mod ->
                                        FixLagModRow(
                                            mod = mod,
                                            onToggle = { vm.toggleModSelection(mod.projectId) }
                                        )
                                    }
                                    if (currentPlan.skippedMods.isNotEmpty()) {
                                        item(key = "skipped_footer") {
                                            Text(
                                                modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
                                                text = stringResource(
                                                    R.string.fixlag_skipped_list,
                                                    currentPlan.skippedMods.joinToString(", ") { it.spec.displayName }
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FixLagModRow(
    mod: ResolvedFixLagMod,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(12.dp),
        color = itemColor()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(
                checked = mod.selected,
                onCheckedChange = { onToggle() }
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = mod.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (mod.autoAddedDependency) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                text = stringResource(R.string.fixlag_badge_dependency),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    if (mod.alreadyInstalled) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                text = stringResource(R.string.fixlag_badge_installed),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
                val subtitle = when {
                    mod.roleRes != null -> stringResource(mod.roleRes)
                    mod.requiredBy.isNotEmpty() -> stringResource(R.string.fixlag_required_by, mod.requiredBy.joinToString(", "))
                    else -> mod.modrinthSlug
                }
                Text(
                    text = "$subtitle • ${mod.version.versionNumber} (${formatFileSize(mod.fileSizeBytes)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
