/*
 * Zalith Launcher 2 / HuTao-launcher
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com>, kaiMC098 and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.hutao.launcher.viewmodel

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hutao.launcher.R
import com.hutao.launcher.notification.AppUpdateNotifier
import com.hutao.launcher.ui.components.AppAlertDialog
import com.hutao.launcher.ui.components.MarqueeText
import com.hutao.launcher.ui.components.SimpleListDialog
import com.hutao.launcher.ui.screens.content.elements.DisabledAlpha
import com.hutao.launcher.ui.upgrade.UpgradeDialog
import com.hutao.launcher.ui.upgrade.UpgradeFilesDialog
import com.hutao.launcher.upgrade.HuTaoGitHubUpdater
import com.hutao.launcher.upgrade.RemoteData
import com.hutao.launcher.upgrade.TooFrequentOperationException
import com.hutao.launcher.upgrade.UpgradePrefs
import com.hutao.launcher.utils.file.formatFileSize
import com.hutao.launcher.utils.logging.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private const val TAG = "LauncherUpgradeVM"

sealed interface LauncherUpgradeOperation {
    data object None : LauncherUpgradeOperation
    /** 已检查到启动器存在新版本，展示更新信息 */
    data class Upgrade(val data: RemoteData) : LauncherUpgradeOperation
    /** 选择要安装的安装包文件 */
    data class SelectApk(val data: RemoteData) : LauncherUpgradeOperation
    /** 正在应用内下载 APK */
    data class DownloadingApk(
        val file: RemoteData.RemoteFile,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = file.size,
        val error: String? = null
    ) : LauncherUpgradeOperation
    /** APK 已下载完成，等待/触发安装（支持权限授予后一键继续安装） */
    data class ReadyToInstall(
        val file: RemoteData.RemoteFile,
        val apkFile: File,
        val needsPermission: Boolean
    ) : LauncherUpgradeOperation
    /** 打开网盘分享 */
    data class OpenCloudDrive(val cloudDrive: RemoteData.CloudDrive) : LauncherUpgradeOperation
}

class LauncherUpgradeViewModel : ViewModel() {
    var operation by mutableStateOf<LauncherUpgradeOperation>(LauncherUpgradeOperation.None)
    var latestRemoteData by mutableStateOf<RemoteData?>(null)
        private set

    private val checkMutex = Mutex()
    private var downloadJob: Job? = null

    private fun isWithinRateLimit(time: Long, lastCheckTime: Long): Boolean {
        val elapsed = System.currentTimeMillis() - lastCheckTime
        return elapsed in 0 until time
    }

    /**
     * 在应用启动时自动检查 GitHub Releases 更新，并在发现新版本时触发通知与弹窗
     */
    fun checkOnAppStart(context: Context? = null) {
        viewModelScope.launch {
            checkMutex.withLock {
                if (
                    isWithinRateLimit(
                        time = TimeUnit.HOURS.toMillis(1L),
                        lastCheckTime = UpgradePrefs.lastUpgradeCheck
                    )
                ) return@withLock

                val result = runCatching {
                    HuTaoGitHubUpdater.fetchLatestRelease()
                }.onFailure { t ->
                    Logger.warning(TAG, "Auto update check failed: ${t.message}")
                }.getOrNull() ?: return@withLock

                UpgradePrefs.lastUpgradeCheck = System.currentTimeMillis()

                when (result) {
                    is HuTaoGitHubUpdater.FetchResult.NoReleases -> {
                        latestRemoteData = null
                    }
                    is HuTaoGitHubUpdater.FetchResult.Found -> {
                        val isNew = HuTaoGitHubUpdater.isNewerThanCurrent(result.release, result.remoteData)
                        if (isNew) {
                            latestRemoteData = result.remoteData
                            if (UpgradePrefs.lastIgnoredVersion != result.remoteData.code) {
                                operation = LauncherUpgradeOperation.Upgrade(result.remoteData)
                            }
                            if (context != null) {
                                AppUpdateNotifier.notifyNewUpdateIfNeeded(
                                    context = context.applicationContext,
                                    releaseTag = result.release.tagName,
                                    versionLabel = result.remoteData.version
                                )
                            }
                        } else {
                            latestRemoteData = null
                        }
                    }
                }
            }
        }
    }

