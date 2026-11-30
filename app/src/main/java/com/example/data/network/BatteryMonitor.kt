package com.example.data.network

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BatteryState(
    val levelPercent: Int = 100,
    val isCharging: Boolean = false,
    val isLowBattery: Boolean = false,
    val isSystemPowerSaver: Boolean = false,
) {
    val shouldPauseBackgroundSync: Boolean
        get() = isLowBattery || isSystemPowerSaver
}

class BatteryMonitor(private val context: Context) {
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

    private val _batteryState = MutableStateFlow(readCurrentState(null))
    val batteryState: StateFlow<BatteryState> = _batteryState.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action
            val current = readCurrentState(if (action == Intent.ACTION_BATTERY_CHANGED) intent else null)
            _batteryState.value = when (action) {
                Intent.ACTION_BATTERY_LOW -> current.copy(isLowBattery = true)
                Intent.ACTION_BATTERY_OKAY -> current.copy(isLowBattery = false)
                else -> current
            }
        }
    }

    init {
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_BATTERY_LOW)
                addAction(Intent.ACTION_BATTERY_OKAY)
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            }
            val sticky = context.registerReceiver(receiver, filter)
            if (sticky != null) {
                _batteryState.value = readCurrentState(sticky)
            }
        }
    }

    fun refreshNow(): BatteryState {
        val state = readCurrentState(null)
        _batteryState.value = state
        return state
    }

    private fun readCurrentState(batteryIntent: Intent?): BatteryState {
        val intent = batteryIntent ?: runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val levelFromIntent = intent?.let {
            val rawLevel = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (rawLevel >= 0 && scale > 0) ((rawLevel * 100f) / scale).toInt() else -1
        } ?: -1

        val level = when {
            levelFromIntent >= 0 -> levelFromIntent
            else -> runCatching {
                batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            }.getOrNull()?.takeIf { it in 0..100 } ?: 100
        }

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            (batteryManager?.isCharging == true)

        val systemSaver = runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)
        val low = !isCharging && level in 0..LOW_BATTERY_THRESHOLD_PERCENT

        return BatteryState(
            levelPercent = level.coerceIn(0, 100),
            isCharging = isCharging,
            isLowBattery = low,
            isSystemPowerSaver = systemSaver,
        )
    }

    companion object {
        const val LOW_BATTERY_THRESHOLD_PERCENT = 20
    }
}
