package com.aioa.finance.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aioa.finance.data.AccountDto
import com.aioa.finance.ui.AioaUiState
import com.aioa.finance.ui.components.AioaCard
import com.aioa.finance.ui.components.AioaLogoMark
import com.aioa.finance.ui.components.AioaPrimaryButton
import com.aioa.finance.ui.components.AioaSecondaryButton
import com.aioa.finance.ui.components.RupeePrefixVisualTransformation
import com.aioa.finance.ui.components.SageHairlineRule
import com.aioa.finance.ui.components.TabularAmountText
import com.aioa.finance.ui.components.ThemeRadioSwitch
import com.aioa.finance.ui.icons.BankBadgeIcon
import com.aioa.finance.ui.icons.BankIconMapper
import com.aioa.finance.ui.theme.AioaThemeTokens

@Composable
fun AccountsScreen(
  state: AioaUiState,
  contentPadding: PaddingValues,
  onCreateAccount: (String, String, Double, Boolean) -> Unit,
  onReconcileAccount: (Int, Double) -> Unit,
) {
  val colors = AioaThemeTokens.colors
  var showNewAcc by remember { mutableStateOf(false) }
  var accName by remember { mutableStateOf("") }
  var accType by remember { mutableStateOf("bank") }
  var accBalance by remember { mutableStateOf("0") }
  var accOffbudget by remember { mutableStateOf(false) }

  var reconcileTarget by remember { mutableStateOf<AccountDto?>(null) }
  var reconcileBalance by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(key = "acc-header", contentType = "header") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("ACCOUNTS", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
        AioaPrimaryButton(label = "+ Account", onClick = { showNewAcc = true })
      }
    }

    if (state.accounts.isEmpty()) {
      item(key = "acc-empty", contentType = "empty") {
        AioaCard {
          Text(
            text = "No accounts yet. Tap + Account to add a bank, cash, or card account.",
            style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
          )
        }
      }
    } else {
      items(
        items = state.accounts,
        key = { "acc-${it.id}" },
        contentType = { "account" },
      ) { acc ->
        AioaCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              BankBadgeIcon(accountName = acc.name, accountType = acc.type)
              Column {
                Text(BankIconMapper.shortBankName(acc.name), style = MaterialTheme.typography.titleMedium.copy(color = colors.ink))
                Text(
                  text = "${acc.type.uppercase()}${if (acc.offbudget) " · OFF-BUDGET" else ""}",
                  style = MaterialTheme.typography.labelSmall.copy(color = colors.muted),
                )
              }
            }
            TabularAmountText(
              amount = acc.currentBalance,
              color = if (acc.currentBalance >= 0) colors.ink else colors.expense,
              fontSizeSp = 16,
            )
          }
          Spacer(Modifier.height(8.dp))
          AioaSecondaryButton(
            label = "Reconcile",
            onClick = {
              reconcileTarget = acc
              reconcileBalance = acc.currentBalance.toString()
            },
          )
        }
      }
    }
  }

  if (showNewAcc) {
    val nameInvalid = accName.isBlank()
    val balParsed = accBalance.toDoubleOrNull()
    val balInvalid = balParsed == null
    AlertDialog(
      onDismissRequest = { showNewAcc = false },
      title = { Text("New Account") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BankBadgeIcon(accountName = accName.ifBlank { "Bank" }, accountType = accType)
            Text(
              text = "Stored as: ${BankIconMapper.shortBankName(accName).ifBlank { "—" }}",
              style = MaterialTheme.typography.labelSmall.copy(color = colors.muted),
            )
          }
          OutlinedTextField(
            value = accName,
            onValueChange = { accName = it },
            label = { Text("Bank / Account (e.g. SBI, HDFC, Kotak)") },
            isError = nameInvalid,
            supportingText = if (nameInvalid) { { Text("Account name is required") } } else null,
            singleLine = true,
          )
          OutlinedTextField(value = accType, onValueChange = { accType = it }, label = { Text("Type (bank, cash, credit_card)") }, singleLine = true)
          OutlinedTextField(
            value = accBalance,
            onValueChange = { accBalance = it },
            label = { Text("Opening Balance (₹)") },
            isError = balInvalid,
            supportingText = if (balInvalid) { { Text("Enter a valid number") } } else null,
            visualTransformation = RupeePrefixVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = accOffbudget, onCheckedChange = { accOffbudget = it })
            Text("Off-Budget (exclude from To Budget)", style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        AioaPrimaryButton(
          label = "Create",
          enabled = !nameInvalid && !balInvalid,
          onClick = {
            onCreateAccount(
              BankIconMapper.shortBankName(accName),
              accType.trim().ifBlank { "bank" },
              balParsed ?: 0.0,
              accOffbudget,
            )
            showNewAcc = false
            accName = ""
          },
        )
      },
      dismissButton = { TextButton(onClick = { showNewAcc = false }) { Text("Cancel") } },
    )
  }

  reconcileTarget?.let { acc ->
    val recParsed = reconcileBalance.toDoubleOrNull()
    AlertDialog(
      onDismissRequest = { reconcileTarget = null },
      title = { Text("Reconcile: ${BankIconMapper.shortBankName(acc.name)}") },
      text = {
        OutlinedTextField(
          value = reconcileBalance,
          onValueChange = { reconcileBalance = it },
          label = { Text("Actual Statement Balance (₹)") },
          isError = recParsed == null,
          supportingText = if (recParsed == null) { { Text("Enter a valid balance") } } else null,
          visualTransformation = RupeePrefixVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
        )
      },
      confirmButton = {
        AioaPrimaryButton(
          label = "Reconcile",
          enabled = recParsed != null,
          onClick = {
            recParsed?.let { bal ->
              onReconcileAccount(acc.id, bal)
              reconcileTarget = null
            }
          },
        )
      },
      dismissButton = { TextButton(onClick = { reconcileTarget = null }) { Text("Cancel") } },
    )
  }
}