    /**
     * 用户手动点击检查更新
     */
    suspend fun checkManually(
        context: Context? = null,
        onInProgress: suspend () -> Unit = {},
        onIsLatest: suspend () -> Unit = {}
    ): Boolean {
        return checkMutex.withLock {
            if (
                isWithinRateLimit(
                    time = TimeUnit.SECONDS.toMillis(5L),
                    lastCheckTime = UpgradePrefs.lastUpgradeCheck
                )
            ) throw TooFrequentOperationException()

            onInProgress()

            val result = try {
                HuTaoGitHubUpdater.fetchLatestRelease()
            } catch (e: Exception) {
                Logger.warning(TAG, "Manual update check failed", e)
                return@withLock false
            }

            UpgradePrefs.lastUpgradeCheck = System.currentTimeMillis()

            when (result) {
                is HuTaoGitHubUpdater.FetchResult.NoReleases -> {
                    latestRemoteData = null
                    onIsLatest()
                    true
                }
                is HuTaoGitHubUpdater.FetchResult.Found -> {
                    val isNew = HuTaoGitHubUpdater.isNewerThanCurrent(result.release, result.remoteData)
                    if (isNew) {
                        latestRemoteData = result.remoteData
                        withContext(Dispatchers.Main) {
                            operation = LauncherUpgradeOperation.Upgrade(result.remoteData)
                        }
                        if (context != null) {
                            AppUpdateNotifier.notifyNewUpdateIfNeeded(
                                context = context.applicationContext,
                                releaseTag = result.release.tagName,
                                versionLabel = result.remoteData.version
                            )
                        }
                    } else {
                        latestRemoteData = null
                        onIsLatest()
                    }
                    true
                }
            }
        }
    }

    fun openLatestUpdateDialog(): Boolean {
        val data = latestRemoteData ?: return false
        operation = LauncherUpgradeOperation.Upgrade(data)
        return true
    }

