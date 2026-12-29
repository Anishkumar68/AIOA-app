package com.aioa.finance.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aioa.finance.data.AccountDto
import com.aioa.finance.data.AioaApi
import com.aioa.finance.data.ApiException
import com.aioa.finance.data.AuthStorage
import com.aioa.finance.data.BudgetMonthSummaryDto
import com.aioa.finance.data.BudgetProgressDto
import com.aioa.finance.data.CashflowPointDto
import com.aioa.finance.data.CategoryDto
import com.aioa.finance.data.ContactDto
import com.aioa.finance.data.DashboardSummaryDto
import com.aioa.finance.data.GDriveAuthUrlDto
import com.aioa.finance.data.GoalDto
import com.aioa.finance.data.ImportJob
import com.aioa.finance.data.ImportJobState
import com.aioa.finance.data.ImportSessionRecord
import com.aioa.finance.data.ImportStorage
import com.aioa.finance.data.ParsedStatementResult
import com.aioa.finance.data.ParsedStatementRowDto
import com.aioa.finance.data.PdfOpenResult
import com.aioa.finance.data.PdfStatementPipeline
import com.aioa.finance.data.StartupStatusDto
import com.aioa.finance.data.TransactionDto
import com.aioa.finance.data.UserDto
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import java.time.Instant
import java.time.YearMonth
import java.util.UUID

data class AioaUiState(
  val checkingAuth: Boolean = true,
  val isAuthenticated: Boolean = false,
  val user: UserDto? = null,
  val startupStatus: StartupStatusDto? = null,
  val gdriveModal: GDriveAuthUrlDto? = null,
  val gdriveConnected: Boolean = false,
  val createdRecoveryKey: String? = null,
  val baseUrl: String = AuthStorage.DEFAULT_BASE_URL,
  val isDarkTheme: Boolean = false,
  val busy: Boolean = false,
  val error: String? = null,
  val infoMessage: String? = null,

  // Core data
  val dashboard: DashboardSummaryDto? = null,
  val accounts: List<AccountDto> = emptyList(),
  val categories: List<CategoryDto> = emptyList(),
  val transactions: List<TransactionDto> = emptyList(),
  val txSearch: String = "",
  val txTypeFilter: String? = null,

  // Actual Budget Envelope state
  val budgetMonth: YearMonth = YearMonth.now(),
  val budgetSummary: BudgetMonthSummaryDto? = null,
  val budgets: List<BudgetProgressDto> = emptyList(),

  // Goals & Udhar & Chart
  val goals: List<GoalDto> = emptyList(),
  val contacts: List<ContactDto> = emptyList(),
  val cashflowSeries: List<CashflowPointDto> = emptyList(),

  // PDF Statement Import Queue (Single-user sequential)
  val importJob: ImportJob? = null,
  val importHistory: List<ImportSessionRecord> = emptyList(),
  val cachedPasswordBanks: List<String> = emptyList(),
)

class AioaViewModel(application: Application) : AndroidViewModel(application) {
  private val storage = AuthStorage(application)
  private val importStorage = ImportStorage(application)
  private val api = AioaApi(storage)
  private var pendingPdfBytes: ByteArray? = null

  private val _ui = MutableStateFlow(
    AioaUiState(
      baseUrl = storage.getBaseUrl(),
      isDarkTheme = storage.isDarkTheme(),
      importHistory = importStorage.getHistory(),
      cachedPasswordBanks = importStorage.listCachedBankIds(),
    )
  )
  val ui: StateFlow<AioaUiState> = _ui.asStateFlow()

  init {
    PDFBoxResourceLoader.init(application)
    bootstrap()
  }

