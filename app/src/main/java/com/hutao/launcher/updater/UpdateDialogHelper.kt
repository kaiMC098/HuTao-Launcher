package com.hutao.launcher.updater

import android.app.Activity
import android.view.LayoutInflater
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.hutao.launcher.R
import com.hutao.launcher.Tools
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

object UpdateDialogHelper {

    @JvmStatic
    fun showUpdateDialog(activity: Activity, release: GitHubReleaseInfo) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_github_update, null)
        val versionSummary = view.findViewById<TextView>(R.id.update_version_summary)
        val assetInfo = view.findViewById<TextView>(R.id.update_asset_info)
        val releaseNotes = view.findViewById<TextView>(R.id.update_release_notes)
        val progressContainer = view.findViewById<View>(R.id.update_download_container)
        val progressBar = view.findViewById<ProgressBar>(R.id.update_download_progress)
        val progressLabel = view.findViewById<TextView>(R.id.update_download_status)

        versionSummary.text = activity.getString(
            R.string.update_dialog_versions,
            GitHubUpdateManager.getCurrentDisplayVersion(),
            release.tagName
        )

        val sizeMb = if (release.apkSizeBytes > 0) {
            String.format(Locale.US, " (%.1f MB)", release.apkSizeBytes / (1024.0 * 1024.0))
        } else {
            ""
        }
        assetInfo.text = if (release.apkAssetName != null) {
            activity.getString(R.string.update_dialog_apk_ready, release.apkAssetName + sizeMb)
        } else {
            activity.getString(R.string.update_dialog_no_apk)
        }

        releaseNotes.text = release.body.ifBlank {
            activity.getString(R.string.update_dialog_default_notes)
        }

        var downloadJob: Job? = null

        val builder = AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.update_dialog_title, release.tagName))
            .setView(view)
            .setNegativeButton(R.string.update_later, null)
            .setNeutralButton(R.string.update_view_github) { _, _ ->
                Tools.openURL(activity, release.htmlUrl)
            }

        if (release.apkAssetUrl != null) {
            builder.setPositiveButton(R.string.update_download_install, null)
        } else {
            builder.setPositiveButton(R.string.update_view_github) { _, _ ->
                Tools.openURL(activity, release.htmlUrl)
            }
        }

        val dialog = builder.create()
        dialog.setOnDismissListener { downloadJob?.cancel() }
        dialog.show()

        if (release.apkAssetUrl != null) {
            val positiveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            positiveBtn.setOnClickListener {
                val owner = activity as? LifecycleOwner ?: return@setOnClickListener
                if (downloadJob?.isActive == true) return@setOnClickListener

                positiveBtn.isEnabled = false
                progressContainer.visibility = View.VISIBLE
                progressBar.isIndeterminate = true
                progressLabel.text = activity.getString(R.string.update_downloading_starting)

                downloadJob = owner.lifecycleScope.launch {
                    try {
                        val apkFile = GitHubUpdateManager.downloadApk(
                            activity,
                            release.apkAssetUrl
                        ) { downloaded, total ->
                            activity.runOnUiThread {
                                if (total > 0) {
                                    val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                    progressBar.isIndeterminate = false
                                    progressBar.progress = pct
                                    progressLabel.text = String.format(
                                        Locale.US,
                                        "Đang tải: %d%% (%.1f / %.1f MB)",
                                        pct,
                                        downloaded / (1024.0 * 1024.0),
                                        total / (1024.0 * 1024.0)
                                    )
                                } else {
                                    progressBar.isIndeterminate = true
                                    progressLabel.text = String.format(
                                        Locale.US,
                                        "Đang tải: %.1f MB...",
                                        downloaded / (1024.0 * 1024.0)
                                    )
                                }
                            }
                        }
                        dialog.dismiss()
                        GitHubUpdateManager.installApk(activity, apkFile)
                    } catch (_: CancellationException) {
                        // Dismissed
                    } catch (e: Exception) {
                        positiveBtn.isEnabled = true
                        progressContainer.visibility = View.GONE
                        Toast.makeText(
                            activity,
                            activity.getString(R.string.update_download_failed, e.message ?: "error"),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }
}
