package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.security.BiometricStatus
import com.example.security.VaultAuthHelper
import com.example.security.VaultCredential
import com.example.ui.ArthurViewModel
import com.example.ui.components.GlassCard
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.IcePearl
import com.example.ui.theme.MistText
import com.example.ui.theme.ModalGlassSurface
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoseAlert

@Composable
fun VaultScreen(
    viewModel: ArthurViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Re-lock vault automatically whenever leaving screen
    DisposableEffect(Unit) {
        onDispose { viewModel.lockVault() }
    }
    BackHandler {
        viewModel.lockVault()
        onBack()
    }

    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val unlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val entries by viewModel.vaultEntries.collectAsStateWithLifecycle()

    var authError by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("vault_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = IcePearl
                )
            }
            Text(
                text = "Password Vault",
                style = MaterialTheme.typography.titleLarge,
                color = IcePearl
            )
            if (unlocked) {
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("vault_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.cd_add_credential),
                        tint = CyanGlow
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(48.dp))
            }
        }

        // Security Boundary Disclosure Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentTint = EmeraldSafe,
            contentPadding = 14.dp
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = EmeraldSafe,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Hardware Keystore · AES-256-GCM",
                        style = MaterialTheme.typography.titleMedium,
                        color = IcePearl
                    )
                    Text(
                        text = "Entries are strictly isolated on-device. Raw passwords are never included in Gemini prompts, memory backups, or logs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (!unlocked) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true,
                contentPadding = 24.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Fingerprint,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "Vault Locked",
                        style = MaterialTheme.typography.headlineMedium,
                        color = IcePearl
                    )
                    Text(
                        text = "Use biometrics or your device PIN to decrypt stored credentials.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistText
                    )
                    authError?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoseAlert
                        )
                    }
                    Button(
                        onClick = {
                            authError = null
                            if (activity == null) {
                                authError = "Biometric prompt unavailable in this host context."
                                return@Button
                            }
                            when (VaultAuthHelper.checkAvailability(activity)) {
                                BiometricStatus.Ready -> {
                                    VaultAuthHelper.authenticate(
                                        activity = activity,
                                        onSuccess = { viewModel.unlockVault() },
                                        onError = { err -> authError = err }
                                    )
                                }
                                BiometricStatus.NoHardwareOrNoneEnrolled -> {
                                    authError = "No screen lock or biometric enrolled on this device. Set a PIN or fingerprint in Android Settings to unlock the vault."
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("vault_unlock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Unlock with Biometrics", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            if (entries.isEmpty()) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No encrypted credentials saved",
                            style = MaterialTheme.typography.titleMedium,
                            color = IcePearl
                        )
                        Text(
                            text = "Tap + to add an entry encrypted with your Android Keystore key.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSlateText
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(entries, key = { it.id }) { item ->
                        VaultCredentialCard(
                            entry = item,
                            onCopy = { label, value, sensitive ->
                                copyToClipboard(context, label, value, sensitive)
                                viewModel.notifyMessage("$label copied to clipboard.")
                            },
                            onDelete = { viewModel.deleteVaultCredential(item.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddCredentialDialog(
            onDismiss = { showAddDialog = false },
            onSave = { service, username, secret, notes ->
                viewModel.saveVaultCredential(service, username, secret, notes)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun VaultCredentialCard(
    entry: VaultCredential,
    onCopy: (String, String, Boolean) -> Unit,
    onDelete: () -> Unit
) {
    var revealed by remember { mutableStateOf(false) }

    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = entry.service,
                    style = MaterialTheme.typography.titleMedium,
                    color = IcePearl
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.cd_delete_memory),
                        tint = RoseAlert.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (entry.username.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = entry.username,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistText
                    )
                    IconButton(onClick = { onCopy("Username", entry.username, false) }) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_username),
                            tint = MistText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (revealed) entry.secret else "••••••••••••",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanGlow
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { revealed = !revealed }) {
                        Icon(
                            imageVector = if (revealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(R.string.cd_toggle_secret),
                            tint = MistText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = { onCopy("Password", entry.secret, true) }) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_secret),
                            tint = CyanGlow,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCredentialDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var service by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ModalGlassSurface,
        titleContentColor = IcePearl,
        title = { Text("Add Encrypted Entry") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = service,
                    onValueChange = { service = it },
                    label = { Text("Service / App") },
                    singleLine = true,
                    colors = glassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username / Email") },
                    singleLine = true,
                    colors = glassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it },
                    label = { Text("Password / Secret") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = glassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Optional Note") },
                    colors = glassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(service, username, secret, notes) },
                enabled = service.isNotBlank() && secret.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = ObsidianVoid
                )
            ) {
                Text("Encrypt & Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MistText)
            }
        }
    )
}

private fun copyToClipboard(context: Context, label: String, value: String, sensitive: Boolean) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    val clip = ClipData.newPlainText(label, value).apply {
        if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            description.extras = PersistableBundle().apply {
                putBoolean("android.content.extra.IS_SENSITIVE", true)
            }
        }
    }
    cm.setPrimaryClip(clip)
}