  fun bootstrap() {
    viewModelScope.launch {
      _ui.update { it.copy(checkingAuth = true, error = null) }
      val tokens = storage.getTokens()
      if (tokens != null) {
        try {
          val me = api.getMe()
          _ui.update { it.copy(isAuthenticated = true, user = me, checkingAuth = false) }
          loadAllWorkspaceData()
          return@launch
        } catch (e: ApiException) {
          if (e.statusCode == 401) {
            storage.clearTokens()
          } else {
            _ui.update {
              it.copy(
                isAuthenticated = true,
                checkingAuth = false,
                error = "Backend error (${e.statusCode}): ${e.message}",
              )
            }
            return@launch
          }
        } catch (e: Exception) {
          // Keep saved tokens on transient network/USB errors so user isn't forced back to Startup
          _ui.update {
            it.copy(
              isAuthenticated = true,
              checkingAuth = false,
              error = "Cannot reach backend at ${storage.getBaseUrl()}: ${e.message}",
            )
          }
          return@launch
        }
      }

      try {
        val status = api.getStartupStatus()
        _ui.update { it.copy(startupStatus = status, isAuthenticated = false, checkingAuth = false) }
      } catch (e: Exception) {
        _ui.update {
          it.copy(
            isAuthenticated = false,
            checkingAuth = false,
            error = "Cannot reach backend at ${storage.getBaseUrl()}: ${e.message}",
          )
        }
      }
    }
  }

  fun toggleTheme(dark: Boolean) {
    storage.setDarkTheme(dark)
    _ui.update { it.copy(isDarkTheme = dark) }
  }

  fun updateBaseUrl(url: String) {
    storage.saveBaseUrl(url)
    _ui.update { it.copy(baseUrl = storage.getBaseUrl(), error = null) }
    bootstrap()
  }

  fun clearMessages() {
    _ui.update { it.copy(error = null, infoMessage = null) }
  }

  fun openGDriveModal() {
    viewModelScope.launch {
      _ui.update { it.copy(busy = true, error = null) }
      try {
        val info = api.getGDriveAuthUrl()
        _ui.update { it.copy(busy = false, gdriveModal = info) }
      } catch (e: Exception) {
        _ui.update { it.copy(busy = false, error = e.message ?: "Failed to load Google Drive setup") }
      }
    }
  }

  fun dismissGDriveModal() {
    _ui.update { it.copy(gdriveModal = null) }
  }

  fun onGDriveDeepLinkConnected() {
    _ui.update {
      it.copy(
        gdriveConnected = true,
        infoMessage = "Google Drive connected! Enter your Master Password to encrypt and sync.",
      )
    }
    if (_ui.value.gdriveModal == null && !_ui.value.isAuthenticated) {
      openGDriveModal()
    }
  }

  fun setupGDrive(masterPassword: String) {
    viewModelScope.launch {
      _ui.update { it.copy(busy = true, error = null) }
      try {
        val res = api.setupGDrive(masterPassword)
        if (!res.accessToken.isNullOrBlank() && !res.refreshToken.isNullOrBlank()) {
          storage.saveTokens(res.accessToken, res.refreshToken)
          val me = api.getMe()
          _ui.update {
            it.copy(
              busy = false,
              isAuthenticated = true,
              user = me,
              gdriveModal = null,
              gdriveConnected = true,
              createdRecoveryKey = res.recoveryKey,
            )
          }
          loadAllWorkspaceData()
        } else {
          _ui.update { it.copy(busy = false, gdriveModal = null, createdRecoveryKey = res.recoveryKey) }
        }
      } catch (e: Exception) {
        _ui.update { it.copy(busy = false, error = e.message ?: "Google Drive vault setup failed") }
      }
    }
  }

  fun syncGDrive(masterPassword: String, direction: String) {
    viewModelScope.launch {
      _ui.update { it.copy(busy = true, error = null, infoMessage = null) }
      try {
        val res = api.syncGDrive(masterPassword = masterPassword, direction = direction)
        _ui.update {
          it.copy(
            busy = false,
            infoMessage = "Synced (${res.direction}) · v${res.remoteVersion} · ${res.encryptedBytes} bytes",
          )
        }
        if (direction == "pull") {
          loadAllWorkspaceData()
        }
      } catch (e: Exception) {
        _ui.update { it.copy(busy = false, error = e.message ?: "Google Drive sync failed") }
      }
    }
  }

