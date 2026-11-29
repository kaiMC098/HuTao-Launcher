/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.notification

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.hutao.launcher.R
import com.hutao.launcher.ui.activities.MainActivity
import com.hutao.launcher.upgrade.UpgradePrefs

object AppUpdateNotifier {

    fun notifyNewUpdateIfNeeded(
        context: Context,
        releaseTag: String,
        versionLabel: String
    ) {
        val cleanTag = releaseTag.trim()
        if (cleanTag.isEmpty() || UpgradePrefs.lastNotifiedTag == cleanTag) return
        UpgradePrefs.lastNotifiedTag = cleanTag

        if (!NotificationManager.checkNotificationEnabled(context)) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_UPDATE_DIALOG, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_APP_UPDATE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            context,
            NotificationChannelData.APP_UPDATE_CHANNEL.channelId
        )
            .setSmallIcon(R.drawable.ic_update)
            .setContentTitle(context.getString(R.string.notification_app_update_title, versionLabel))
            .setContentText(context.getString(R.string.notification_app_update_body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_APP_UPDATE, notification)
        }
    }
}
