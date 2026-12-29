package com.aioa.finance.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class ApiException(val statusCode: Int, override val message: String) : Exception(message)

class AioaApi(private val storage: AuthStorage) {

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
  }

  private val client = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(60, TimeUnit.SECONDS)
    .writeTimeout(60, TimeUnit.SECONDS)
    .build()

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  private suspend inline fun <reified T> request(
    path: String,
    method: String = "GET",
    bodyJson: String? = null,
    requiresAuth: Boolean = true,
    retryOn401: Boolean = true,
  ): T = requestRaw(
    path = path,
    method = method,
    bodyJson = bodyJson,
    requiresAuth = requiresAuth,
    retryOn401 = retryOn401,
  ) { raw ->
    if (T::class == Unit::class) {
      @Suppress("UNCHECKED_CAST")
      Unit as T
    } else {
      json.decodeFromString<T>(raw)
    }
  }

  private suspend fun <T> requestRaw(
    path: String,
    method: String = "GET",
    bodyJson: String? = null,
    requiresAuth: Boolean = true,
    retryOn401: Boolean = true,
    decode: (String) -> T,
  ): T = withContext(Dispatchers.IO) {
    val url = "${storage.getBaseUrl()}$path"
    val builder = Request.Builder().url(url)

    if (requiresAuth) {
      val tokens = storage.getTokens()
      if (tokens != null) {
        builder.header("Authorization", "Bearer ${tokens.accessToken}")
      }
    }

    val reqBody = bodyJson?.toRequestBody(jsonMediaType)
    when (method) {
      "GET" -> builder.get()
      "POST" -> builder.post(reqBody ?: "".toRequestBody(jsonMediaType))
      "PUT" -> builder.put(reqBody ?: "".toRequestBody(jsonMediaType))
      "DELETE" -> if (reqBody != null) builder.delete(reqBody) else builder.delete()
      else -> builder.method(method, reqBody)
    }

    client.newCall(builder.build()).execute().use { resp ->
      val raw = resp.body?.string().orEmpty()

      if (resp.code == 401 && requiresAuth && retryOn401) {
        val refreshed = refreshAccessTokenInternal()
        if (refreshed) {
          return@withContext requestRaw(
            path = path,
            method = method,
            bodyJson = bodyJson,
            requiresAuth = true,
            retryOn401 = false,
            decode = decode,
          )
        }
        storage.clearTokens()
      }

      if (!resp.isSuccessful) {
        val detail = try {
          json.decodeFromString<JsonObject>(raw)["detail"]?.jsonPrimitive?.contentOrNull
        } catch (_: Exception) {
          null
        }
        throw ApiException(resp.code, detail ?: resp.message.ifBlank { "HTTP ${resp.code}" })
      }

      decode(raw)
    }
  }

  private fun refreshAccessTokenInternal(): Boolean {
    val tokens = storage.getTokens() ?: return false
    return try {
      val payload = buildJsonObject { put("refresh_token", tokens.refreshToken) }
      val req = Request.Builder()
        .url("${storage.getBaseUrl()}/api/v1/auth/refresh")
        .post(json.encodeToString(payload).toRequestBody(jsonMediaType))
        .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return false
        val raw = resp.body?.string().orEmpty()
        val parsed = json.decodeFromString<RefreshResponseDto>(raw)
        storage.saveAccessToken(parsed.accessToken)
        true
      }
    } catch (_: Exception) {
      false
    }
  }

  // --- Auth & Startup ---

  suspend fun getStartupStatus(): StartupStatusDto =
    request("/api/v1/startup/status", requiresAuth = false)

  suspend fun setupLocalVault(masterPassword: String): SetupLocalVaultResponseDto {
    val body = buildJsonObject { put("master_password", masterPassword) }
    return request("/api/v1/startup/setup-local", method = "POST", bodyJson = json.encodeToString(body), requiresAuth = false)
  }

  suspend fun setupSelfHosted(): StartupStatusDto =
    request("/api/v1/startup/setup-self-hosted", method = "POST", bodyJson = "{}", requiresAuth = false)

  suspend fun unlockVault(masterPassword: String? = null, recoveryKey: String? = null): StartupStatusDto {
    val body = buildJsonObject {
      if (!masterPassword.isNullOrBlank()) put("master_password", masterPassword)
      if (!recoveryKey.isNullOrBlank()) put("recovery_key", recoveryKey)
    }
    return request("/api/v1/startup/unlock", method = "POST", bodyJson = json.encodeToString(body), requiresAuth = false)
  }

  suspend fun lockVault(masterPassword: String): StartupStatusDto {
    val body = buildJsonObject { put("master_password", masterPassword) }
    return request("/api/v1/startup/lock", method = "POST", bodyJson = json.encodeToString(body), requiresAuth = false)
  }

  suspend fun getGDriveAuthUrl(): GDriveAuthUrlDto =
    request("/api/v1/startup/gdrive/auth-url?platform=android", requiresAuth = false)

  suspend fun setupGDrive(masterPassword: String): SetupLocalVaultResponseDto {
    val body = buildJsonObject { put("master_password", masterPassword) }
    return request("/api/v1/startup/setup-gdrive", method = "POST", bodyJson = json.encodeToString(body), requiresAuth = false)
  }

  suspend fun syncGDrive(
    masterPassword: String,
    direction: String = "push",
    force: Boolean = false,
  ): GDriveSyncResponseDto {
    val body = buildJsonObject {
      put("master_password", masterPassword)
      put("direction", direction)
      put("force", force)
    }
    return request("/api/v1/startup/gdrive/sync", method = "POST", bodyJson = json.encodeToString(body), requiresAuth = false)
  }

  suspend fun login(email: String, password: String): TokenResponseDto {
    val body = buildJsonObject {
      put("email", email)
      put("password", password)
    }
    return request("/api/v1/auth/login", method = "POST", bodyJson = json.encodeToString(body), requiresAuth = false)
  }

  suspend fun getMe(): UserDto = request("/api/v1/auth/me")

  // --- Dashboard ---

  suspend fun getDashboardSummary(): DashboardSummaryDto = request("/api/v1/dashboard/summary")

  // --- Accounts & Categories ---

  suspend fun getAccounts(includeInactive: Boolean = false): List<AccountDto> =
    request("/api/v1/accounts/?include_inactive=$includeInactive")

  suspend fun createAccount(
    name: String,
    type: String,
    currency: String = "INR",
    openingBalance: Double = 0.0,
    offbudget: Boolean = false,
  ): AccountDto {
    val body = buildJsonObject {
      put("name", name)
      put("type", type)
      put("currency", currency)
      put("opening_balance", openingBalance)
      put("offbudget", offbudget)
    }
    return request("/api/v1/accounts/", method = "POST", bodyJson = json.encodeToString(body))
  }

  suspend fun reconcileAccount(accountId: Int, targetBalance: Double) {
    val body = buildJsonObject { put("target_balance", targetBalance) }
    request<Unit>("/api/v1/accounts/$accountId/reconcile", method = "POST", bodyJson = json.encodeToString(body))
  }

  suspend fun getCategories(): List<CategoryDto> = request("/api/v1/categories/")

  // --- Transactions ---

  suspend fun getTransactions(
    page: Int = 1,
    limit: Int = 40,
    type: String? = null,
    search: String? = null,
  ): PaginatedTransactionsDto {
    val params = buildList {
      add("page=$page")
      add("limit=$limit")
      if (!type.isNullOrBlank()) add("type=$type")
      if (!search.isNullOrBlank()) add("search=${java.net.URLEncoder.encode(search, "UTF-8")}")
    }.joinToString("&")
    return request("/api/v1/transactions/?$params")
  }

  suspend fun createTransaction(
    type: String,
    amount: Double,
    accountId: Int,
    categoryId: Int? = null,
    transferAccountId: Int? = null,
    date: String,
    note: String? = null,
    cleared: Boolean = true,
  ): TransactionDto {
    val body = buildJsonObject {
      put("type", type)
      put("amount", amount)
      put("account_id", accountId)
      if (categoryId != null) put("category_id", categoryId)
      if (transferAccountId != null) put("transfer_account_id", transferAccountId)
      put("date", date)
      if (!note.isNullOrBlank()) put("note", note)
      put("cleared", cleared)
    }
    return request("/api/v1/transactions/", method = "POST", bodyJson = json.encodeToString(body))
  }

  suspend fun toggleTransactionCleared(transactionId: Int, cleared: Boolean): TransactionDto {
    val body = buildJsonObject { put("cleared", cleared) }
    return request("/api/v1/transactions/$transactionId", method = "PUT", bodyJson = json.encodeToString(body))
  }

  suspend fun deleteTransaction(transactionId: Int) {
    request<Unit>("/api/v1/transactions/$transactionId", method = "DELETE")
  }

  // --- Actual Budget Envelope Budgeting ---

  suspend fun getBudgetMonthSummary(month: String): BudgetMonthSummaryDto =
    request("/api/v1/budgets/summary?month=$month")

  suspend fun getBudgetProgress(month: String): List<BudgetProgressDto> =
    request("/api/v1/budgets/?month=$month&include_progress=true")

  suspend fun setBudgetAmount(categoryId: Int, month: String, amount: Double, budgetId: Int? = null) {
    if (budgetId != null) {
      val body = buildJsonObject { put("amount", amount) }
      request<Unit>("/api/v1/budgets/$budgetId", method = "PUT", bodyJson = json.encodeToString(body))
    } else {
      val body = buildJsonObject {
        put("category_id", categoryId)
        put("month", month)
        put("amount", amount)
      }
      request<Unit>("/api/v1/budgets/", method = "POST", bodyJson = json.encodeToString(body))
    }
  }

  suspend fun copyPreviousMonthBudgets(month: String) {
    request<Unit>("/api/v1/budgets/copy-previous-month?month=$month", method = "POST", bodyJson = "{}")
  }

  suspend fun setAverageBudgets(month: String, months: Int = 3) {
    val body = buildJsonObject {
      put("month", month)
      put("months", months)
    }
    request<Unit>("/api/v1/budgets/set-average", method = "POST", bodyJson = json.encodeToString(body))
  }

  suspend fun setCategoryCarryover(month: String, categoryId: Int, carryover: Boolean) {
    val body = buildJsonObject {
      put("month", month)
      put("category_id", categoryId)
      put("carryover", carryover)
    }
    request<Unit>("/api/v1/budgets/carryover", method = "POST", bodyJson = json.encodeToString(body))
  }

  suspend fun holdForNextMonth(month: String, amount: Double) {
    val body = buildJsonObject {
      put("month", month)
      put("amount", amount)
    }
    request<Unit>("/api/v1/budgets/hold-for-next-month", method = "POST", bodyJson = json.encodeToString(body))
  }

  // --- Goals & Udhar Khata ---

  suspend fun getGoals(): List<GoalDto> = request("/api/v1/goals/")

  suspend fun getContacts(): List<ContactDto> = request("/api/v1/contacts/")

  suspend fun getCashflowSeries(fromDate: String, toDate: String, bucket: String = "month"): CashflowSeriesDto =
    request("/api/v1/reports/cashflow-series?from_date=$fromDate&to_date=$toDate&bucket=$bucket")

  suspend fun confirmOrCommitImport(
    bankId: String,
    fileName: String,
    fileHash: String,
    accountId: Int? = null,
    openingBalance: Double? = null,
    closingBalance: Double? = null,
    totalCredits: Double,
    totalDebits: Double,
    rows: List<ParsedStatementRowDto>,
    skipDuplicates: Boolean = true,
    commit: Boolean = false,
  ): ImportConfirmResponseDto {
    val body = buildJsonObject {
      put("bank_id", bankId)
      put("file_name", fileName)
      put("file_hash", fileHash)
      if (accountId != null) put("account_id", accountId)
      if (openingBalance != null) put("opening_balance", openingBalance)
      if (closingBalance != null) put("closing_balance", closingBalance)
      put("total_credits", totalCredits)
      put("total_debits", totalDebits)
      put(
        "transaction_hashes",
        buildJsonArray { rows.forEach { add(it.txHash) } },
      )
      put(
        "rows",
        buildJsonArray {
          rows.forEach { r ->
            add(
              buildJsonObject {
                put("tx_hash", r.txHash)
                put("date", r.date)
                put("type", r.type)
                put("amount", r.amount)
                if (!r.note.isNullOrBlank()) put("note", r.note)
              },
            )
          }
        },
      )
      put("skip_duplicates", skipDuplicates)
      put("commit", commit)
    }
    return request("/api/v1/transactions/import-confirm", method = "POST", bodyJson = json.encodeToString(body))
  }

  suspend fun extractPdfOnBackend(
    fileName: String,
    pdfBytes: ByteArray,
    password: String? = null,
  ): ExtractPdfResponseDto = withContext(Dispatchers.IO) {
    val pdfMedia = "application/pdf".toMediaType()
    val multipart = MultipartBody.Builder()
      .setType(MultipartBody.FORM)
      .addFormDataPart("file", fileName, pdfBytes.toRequestBody(pdfMedia))
      .apply {
        if (!password.isNullOrEmpty()) {
          addFormDataPart("password", password)
        }
      }
      .build()

    suspend fun exec(retryOn401: Boolean): ExtractPdfResponseDto {
      val builder = Request.Builder()
        .url("${storage.getBaseUrl()}/api/v1/transactions/extract-pdf")
        .post(multipart)
      storage.getTokens()?.let { t ->
        builder.header("Authorization", "Bearer ${t.accessToken}")
      }
      client.newCall(builder.build()).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (resp.code == 401 && retryOn401) {
          val detail = runCatching { json.decodeFromString<JsonObject>(raw)["detail"]?.jsonPrimitive?.contentOrNull }.getOrNull()
          if (detail?.contains("password", ignoreCase = true) == true) {
            throw ApiException(401, detail)
          }
          if (refreshAccessTokenInternal()) {
            return exec(false)
          }
        }
        if (!resp.isSuccessful) {
          val detail = runCatching { json.decodeFromString<JsonObject>(raw)["detail"]?.jsonPrimitive?.contentOrNull }.getOrNull()
          throw ApiException(resp.code, detail ?: "HTTP ${resp.code}")
        }
        return json.decodeFromString<ExtractPdfResponseDto>(raw)
      }
    }
    exec(true)
  }
}