  fun setupLocalVault(masterPassword: String) {
    viewModelScope.launch {
      _ui.update { it.copy(busy = true, error = null) }
      try {
        val res = api.setupLocalVault(masterPassword)
        if (!res.accessToken.isNullOrBlank() && !res.refreshToken.isNullOrBlank()) {
          storage.saveTokens(res.accessToken, res.refreshToken)
          val me = api.getMe()
          _ui.update {
            it.copy(
              busy = false,
              isAuthenticated = true,
              user = me,
              createdRecoveryKey = res.recoveryKey,
            )
          }
          loadAllWorkspaceData()
        } else {
          _ui.update { it.copy(busy = false, createdRecoveryKey = res.recoveryKey) }
        }
      } catch (e: Exception) {
        _ui.update { it.copy(busy = false, error = e.message ?: "Local vault setup failed") }
      }
    }
  }

  fun setupSelfHosted() {
    viewModelScope.launch {
      _ui.update { it.copy(busy = true, error = null) }
      try {
        val res = api.setupSelfHosted()
        if (!res.accessToken.isNullOrBlank() && !res.refreshToken.isNullOrBlank()) {
          storage.saveTokens(res.accessToken, res.refreshToken)
          val me = api.getMe()
          _ui.update { it.copy(busy = false, isAuthenticated = true, user = me, startupStatus = res) }
          loadAllWorkspaceData()
        } else {
          _ui.update { it.copy(busy = false, startupStatus = res) }
        }
      } catch (e: Exception) {
        _ui.update { it.copy(busy = false, error = e.message ?: "Self-hosted setup failed") }
      }
    }
  }

  fun unlockVault(masterPassword: String?, recoveryKey: String?) {
    viewModelScope.launch {
      _ui.update { it.copy(busy = true, error = null) }
      try {
        val res = api.unlockVault(masterPassword = masterPassword, recoveryKey = recoveryKey)
        if (!res.accessToken.isNullOrBlank() && !res.refreshToken.isNullOrBlank()) {
          storage.saveTokens(res.accessToken, res.refreshToken)
          val me = api.getMe()
          _ui.update { it.copy(busy = false, isAuthenticated = true, user = me, startupStatus = res) }
          loadAllWorkspaceData()
        } else {
          _ui.update { it.copy(busy = false, error = "Backend did not return session tokens") }
        }
      } catch (e: Exception) {
        _ui.update { it.copy(busy = false, error = e.message ?: "Unlock failed") }
      }
    }
  }

  fun loginWithPassword(email: String, password: String) {
    viewModelScope.launch {
      _ui.update { it.copy(busy = true, error = null) }
      try {
        val res = api.login(email, password)
        storage.saveTokens(res.accessToken, res.refreshToken)
        val me = api.getMe()
        _ui.update { it.copy(busy = false, isAuthenticated = true, user = me) }
        loadAllWorkspaceData()
      } catch (e: Exception) {
        _ui.update { it.copy(busy = false, error = e.message ?: "Login failed") }
      }
    }
  }

  fun dismissRecoveryKey() {
    _ui.update { it.copy(createdRecoveryKey = null) }
  }

  fun logout() {
    storage.clearTokens()
    _ui.update { it.copy(isAuthenticated = false, user = null, dashboard = null) }
    bootstrap()
  }

  fun lockVault(masterPassword: String) {
    viewModelScope.launch {
      _ui.update { it.copy(busy = true, error = null) }
      try {
        api.lockVault(masterPassword)
        storage.clearTokens()
        _ui.update { it.copy(busy = false, isAuthenticated = false, user = null, dashboard = null) }
        bootstrap()
      } catch (e: Exception) {
        _ui.update { it.copy(busy = false, error = e.message ?: "Lock failed") }
      }
    }
  }

