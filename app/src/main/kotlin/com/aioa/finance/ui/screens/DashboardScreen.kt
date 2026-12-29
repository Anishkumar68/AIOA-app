package com.aioa.finance.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aioa.finance.data.CashflowPointDto
import com.aioa.finance.ui.AioaUiState
import com.aioa.finance.ui.components.AioaCard
import com.aioa.finance.ui.components.AioaPrimaryButton
import com.aioa.finance.ui.components.AioaSecondaryButton
import com.aioa.finance.ui.components.SageSummaryCard
import com.aioa.finance.ui.components.TabularAmountText
import com.aioa.finance.ui.icons.BankBadgeIcon
import com.aioa.finance.ui.icons.BankIconMapper
import com.aioa.finance.ui.icons.BrandBadgeIcon
import com.aioa.finance.ui.theme.AioaThemeTokens

@Composable
fun DashboardScreen(
  state: AioaUiState,
  contentPadding: PaddingValues,
  onAddTransactionClick: () -> Unit,
  onOpenBudgetsClick: () -> Unit,
  onRefresh: () -> Unit,
) {
  val colors = AioaThemeTokens.colors
  val dash = state.dashboard

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Signature Olive-Sage Summary Block (DESIGN.md R-20, R-29)
    item(key = "dash-summary", contentType = "summary") {
      SageSummaryCard {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "TOTAL NET BALANCE",
            style = MaterialTheme.typography.labelSmall.copy(color = colors.sageInk),
          )
          Text(
            text = "${dash?.accountsCount ?: state.accounts.size} accounts",
            style = MaterialTheme.typography.labelSmall.copy(color = colors.sageInk),
          )
        }
        Spacer(Modifier.height(6.dp))
        TabularAmountText(
          amount = dash?.totalBalance ?: 0.0,
          color = colors.ink,
          fontSizeSp = 30,
          fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(thickness = 1.dp, color = colors.sageInk.copy(alpha = 0.22f))
        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Text("INCOME", style = MaterialTheme.typography.labelSmall.copy(color = colors.sageInk))
            Spacer(Modifier.height(2.dp))
            TabularAmountText(
              amount = dash?.monthlyIncome ?: 0.0,
              color = colors.income,
              fontSizeSp = 15,
            )
          }
          Column {
            Text("EXPENSE", style = MaterialTheme.typography.labelSmall.copy(color = colors.sageInk))
            Spacer(Modifier.height(2.dp))
            TabularAmountText(
              amount = dash?.monthlyExpense ?: 0.0,
              color = colors.expense,
              fontSizeSp = 15,
            )
          }
          Column(horizontalAlignment = Alignment.End) {
            Text("CASHFLOW", style = MaterialTheme.typography.labelSmall.copy(color = colors.sageInk))
            Spacer(Modifier.height(2.dp))
            val net = dash?.netCashflow ?: 0.0
            TabularAmountText(
              amount = net,
              color = if (net >= 0) colors.income else colors.expense,
              fontSizeSp = 15,
            )
          }
        }
      }
    }

    // Quick Actions
    item(key = "dash-actions", contentType = "actions") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AioaPrimaryButton(
          label = "+ New Entry",
          onClick = onAddTransactionClick,
          modifier = Modifier.weight(1f),
        )
        AioaSecondaryButton(
          label = "Envelopes",
          onClick = onOpenBudgetsClick,
          modifier = Modifier.weight(1f),
        )
        AioaSecondaryButton(
          label = "Sync",
          onClick = onRefresh,
        )
      }
    }

    // 6-Month Cashflow Graph
    item(key = "dash-chart", contentType = "chart") {
      CashflowChartCard(series = state.cashflowSeries)
    }

    // Envelope To-Budget Snapshot
    state.budgetSummary?.let { bSum ->
      item(key = "dash-budget-snap", contentType = "budget_snap") {
        AioaCard(onClick = onOpenBudgetsClick) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "ENVELOPE TO BUDGET (${bSum.month.take(7)})",
                style = MaterialTheme.typography.labelSmall.copy(color = colors.muted),
              )
              Spacer(Modifier.height(4.dp))
              TabularAmountText(
                amount = bSum.toBudget,
                color = if (bSum.toBudget >= 0) colors.income else colors.expense,
                fontSizeSp = 20,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("Budgeted", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
              TabularAmountText(amount = bSum.totalBudgeted, fontSizeSp = 14)
            }
          }
        }
      }
    }

    // Accounts Snapshot
    if (state.accounts.isNotEmpty()) {
      item(key = "dash-acc-header", contentType = "header") {
        Text(
          text = "ACCOUNTS",
          style = MaterialTheme.typography.labelSmall.copy(color = colors.muted),
          modifier = Modifier.padding(top = 4.dp),
        )
      }
      items(
        items = state.accounts.take(4),
        key = { "dash-acc-${it.id}" },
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
                  text = acc.type.uppercase() + if (acc.offbudget) " · OFF-BUDGET" else "",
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
        }
      }
    }

    // Recent Transactions
    val recent = dash?.recentTransactions ?: state.transactions.take(6)
    item(key = "dash-tx-header", contentType = "header") {
      Text(
        text = "RECENT LEDGER",
        style = MaterialTheme.typography.labelSmall.copy(color = colors.muted),
        modifier = Modifier.padding(top = 4.dp),
      )
    }
    if (recent.isEmpty()) {
      item(key = "dash-tx-empty", contentType = "empty") {
        AioaCard {
          Text(
            text = "No transactions yet. Tap + New Entry to record income, expense, or transfer.",
            style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
          )
        }
      }
    } else {
      items(
        items = recent,
        key = { "dash-tx-${it.id}" },
        contentType = { "transaction" },
      ) { tx ->
        val isIncome = tx.type == "income"
        val isExpense = tx.type == "expense"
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
              BrandBadgeIcon(note = tx.note)
              Column {
                Text(
                  text = tx.note?.takeIf { it.isNotBlank() } ?: tx.type.replaceFirstChar { it.uppercase() },
                  style = MaterialTheme.typography.bodyMedium.copy(color = colors.ink, fontWeight = FontWeight.Medium),
                )
                Text(
                  text = "${tx.date} · ${if (tx.reconciled) "Reconciled" else if (tx.cleared) "Cleared" else "Pending"}",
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
        }
      }
    }
  }
}

