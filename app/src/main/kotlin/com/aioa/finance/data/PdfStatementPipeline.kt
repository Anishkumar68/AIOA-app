package com.aioa.finance.data

import com.aioa.finance.ui.icons.BankIconMapper
import com.aioa.finance.ui.icons.BrandIconMapper
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

sealed class PdfOpenResult {
  data class Success(val text: String, val pageCount: Int) : PdfOpenResult()
  data object NeedsPassword : PdfOpenResult()
  data object WrongPassword : PdfOpenResult()
  data class Error(val message: String) : PdfOpenResult()
}

data class ParsedStatementResult(
  val bankId: String,
  val bankIconName: String,
  val openingBalance: Double?,
  val closingBalance: Double?,
  val totalCredits: Double,
  val totalDebits: Double,
  val mathValid: Boolean,
  val rows: List<ParsedStatementRowDto>,
  val warnings: List<String>,
)

object PdfStatementPipeline {

  fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun sha256String(input: String): String = sha256Hex(input.toByteArray(Charsets.UTF_8))

  /**
   * Ephemeral in-memory PDF open + text extraction. Never writes unencrypted PDFs to disk.
   */
  suspend fun extractTextInMemory(pdfBytes: ByteArray, password: String? = null): PdfOpenResult =
    withContext(Dispatchers.IO) {
      var doc: PDDocument? = null
      try {
        doc = if (password.isNullOrEmpty()) {
          PDDocument.load(ByteArrayInputStream(pdfBytes))
        } else {
          PDDocument.load(ByteArrayInputStream(pdfBytes), password)
        }
        val stripper = PDFTextStripper().apply {
          sortByPosition = true
        }
        val text = stripper.getText(doc).orEmpty()
        if (text.isBlank()) {
          PdfOpenResult.Error("Scanned image PDF detected (empty text layer). Export a text-based e-statement PDF.")
        } else {
          PdfOpenResult.Success(text = text, pageCount = doc.numberOfPages)
        }
      } catch (_: InvalidPasswordException) {
        if (password.isNullOrEmpty()) PdfOpenResult.NeedsPassword else PdfOpenResult.WrongPassword
      } catch (e: Exception) {
        PdfOpenResult.Error(e.message ?: "Corrupted or unreadable PDF file")
      } finally {
        runCatching { doc?.close() }
      }
    }

  /**
   * Scans the first ~3500 chars (first 1-2 pages) for Indian bank identifiers.
   */
  fun detectBank(text: String, fileName: String): Pair<String, String> {
    val sample = "${fileName.lowercase()} ${text.take(3500).lowercase()}"
    val bankId = when {
      sample.contains("state bank of india") || sample.contains("sbi") -> "SBI"
      sample.contains("hdfc bank") || sample.contains("hdfc") -> "HDFC"
      sample.contains("icici bank") || sample.contains("icici") -> "ICICI"
      sample.contains("kotak mahindra") || sample.contains("kotak") -> "KOTAK"
      sample.contains("axis bank") || sample.contains("axis") -> "AXIS"
      sample.contains("punjab national") || sample.contains("pnb") -> "PNB"
      sample.contains("bank of baroda") || sample.contains("bob") -> "BOB"
      sample.contains("idfc first") || sample.contains("idfc") -> "IDFC"
      sample.contains("yes bank") -> "YES"
      sample.contains("paytm payments") || sample.contains("paytm") -> "PAYTM"
      else -> "BANK"
    }
    val iconName = BankIconMapper.resolveIconName(bankId)
    return bankId to iconName
  }

