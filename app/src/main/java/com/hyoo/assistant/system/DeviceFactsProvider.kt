package com.hyoo.assistant.system

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import com.hyoo.assistant.automation.DeviceFacts
import com.hyoo.assistant.service.accessibility.HyooAccessibilityService

/** Reads the small set of device facts routine conditions are allowed to use. */
class DeviceFactsProvider(
    private val context: Context,
    private val permissions: PermissionManager,
) {

    fun facts(currentPackage: String? = null, lastStepSucceeded: Boolean? = null): DeviceFacts {
        val battery = battery()
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val capabilities = connectivity?.activeNetwork?.let { connectivity.getNetworkCapabilities(it) }
        return DeviceFacts(
            batteryPercent = battery.first,
            charging = battery.second,
            wifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true,
            network = capabilities != null,
            vpn = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true,
            bluetooth = bluetoothEnabled(),
            currentPackage = currentPackage ?: currentPackageName(),
            accessibility = permissions.has(com.hyoo.assistant.domain.model.Capability.ACCESSIBILITY),
            lastStepSucceeded = lastStepSucceeded,
        )
    }

    private fun battery(): Pair<Int?, Boolean?> {
        val intent: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return null to null
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else null
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING, BatteryManager.BATTERY_STATUS_FULL -> true
            BatteryManager.BATTERY_STATUS_DISCHARGING, BatteryManager.BATTERY_STATUS_NOT_CHARGING -> false
            else -> null
        }
        return percent to charging
    }

    private fun bluetoothEnabled(): Boolean? {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && !permissions.has(
                com.hyoo.assistant.domain.model.Capability.CONTACTS,
            )
        ) {
            // BLUETOOTH_CONNECT is a nearby-device permission; without it the
            // state is genuinely unknown, so conditions stay honest.
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.BLUETOOTH_CONNECT,
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                return null
            }
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return try {
            manager?.adapter?.isEnabled
        } catch (error: SecurityException) {
            null
        }
    }

    private fun currentPackageName(): String? = HyooAccessibilityService.instance?.currentPackageName()
}
