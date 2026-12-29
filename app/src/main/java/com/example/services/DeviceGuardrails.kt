package com.example.services

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import java.io.File

data class DeviceTelemetry(
    val deviceLabel: String,
    val androidVersion: String,
    val batteryPercent: Int,
    val batteryTempCelsius: Float,
    val isCharging: Boolean,
    val isOnline: Boolean,
    val dndPolicyGranted: Boolean,
    val dndEnabled: Boolean,
    val accessibilityEnabled: Boolean,
    val notificationListenerEnabled: Boolean
)

data class PrivilegeCapability(
    val isRooted: Boolean,
    val hasShizukuInstalled: Boolean,
    val explanation: String
)

/**
 * Standard Android hardware/device telemetry and permission helper.
 * Never fakes overclocking, GPU clock tweaks, or thermal bypasses on non-rooted devices.
 */
object DeviceGuardrails {

    fun isNetworkOnline(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun readTelemetry(context: Context): DeviceTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val nm = context.getSystemService(NotificationManager::class.java)
        val policyGranted = nm?.isNotificationPolicyAccessGranted == true
        val dndOn = nm?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL

        val rawModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        val displayDevice = if (rawModel.contains("OPPO", ignoreCase = true) || rawModel.contains("CPH", ignoreCase = true)) {
            "$rawModel · Oppo Target"
        } else {
            rawModel.ifBlank { "Android Device" }
        }

        return DeviceTelemetry(
            deviceLabel = displayDevice,
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            batteryPercent = batteryPct,
            batteryTempCelsius = tempTenths / 10f,
            isCharging = charging,
            isOnline = isNetworkOnline(context),
            dndPolicyGranted = policyGranted,
            dndEnabled = policyGranted && dndOn,
            accessibilityEnabled = isAccessibilityServiceEnabled(context),
            notificationListenerEnabled = isNotificationListenerEnabled(context)
        )
    }

    fun toggleDnd(context: Context, enable: Boolean): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!nm.isNotificationPolicyAccessGranted) {
            openDndSettings(context)
            return false
        }
        return try {
            nm.setInterruptionFilter(
                if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun openDndSettings(context: Context) {
        safeStartActivity(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    }

    fun openAccessibilitySettings(context: Context) {
        safeStartActivity(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun openNotificationListenerSettings(context: Context) {
        safeStartActivity(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    fun openDisplaySettings(context: Context) {
        safeStartActivity(context, Intent(Settings.ACTION_DISPLAY_SETTINGS))
    }

    fun openGameLauncherShortcut(context: Context): Boolean {
        val candidates = listOf(
            "com.coloros.gamespace",
            "com.oplus.games",
            "com.google.android.play.games"
        )
        val pm = context.packageManager
        for (pkg in candidates) {
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return try {
                    context.startActivity(intent)
                    true
                } catch (_: Exception) {
                    false
                }
            }
        }
        return false
    }

    /**
     * Checks genuine Root binary availability and Shizuku installation without invoking
     * privilege escalation or simulating clock/thermal overrides.
     */
    fun checkPrivilegedCapabilities(context: Context): PrivilegeCapability {
        val suPaths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/system/app/Superuser.apk"
        )
        val rooted = suPaths.any { runCatching { File(it).exists() }.getOrDefault(false) }
        val shizukuInstalled = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    "moe.shizuku.privileged.api",
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

        val explanation = when {
            rooted -> "Root binary detected. Kernel sysfs governor and thermal node writes still require an unlocked bootloader, compatible custom kernel, and explicit user-approved shell commands."
            shizukuInstalled -> "Shizuku app detected. ADB-level permissions allow safer system toggles, but ColorOS/Android blocks CPU clock overclocking and thermal throttling bypasses without root and a custom kernel."
            else -> "No Root or Shizuku detected. ColorOS / standard Android OEM security blocks kernel clock tweaks, voltage changes, and thermal throttling bypasses. Use the safe profiles above."
        }
        return PrivilegeCapability(
            isRooted = rooted,
            hasShizukuInstalled = shizukuInstalled,
            explanation = explanation
        )
    }

    private fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expected = ComponentName(context, ArthurAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun isNotificationListenerEnabled(context: Context): Boolean {
        val expected = ComponentName(context, ArthurNotificationListenerService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun safeStartActivity(context: Context, intent: Intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            // Gracefully ignore missing OEM settings screen
        }
    }
}
