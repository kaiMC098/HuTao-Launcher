package com.hutao.launcher.ui.screens.content.versions

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.hutao.launcher.R
import com.hutao.launcher.game.version.installed.Version
import com.hutao.launcher.game.version.mod.RemoteMod
import com.hutao.launcher.game.version.mod.diagnostics.DiagnosticIssueKind
import com.hutao.launcher.game.version.mod.diagnostics.DiagnosticSeverity
import com.hutao.launcher.game.version.mod.diagnostics.ModDiagnosticIssueDto
import com.hutao.launcher.game.version.mod.diagnostics.ModDiagnosticsEngine
import com.hutao.launcher.game.version.mod.diagnostics.ModDiagnosticsReportDto
import com.hutao.launcher.ui.components.AppDialog
import com.hutao.launcher.ui.components.MarqueeText
import com.hutao.launcher.ui.components.rememberDialogMaxHeight
import com.hutao.launcher.ui.theme.cardColor
import com.hutao.launcher.ui.theme.itemColor
import com.hutao.launcher.ui.theme.onCardColor
import com.hutao.launcher.viewmodel.ErrorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ModDiagnosticsDialog(
    version: Version,
    allMods: List<RemoteMod>,
    onRefreshMods: () -> Unit,
    submitError: (ErrorViewModel.ThrowableMessage) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var scanTrigger by remember { mutableIntStateOf(0) }
    var isScanning by remember { mutableStateOf(true) }
    var isInstallingDeps by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<ModDiagnosticsReportDto?>(null) }

    LaunchedEffect(scanTrigger, allMods.size) {
        isScanning = true
        report = ModDiagnosticsEngine.analyzeVersion(version, allMods)
        isScanning = false
    }

    val maxHeight = rememberDialogMaxHeight()

    AppDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .height((maxHeight * 0.86f).coerceIn(320.dp, 620.dp)),
            shape = RoundedCornerShape(22.dp),
            color = cardColor(),
            contentColor = onCardColor(),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_build_filled),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.mods_diagnostics_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = report?.let {
                                    stringResource(
                                        R.string.mods_diagnostics_summary,
                                        it.enabledMods,
                                        it.errorCount,
                                        it.warningCount
                                    )
                                } ?: stringResource(R.string.mods_diagnostics_scanning),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val verLabel = "${version.getVersionName()} (${version.getVersionInfo()?.getInfoString().orEmpty()})"
                                val body = buildString {
                                    appendLine("=== $verLabel ===")
                                    allMods.forEachIndexed { i, remote ->
                                        val m = remote.localMod
                                        val flag = if (m.file.name.endsWith(".disabled", true)) "[OFF]" else "[ON]"
                                        appendLine("${i + 1}. $flag ${m.name} (${m.id}) ${m.version.orEmpty()} - ${m.file.name}")
                                    }
                                    report?.issues?.takeIf { it.isNotEmpty() }?.let { iss ->
                                        appendLine("--- Diagnostics (${iss.size}) ---")
                                        iss.forEach { appendLine("* ${it.kind}: ${it.sourceModId} -> ${it.targetModId} (${it.detailCode})") }
                                    }
                                }
                                clipboard.setText(AnnotatedString(body))
                                Toast.makeText(context, context.getString(R.string.mods_diagnostics_copied_modlist), Toast.LENGTH_SHORT).show()
                            },
                            enabled = !isScanning
                        ) {
                            Icon(
                                modifier = Modifier.size(16.dp),
                                painter = painterResource(R.drawable.ic_content_copy_filled),
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(text = stringResource(R.string.mods_diagnostics_copy_modlist))
                        }
                        FilledTonalButton(
                            onClick = { scanTrigger++ },
                            enabled = !isScanning && !isInstallingDeps
                        ) {
                            Icon(
                                modifier = Modifier.size(16.dp),
                                painter = painterResource(R.drawable.ic_refresh),
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(text = stringResource(R.string.generic_refresh))
                        }
                        TextButton(onClick = onDismiss) {
                            Text(text = stringResource(R.string.generic_close))
                        }
                    }
                }

                val currentReport = report
                val downloadableMissing = remember(currentReport) {
                    currentReport?.issues?.filter {
                        (it.kind == DiagnosticIssueKind.MISSING_DEPENDENCY ||
                            it.kind == DiagnosticIssueKind.OBSOLETE_PERFORMANCE_MOD) &&
                            it.suggestedModrinthSlug.isNotBlank()
                    }.orEmpty()
                }

                if (downloadableMissing.isNotEmpty() && !isScanning) {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isInstallingDeps,
                        onClick = {
                            isInstallingDeps = true
                            scope.launch {
                                runCatching {
                                    ModDiagnosticsEngine.installMissingDependencies(
                                        version = version,
                                        issues = downloadableMissing,
                                        submitError = submitError
                                    )
                                }
                                isInstallingDeps = false
                                onRefreshMods()
                                onDismiss()
                            }
                        }
                    ) {
                        if (isInstallingDeps) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        val slugCount = downloadableMissing.map { it.suggestedModrinthSlug }.distinct().size
                        Text(
                            text = stringResource(
                                R.string.mods_diagnostics_install_all_missing,
                                slugCount
                            )
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when {
                        isScanning -> {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        }
                        currentReport == null || currentReport.issues.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    modifier = Modifier.size(40.dp),
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = Color(0xFF4CAF50)
                                )
                                Text(
                                    text = stringResource(R.string.mods_diagnostics_all_clean),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = currentReport?.engine.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(
                                    items = currentReport.issues,
                                    key = { idx, issue -> "${idx}_${issue.kind}_${issue.sourceModId}_${issue.targetModId}" }
                                ) { _, issue ->
                                    DiagnosticIssueCard(
                                        issue = issue,
                                        allMods = allMods,
                                        busy = isInstallingDeps,
                                        onEnableMod = { fileName ->
                                            scope.launch {
                                                withContext(Dispatchers.IO) {
                                                    allMods.firstOrNull { it.localMod.file.name == fileName }
                                                        ?.localMod?.enable()
                                                }
                                                onRefreshMods()
                                                scanTrigger++
                                            }
                                        },
                                        onDisableMod = { fileName ->
                                            scope.launch {
                                                withContext(Dispatchers.IO) {
                                                    allMods.firstOrNull { it.localMod.file.name == fileName }
                                                        ?.localMod?.disable()
                                                }
                                                onRefreshMods()
                                                scanTrigger++
                                            }
                                        },
                                        onInstallMissing = { targetIssue ->
                                            isInstallingDeps = true
                                            scope.launch {
                                                runCatching {
                                                    ModDiagnosticsEngine.installMissingDependencies(
                                                        version = version,
                                                        issues = listOf(targetIssue),
                                                        submitError = submitError
                                                    )
                                                }
                                                isInstallingDeps = false
                                                onRefreshMods()
                                                onDismiss()
                                            }
                                        }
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

@Composable
private fun DiagnosticIssueCard(
    issue: ModDiagnosticIssueDto,
    allMods: List<RemoteMod>,
    busy: Boolean,
    onEnableMod: (String) -> Unit,
    onDisableMod: (String) -> Unit,
    onInstallMissing: (ModDiagnosticIssueDto) -> Unit
) {
    val accent = when (issue.severity) {
        DiagnosticSeverity.ERROR -> MaterialTheme.colorScheme.error
        DiagnosticSeverity.WARNING -> Color(0xFFFFA000)
        DiagnosticSeverity.INFO -> MaterialTheme.colorScheme.primary
    }

    val headline = when (issue.kind) {
        DiagnosticIssueKind.MISSING_DEPENDENCY -> stringResource(
            R.string.mods_diagnostics_kind_missing,
            issue.suggestedQuery.ifBlank { issue.targetModId }
        )
        DiagnosticIssueKind.DISABLED_DEPENDENCY -> stringResource(
            R.string.mods_diagnostics_kind_disabled_dep,
            issue.targetModId
        )
        DiagnosticIssueKind.MOD_CONFLICT -> stringResource(
            R.string.mods_diagnostics_kind_conflict,
            issue.sourceModName.ifBlank { issue.sourceModId },
            issue.targetModId
        )
        DiagnosticIssueKind.DUPLICATE_MOD -> stringResource(
            R.string.mods_diagnostics_kind_duplicate,
            issue.sourceModName.ifBlank { issue.sourceModId }
        )
        DiagnosticIssueKind.LOADER_MISMATCH -> stringResource(
            R.string.mods_diagnostics_kind_loader,
            issue.sourceModName.ifBlank { issue.sourceFileName },
            issue.targetModId
        )
        DiagnosticIssueKind.OBSOLETE_PERFORMANCE_MOD -> stringResource(
            R.string.mods_diagnostics_kind_obsolete,
            issue.sourceModName.ifBlank { issue.sourceModId }
        )
    }

    val description = when (issue.kind) {
        DiagnosticIssueKind.MISSING_DEPENDENCY -> stringResource(
            R.string.mods_diagnostics_desc_missing,
            issue.sourceModName.ifBlank { issue.sourceFileName },
            issue.targetModId,
            issue.requiredVersion.ifBlank { "*" }
        )
        DiagnosticIssueKind.DISABLED_DEPENDENCY -> stringResource(
            R.string.mods_diagnostics_desc_disabled,
            issue.sourceModName.ifBlank { issue.sourceFileName },
            issue.targetFileName
        )
        DiagnosticIssueKind.MOD_CONFLICT -> stringResource(
            R.string.mods_diagnostics_desc_conflict,
            issue.sourceFileName,
            issue.targetFileName,
            issue.detailCode
        )
        DiagnosticIssueKind.DUPLICATE_MOD -> stringResource(
            R.string.mods_diagnostics_desc_duplicate,
            issue.sourceFileName,
            issue.targetFileName
        )
        DiagnosticIssueKind.LOADER_MISMATCH -> stringResource(
            R.string.mods_diagnostics_desc_loader,
            issue.requiredVersion,
            issue.targetModId
        )
        DiagnosticIssueKind.OBSOLETE_PERFORMANCE_MOD -> stringResource(
            R.string.mods_diagnostics_desc_obsolete,
            issue.requiredVersion
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = itemColor()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    painter = painterResource(R.drawable.ic_warning_filled),
                    contentDescription = null,
                    tint = accent
                )
                MarqueeText(
                    modifier = Modifier.weight(1f),
                    text = headline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (issue.kind) {
                    DiagnosticIssueKind.MISSING_DEPENDENCY -> {
                        if (issue.suggestedModrinthSlug.isNotBlank()) {
                            FilledTonalButton(
                                enabled = !busy,
                                onClick = { onInstallMissing(issue) }
                            ) {
                                Text(text = stringResource(R.string.mods_diagnostics_action_download))
                            }
                        }
                    }
                    DiagnosticIssueKind.DISABLED_DEPENDENCY -> {
                        val canEnable = allMods.any { it.localMod.file.name == issue.targetFileName }
                        if (canEnable) {
                            Button(
                                enabled = !busy,
                                onClick = { onEnableMod(issue.targetFileName) }
                            ) {
                                Text(text = stringResource(R.string.mods_diagnostics_action_enable))
                            }
                        }
                    }
                    DiagnosticIssueKind.MOD_CONFLICT, DiagnosticIssueKind.DUPLICATE_MOD -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (allMods.any { it.localMod.file.name == issue.sourceFileName }) {
                                FilledTonalButton(
                                    enabled = !busy,
                                    onClick = { onDisableMod(issue.sourceFileName) },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                ) {
                                    Text(text = stringResource(R.string.mods_diagnostics_action_disable_file, issue.sourceModId))
                                }
                            }
                            if (issue.targetFileName.isNotBlank() &&
                                issue.targetFileName != issue.sourceFileName &&
                                allMods.any { it.localMod.file.name == issue.targetFileName }
                            ) {
                                FilledTonalButton(
                                    enabled = !busy,
                                    onClick = { onDisableMod(issue.targetFileName) }
                                ) {
                                    Text(text = stringResource(R.string.mods_diagnostics_action_disable_file, issue.targetModId))
                                }
                            }
                        }
                    }
                    DiagnosticIssueKind.LOADER_MISMATCH -> {
                        if (allMods.any { it.localMod.file.name == issue.sourceFileName }) {
                            FilledTonalButton(
                                enabled = !busy,
                                onClick = { onDisableMod(issue.sourceFileName) },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            ) {
                                Text(text = stringResource(R.string.mods_diagnostics_action_disable_file, issue.sourceModId))
                            }
                        }
                    }
                    DiagnosticIssueKind.OBSOLETE_PERFORMANCE_MOD -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (allMods.any { it.localMod.file.name == issue.sourceFileName }) {
                                FilledTonalButton(
                                    enabled = !busy,
                                    onClick = { onDisableMod(issue.sourceFileName) }
                                ) {
                                    Text(text = stringResource(R.string.mods_diagnostics_action_disable_file, issue.sourceModId))
                                }
                            }
                            if (issue.suggestedModrinthSlug.isNotBlank()) {
                                Button(
                                    enabled = !busy,
                                    onClick = { onInstallMissing(issue) }
                                ) {
                                    Text(text = stringResource(R.string.mods_diagnostics_action_replace_scalablelux))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