  fun loadAllWorkspaceData() {
    viewModelScope.launch {
      val monthStr = _ui.value.budgetMonth.atDay(1).toString()
      supervisorScope {
        val dashDef = async { runCatching { api.getDashboardSummary() } }
        val accDef = async { runCatching { api.getAccounts() } }
        val catDef = async { runCatching { api.getCategories() } }
        val txDef = async { runCatching { api.getTransactions(type = _ui.value.txTypeFilter, search = _ui.value.txSearch) } }
        val budSumDef = async { runCatching { api.getBudgetMonthSummary(monthStr) } }
        val budDef = async { runCatching { api.getBudgetProgress(monthStr) } }
        val goalDef = async { runCatching { api.getGoals() }.getOrDefault(emptyList()) }
        val contactDef = async { runCatching { api.getContacts() }.getOrDefault(emptyList()) }
        val toDate = java.time.LocalDate.now()
        val fromDate = toDate.minusMonths(5).withDayOfMonth(1)
        val seriesDef = async {
          runCatching { api.getCashflowSeries(fromDate.toString(), toDate.toString(), "month").series }
            .getOrDefault(emptyList())
        }

        val dashRes = dashDef.await()
        val accRes = accDef.await()
        val catRes = catDef.await()
        val txRes = txDef.await()
        val budSumRes = budSumDef.await()
        val budRes = budDef.await()

        val firstErr = listOf(dashRes, accRes, catRes, txRes, budSumRes, budRes)
          .firstNotNullOfOrNull { it.exceptionOrNull()?.message }

        _ui.update {
          it.copy(
            dashboard = dashRes.getOrNull() ?: it.dashboard,
            accounts = accRes.getOrNull() ?: it.accounts,
            categories = catRes.getOrNull() ?: it.categories,
            transactions = txRes.getOrNull()?.items ?: it.transactions,
            budgetSummary = budSumRes.getOrNull() ?: it.budgetSummary,
            budgets = budRes.getOrNull() ?: it.budgets,
            goals = goalDef.await(),
            contacts = contactDef.await(),
            cashflowSeries = seriesDef.await(),
            error = firstErr,
          )
        }
      }
    }
  }

  fun filterTransactions(search: String, typeFilter: String?) {
    _ui.update { it.copy(txSearch = search, txTypeFilter = typeFilter) }
    viewModelScope.launch {
      try {
        val res = api.getTransactions(type = typeFilter, search = search)
        _ui.update { it.copy(transactions = res.items) }
      } catch (e: Exception) {
        _ui.update { it.copy(error = e.message) }
      }
    }
  }

  fun createTransaction(
    type: String,
    amount: Double,
    accountId: Int,
    categoryId: Int?,
    transferAccountId: Int?,
    date: String,
    note: String?,
  ) {
    viewModelScope.launch {
      _ui.update { it.copy(busy = true, error = null) }
      try {
        api.createTransaction(
          type = type,
          amount = amount,
          accountId = accountId,
          categoryId = categoryId,
          transferAccountId = transferAccountId,
          date = date,
          note = note,
        )
        _ui.update { it.copy(busy = false, infoMessage = "Transaction saved") }
        loadAllWorkspaceData()
      } catch (e: Exception) {
        _ui.update { it.copy(busy = false, error = e.message ?: "Failed to save transaction") }
      }
    }
  }

  fun toggleCleared(tx: TransactionDto) {
    viewModelScope.launch {
      try {
        api.toggleTransactionCleared(tx.id, !tx.cleared)
        loadAllWorkspaceData()
      } catch (e: Exception) {
        _ui.update { it.copy(error = e.message) }
      }
    }
  }

  fun deleteTransaction(id: Int) {
    viewModelScope.launch {
      try {
        api.deleteTransaction(id)
        loadAllWorkspaceData()
      } catch (e: Exception) {
        _ui.update { it.copy(error = e.message) }
      }
    }
  }

