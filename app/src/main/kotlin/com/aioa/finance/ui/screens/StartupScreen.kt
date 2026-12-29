package com.aioa.finance.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.aioa.finance.ui.AioaUiState
import com.aioa.finance.ui.components.AioaCard
import com.aioa.finance.ui.components.AioaLogoMark
import com.aioa.finance.ui.components.AioaPrimaryButton
import com.aioa.finance.ui.components.AioaSecondaryButton
import com.aioa.finance.ui.components.InlineErrorBanner
import com.aioa.finance.ui.components.SageHairlineRule
import com.aioa.finance.ui.components.ThemeRadioSwitch
import com.aioa.finance.ui.theme.AioaThemeTokens

@Composable
fun StartupScreen(
  state: AioaUiState,
  onToggleTheme: (Boolean) -> Unit,
  onSaveBaseUrl: (String) -> Unit,
  onSetupLocal: (String) -> Unit,
  onOpenGDriveModal: () -> Unit,
  onDismissGDriveModal: () -> Unit,
  onSetupGDrive: (String) -> Unit,
  onSetupSelfHosted: () -> Unit,
  onUnlock: (String?, String?) -> Unit,
  onLogin: (String, String) -> Unit,
) {
  val colors = AioaThemeTokens.colors
  val context = LocalContext.current
  var masterPassword by remember { mutableStateOf("") }
  var recoveryKey by remember { mutableStateOf("") }
  var useRecovery by remember { mutableStateOf(false) }
  var showPasswordLogin by remember { mutableStateOf(false) }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var urlInput by remember(state.baseUrl) { mutableStateOf(state.baseUrl) }
  var showUrlEditor by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(colors.canvas)
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .imePadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Editorial Header + Theme Radio Switch
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        AioaLogoMark(size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Text(
          text = "Personal Finance · Zero-Knowledge",
          style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
        )
      }
      ThemeRadioSwitch(isDark = state.isDarkTheme, onToggle = onToggleTheme)
    }

    SageHairlineRule()

    if (state.error != null) {
      InlineErrorBanner(state.error)
    }

    if (state.infoMessage != null) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(colors.incomeBg)
          .border(1.dp, colors.income.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
          .padding(12.dp),
      ) {
        Text(
          text = state.infoMessage,
          style = MaterialTheme.typography.bodySmall.copy(color = colors.income, fontWeight = FontWeight.Medium),
        )
      }
    }

    val status = state.startupStatus
    if (status != null && status.vaultExists && !status.vaultUnlocked) {
      AioaCard {
        Text(
          text = "Unlock Encrypted Vault",
          style = MaterialTheme.typography.titleMedium.copy(color = colors.ink),
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "Mode: ${status.mode} · Enter your Master Password or Recovery Key.",
          style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
        )
        Spacer(Modifier.height(12.dp))
        if (!useRecovery) {
          OutlinedTextField(
            value = masterPassword,
            onValueChange = { masterPassword = it },
            label = { Text("Master Password") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        } else {
          OutlinedTextField(
            value = recoveryKey,
            onValueChange = { recoveryKey = it },
            label = { Text("Recovery Key") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = { useRecovery = !useRecovery }) {
            Text(
              text = if (useRecovery) "Use Master Password" else "Use Recovery Key",
              style = MaterialTheme.typography.labelMedium.copy(color = colors.muted),
            )
          }
          AioaPrimaryButton(
            label = if (state.busy) "Unlocking…" else "Unlock Vault",
            enabled = !state.busy && (if (useRecovery) recoveryKey.isNotBlank() else masterPassword.length >= 8),
            onClick = {
              if (useRecovery) onUnlock(null, recoveryKey.trim())
              else onUnlock(masterPassword, null)
            },
          )
        }
      }
    } else {
      // Option A: Local Encrypted Vault
      AioaCard {
        Text(
          text = "OPTION A · ON-DEVICE",
          style = MaterialTheme.typography.labelSmall.copy(color = colors.sageInk),
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "Local Encrypted Vault",
          style = MaterialTheme.typography.titleMedium.copy(color = colors.ink),
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "AES-256-GCM encrypted SQLite vault with no email/password login required.",
          style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
          value = masterPassword,
          onValueChange = { masterPassword = it },
          label = { Text("Create Master Password (8+ chars)") },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        AioaPrimaryButton(
          label = if (state.busy) "Initializing…" else "Use Local Vault",
          enabled = !state.busy && masterPassword.length >= 8,
          onClick = { onSetupLocal(masterPassword) },
          modifier = Modifier.fillMaxWidth(),
        )
      }

      // Option B: Zero-Knowledge Google Drive Sync
      AioaCard {
        Text(
          text = "OPTION B · GUIDED & SYNCED",
          style = MaterialTheme.typography.labelSmall.copy(color = colors.sageInk),
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "Zero-Knowledge Google Drive",
          style = MaterialTheme.typography.titleMedium.copy(color = colors.ink),
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "Connect your Google account once. Data is encrypted on your device before storing in your private Drive app folder.",
          style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
        )
        Spacer(Modifier.height(12.dp))
        AioaPrimaryButton(
          label = if (state.gdriveConnected || status?.gdriveConnected == true) "✓ Google Connected · Setup" else "Connect Google Drive (E2E)",
          enabled = !state.busy,
          onClick = onOpenGDriveModal,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      // Option C: Self-Hosted / Direct Backend Session
      AioaCard {
        Text(
          text = "OPTION C · SELF-HOSTED",
          style = MaterialTheme.typography.labelSmall.copy(color = colors.sageInk),
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "Connect to AIOA Backend",
          style = MaterialTheme.typography.titleMedium.copy(color = colors.ink),
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "Direct owner session on your FastAPI + PostgreSQL/SQLite backend.",
          style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          AioaPrimaryButton(
            label = "Quick Connect",
            enabled = !state.busy,
            onClick = onSetupSelfHosted,
            modifier = Modifier.weight(1f),
          )
          AioaSecondaryButton(
            label = if (showPasswordLogin) "Hide Login" else "Email Login",
            onClick = { showPasswordLogin = !showPasswordLogin },
          )
        }

        if (showPasswordLogin) {
          Spacer(Modifier.height(12.dp))
          OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(Modifier.height(8.dp))
          OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(Modifier.height(10.dp))
          AioaPrimaryButton(
            label = "Sign In",
            enabled = !state.busy && email.isNotBlank() && password.isNotBlank(),
            onClick = { onLogin(email.trim(), password) },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    // Backend URL Config (Emulator vs Physical Device)
    AioaCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Backend URL", style = MaterialTheme.typography.labelMedium.copy(color = colors.ink))
          Text(
            text = state.baseUrl,
            style = MaterialTheme.typography.bodySmall.copy(color = colors.muted, fontFamily = FontFamily.Monospace),
          )
        }
        AioaSecondaryButton(
          label = if (showUrlEditor) "Close" else "Change",
          onClick = { showUrlEditor = !showUrlEditor },
        )
      }
      if (showUrlEditor) {
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
          value = urlInput,
          onValueChange = { urlInput = it },
          label = { Text("http://10.0.2.2:8000 or LAN IP") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AioaSecondaryButton(
            label = "USB (127.0.0.1)",
            onClick = {
              urlInput = "http://127.0.0.1:8000"
              onSaveBaseUrl("http://127.0.0.1:8000")
              showUrlEditor = false
            },
            modifier = Modifier.weight(1f),
          )
          AioaPrimaryButton(
            label = "Save",
            onClick = {
              onSaveBaseUrl(urlInput)
              showUrlEditor = false
            },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }

  state.gdriveModal?.let { modal ->
    AlertDialog(
      onDismissRequest = onDismissGDriveModal,
      title = { Text(modal.modalTitle) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = modal.modalMessage,
            style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
          )
          AioaSecondaryButton(
            label = if (state.gdriveConnected || state.startupStatus?.gdriveConnected == true) {
              "✓ Google Connected (Reconnect)"
            } else {
              "1. Connect Google Account →"
            },
            onClick = {
              val intent = Intent(Intent.ACTION_VIEW, Uri.parse(modal.authUrl))
              context.startActivity(intent)
            },
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = masterPassword,
            onValueChange = { masterPassword = it },
            label = { Text("2. Create Master Password (8+ chars)") },
            isError = masterPassword.isNotEmpty() && masterPassword.length < 8,
            supportingText = if (masterPassword.isNotEmpty() && masterPassword.length < 8) {
              { Text("At least 8 characters required") }
            } else null,
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (state.error != null) {
            InlineErrorBanner(state.error)
          }
        }
      },
      confirmButton = {
        AioaPrimaryButton(
          label = if (state.busy) "Encrypting…" else "Save & Encrypt",
          enabled = !state.busy && masterPassword.length >= 8,
          onClick = { onSetupGDrive(masterPassword) },
        )
      },
      dismissButton = {
        TextButton(onClick = onDismissGDriveModal) { Text("Cancel") }
      },
    )
  }
}
