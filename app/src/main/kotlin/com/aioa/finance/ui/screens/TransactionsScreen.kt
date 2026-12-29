package com.aioa.finance.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aioa.finance.data.TransactionDto
import com.aioa.finance.ui.AioaUiState
import com.aioa.finance.ui.components.AioaCard
import com.aioa.finance.ui.components.AioaPrimaryButton
import com.aioa.finance.ui.components.AioaSecondaryButton
import com.aioa.finance.ui.components.FinancialMaskVisualTransformation
import com.aioa.finance.ui.components.RupeePrefixVisualTransformation
import com.aioa.finance.ui.components.TabularAmountText
import com.aioa.finance.ui.icons.BankIconMapper
import com.aioa.finance.ui.icons.BrandBadgeIcon
import com.aioa.finance.ui.theme.AioaThemeTokens
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun TransactionsScreen(
  state: AioaUiState,
  contentPadding: PaddingValues,
  showCreateDialog: Boolean,
  onOpenCreateDialog: () -> Unit,
  onOpenImportPdf: () -> Unit,
  onDismissCreateDialog: () -> Unit,
  onFilter: (String, String?) -> Unit,
  onCreateTransaction: (String, Double, Int, Int?, Int?, String, String?) -> Unit,
  onToggleCleared: (TransactionDto) -> Unit,
  onDeleteTransaction: (Int) -> Unit,
) {
  val colors = AioaThemeTokens.colors
  var search by remember(state.txSearch) { mutableStateOf(state.txSearch) }
  val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
  val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item(key = "tx-search", contentType = "search") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = search,
          onValueChange = {
            search = it
            onFilter(it, state.txTypeFilter)
          },
          label = { Text("Search ledger") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        AioaSecondaryButton(label = "PDF", onClick = onOpenImportPdf)
        AioaPrimaryButton(label = "+ Add", onClick = onOpenCreateDialog)
      }
    }

    item(key = "tx-filters", contentType = "filters") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        listOf(null to "All", "expense" to "Expense", "income" to "Income", "transfer" to "Transfer").forEach { (typeVal, label) ->
          val active = state.txTypeFilter == typeVal
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(999.dp))
              .background(if (active) colors.ink else colors.surface)
              .border(1.dp, colors.border, RoundedCornerShape(999.dp))
              .clickable { onFilter(search, typeVal) }
              .padding(horizontal = 12.dp, vertical = 6.dp),
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelSmall.copy(
                color = if (active) colors.onInk else colors.muted,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
              ),
            )
          }
        }
      }
    }

    if (state.transactions.isEmpty()) {
      item(key = "tx-empty", contentType = "empty") {
        AioaCard {
          Text(
            text = "No matching transactions.",
            style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
          )
        }
      }
    } else {
      items(
        items = state.transactions,
        key = { "tx-${it.id}" },
        contentType = { "transaction" },
      ) { tx ->
        val accName = accountMap[tx.accountId]?.name ?: "Account #${tx.accountId}"
        val catName = tx.categoryId?.let { categoryMap[it]?.name }
        val isIncome = tx.type == "income"
        val isExpense = tx.type == "expense"

        AioaCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              BrandBadgeIcon(note = tx.note, categoryName = catName)
              Column {
                Text(
                  text = tx.note?.takeIf { it.isNotBlank() } ?: catName ?: tx.type.replaceFirstChar { it.uppercase() },
                  style = MaterialTheme.typography.titleMedium.copy(color = colors.ink),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                  text = buildString {
                    append(tx.date)
                    append(" · ")
                    append(BankIconMapper.shortBankName(accName))
                    if (!catName.isNullOrBlank()) append(" · $catName")
                  },
                  style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
                )
              }
            }
            TabularAmountText(
              amount = if (isExpense) -tx.amount else tx.amount,
              color = when {
                isIncome -> colors.income
                isExpense -> colors.expense
                else -> colors.ink
              },
              fontSizeSp = 15,
            )
          }

          Spacer(Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            AioaSecondaryButton(
              label = when {
                tx.reconciled -> "Reconciled"
                tx.cleared -> "✓ Cleared"
                else -> "Pending"
              },
              enabled = !tx.reconciled,
              onClick = { onToggleCleared(tx) },
            )
            TextButton(onClick = { onDeleteTransaction(tx.id) }) {
              Text("Delete", style = MaterialTheme.typography.labelSmall.copy(color = colors.expense))
            }
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    CreateTransactionDialog(
      state = state,
      onDismiss = onDismissCreateDialog,
      onSave = { type, amt, accId, catId, transferId, date, note ->
        onCreateTransaction(type, amt, accId, catId, transferId, date, note)
        onDismissCreateDialog()
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTransactionDialog(
  state: AioaUiState,
  onDismiss: () -> Unit,
  onSave: (String, Double, Int, Int?, Int?, String, String?) -> Unit,
) {
  val colors = AioaThemeTokens.colors
  var type by remember { mutableStateOf("expense") }
  var amountText by remember { mutableStateOf("") }
  var amountTouched by remember { mutableStateOf(false) }
  var maskAmount by remember { mutableStateOf(false) }
  var noteText by remember { mutableStateOf("") }
  var selectedDate by remember { mutableStateOf(LocalDate.now()) }
  var showDatePicker by remember { mutableStateOf(false) }

  var selectedAccount by remember(state.accounts) { mutableStateOf(state.accounts.firstOrNull()) }
  var accExpanded by remember { mutableStateOf(false) }

  val filteredCategories = remember(state.categories, type) {
    state.categories.filter { it.type == type }
  }
  var selectedCategory by remember(filteredCategories) { mutableStateOf(filteredCategories.firstOrNull()) }
  var catExpanded by remember { mutableStateOf(false) }

  var transferAccount by remember(state.accounts) { mutableStateOf(state.accounts.getOrNull(1)) }
  var transferExpanded by remember { mutableStateOf(false) }

  val parsedAmount = amountText.toDoubleOrNull()
  val amountError = when {
    !amountTouched && amountText.isEmpty() -> null
    amountText.isBlank() -> "Amount is required"
    parsedAmount == null -> "Enter a valid number"
    parsedAmount <= 0.0 -> "Amount must be greater than ₹0"
    else -> null
  }
  val transferError = if (type == "transfer" && (transferAccount == null || transferAccount?.id == selectedAccount?.id)) {
    "Select a different destination account"
  } else null
  val canSubmit = parsedAmount != null && parsedAmount > 0.0 && selectedAccount != null && transferError == null

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("New Ledger Entry") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("expense" to "Expense", "income" to "Income", "transfer" to "Transfer").forEach { (t, lbl) ->
            val active = type == t
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (active) colors.ink else colors.surfaceMuted)
                .clickable { type = t }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(lbl, style = MaterialTheme.typography.labelSmall.copy(color = if (active) colors.onInk else colors.muted))
            }
          }
        }

        OutlinedTextField(
          value = amountText,
          onValueChange = {
            amountTouched = true
            if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
              amountText = it
            }
          },
          label = { Text("Amount (₹)") },
          isError = amountError != null,
          supportingText = amountError?.let { msg -> { Text(msg) } },
          visualTransformation = if (maskAmount) FinancialMaskVisualTransformation(true) else RupeePrefixVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          trailingIcon = {
            IconButton(onClick = { maskAmount = !maskAmount }) {
              Icon(
                imageVector = if (maskAmount) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = "Toggle amount privacy mask",
              )
            }
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        ExposedDropdownMenuBox(expanded = accExpanded, onExpandedChange = { accExpanded = !accExpanded }) {
          OutlinedTextField(
            value = selectedAccount?.let { BankIconMapper.shortBankName(it.name) } ?: "Select Account",
            onValueChange = {},
            readOnly = true,
            isError = selectedAccount == null,
            label = { Text("Account") },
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

        if (type == "transfer") {
          ExposedDropdownMenuBox(expanded = transferExpanded, onExpandedChange = { transferExpanded = !transferExpanded }) {
            OutlinedTextField(
              value = transferAccount?.let { BankIconMapper.shortBankName(it.name) } ?: "Destination Account",
              onValueChange = {},
              readOnly = true,
              isError = transferError != null,
              supportingText = transferError?.let { msg -> { Text(msg) } },
              label = { Text("To Account") },
              trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = transferExpanded) },
              modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth(),
            )
            ExposedDropdownMenu(expanded = transferExpanded, onDismissRequest = { transferExpanded = false }) {
              state.accounts.filter { it.id != selectedAccount?.id }.forEach { acc ->
                DropdownMenuItem(
                  text = { Text(BankIconMapper.shortBankName(acc.name)) },
                  onClick = {
                    transferAccount = acc
                    transferExpanded = false
                  },
                )
              }
            }
          }
        } else {
          ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
            OutlinedTextField(
              value = selectedCategory?.name ?: "Category",
              onValueChange = {},
              readOnly = true,
              label = { Text("Category") },
              trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
              modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth(),
            )
            ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
              filteredCategories.forEach { cat ->
                DropdownMenuItem(
                  text = { Text(cat.name) },
                  onClick = {
                    selectedCategory = cat
                    catExpanded = false
                  },
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = selectedDate.toString(),
          onValueChange = {},
          readOnly = true,
          label = { Text("Date") },
          trailingIcon = {
            IconButton(onClick = { showDatePicker = true }) {
              Icon(Icons.Outlined.CalendarToday, contentDescription = "Pick date")
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .clickable { showDatePicker = true },
        )

        OutlinedTextField(
          value = noteText,
          onValueChange = { if (it.length <= 120) noteText = it },
          label = { Text("Merchant / Note (e.g. Swiggy, SBI UPI)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      AioaPrimaryButton(
        label = "Save",
        enabled = canSubmit,
        onClick = {
          val amt = parsedAmount ?: return@AioaPrimaryButton
          val acc = selectedAccount ?: return@AioaPrimaryButton
          onSave(
            type,
            amt,
            acc.id,
            if (type == "transfer") null else selectedCategory?.id,
            if (type == "transfer") transferAccount?.id else null,
            selectedDate.toString(),
            noteText.takeIf { it.isNotBlank() },
          )
        },
      )
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )

  if (showDatePicker) {
    val dateState = rememberDatePickerState(
      initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            dateState.selectedDateMillis?.let { millis ->
              selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
            }
            showDatePicker = false
          },
        ) { Text("OK") }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = dateState)
    }
  }
}