  fun changeBudgetMonth(deltaMonths: Long) {
    val next = _ui.value.budgetMonth.plusMonths(deltaMonths)
    _ui.update { it.copy(budgetMonth = next) }
    refreshBudgets()
  }

  fun refreshBudgets() {
    viewModelScope.launch {
      val monthStr = _ui.value.budgetMonth.atDay(1).toString()
      try {
        val sum = api.getBudgetMonthSummary(monthStr)
        val list = api.getBudgetProgress(monthStr)
        _ui.update { it.copy(budgetSummary = sum, budgets = list) }
      } catch (e: Exception) {
        _ui.update { it.copy(error = e.message) }
      }
    }
  }

  fun setBudgetAmount(item: BudgetProgressDto, amount: Double) {
    viewModelScope.launch {
      val monthStr = _ui.value.budgetMonth.atDay(1).toString()
      try {
        api.setBudgetAmount(item.categoryId, monthStr, amount, item.id)
        refreshBudgets()
      } catch (e: Exception) {
        _ui.update { it.copy(error = e.message) }
      }
    }
  }

  fun copyPreviousMonthBudgets() {
    viewModelScope.launch {
      val monthStr = _ui.value.budgetMonth.atDay(1).toString()
      try {
        api.copyPreviousMonthBudgets(monthStr)
        _ui.update { it.copy(infoMessage = "Copied previous month's budgets") }
        refreshBudgets()
      } catch (e: Exception) {
        _ui.update { it.copy(error = e.message) }
      }
    }
  }

  fun setAverageBudgets(months: Int = 3) {
    viewModelScope.launch {
      val monthStr = _ui.value.budgetMonth.atDay(1).toString()
      try {
        api.setAverageBudgets(monthStr, months)
        _ui.update { it.copy(infoMessage = "Applied $months-month spending average") }
        refreshBudgets()
      } catch (e: Exception) {
        _ui.update { it.copy(error = e.message) }
      }
    }
  }

  fun toggleCarryover(item: BudgetProgressDto) {
    viewModelScope.launch {
      val monthStr = _ui.value.budgetMonth.atDay(1).toString()
      try {
        api.setCategoryCarryover(monthStr, item.categoryId, !item.carryover)
        refreshBudgets()
      } catch (e: Exception) {
        _ui.update { it.copy(error = e.message) }
      }
    }
  }

  fun holdForNextMonth(amount: Double) {
    viewModelScope.launch {
      val monthStr = _ui.value.budgetMonth.atDay(1).toString()
      try {
        api.holdForNextMonth(monthStr, amount)
        refreshBudgets()
      } catch (e: Exception) {
        _ui.update { it.copy(error = e.message) }
      }
    }
  }

  fun createAccount(name: String, type: String, openingBalance: Double, offbudget: Boolean) {
    viewModelScope.launch {
      _ui.update { it.copy(busy = true, error = null) }
      try {
        api.createAccount(name = name, type = type, openingBalance = openingBalance, offbudget = offbudget)
        _ui.update { it.copy(busy = false, infoMessage = "Account created") }
        loadAllWorkspaceData()
      } catch (e: Exception) {
        _ui.update { it.copy(busy = false, error = e.message) }
      }
    }
  }

  fun reconcileAccount(accountId: Int, targetBalance: Double) {
    viewModelScope.launch {
      _ui.update { it.copy(busy = true, error = null) }
      try {
        api.reconcileAccount(accountId, targetBalance)
        _ui.update { it.copy(busy = false, infoMessage = "Account reconciled") }
        loadAllWorkspaceData()
      } catch (e: Exception) {
        _ui.update { it.copy(busy = false, error = e.message) }
      }
    }
  }

  // --- PDF Statement Import Queue (Single-user sequential state machine) ---

