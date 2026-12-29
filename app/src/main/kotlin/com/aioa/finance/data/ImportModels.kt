package com.aioa.finance.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class ImportJobState {
  IDLE,
  FILE_SELECTED,
  VALIDATING_FILE,
  NEEDS_PASSWORD,
  WAITING_USER_INPUT,
  DECRYPTING,
  EXTRACTING_TEXT,
  DETECTING_BANK,
  PARSING,
  VALIDATING_MATH,
  BACKEND_CONFIRMATION,
  NEEDS_USER_REVIEW,
  SAVING_TO_DB,
  COMPLETED,
  FAILED,
}

@Serializable
data class ParsedStatementRowDto(
  @SerialName("tx_hash") val txHash: String,
  val date: String,
  val type: String, // "income" | "expense"
  val amount: Double,
  val note: String? = null,
  val balance: Double? = null,
  @SerialName("icon_name") val iconName: String = "brand_rupee",
)

@Serializable
data class ImportSessionRecord(
  val sessionId: String,
  val timestamp: String,
  val bankId: String,
  val iconName: String,
  val fileName: String,
  val fileHash: String,
  val transactionCount: Int,
  val totalCredits: Double,
  val totalDebits: Double,
  val openingBalance: Double? = null,
  val closingBalance: Double? = null,
  val status: String, // COMPLETED | PARTIAL | FAILED
  val backendConfirmed: Boolean,
)

@Serializable
data class ImportConfirmResponseDto(
  val status: String,
  val duplicates: List<String> = emptyList(),
  @SerialName("overlapping_sessions") val overlappingSessions: List<Int> = emptyList(),
  val warnings: List<String> = emptyList(),
  @SerialName("imported_count") val importedCount: Int = 0,
  @SerialName("batch_id") val batchId: Int? = null,
)

data class ImportJob(
  val fileName: String,
  val fileHash: String,
  val state: ImportJobState = ImportJobState.FILE_SELECTED,
  val bankId: String = "BANK",
  val bankIconName: String = "bank_generic",
  val openingBalance: Double? = null,
  val closingBalance: Double? = null,
  val totalCredits: Double = 0.0,
  val totalDebits: Double = 0.0,
  val mathValid: Boolean = true,
  val rows: List<ParsedStatementRowDto> = emptyList(),
  val duplicateHashes: Set<String> = emptySet(),
  val warnings: List<String> = emptyList(),
  val backendConfirmed: Boolean = false,
  val errorMessage: String? = null,
  val passwordAttempts: Int = 0,
)
