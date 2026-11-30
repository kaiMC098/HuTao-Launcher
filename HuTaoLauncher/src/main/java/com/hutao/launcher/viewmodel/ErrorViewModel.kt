/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.hutao.launcher.R
import com.hutao.launcher.ui.AndroidStringText
import com.hutao.launcher.ui.theme.showThemed
import com.hutao.launcher.ui.toAndroidString
import com.hutao.launcher.utils.logging.ErrorCategory
import com.hutao.launcher.utils.logging.HuTaoErrorAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ErrorViewModel : ViewModel() {
    private val _errorEvents = MutableSharedFlow<ThrowableMessage>()
    val errorEvents: SharedFlow<ThrowableMessage> = _errorEvents

    fun showError(message: ThrowableMessage) {
        viewModelScope.launch {
            _errorEvents.emit(message)
        }
    }

    /**
     * 通用的错误信息展示对话框
     */
    suspend fun showErrorDialog(
        context: Context,
        tm: ThrowableMessage
    ) {
        val rawTitle = tm.title.toAndroidString(context)
        val rawMsg = tm.message.toAndroidString(context)
        val combined = "$rawTitle\n$rawMsg"
        val isVi = HuTaoErrorAnalyzer.defaultIsVietnamese()
        val diagnosis = HuTaoErrorAnalyzer.analyzeText(combined, isVietnamese = isVi)
        val displayMessage = if (diagnosis.category != ErrorCategory.UNKNOWN || diagnosis.matchedLogSnippet != null) {
            buildString {
                append(rawMsg)
                append("\n\n──── ")
                append(context.getString(R.string.error_doctor_title))
                append(" ────\n")
                append(diagnosis.toDisplayText(isVi))
            }
        } else {
            rawMsg
        }
        withContext(Dispatchers.Main) {
            //展示一个一次性的错误信息对话框（附带 HuTao Doctor 自动诊断建议）
            MaterialAlertDialogBuilder(context)
                .setTitle(rawTitle)
                .setMessage(displayMessage)
                .setPositiveButton(R.string.generic_confirm) { dialog, _ ->
                    dialog.dismiss()
                }.setCancelable(false)
                .showThemed()
        }
    }

    data class ThrowableMessage(val title: AndroidStringText, val message: AndroidStringText)
}