  fun startPdfImport(fileName: String, pdfBytes: ByteArray) {
    pendingPdfBytes = pdfBytes
    val fileHash = PdfStatementPipeline.sha256Hex(pdfBytes)
    val existingSession = importStorage.findByFileHash(fileHash)
    val initialWarnings = if (existingSession != null) {
      listOf("You already imported this exact PDF on ${existingSession.timestamp.take(10)}.")
    } else {
      emptyList()
    }
    val guessedBank = PdfStatementPipeline.detectBank("", fileName).first
    _ui.update {
      it.copy(
        importJob = ImportJob(
          fileName = fileName,
          fileHash = fileHash,
          state = ImportJobState.VALIDATING_FILE,
          bankId = guessedBank,
          warnings = initialWarnings,
        ),
      )
    }
    val cachedPass = if (guessedBank != "BANK") importStorage.getBankPassword(guessedBank) else null
    processPdfInMemory(password = cachedPass, fromCache = cachedPass != null, rememberPassword = false)
  }

  fun submitPdfPassword(password: String, rememberForBank: Boolean) {
    val job = _ui.value.importJob ?: return
    _ui.update { it.copy(importJob = job.copy(state = ImportJobState.DECRYPTING, errorMessage = null)) }
    processPdfInMemory(password = password, fromCache = false, rememberPassword = rememberForBank)
  }