@Composable
private fun CashflowChartCard(series: List<CashflowPointDto>) {
  val colors = AioaThemeTokens.colors
  val points = remember(series) { series.takeLast(6) }
  val maxVal = remember(points) {
    points.maxOfOrNull { maxOf(it.income, it.expense) }?.takeIf { it > 0.0 } ?: 1.0
  }

  AioaCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "CASHFLOW (6 MONTHS)",
        style = MaterialTheme.typography.labelSmall.copy(color = colors.muted),
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(colors.income))
          Spacer(Modifier.width(4.dp))
          Text("In", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(colors.expense))
          Spacer(Modifier.width(4.dp))
          Text("Out", style = MaterialTheme.typography.labelSmall.copy(color = colors.muted))
        }
      }
    }

    Spacer(Modifier.height(14.dp))

    if (points.isEmpty()) {
      Text(
        text = "Record income or expenses to view your 6-month cashflow trend.",
        style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
      )
    } else {
      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(128.dp),
      ) {
        val gridLines = 3
        for (i in 0..gridLines) {
          val y = size.height * (i.toFloat() / gridLines)
          drawLine(
            color = colors.border,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.dp.toPx(),
          )
        }

        val groupWidth = size.width / points.size
        val barWidth = (groupWidth * 0.26f).coerceAtMost(18.dp.toPx())
        val gap = 3.dp.toPx()
        val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

        points.forEachIndexed { idx, pt ->
          val centerX = groupWidth * idx + groupWidth / 2f
          val incH = ((pt.income / maxVal).toFloat() * (size.height - 8.dp.toPx())).coerceAtLeast(if (pt.income > 0) 4f else 0f)
          val expH = ((pt.expense / maxVal).toFloat() * (size.height - 8.dp.toPx())).coerceAtLeast(if (pt.expense > 0) 4f else 0f)

          if (incH > 0f) {
            drawRoundRect(
              color = colors.income,
              topLeft = Offset(centerX - barWidth - gap / 2f, size.height - incH),
              size = Size(barWidth, incH),
              cornerRadius = radius,
            )
          }
          if (expH > 0f) {
            drawRoundRect(
              color = colors.expense,
              topLeft = Offset(centerX + gap / 2f, size.height - expH),
              size = Size(barWidth, expH),
              cornerRadius = radius,
            )
          }
        }
      }

      Spacer(Modifier.height(6.dp))
      Row(modifier = Modifier.fillMaxWidth()) {
        points.forEach { pt ->
          val monthNum = pt.period.drop(5).take(2)
          val label = when (monthNum) {
            "01" -> "Jan"
            "02" -> "Feb"
            "03" -> "Mar"
            "04" -> "Apr"
            "05" -> "May"
            "06" -> "Jun"
            "07" -> "Jul"
            "08" -> "Aug"
            "09" -> "Sep"
            "10" -> "Oct"
            "11" -> "Nov"
            "12" -> "Dec"
            else -> pt.period.take(7)
          }
          Text(
            text = label,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall.copy(color = colors.muted),
          )
        }
      }
    }
  }
}