  /**
   * Parses Indian bank statement rows & validates Opening + Credits - Debits = Closing.
   * Supports:
   * - Standard multi-column bank tables (Date, Description, Debit/Credit, Balance)
   * - Designed template sheets with single signed/unsigned amount column
   *   (`+` sign = credit/income; no sign or `-` = debit/expense)
   * - Multi-line rows where date starts on one line and amount appears on the next line.
   */
  fun parseStatement(text: String, fileName: String): ParsedStatementResult {
    val (bankId, bankIconName) = detectBank(text, fileName)
    val rawLines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

    val datePrefixRegex = Regex(
      "^(\\d{4}-\\d{2}-\\d{2}|\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}|\\d{1,2}[\\s-][A-Za-z]{3},?\\s*\\d{2,4}|[A-Za-z]{3}\\s+\\d{1,2},?\\s+\\d{2,4})(?:\\s+(.+))?$"
    )
    val amountTokenRegex = Regex(
      "([+-])?\\s*(?:₹|Rs\\.?|INR)?\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)\\s*(CR|DR|Cr|Dr)?"
    )

    val openingBal = extractLabeledBalance(rawLines, listOf("opening balance", "open bal", "balance b/f", "previous balance"))
    val closingBal = extractLabeledBalance(rawLines, listOf("closing balance", "close bal", "balance c/f", "ending balance"))

    // Merge multi-line transactions: if a line starts with a date but has no amount, join next 1-2 lines.
    val logicalLines = mutableListOf<String>()
    var idx = 0
    while (idx < rawLines.size) {
      val line = rawLines[idx]
      if (datePrefixRegex.containsMatchIn(line) && !hasMonetaryAmount(line) && idx + 1 < rawLines.size) {
        val next1 = rawLines[idx + 1]
        if (!datePrefixRegex.containsMatchIn(next1)) {
          var merged = "$line $next1"
          idx += 2
          if (!hasMonetaryAmount(merged) && idx < rawLines.size && !datePrefixRegex.containsMatchIn(rawLines[idx])) {
            merged = "$merged ${rawLines[idx]}"
            idx += 1
          }
          logicalLines.add(merged)
          continue
        }
      }
      logicalLines.add(line)
      idx += 1
    }

    val rows = mutableListOf<ParsedStatementRowDto>()
    var runningPrevBal: Double? = openingBal
    var totalCredits = 0.0
    var totalDebits = 0.0

    for (line in logicalLines) {
      val lowerLine = line.lowercase()
      if (
        lowerLine.contains("opening balance") ||
        lowerLine.contains("closing balance") ||
        lowerLine.startsWith("date ") ||
        lowerLine.startsWith("page ")
      ) {
        continue
      }

      val match = datePrefixRegex.find(line) ?: continue
      val rawDate = match.groupValues[1]
      val rest = match.groupValues[2].trim()
      if (rest.isEmpty()) continue
      val isoDate = normalizeDate(rawDate) ?: continue

      // Filter out false-positive integers like reference numbers/years; prefer decimals, currency-prefixed, or +/- signed numbers
      val allMatches = amountTokenRegex.findAll(rest).filter { m ->
        val rawNum = m.groupValues[2]
        val hasDecimal = rawNum.contains('.')
        val hasSign = m.groupValues[1].isNotEmpty()
        val hasTag = m.groupValues[3].isNotEmpty()
        val hasCurrency = m.value.contains("₹") || m.value.contains("Rs", ignoreCase = true) || m.value.contains("INR", ignoreCase = true)
        hasDecimal || hasSign || hasTag || hasCurrency
      }.toList()

      if (allMatches.isEmpty()) continue

      // If 2+ amounts on row: usually [TxAmount, RunningBalance]; if 1 amount: [TxAmount]
      val txMatch = if (allMatches.size >= 2) allMatches[allMatches.size - 2] else allMatches.last()
      val balMatch = if (allMatches.size >= 2) allMatches.last() else null

      val amount = txMatch.groupValues[2].replace(",", "").toDoubleOrNull() ?: continue
      if (amount <= 0.0) continue

      val sign = txMatch.groupValues[1] // "+", "-", or ""
      val tag = txMatch.groupValues[3].uppercase()
      val balVal = balMatch?.groupValues?.get(2)?.replace(",", "")?.toDoubleOrNull()

      val descEnd = txMatch.range.first.coerceAtLeast(0)
      val desc = rest.substring(0, descEnd)
        .replace(Regex("^\\d{1,2}:\\d{2}(?::\\d{2})?(?:\\s*[APap][Mm])?\\s*"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .ifBlank { "Bank Transaction" }

      // Single-column template rule: '+' sign = credit; no sign or '-' = debit (unless running balance or CR tag proves credit)
      val isCredit = when {
        sign == "+" || tag == "CR" -> true
        sign == "-" || tag == "DR" -> false
        balVal != null && runningPrevBal != null && abs((runningPrevBal + amount) - balVal) < 0.05 -> true
        balVal != null && runningPrevBal != null && abs((runningPrevBal - amount) - balVal) < 0.05 -> false
        lowerLine.contains("received from") || lowerLine.contains("credited") || lowerLine.contains("refund") ||
          lowerLine.contains("salary") || lowerLine.contains("cashback") || lowerLine.contains("interest") -> true
        else -> false
      }

      if (balVal != null) {
        runningPrevBal = balVal
      }

      val type = if (isCredit) "income" else "expense"
      if (isCredit) totalCredits += amount else totalDebits += amount

      val txHash = sha256String("$isoDate|${"%.2f".format(Locale.US, amount)}|$type|${desc.lowercase()}")
      val brandIcon = BrandIconMapper.resolveIconName(desc)

      rows.add(
        ParsedStatementRowDto(
          txHash = txHash,
          date = isoDate,
          type = type,
          amount = amount,
          note = desc.take(160),
          balance = balVal,
          iconName = brandIcon,
        )
      )
    }

    val warnings = mutableListOf<String>()
    var mathValid = true
    if (openingBal != null && closingBal != null) {
      val expected = openingBal + totalCredits - totalDebits
      if (abs(expected - closingBal) > 0.05) {
        mathValid = false
        warnings.add("Math check: Opening ($openingBal) + Credits ($totalCredits) - Debits ($totalDebits) = ${"%.2f".format(Locale.US, expected)}, expected $closingBal")
      }
    }
    if (rows.isEmpty()) {
      warnings.add("No standard transaction rows detected in this PDF.")
    }

    return ParsedStatementResult(
      bankId = bankId,
      bankIconName = bankIconName,
      openingBalance = openingBal,
      closingBalance = closingBal,
      totalCredits = totalCredits,
      totalDebits = totalDebits,
      mathValid = mathValid,
      rows = rows,
      warnings = warnings,
    )
  }

  private fun hasMonetaryAmount(line: String): Boolean {
    val r = Regex("(?:[+-]\\s*|₹\\s*|Rs\\.?\\s*|INR\\s*)[0-9][0-9,]*(?:\\.\\d{1,2})?|[0-9,]+\\.\\d{2}")
    return r.containsMatchIn(line)
  }

  private fun extractLabeledBalance(lines: List<String>, labels: List<String>): Double? {
    val numRegex = Regex("([0-9,]+\\.\\d{2})")
    for (line in lines) {
      val lower = line.lowercase()
      if (labels.any { lower.contains(it) }) {
        val m = numRegex.findAll(line).lastOrNull()
        val valNum = m?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
        if (valNum != null) return valNum
      }
    }
    return null
  }

  private fun normalizeDate(raw: String): String? {
    val cleaned = raw.trim().replace(",", "").replace(Regex("\\s+"), " ")
    val patterns = listOf(
      "yyyy-MM-dd",
      "dd/MM/yyyy",
      "d/M/yyyy",
      "dd-MM-yyyy",
      "d-M-yyyy",
      "dd/MM/yy",
      "dd-MM-yy",
      "dd MMM yyyy",
      "d MMM yyyy",
      "dd-MMM-yyyy",
      "d-MMM-yyyy",
      "dd MMM yy",
      "dd-MMM-yy",
      "MMM dd yyyy",
      "MMM d yyyy",
    )
    for (p in patterns) {
      try {
        val fmt = DateTimeFormatter.ofPattern(p, Locale.ENGLISH)
        return LocalDate.parse(cleaned, fmt).toString()
      } catch (_: Exception) {
      }
    }
    return null
  }
}