  private fun processPdfInMemory(password: String?, fromCache: Boolean, rememberPassword: Boolean) {
    val bytes = pendingPdfBytes ?: return
    val currentJob = _ui.value.importJob ?: return

    viewModelScope.launch {
      when (val openRes = PdfStatementPipeline.extractTextInMemory(bytes, password)) {
        is PdfOpenResult.NeedsPassword -> {
          _ui.update {
            it.copy(importJob = currentJob.copy(state = ImportJobState.WAITING_USER_INPUT, errorMessage = null))
          }
        }
        is PdfOpenResult.WrongPassword -> {
          if (fromCache && currentJob.bankId != "BANK") {
            importStorage.clearBankPassword(currentJob.bankId)
            _ui.update { it.copy(cachedPasswordBanks = importStorage.listCachedBankIds()) }
          }
          val attempts = currentJob.passwordAttempts + 1
          if (attempts >= 3 && !fromCache) {
            pendingPdfBytes = null
            _ui.update {
              it.copy(
                importJob = currentJob.copy(
                  state = ImportJobState.FAILED,
                  passwordAttempts = attempts,
                  errorMessage = "Incorrect password 3 times. Please verify and retry.",
                ),
              )
            }
          } else {
            _ui.update {
              it.copy(
                importJob = currentJob.copy(
                  state = ImportJobState.WAITING_USER_INPUT,
                  passwordAttempts = if (fromCache) currentJob.passwordAttempts else attempts,
                  errorMessage = if (fromCache) null else "Incorrect PDF password. Try again.",
                ),
              )
            }
          }
        }
        is PdfOpenResult.Error -> {
          // If scanned PDF or local open error, try backend pdfplumber + Tesseract OCR pipeline
          try {
            _ui.update { it.copy(importJob = currentJob.copy(state = ImportJobState.PARSING)) }
            val remote = api.extractPdfOnBackend(currentJob.fileName, bytes, password)
            val parsed = ParsedStatementResult(
              bankId = remote.bankId,
              bankIconName = com.aioa.finance.ui.icons.BankIconMapper.resolveIconName(remote.bankId),
              openingBalance = remote.openingBalance,
              closingBalance = remote.closingBalance,
              totalCredits = remote.totalCredits,
              totalDebits = remote.totalDebits,
              mathValid = remote.mathValid,
              rows = remote.transactions.map { r ->
                ParsedStatementRowDto(
                  txHash = r.txHash,
                  date = r.date,
                  type = r.type,
                  amount = r.amount,
                  note = r.note,
                  balance = r.balance,
                  iconName = com.aioa.finance.ui.icons.BrandIconMapper.resolveIconName(r.note),
                )
              },
              warnings = remote.warnings + listOf("Extracted via backend (${remote.method})"),
            )
            finishParsedStatement(currentJob, parsed, password, rememberPassword)
          } catch (e: ApiException) {
            when (e.statusCode) {
              423 -> _ui.update { it.copy(importJob = currentJob.copy(state = ImportJobState.WAITING_USER_INPUT, errorMessage = null)) }
              401 -> _ui.update { it.copy(importJob = currentJob.copy(state = ImportJobState.WAITING_USER_INPUT, errorMessage = e.message)) }
              else -> {
                pendingPdfBytes = null
                _ui.update { it.copy(importJob = currentJob.copy(state = ImportJobState.FAILED, errorMessage = openRes.message)) }
              }
            }
          } catch (_: Exception) {
            pendingPdfBytes = null
            _ui.update { it.copy(importJob = currentJob.copy(state = ImportJobState.FAILED, errorMessage = openRes.message)) }
          }
        }
        is PdfOpenResult.Success -> {
          _ui.update { it.copy(importJob = currentJob.copy(state = ImportJobState.PARSING)) }
          var parsed = PdfStatementPipeline.parseStatement(openRes.text, currentJob.fileName)
          // Upgrade to backend pdfplumber table extraction if online (or if local found 0 rows)
          val remoteRes = runCatching { api.extractPdfOnBackend(currentJob.fileName, bytes, password) }.getOrNull()
          if (remoteRes != null && remoteRes.transactions.size >= parsed.rows.size) {
            parsed = ParsedStatementResult(
              bankId = remoteRes.bankId,
              bankIconName = com.aioa.finance.ui.icons.BankIconMapper.resolveIconName(remoteRes.bankId),
              openingBalance = remoteRes.openingBalance,
              closingBalance = remoteRes.closingBalance,
              totalCredits = remoteRes.totalCredits,
              totalDebits = remoteRes.totalDebits,
              mathValid = remoteRes.mathValid,
              rows = remoteRes.transactions.map { r ->
                ParsedStatementRowDto(
                  txHash = r.txHash,
                  date = r.date,
                  type = r.type,
                  amount = r.amount,
                  note = r.note,
                  balance = r.balance,
                  iconName = com.aioa.finance.ui.icons.BrandIconMapper.resolveIconName(r.note),
                )
              },
              warnings = remoteRes.warnings + listOf("Extracted via backend (${remoteRes.method})"),
            )
          }
          finishParsedStatement(currentJob, parsed, password, rememberPassword)
        }
      }
    }
  }

