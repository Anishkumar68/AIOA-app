package com.aioa.finance.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
  val id: Int,
  val name: String,
  val email: String,
  @SerialName("is_active") val isActive: Boolean = true,
)

@Serializable
data class TokenResponseDto(
  @SerialName("access_token") val accessToken: String,
  @SerialName("refresh_token") val refreshToken: String,
  @SerialName("token_type") val tokenType: String = "bearer",
)

@Serializable
data class RefreshResponseDto(
  @SerialName("access_token") val accessToken: String,
  @SerialName("token_type") val tokenType: String = "bearer",
)

@Serializable
data class StartupStatusDto(
  val mode: String,
  @SerialName("vault_exists") val vaultExists: Boolean = false,
  @SerialName("vault_unlocked") val vaultUnlocked: Boolean = false,
  @SerialName("gdrive_connected") val gdriveConnected: Boolean = false,
  @SerialName("last_synced_at") val lastSyncedAt: String? = null,
  @SerialName("remote_version") val remoteVersion: Int = 0,
  @SerialName("zero_knowledge_notice") val zeroKnowledgeNotice: String = "",
  @SerialName("access_token") val accessToken: String? = null,
  @SerialName("refresh_token") val refreshToken: String? = null,
)

@Serializable
data class SetupLocalVaultResponseDto(
  val mode: String,
  @SerialName("vault_unlocked") val vaultUnlocked: Boolean,
  @SerialName("recovery_key") val recoveryKey: String,
  @SerialName("zero_knowledge_notice") val zeroKnowledgeNotice: String,
  @SerialName("access_token") val accessToken: String? = null,
  @SerialName("refresh_token") val refreshToken: String? = null,
)

@Serializable
data class AccountDto(
  val id: Int,
  val name: String,
  val type: String,
  val currency: String = "INR",
  @SerialName("opening_balance") val openingBalance: Double = 0.0,
  @SerialName("current_balance") val currentBalance: Double = 0.0,
  @SerialName("is_active") val isActive: Boolean = true,
  val offbudget: Boolean = false,
  val closed: Boolean = false,
)

@Serializable
data class CategoryDto(
  val id: Int,
  val name: String,
  val type: String,
  @SerialName("is_active") val isActive: Boolean = true,
)

@Serializable
data class TransactionDto(
  val id: Int,
  val type: String,
  val amount: Double,
  @SerialName("account_id") val accountId: Int,
  @SerialName("category_id") val categoryId: Int? = null,
  val date: String,
  val note: String? = null,
  val reference: String? = null,
  @SerialName("transfer_account_id") val transferAccountId: Int? = null,
  val cleared: Boolean = false,
  val reconciled: Boolean = false,
)

@Serializable
data class PaginatedTransactionsDto(
  val items: List<TransactionDto> = emptyList(),
  val total: Int = 0,
  val page: Int = 1,
  val limit: Int = 20,
  val pages: Int = 1,
)

@Serializable
data class DashboardSummaryDto(
  @SerialName("total_balance") val totalBalance: Double = 0.0,
  @SerialName("monthly_income") val monthlyIncome: Double = 0.0,
  @SerialName("monthly_expense") val monthlyExpense: Double = 0.0,
  @SerialName("net_cashflow") val netCashflow: Double = 0.0,
  @SerialName("accounts_count") val accountsCount: Int = 0,
  @SerialName("recent_transactions") val recentTransactions: List<TransactionDto> = emptyList(),
)

@Serializable
data class BudgetMonthSummaryDto(
  val month: String,
  @SerialName("total_income") val totalIncome: Double = 0.0,
  @SerialName("prev_month_unassigned") val prevMonthUnassigned: Double = 0.0,
  @SerialName("prev_buffered") val prevBuffered: Double = 0.0,
  @SerialName("total_budgeted") val totalBudgeted: Double = 0.0,
  @SerialName("current_buffered") val currentBuffered: Double = 0.0,
  @SerialName("to_budget") val toBudget: Double = 0.0,
  @SerialName("total_spent") val totalSpent: Double = 0.0,
)

@Serializable
data class BudgetProgressDto(
  val id: Int? = null,
  @SerialName("category_id") val categoryId: Int,
  @SerialName("category_name") val categoryName: String = "",
  val month: String = "",
  val amount: Double = 0.0,
  val spent: Double = 0.0,
  @SerialName("prev_leftover") val prevLeftover: Double = 0.0,
  val leftover: Double = 0.0,
  val carryover: Boolean = false,
)

@Serializable
data class GoalDto(
  val id: Int,
  val name: String,
  @SerialName("target_amount") val targetAmount: Double,
  @SerialName("current_amount") val currentAmount: Double = 0.0,
  @SerialName("target_date") val targetDate: String? = null,
)

@Serializable
data class ContactDto(
  val id: Int,
  val name: String,
  val phone: String? = null,
  @SerialName("net_balance") val netBalance: Double = 0.0,
)

@Serializable
data class GDriveAuthUrlDto(
  @SerialName("auth_url") val authUrl: String,
  val scope: String,
  @SerialName("modal_title") val modalTitle: String,
  @SerialName("modal_message") val modalMessage: String,
)

@Serializable
data class GDriveSyncResponseDto(
  val direction: String,
  @SerialName("remote_file_id") val remoteFileId: String,
  @SerialName("remote_version") val remoteVersion: Int,
  @SerialName("synced_at") val syncedAt: String,
  @SerialName("encrypted_bytes") val encryptedBytes: Int,
)

@Serializable
data class CashflowPointDto(
  val period: String,
  val income: Double = 0.0,
  val expense: Double = 0.0,
  val net: Double = 0.0,
)

@Serializable
data class CashflowSeriesDto(
  val series: List<CashflowPointDto> = emptyList(),
)

@Serializable
data class ExtractPdfRowDto(
  @SerialName("tx_hash") val txHash: String,
  val date: String,
  val type: String,
  val amount: Double,
  val note: String? = null,
  val balance: Double? = null,
)

@Serializable
data class ExtractPdfResponseDto(
  @SerialName("bank_id") val bankId: String = "BANK",
  val method: String = "pdfplumber",
  @SerialName("page_count") val pageCount: Int = 1,
  @SerialName("transaction_count") val transactionCount: Int = 0,
  @SerialName("total_credits") val totalCredits: Double = 0.0,
  @SerialName("total_debits") val totalDebits: Double = 0.0,
  @SerialName("opening_balance") val openingBalance: Double? = null,
  @SerialName("closing_balance") val closingBalance: Double? = null,
  @SerialName("math_valid") val mathValid: Boolean = true,
  val warnings: List<String> = emptyList(),
  val transactions: List<ExtractPdfRowDto> = emptyList(),
)
