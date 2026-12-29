package com.aioa.finance.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.aioa.finance.data.ImportJobState
import com.aioa.finance.ui.AioaUiState
import com.aioa.finance.ui.components.AioaCard
import com.aioa.finance.ui.components.AioaPrimaryButton
import com.aioa.finance.ui.components.AioaSecondaryButton
import com.aioa.finance.ui.components.InlineErrorBanner
import com.aioa.finance.ui.components.TabularAmountText
import com.aioa.finance.ui.icons.BankBadgeIcon
import com.aioa.finance.ui.icons.BankIconMapper
import com.aioa.finance.ui.icons.BrandBadgeIcon
import com.aioa.finance.ui.theme.AioaThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportStatementDialog(
  state: AioaUiState,
  onDismiss: () -> Unit,
  onStartPdfImport: (String, ByteArray) -> Unit,
  onSubmitPassword: (String, Boolean) -> Unit,
  onCommitImport: (Int, Boolean) -> Unit,
  onCancelJob: () -> Unit,
  onDeleteSession: (String) -> Unit,
) {
  val colors = AioaThemeTokens.colors
  val context = LocalContext.current
  val job = state.importJob

  var pdfPassword by remember { mutableStateOf("") }
  var rememberPass by remember { mutableStateOf(true) }
  var skipDuplicates by remember { mutableStateOf(true) }
  var selectedAccount by remember(state.accounts) { mutableStateOf(state.accounts.firstOrNull()) }
  var accExpanded by remember { mutableStateOf(false) }

  val pdfPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri: Uri? ->
    if (uri != null) {
      val name = resolveFileName(context, uri) ?: "statement.pdf"
      val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
      if (bytes != null) {
        onStartPdfImport(name, bytes)
      }
    }
  }

  AlertDialog(
    onDismissRequest = {
      onCancelJob()
      onDismiss()
    },
    title = { Text("Import Bank Statement (PDF)") },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 480.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (job == null) {
          Text(
            text = "PDFs are decrypted & parsed on-device. Raw files and passwords never leave your phone.",
            style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
          )
          AioaPrimaryButton(
            label = "Select Bank Statement PDF",
            onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
            modifier = Modifier.fillMaxWidth(),
          )

          if (state.importHistory.isNotEmpty()) {
            val totalTx = state.importHistory.sumOf { it.transactionCount }
            Text(
              text = "HISTORY · ${state.importHistory.size} statements · $totalTx txns",
              style = MaterialTheme.typography.labelSmall.copy(color = colors.muted),
              modifier = Modifier.padding(top = 6.dp),
            )
            state.importHistory.take(5).forEach { sess ->
              AioaCard {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    BankBadgeIcon(accountName = sess.bankId, size = 32.dp)
                    Column {
                      Text(sess.fileName, style = MaterialTheme.typography.labelMedium.copy(color = colors.ink), maxLines = 1)
                      Text(
                        text = "${sess.transactionCount} txns · ${sess.timestamp.take(10)}",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
                      )
                    }
                  }
                  TextButton(onClick = { onDeleteSession(sess.sessionId) }) {
                    Text("Remove", style = MaterialTheme.typography.labelSmall.copy(color = colors.expense))
                  }
                }
              }
            }
          }
        } else {
          // Active Job State Machine
          when (job.state) {
            ImportJobState.FILE_SELECTED,
            ImportJobState.VALIDATING_FILE,
            ImportJobState.DECRYPTING,
            ImportJobState.EXTRACTING_TEXT,
            ImportJobState.DETECTING_BANK,
            ImportJobState.PARSING,
            ImportJobState.VALIDATING_MATH,
            ImportJobState.BACKEND_CONFIRMATION,
            ImportJobState.SAVING_TO_DB -> {
              Text(
                text = "Stage: ${job.state.name.replace('_', ' ')}",
                style = MaterialTheme.typography.labelMedium.copy(color = colors.sageInk, fontWeight = FontWeight.SemiBold),
              )
              LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = colors.ink,
                trackColor = colors.surfaceMuted,
              )
              Text(
                text = job.fileName,
                style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
              )
            }

            ImportJobState.NEEDS_PASSWORD,
            ImportJobState.WAITING_USER_INPUT -> {
              Text(
                text = "This PDF is password-protected.",
                style = MaterialTheme.typography.titleMedium.copy(color = colors.ink),
              )
              if (job.errorMessage != null) {
                InlineErrorBanner(job.errorMessage)
              }
              OutlinedTextField(
                value = pdfPassword,
                onValueChange = { pdfPassword = it },
                label = { Text("PDF Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = rememberPass, onCheckedChange = { rememberPass = it })
                Text("Remember encrypted for this bank", style = MaterialTheme.typography.bodySmall)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AioaSecondaryButton(label = "Cancel", onClick = onCancelJob, modifier = Modifier.weight(1f))
                AioaPrimaryButton(
                  label = "Unlock PDF",
                  enabled = pdfPassword.isNotEmpty(),
                  onClick = { onSubmitPassword(pdfPassword, rememberPass) },
                  modifier = Modifier.weight(1f),
                )
              }
            }

            ImportJobState.NEEDS_USER_REVIEW -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                BankBadgeIcon(accountName = job.bankId, size = 36.dp)
                Column {
                  Text(
                    text = "${job.bankId} Statement · ${job.rows.size} rows",
                    style = MaterialTheme.typography.titleMedium.copy(color = colors.ink),
                  )
                  Text(
                    text = if (job.mathValid) "✓ Math balanced" else "⚠ Balance mismatch",
                    style = MaterialTheme.typography.labelSmall.copy(
                      color = if (job.mathValid) colors.income else colors.expense,
                    ),
                  )
                }
              }

              job.warnings.forEach { w ->
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceMuted)
                    .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                    .padding(8.dp),
                ) {
                  Text(w, style = MaterialTheme.typography.bodySmall.copy(color = colors.muted))
                }
              }

              if (job.errorMessage != null) {
                InlineErrorBanner(job.errorMessage)
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                  Text("CREDITS", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
                  TabularAmountText(amount = job.totalCredits, color = colors.income, fontSizeSp = 14)
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text("DEBITS", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
                  TabularAmountText(amount = job.totalDebits, color = colors.expense, fontSizeSp = 14)
                }
              }

              ExposedDropdownMenuBox(expanded = accExpanded, onExpandedChange = { accExpanded = !accExpanded }) {
                OutlinedTextField(
                  value = selectedAccount?.let { BankIconMapper.shortBankName(it.name) } ?: "Select Account",
                  onValueChange = {},
                  readOnly = true,
                  isError = selectedAccount == null,
                  label = { Text("Import into Account") },
                  trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accExpanded) },
                  modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth(),
                )
                ExposedDropdownMenu(expanded = accExpanded, onDismissRequest = { accExpanded = false }) {
                  state.accounts.forEach { acc ->
                    DropdownMenuItem(
                      text = { Text("${BankIconMapper.shortBankName(acc.name)} (${acc.name})") },
                      onClick = {
                        selectedAccount = acc
                        accExpanded = false
                      },
                    )
                  }
                }
              }

              if (job.duplicateHashes.isNotEmpty()) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Skip ${job.duplicateHashes.size} duplicate(s)",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.ink),
                  )
                  Switch(checked = skipDuplicates, onCheckedChange = { skipDuplicates = it })
                }
              }

              job.rows.take(5).forEach { r ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    BrandBadgeIcon(note = r.note, size = 28.dp)
                    Column {
                      Text(r.note ?: r.type, style = MaterialTheme.typography.bodySmall.copy(color = colors.ink), maxLines = 1)
                      Text(r.date, style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
                    }
                  }
                  TabularAmountText(
                    amount = if (r.type == "expense") -r.amount else r.amount,
                    color = if (r.type == "income") colors.income else colors.expense,
                    fontSizeSp = 13,
                  )
                }
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AioaSecondaryButton(label = "Cancel", onClick = onCancelJob, modifier = Modifier.weight(1f))
                AioaPrimaryButton(
                  label = "Import",
                  enabled = selectedAccount != null && job.rows.isNotEmpty(),
                  onClick = {
                    selectedAccount?.let { acc -> onCommitImport(acc.id, skipDuplicates) }
                  },
                  modifier = Modifier.weight(1f),
                )
              }
            }

            ImportJobState.COMPLETED -> {
              Text(
                text = "Statement Imported",
                style = MaterialTheme.typography.titleMedium.copy(color = colors.income, fontWeight = FontWeight.Bold),
              )
              Text(
                text = state.infoMessage ?: "Transactions added to your ledger and saved to import history.",
                style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
              )
              AioaPrimaryButton(
                label = "Import Another PDF",
                onClick = {
                  onCancelJob()
                  pdfPicker.launch(arrayOf("application/pdf"))
                },
                modifier = Modifier.fillMaxWidth(),
              )
            }

            ImportJobState.FAILED,
            ImportJobState.IDLE -> {
              if (job.errorMessage != null) {
                InlineErrorBanner(job.errorMessage)
              }
              AioaPrimaryButton(
                label = "Try Another PDF",
                onClick = {
                  onCancelJob()
                  pdfPicker.launch(arrayOf("application/pdf"))
                },
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          onCancelJob()
          onDismiss()
        },
      ) { Text("Close") }
    },
  )
}

private fun resolveFileName(context: android.content.Context, uri: Uri): String? {
  context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
    if (idx >= 0 && cursor.moveToFirst()) {
      return cursor.getString(idx)
    }
  }
  return uri.lastPathSegment
}
