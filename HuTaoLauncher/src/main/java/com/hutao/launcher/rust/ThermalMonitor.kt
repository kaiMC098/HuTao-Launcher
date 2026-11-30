/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.rust

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

enum class ThermalLevel {
    NORMAL,
    WARM,
    HOT,
    CRITICAL
}

data class DeviceThermalState(
    val temperatureC: Float = 0f,
    val level: ThermalLevel = ThermalLevel.NORMAL,
    val systemStatus: Int = 0
)

object ThermalMonitor {

    fun readSnapshot(context: Context): DeviceThermalState {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val batteryTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val batteryTemp = if (batteryTenths > 0) batteryTenths / 10f else 0f

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val sysStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) {
            runCatching { pm.currentThermalStatus }.getOrDefault(0)
        } else {
            0
        }

        val cpuTemp = readSysfsThermalMaxC()
        val effectiveTemp = when {
            batteryTemp > 0f && cpuTemp > 0f -> maxOf(batteryTemp, cpuTemp * 0.72f + batteryTemp * 0.28f)
            batteryTemp > 0f -> batteryTemp
            cpuTemp > 0f -> cpuTemp
            else -> 0f
        }

        return DeviceThermalState(
            temperatureC = effectiveTemp,
            level = classify(effectiveTemp, sysStatus),
            systemStatus = sysStatus
        )
    }

    private fun readSysfsThermalMaxC(): Float {
        var maxC = 0f
        runCatching {
            val base = File("/sys/class/thermal")
            if (!base.isDirectory) return 0f
            base.listFiles { _, name -> name.startsWith("thermal_zone") }?.take(12)?.forEach { zone ->
                val raw = File(zone, "temp").takeIf { it.canRead() }?.readText()?.trim()?.toFloatOrNull()
                if (raw != null) {
                    val celsius = if (raw > 1000f) raw / 1000f else raw
                    if (celsius in 15f..110f && celsius > maxC) {
                        maxC = celsius
                    }
                }
            }
        }
        return maxC
    }

    fun classify(tempC: Float, sysStatus: Int): ThermalLevel {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when {
                sysStatus >= PowerManager.THERMAL_STATUS_CRITICAL -> return ThermalLevel.CRITICAL
                sysStatus >= PowerManager.THERMAL_STATUS_SEVERE -> return ThermalLevel.HOT
                sysStatus >= PowerManager.THERMAL_STATUS_MODERATE -> return ThermalLevel.WARM
            }
        }
        return when {
            tempC >= 46.5f -> ThermalLevel.CRITICAL
            tempC >= 43.0f -> ThermalLevel.HOT
            tempC >= 39.5f -> ThermalLevel.WARM
            else -> ThermalLevel.NORMAL
        }
    }
}

@Composable
fun rememberDeviceThermalState(enabled: Boolean = true): State<DeviceThermalState> {
    val context = LocalContext.current
    val state = remember {
        mutableStateOf(if (enabled) ThermalMonitor.readSnapshot(context) else DeviceThermalState())
    }

    DisposableEffect(context, enabled) {
        if (!enabled) {
            state.value = DeviceThermalState()
            return@DisposableEffect onDispose {}
        }

        state.value = ThermalMonitor.readSnapshot(context)

        val batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                state.value = ThermalMonitor.readSnapshot(context)
            }
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(
                    batteryReceiver,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                    Context.RECEIVER_NOT_EXPORTED
                )
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }
        }

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        var thermalListener: Any? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) {
            val listener = PowerManager.OnThermalStatusChangedListener {
                state.value = ThermalMonitor.readSnapshot(context)
            }
            thermalListener = listener
            runCatching { pm.addThermalStatusListener(listener) }
        }

        val pollJob: Job = CoroutineScope(Dispatchers.Default).launch {
            while (isActive) {
                delay(5000L)
                val snap = ThermalMonitor.readSnapshot(context)
                state.value = snap
            }
        }

        onDispose {
            pollJob.cancel()
            runCatching { context.unregisterReceiver(batteryReceiver) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null && thermalListener is PowerManager.OnThermalStatusChangedListener) {
                runCatching { pm.removeThermalStatusListener(thermalListener) }
            }
        }
    }

    return state
}
