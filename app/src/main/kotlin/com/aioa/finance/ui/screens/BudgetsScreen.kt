package com.aioa.finance.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aioa.finance.data.BudgetProgressDto
import com.aioa.finance.ui.AioaUiState
import com.aioa.finance.ui.components.AioaCard
import com.aioa.finance.ui.components.AioaPrimaryButton
import com.aioa.finance.ui.components.AioaSecondaryButton
import com.aioa.finance.ui.components.SageSummaryCard
import com.aioa.finance.ui.components.TabularAmountText
import com.aioa.finance.ui.theme.AioaThemeTokens

@Composable
fun BudgetsScreen(
  state: AioaUiState,
  contentPadding: PaddingValues,
  onChangeMonth: (Long) -> Unit,
  onSetBudgetAmount: (BudgetProgressDto, Double) -> Unit,
  onCopyPrevMonth: () -> Unit,
  onSetAverage: () -> Unit,
  onToggleCarryover: (BudgetProgressDto) -> Unit,
  onHoldForNextMonth: (Double) -> Unit,
) {
  val colors = AioaThemeTokens.colors
  var editingBudget by remember { mutableStateOf<BudgetProgressDto?>(null) }
  var editAmountInput by remember { mutableStateOf("") }
  var showHoldDialog by remember { mutableStateOf(false) }
  var holdAmountInput by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Month Selector
    item(key = "bud-month", contentType = "month_nav") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AioaSecondaryButton(label = "← Prev", onClick = { onChangeMonth(-1) })
        Text(
          text = state.budgetMonth.toString(),
          style = MaterialTheme.typography.titleMedium.copy(color = colors.ink, fontWeight = FontWeight.Bold),
        )
        AioaSecondaryButton(label = "Next →", onClick = { onChangeMonth(1) })
      }
    }

    // Actual Budget Envelope Summary (Olive-Sage)
    item(key = "bud-summary", contentType = "summary") {
      val sum = state.budgetSummary
      SageSummaryCard {
        Text("AVAILABLE TO BUDGET", style = MaterialTheme.typography.labelSmall.copy(color = colors.sageInk))
        Spacer(Modifier.height(4.dp))
        TabularAmountText(
          amount = sum?.toBudget ?: 0.0,
          color = if ((sum?.toBudget ?: 0.0) >= 0) colors.ink else colors.expense,
          fontSizeSp = 28,
          fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(thickness = 1.dp, color = colors.sageInk.copy(alpha = 0.22f))
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Column {
            Text("INCOME", style = MaterialTheme.typography.labelSmall.copy(color = colors.sageInk))
            TabularAmountText(amount = sum?.totalIncome ?: 0.0, color = colors.income, fontSizeSp = 14)
          }
          Column {
            Text("BUDGETED", style = MaterialTheme.typography.labelSmall.copy(color = colors.sageInk))
            TabularAmountText(amount = sum?.totalBudgeted ?: 0.0, color = colors.ink, fontSizeSp = 14)
          }
          Column(horizontalAlignment = Alignment.End) {
            Text("BUFFERED", style = MaterialTheme.typography.labelSmall.copy(color = colors.sageInk))
            TabularAmountText(amount = sum?.currentBuffered ?: 0.0, color = colors.sageInk, fontSizeSp = 14)
          }
        }
      }
    }

    // Actual Budget Quick Actions
    item(key = "bud-actions", contentType = "actions") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AioaSecondaryButton(label = "Copy Prev", onClick = onCopyPrevMonth, modifier = Modifier.weight(1f))
        AioaSecondaryButton(label = "3-Mo Avg", onClick = onSetAverage, modifier = Modifier.weight(1f))
        AioaSecondaryButton(
          label = "Hold Next",
          onClick = {
            holdAmountInput = (state.budgetSummary?.currentBuffered ?: 0.0).toString()
            showHoldDialog = true
          },
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Category Envelopes
    item(key = "bud-header", contentType = "header") {
      Text(
        text = "CATEGORY ENVELOPES",
        style = MaterialTheme.typography.labelSmall.copy(color = colors.muted),
      )
    }

    if (state.budgets.isEmpty()) {
      item(key = "bud-empty", contentType = "empty") {
        AioaCard {
          Text(
            text = "No envelope categories found for ${state.budgetMonth}.",
            style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
          )
        }
      }
    } else {
      items(
        items = state.budgets,
        key = { "bud-${it.categoryId}" },
        contentType = { "envelope" },
      ) { item ->
        val spentAbs = kotlin.math.abs(item.spent)
        val ratio = if (item.amount > 0) (spentAbs / item.amount).toFloat().coerceIn(0f, 1f) else 0f
        AioaCard(
          onClick = {
            editingBudget = item
            editAmountInput = item.amount.toString()
          },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = item.categoryName.ifBlank { "Category #${item.categoryId}" },
                style = MaterialTheme.typography.titleMedium.copy(color = colors.ink),
              )
              if (item.prevLeftover != 0.0) {
                Text(
                  text = "Prev rollover: ${String.format("%.2f", item.prevLeftover)}",
                  style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
                )
              }
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("LEFTOVER", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
              TabularAmountText(
                amount = item.leftover,
                color = if (item.leftover >= 0) colors.income else colors.expense,
                fontSizeSp = 16,
              )
            }
          }

          Spacer(Modifier.height(8.dp))
          LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier.fillMaxWidth().height(5.dp),
            color = if (item.leftover < 0) colors.expense else colors.sageInk,
            trackColor = colors.surfaceMuted,
          )
          Spacer(Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text("BUDGETED (tap)", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
              TabularAmountText(amount = item.amount, fontSizeSp = 14)
            }
            Column {
              Text("SPENT", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
              TabularAmountText(amount = item.spent, color = colors.muted, fontSizeSp = 14)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text("Rollover", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
              Switch(
                checked = item.carryover,
                onCheckedChange = { onToggleCarryover(item) },
              )
            }
          }
        }
      }
    }
  }

  editingBudget?.let { target ->
    AlertDialog(
      onDismissRequest = { editingBudget = null },
      title = { Text("Budget: ${target.categoryName.ifBlank { "Category" }}") },
      text = {
        OutlinedTextField(
          value = editAmountInput,
          onValueChange = { editAmountInput = it },
          label = { Text("Monthly Amount") },
          singleLine = true,
        )
      },
      confirmButton = {
        AioaPrimaryButton(
          label = "Save",
          onClick = {
            editAmountInput.toDoubleOrNull()?.let { amt ->
              onSetBudgetAmount(target, amt)
              editingBudget = null
            }
          },
        )
      },
      dismissButton = {
        TextButton(onClick = { editingBudget = null }) { Text("Cancel") }
      },
    )
  }

  if (showHoldDialog) {
    AlertDialog(
      onDismissRequest = { showHoldDialog = false },
      title = { Text("Hold for Next Month") },
      text = {
        OutlinedTextField(
          value = holdAmountInput,
          onValueChange = { holdAmountInput = it },
          label = { Text("Buffer Amount") },
          singleLine = true,
        )
      },
      confirmButton = {
        AioaPrimaryButton(
          label = "Apply",
          onClick = {
            holdAmountInput.toDoubleOrNull()?.let { amt ->
              onHoldForNextMonth(amt)
              showHoldDialog = false
            }
          },
        )
      },
      dismissButton = {
        TextButton(onClick = { showHoldDialog = false }) { Text("Cancel") }
      },
    )
  }
}