    fun startDownloadAndInstall(context: Context, file: RemoteData.RemoteFile) {
        val appContext = context.applicationContext
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            operation = LauncherUpgradeOperation.DownloadingApk(
                file = file,
                downloadedBytes = 0L,
                totalBytes = file.size
            )
            try {
                var lastReportTime = 0L
                val mainDispatcher = Dispatchers.Main.immediate
                val apkFile = HuTaoGitHubUpdater.downloadApkToCache(appContext, file) { downloaded, total ->
                    val now = System.currentTimeMillis()
                    if (now - lastReportTime >= 150L || (total > 0L && downloaded >= total)) {
                        lastReportTime = now
                        val current = operation
                        if (current is LauncherUpgradeOperation.DownloadingApk && current.file == file) {
                            viewModelScope.launch(mainDispatcher) {
                                val latest = operation
                                if (latest is LauncherUpgradeOperation.DownloadingApk && latest.file == file) {
                                    operation = latest.copy(
                                        downloadedBytes = downloaded,
                                        totalBytes = if (total > 0L) total else latest.totalBytes
                                    )
                                }
                            }
                        }
                    }
                }
                val launchedInstaller = HuTaoGitHubUpdater.installApk(appContext, apkFile)
                operation = if (launchedInstaller) {
                    LauncherUpgradeOperation.None
                } else {
                    LauncherUpgradeOperation.ReadyToInstall(
                        file = file,
                        apkFile = apkFile,
                        needsPermission = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Logger.warning(TAG, "Failed to download/install update APK", t)
                operation = LauncherUpgradeOperation.DownloadingApk(
                    file = file,
                    downloadedBytes = 0L,
                    totalBytes = file.size,
                    error = t.localizedMessage ?: t.javaClass.simpleName
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        if (operation is LauncherUpgradeOperation.DownloadingApk) {
            operation = LauncherUpgradeOperation.None
        }
    }
}

@Composable
fun LauncherUpgradeOperation(
    operation: LauncherUpgradeOperation,
    onChanged: (LauncherUpgradeOperation) -> Unit,
    onIgnoredClick: (code: Int) -> Unit,
    onLinkClick: (String) -> Unit,
    onDownloadFile: ((RemoteData.RemoteFile) -> Unit)? = null,
    onInstallApk: ((File) -> Unit)? = null,
    onCancelDownload: () -> Unit = {}
) {
    when (operation) {
        is LauncherUpgradeOperation.None -> {}
        is LauncherUpgradeOperation.Upgrade -> {
            UpgradeDialog(
                data = operation.data,
                onDismissRequest = {
                    onChanged(LauncherUpgradeOperation.None)
                },
                onFilesClick = {
                    if (operation.data.files.isEmpty()) {
                        onLinkClick(com.hutao.launcher.path.URL_PROJECT + "/releases")
                        onChanged(LauncherUpgradeOperation.None)
                    } else {
                        onChanged(LauncherUpgradeOperation.SelectApk(operation.data))
                    }
                },
                onIgnored = {
                    onIgnoredClick(operation.data.code)
                },
                onLinkClick = onLinkClick,
                onCloudDriveClick = { cloudDrive ->
                    onChanged(LauncherUpgradeOperation.OpenCloudDrive(cloudDrive))
                }
            )
        }
        is LauncherUpgradeOperation.SelectApk -> {
            UpgradeFilesDialog(
                data = operation.data,
                onDismissRequest = { selected ->
                    if (!selected && operation == LauncherUpgradeOperation.SelectApk(operation.data)) {
                        onChanged(LauncherUpgradeOperation.None)
                    }
                },
                onFileSelected = { file ->
                    if (onDownloadFile != null) {
                        onDownloadFile(file)
                    } else {
                        onLinkClick(file.uri)
                        onChanged(LauncherUpgradeOperation.None)
                    }
                }
            )
        }
        is LauncherUpgradeOperation.DownloadingApk -> {
            val total = operation.totalBytes
            val progress = if (total > 0L) {
                (operation.downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            } else 0f
            val percent = (progress * 100f).roundToInt().coerceIn(0, 100)
            AppAlertDialog(
                onDismissRequest = {},
                title = {
                    Text(
                        text = if (operation.error == null) {
                            stringResource(R.string.upgrade_downloading_title)
                        } else {
                            stringResource(R.string.upgrade_download_failed_title)
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MarqueeText(
                            text = operation.file.fileName,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (operation.error == null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            if (total > 0L) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "$percent% · ${formatFileSize(operation.downloadedBytes)} / ${formatFileSize(total)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    text = formatFileSize(operation.downloadedBytes),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        } else {
                            Text(
                                text = operation.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                confirmButton = {
                    if (operation.error != null && onDownloadFile != null) {
                        Button(
                            onClick = { onDownloadFile(operation.file) }
                        ) {
                            MarqueeText(text = stringResource(R.string.generic_retry))
                        }
                    } else {
                        Button(
                            onClick = {
                                onLinkClick(operation.file.uri)
                                onCancelDownload()
                                onChanged(LauncherUpgradeOperation.None)
                            }
                        ) {
                            MarqueeText(text = stringResource(R.string.upgrade_open_in_browser))
                        }
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (operation.error != null) {
                            FilledTonalButton(
                                onClick = {
                                    onLinkClick(operation.file.uri)
                                    onChanged(LauncherUpgradeOperation.None)
                                }
                            ) {
                                MarqueeText(text = stringResource(R.string.upgrade_open_in_browser))
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                onCancelDownload()
                                onChanged(LauncherUpgradeOperation.None)
                            }
                        ) {
                            MarqueeText(text = stringResource(R.string.generic_cancel))
                        }
                    }
                }
            )
        }
        is LauncherUpgradeOperation.ReadyToInstall -> {
            AppAlertDialog(
                onDismissRequest = { onChanged(LauncherUpgradeOperation.None) },
                title = {
                    Text(
                        text = stringResource(R.string.upgrade_ready_install_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarqueeText(
                            text = operation.file.fileName,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (operation.needsPermission) {
                            Text(
                                text = stringResource(R.string.upgrade_ready_install_permission),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (onInstallApk != null) {
                                onInstallApk(operation.apkFile)
                            } else {
                                onLinkClick(operation.file.uri)
                                onChanged(LauncherUpgradeOperation.None)
                            }
                        }
                    ) {
                        MarqueeText(text = stringResource(R.string.upgrade_ready_install_action))
                    }
                },
                dismissButton = {
                    FilledTonalButton(
                        onClick = { onChanged(LauncherUpgradeOperation.None) }
                    ) {
                        MarqueeText(text = stringResource(R.string.generic_close))
                    }
                }
            )
        }
        is LauncherUpgradeOperation.OpenCloudDrive -> {
            val current by remember(operation) {
                mutableStateOf<RemoteData.CloudDrive.Link?>(null)
            }
            SimpleListDialog(
                title = stringResource(R.string.upgrade_cloud_drive),
                items = operation.cloudDrive.links,
                onItemSelected = { link ->
                    onLinkClick(link.link)
                },
                onDismissRequest = {
                    onChanged(LauncherUpgradeOperation.None)
                },
                current = current,
                itemLayout = { link, isCurrent, onClick ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape = MaterialTheme.shapes.large)
                            .clickable(onClick = onClick),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isCurrent,
                            onClick = onClick
                        )
                        Text(
                            modifier = Modifier.alpha(if (isCurrent) 1.0f else DisabledAlpha),
                            text = link.name,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            )
        }
    }
}