  private suspend fun finishParsedStatement(
    currentJob: ImportJob,
    parsed: ParsedStatementResult,
    password: String?,
    rememberPassword: Boolean,
  ) {
    if (rememberPassword && !password.isNullOrEmpty() && parsed.bankId != "BANK") {
      importStorage.saveBankPassword(parsed.bankId, password)
      _ui.update { it.copy(cachedPasswordBanks = importStorage.listCachedBankIds()) }
    }

    val mergedWarnings = (currentJob.warnings + parsed.warnings).distinct()
    val localDupes = importStorage.getKnownTxHashes()
    var dupHashes = parsed.rows.map { it.txHash }.filter { it in localDupes }.toSet()
    var backendConfirmed = false
    val backendWarnings = mutableListOf<String>()

    _ui.update {
      it.copy(
        importJob = currentJob.copy(
          state = ImportJobState.BACKEND_CONFIRMATION,
          bankId = parsed.bankId,
          bankIconName = parsed.bankIconName,
          openingBalance = parsed.openingBalance,
          closingBalance = parsed.closingBalance,
          totalCredits = parsed.totalCredits,
          totalDebits = parsed.totalDebits,
          mathValid = parsed.mathValid,
          rows = parsed.rows,
          warnings = mergedWarnings,
        ),
      )
    }

    try {
      val confirm = api.confirmOrCommitImport(
        bankId = parsed.bankId,
        fileName = currentJob.fileName,
        fileHash = currentJob.fileHash,
        openingBalance = parsed.openingBalance,
        closingBalance = parsed.closingBalance,
        totalCredits = parsed.totalCredits,
        totalDebits = parsed.totalDebits,
        rows = parsed.rows,
        commit = false,
      )
      backendConfirmed = true
      dupHashes = dupHashes + confirm.duplicates
      backendWarnings.addAll(confirm.warnings)
    } catch (_: Exception) {
      backendWarnings.add("Backend offline — using local validation & deduplication.")
    }

    _ui.update {
      it.copy(
        importJob = currentJob.copy(
          state = ImportJobState.NEEDS_USER_REVIEW,
          bankId = parsed.bankId,
          bankIconName = parsed.bankIconName,
          openingBalance = parsed.openingBalance,
          closingBalance = parsed.closingBalance,
          totalCredits = parsed.totalCredits,
          totalDebits = parsed.totalDebits,
          mathValid = parsed.mathValid,
          rows = parsed.rows,
          duplicateHashes = dupHashes,
          warnings = (mergedWarnings + backendWarnings).distinct(),
          backendConfirmed = backendConfirmed,
        ),
      )
    }
  }

  fun commitPdfImport(accountId: Int, skipDuplicates: Boolean) {
    val job = _ui.value.importJob ?: return
    if (job.rows.isEmpty()) return

    viewModelScope.launch {
      _ui.update { it.copy(importJob = job.copy(state = ImportJobState.SAVING_TO_DB, errorMessage = null)) }
      try {
        val res = api.confirmOrCommitImport(
          bankId = job.bankId,
          fileName = job.fileName,
          fileHash = job.fileHash,
          accountId = accountId,
          openingBalance = job.openingBalance,
          closingBalance = job.closingBalance,
          totalCredits = job.totalCredits,
          totalDebits = job.totalDebits,
          rows = job.rows,
          skipDuplicates = skipDuplicates,
          commit = true,
        )
        val session = ImportSessionRecord(
          sessionId = UUID.randomUUID().toString(),
          timestamp = Instant.now().toString(),
          bankId = job.bankId,
          iconName = job.bankIconName,
          fileName = job.fileName,
          fileHash = job.fileHash,
          transactionCount = res.importedCount,
          totalCredits = job.totalCredits,
          totalDebits = job.totalDebits,
          openingBalance = job.openingBalance,
          closingBalance = job.closingBalance,
          status = "COMPLETED",
          backendConfirmed = true,
        )
        importStorage.addSession(session)
        importStorage.addKnownTxHashes(job.rows.map { it.txHash })
        pendingPdfBytes = null

        _ui.update {
          it.copy(
            importJob = job.copy(
              state = ImportJobState.COMPLETED,
              backendConfirmed = true,
            ),
            importHistory = importStorage.getHistory(),
            infoMessage = "Imported ${res.importedCount} transactions from ${job.bankId} statement.",
          )
        }
        loadAllWorkspaceData()
      } catch (e: Exception) {
        _ui.update {
          it.copy(
            importJob = job.copy(
              state = ImportJobState.NEEDS_USER_REVIEW,
              errorMessage = e.message ?: "Failed to save transactions",
            ),
          )
        }
      }
    }
  }

  fun cancelPdfImport() {
    pendingPdfBytes = null
    _ui.update { it.copy(importJob = null) }
  }

  fun deleteImportSession(sessionId: String) {
    importStorage.deleteSession(sessionId)
    _ui.update { it.copy(importHistory = importStorage.getHistory()) }
  }

  fun clearCachedBankPassword(bankId: String) {
    importStorage.clearBankPassword(bankId)
    _ui.update { it.copy(cachedPasswordBanks = importStorage.listCachedBankIds()) }
  }
}
