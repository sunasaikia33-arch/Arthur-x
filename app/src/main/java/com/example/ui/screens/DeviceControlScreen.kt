package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.prefs.PerformanceProfile
import com.example.services.DeviceGuardrails
import com.example.ui.ArthurViewModel
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberGuard
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.IcePearl
import com.example.ui.theme.MistText
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PrismViolet
import com.example.ui.theme.RoseAlert

@Composable
fun DeviceControlScreen(
    viewModel: ArthurViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val privilegeCap by viewModel.privilegeCap.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshDeviceTelemetry()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("controls_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = IcePearl
                )
            }
            Text(
                text = "Device Guardrails",
                style = MaterialTheme.typography.titleLarge,
                color = IcePearl
            )
            IconButton(
                onClick = { viewModel.refreshDeviceTelemetry() },
                modifier = Modifier.testTag("controls_refresh_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Refresh telemetry",
                    tint = CyanGlow
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live hardware telemetry from BatteryManager
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevated = true, accentTint = ElectricCyan) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = telemetry.deviceLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = IcePearl
                        )
                        Text(
                            text = telemetry.androidVersion,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlateText
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TelemetryMetric("Battery", "${telemetry.batteryPercent}%" + if (telemetry.isCharging) " ⚡" else "")
                            TelemetryMetric("Thermal", "${"%.1f".format(telemetry.batteryTempCelsius)} °C")
                            TelemetryMetric("Network", if (telemetry.isOnline) "Online" else "Offline")
                        }
                    }
                }
            }

            // Performance Profiles
            item {
                Text(
                    text = "Performance Profile (Quick Tile synced)",
                    style = MaterialTheme.typography.titleMedium,
                    color = IcePearl,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(
                        Triple(PerformanceProfile.BATTERY_SAVER, Icons.Outlined.BatterySaver, "Flat OLED"),
                        Triple(PerformanceProfile.BALANCED, Icons.Outlined.Tune, "Glass FX"),
                        Triple(PerformanceProfile.GAMING, Icons.Outlined.SportsEsports, "Focus")
                    ).forEach { (profile, icon, desc) ->
                        val active = settings.profile == profile
                        val accent = when (profile) {
                            PerformanceProfile.BATTERY_SAVER -> EmeraldSafe
                            PerformanceProfile.BALANCED -> ElectricCyan
                            PerformanceProfile.GAMING -> PrismViolet
                        }
                        GlassCard(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_card_${profile.name.lowercase()}"),
                            accentTint = if (active) accent else null,
                            elevated = active,
                            contentPadding = 12.dp,
                            onClick = {
                                viewModel.setProfile(profile)
                                viewModel.notifyMessage("Profile set to ${profile.displayName}")
                            }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (active) accent else MistText,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = profile.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) IcePearl else MistText
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSlateText
                                )
                            }
                        }
                    }
                }
            }

            // Safe Android Controls
            item {
                Text(
                    text = "Safe System Controls",
                    style = MaterialTheme.typography.titleMedium,
                    color = IcePearl,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ControlSwitchRow(
                            icon = Icons.Outlined.DoNotDisturbOn,
                            title = "Do Not Disturb",
                            subtitle = if (telemetry.dndPolicyGranted) {
                                "Active via Notification Policy API"
                            } else {
                                "Grant DND access in Settings to toggle"
                            },
                            checked = telemetry.dndEnabled,
                            onCheckedChange = { enable ->
                                DeviceGuardrails.toggleDnd(context, enable)
                                viewModel.refreshDeviceTelemetry()
                            }
                        )
                        ControlSwitchRow(
                            icon = Icons.Outlined.Thermostat,
                            title = "Background Sync Hint",
                            subtitle = "Prefers local cache during Battery Saver",
                            checked = settings.backgroundSyncHint,
                            onCheckedChange = { viewModel.setBackgroundSyncHint(it) }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { DeviceGuardrails.openDisplaySettings(context) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.10f),
                                    contentColor = IcePearl
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Refresh Rate")
                            }
                            Button(
                                onClick = {
                                    val ok = DeviceGuardrails.openGameLauncherShortcut(context)
                                    if (!ok) viewModel.notifyMessage("No Oppo Game Space / Play Games app found.")
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PrismViolet.copy(alpha = 0.25f),
                                    contentColor = IcePearl
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Game Space")
                            }
                        }
                    }
                }
            }

            // Opt-in Android Services (Accessibility & Notification Listener)
            item {
                Text(
                    text = "Opt-In Assistant Permissions",
                    style = MaterialTheme.typography.titleMedium,
                    color = IcePearl,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PermissionActionRow(
                            icon = Icons.Outlined.AccessibilityNew,
                            title = "Accessibility Screen Actions",
                            enabled = telemetry.accessibilityEnabled,
                            description = "User-triggered only. Never reads password fields.",
                            onConfigure = { DeviceGuardrails.openAccessibilitySettings(context) }
                        )
                        PermissionActionRow(
                            icon = Icons.Outlined.NotificationsActive,
                            title = "Notification Digest Listener",
                            enabled = telemetry.notificationListenerEnabled,
                            description = "On-demand summaries; OTP alerts automatically filtered.",
                            onConfigure = { DeviceGuardrails.openNotificationListenerSettings(context) }
                        )
                    }
                }
            }

            // Clearly Separated Root / Shizuku Gated Section (NO fake overclocking!)
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("root_gated_section"),
                    accentTint = AmberGuard,
                    contentPadding = 16.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = AmberGuard,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Kernel / Thermal / Clock Tweaks (Gated)",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberGuard
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(
                                text = "Root: ${if (privilegeCap.isRooted) "Detected" else "Unavailable"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (privilegeCap.isRooted) EmeraldSafe else RoseAlert
                            )
                            Text(
                                text = "Shizuku: ${if (privilegeCap.hasShizukuInstalled) "Installed" else "Not found"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (privilegeCap.hasShizukuInstalled) CyanGlow else MutedSlateText
                            )
                        }

                        Text(
                            text = privilegeCap.explanation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MistText
                        )

                        Text(
                            text = "Thermal Warning: Overclocking or bypassing thermal throttling can cause battery degradation, overheating, or hardware shutdowns. Non-rooted builds intentionally lock these controls.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGuard.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryMetric(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSlateText)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = CyanGlow
        )
    }
}

@Composable
private fun ControlSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = IcePearl)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = MutedSlateText)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = ElectricCyan
            )
        )
    }
}

@Composable
private fun PermissionActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    enabled: Boolean,
    description: String,
    onConfigure: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) EmeraldSafe else MistText,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = IcePearl)
            Text(
                text = if (enabled) "Enabled · $description" else description,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) EmeraldSafe else MutedSlateText
            )
        }
        Button(
            onClick = onConfigure,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (enabled) EmeraldSafe.copy(alpha = 0.2f) else ElectricCyan.copy(alpha = 0.2f),
                contentColor = IcePearl
            )
        ) {
            Text(if (enabled) "Manage" else "Enable")
        }
    }
}