@Composable
fun ProfileDrawerContent(
  state: AioaUiState,
  onToggleTheme: (Boolean) -> Unit,
  onSaveBaseUrl: (String) -> Unit,
  onSyncGDrive: (String, String) -> Unit,
  onOpenImportPdf: () -> Unit,
  onClearBankPassword: (String) -> Unit,
  onLockVault: (String) -> Unit,
  onLogout: () -> Unit,
) {
  val colors = AioaThemeTokens.colors
  var syncPassword by remember { mutableStateOf("") }
  var urlInput by remember(state.baseUrl) { mutableStateOf(state.baseUrl) }
  var showLockDialog by remember { mutableStateOf(false) }
  var lockPass by remember { mutableStateOf("") }

  Column(
    modifier = Modifier
      .widthIn(max = 330.dp)
      .fillMaxHeight()
      .background(colors.canvas)
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column {
      Text(
        text = state.user?.name ?: "Vault Owner",
        style = MaterialTheme.typography.headlineSmall.copy(color = colors.ink, fontWeight = FontWeight.Bold),
      )
      Text(
        text = state.user?.email ?: "owner@local.aioa",
        style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
      )
    }

    SageHairlineRule()

    // Appearance & Settings
    AioaCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("Appearance", style = MaterialTheme.typography.titleMedium.copy(color = colors.ink))
          Text("Editorial Light / Dark", style = MaterialTheme.typography.bodySmall.copy(color = colors.muted))
        }
        ThemeRadioSwitch(isDark = state.isDarkTheme, onToggle = onToggleTheme)
      }
      Spacer(Modifier.height(14.dp))
      OutlinedTextField(
        value = urlInput,
        onValueChange = { urlInput = it },
        label = { Text("Backend URL") },
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Spacer(Modifier.height(8.dp))
      AioaSecondaryButton(
        label = "Update URL",
        onClick = { onSaveBaseUrl(urlInput) },
        modifier = Modifier.fillMaxWidth(),
      )
    }

    // PDF Import & Cached Bank Passwords
    AioaCard {
      Text("STATEMENT IMPORT", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
      Spacer(Modifier.height(8.dp))
      AioaPrimaryButton(
        label = "Import Bank Statement (PDF)",
        onClick = onOpenImportPdf,
        modifier = Modifier.fillMaxWidth(),
      )
      if (state.cachedPasswordBanks.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        Text("Saved PDF Passwords", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
        state.cachedPasswordBanks.forEach { bankId ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(bankId, style = MaterialTheme.typography.bodySmall.copy(color = colors.ink))
            TextButton(onClick = { onClearBankPassword(bankId) }) {
              Text("Forget", style = MaterialTheme.typography.labelSmall.copy(color = colors.expense))
            }
          }
        }
      }
    }

    // Google Drive & Vault
    AioaCard {
      Text("VAULT & DRIVE SYNC", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
      Spacer(Modifier.height(8.dp))
      OutlinedTextField(
        value = syncPassword,
        onValueChange = { syncPassword = it },
        label = { Text("Master Password (Drive Sync)") },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Spacer(Modifier.height(8.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AioaSecondaryButton(
          label = "Push",
          enabled = !state.busy && syncPassword.length >= 8,
          onClick = { onSyncGDrive(syncPassword, "push") },
          modifier = Modifier.weight(1f),
        )
        AioaSecondaryButton(
          label = "Pull",
          enabled = !state.busy && syncPassword.length >= 8,
          onClick = { onSyncGDrive(syncPassword, "pull") },
          modifier = Modifier.weight(1f),
        )
      }
      Spacer(Modifier.height(10.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AioaSecondaryButton(
          label = "Lock Vault",
          onClick = { showLockDialog = true },
          modifier = Modifier.weight(1f),
        )
        AioaPrimaryButton(
          label = "Sign Out",
          onClick = onLogout,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Goals
    if (state.goals.isNotEmpty()) {
      Text("SAVINGS GOALS", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
      state.goals.forEach { g ->
        val pct = if (g.targetAmount > 0) (g.currentAmount / g.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
        AioaCard {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(g.name, style = MaterialTheme.typography.titleMedium.copy(color = colors.ink))
            TabularAmountText(amount = g.currentAmount, fontSizeSp = 14)
          }
          Spacer(Modifier.height(6.dp))
          LinearProgressIndicator(
            progress = { pct },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = colors.sageInk,
            trackColor = colors.surfaceMuted,
          )
        }
      }
    }

    // Udhar Khata
    if (state.contacts.isNotEmpty()) {
      Text("UDHAR KHATA", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
      state.contacts.forEach { c ->
        AioaCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(c.name, style = MaterialTheme.typography.titleMedium.copy(color = colors.ink))
              if (!c.phone.isNullOrBlank()) {
                Text(c.phone, style = MaterialTheme.typography.bodySmall.copy(color = colors.muted))
              }
            }
            TabularAmountText(
              amount = c.netBalance,
              color = if (c.netBalance >= 0) colors.income else colors.expense,
              fontSizeSp = 15,
            )
          }
        }
      }
    }

    Spacer(Modifier.weight(1f, fill = true))
    SageHairlineRule()
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 6.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      AioaLogoMark(size = 42.dp)
      Spacer(Modifier.width(12.dp))
      Column {
        Text(
          text = "AIOA",
          style = MaterialTheme.typography.headlineSmall.copy(
            color = colors.ink,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
          ),
        )
        Text(
          text = "Personal Finance",
          style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
        )
      }
    }
  }

  if (showLockDialog) {
    AlertDialog(
      onDismissRequest = { showLockDialog = false },
      title = { Text("Lock & Re-Encrypt Vault") },
      text = {
        OutlinedTextField(
          value = lockPass,
          onValueChange = { lockPass = it },
          label = { Text("Master Password") },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
        )
      },
      confirmButton = {
        AioaPrimaryButton(
          label = "Lock",
          enabled = lockPass.length >= 8,
          onClick = {
            onLockVault(lockPass)
            showLockDialog = false
            lockPass = ""
          },
        )
      },
      dismissButton = { TextButton(onClick = { showLockDialog = false }) { Text("Cancel") } },
    )
  }
}
