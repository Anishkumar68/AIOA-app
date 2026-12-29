package com.aioa.finance

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aioa.finance.ui.AioaViewModel
import com.aioa.finance.ui.components.AioaCard
import com.aioa.finance.ui.components.AioaLogoMark
import com.aioa.finance.ui.components.AioaPrimaryButton
import com.aioa.finance.ui.components.AioaSecondaryButton
import com.aioa.finance.ui.components.DotNavBar
import com.aioa.finance.ui.components.InlineErrorBanner
import com.aioa.finance.ui.components.NavTabItem
import com.aioa.finance.ui.components.SageHairlineRule
import com.aioa.finance.ui.screens.AccountsScreen
import com.aioa.finance.ui.screens.BudgetsScreen
import com.aioa.finance.ui.screens.CreateTransactionDialog
import com.aioa.finance.ui.screens.DashboardScreen
import com.aioa.finance.ui.screens.ImportStatementDialog
import com.aioa.finance.ui.screens.ProfileDrawerContent
import com.aioa.finance.ui.screens.StartupScreen
import com.aioa.finance.ui.screens.TransactionsScreen
import com.aioa.finance.ui.theme.AIOATheme
import com.aioa.finance.ui.theme.AioaThemeTokens
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  private val vm: AioaViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    handleDeepLink(intent)
    enableEdgeToEdge()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      window.isNavigationBarContrastEnforced = false
    }
    setContent {
      val state by vm.ui.collectAsState()

      AIOATheme(darkTheme = state.isDarkTheme) {
        AioaAppRoot(vm = vm, state = state)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleDeepLink(intent)
  }

  private fun handleDeepLink(intent: Intent?) {
    val data = intent?.data ?: return
    if (data.scheme == "aioa" && data.host == "oauth" && data.path?.startsWith("/gdrive") == true) {
      if (data.getQueryParameter("connected") == "true") {
        vm.onGDriveDeepLinkConnected()
      }
    }
  }
}

@Composable
private fun AioaAppRoot(
  vm: AioaViewModel,
  state: com.aioa.finance.ui.AioaUiState,
) {
  val colors = AioaThemeTokens.colors
  var selectedTab by rememberSaveable { mutableStateOf("dashboard") }
  var showCreateTx by rememberSaveable { mutableStateOf(false) }
  var showImportPdf by rememberSaveable { mutableStateOf(false) }
  val drawerState = rememberDrawerState(DrawerValue.Closed)
  val scope = rememberCoroutineScope()

  if (state.checkingAuth) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(colors.canvas),
      contentAlignment = Alignment.Center,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AioaLogoMark(size = 48.dp)
        Spacer(Modifier.height(10.dp))
        Text(
          text = "Verifying session…",
          style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
        )
      }
    }
    return
  }

  if (!state.isAuthenticated) {
    StartupScreen(
      state = state,
      onToggleTheme = vm::toggleTheme,
      onSaveBaseUrl = vm::updateBaseUrl,
      onSetupLocal = vm::setupLocalVault,
      onOpenGDriveModal = vm::openGDriveModal,
      onDismissGDriveModal = vm::dismissGDriveModal,
      onSetupGDrive = vm::setupGDrive,
      onSetupSelfHosted = vm::setupSelfHosted,
      onUnlock = vm::unlockVault,
      onLogin = vm::loginWithPassword,
    )
    return
  }

  ModalNavigationDrawer(
    drawerState = drawerState,
    drawerContent = {
      ModalDrawerSheet(drawerContainerColor = colors.canvas) {
        ProfileDrawerContent(
          state = state,
          onToggleTheme = vm::toggleTheme,
          onSaveBaseUrl = vm::updateBaseUrl,
          onSyncGDrive = vm::syncGDrive,
          onOpenImportPdf = {
            scope.launch { drawerState.close() }
            showImportPdf = true
          },
          onClearBankPassword = vm::clearCachedBankPassword,
          onLockVault = vm::lockVault,
          onLogout = vm::logout,
        )
      }
    },
  ) {
    Scaffold(
      modifier = Modifier
        .fillMaxSize()
        .background(colors.canvas),
      containerColor = colors.canvas,
      topBar = {
        Column(modifier = Modifier.fillMaxWidth().background(colors.surface)) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .windowInsetsPadding(WindowInsets.statusBars)
              .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              AioaLogoMark(size = 34.dp)
              Spacer(Modifier.width(10.dp))
              Text(
                text = state.user?.email ?: "Owner",
                style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
              )
            }
            val initial = (state.user?.name?.firstOrNull() ?: 'A').uppercaseChar().toString()
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(colors.surfaceMuted)
                .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(999.dp))
                .clickable { scope.launch { drawerState.open() } }
                .padding(start = 6.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .size(26.dp)
                  .clip(CircleShape)
                  .background(colors.ink),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = initial,
                  style = MaterialTheme.typography.labelSmall.copy(color = colors.onInk, fontWeight = FontWeight.Bold),
                )
              }
              Spacer(Modifier.width(6.dp))
              Icon(
                imageVector = Icons.Outlined.Menu,
                contentDescription = "Profile & Settings",
                tint = colors.ink,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          SageHairlineRule()
        }
      },
      bottomBar = {
        DotNavBar(
          items = listOf(
            NavTabItem("dashboard", "Home", Icons.Outlined.Home),
            NavTabItem("budgets", "Budgets", Icons.Outlined.PieChart),
            NavTabItem("ledger", "Ledger", Icons.AutoMirrored.Outlined.ReceiptLong),
            NavTabItem("accounts", "Accounts", Icons.Outlined.AccountBalance),
          ),
          selectedKey = selectedTab,
          onSelect = { selectedTab = it },
        )
      },
      floatingActionButton = {
        if (selectedTab == "dashboard") {
          FloatingActionButton(
            onClick = { showCreateTx = true },
            shape = RoundedCornerShape(14.dp),
            containerColor = colors.ink,
            contentColor = colors.sageSurface,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Add,
              contentDescription = "Add new ledger entry",
            )
          }
        }
      },
    ) { innerPadding ->
      val layoutDirection = LocalLayoutDirection.current
      val listContentPadding = PaddingValues(
        start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
        top = innerPadding.calculateTopPadding() + 14.dp,
        end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
        bottom = innerPadding.calculateBottomPadding() + 16.dp,
      )

      Column(modifier = Modifier.fillMaxSize()) {
        state.createdRecoveryKey?.let { key ->
          val clipboard = LocalClipboardManager.current
          Box(
            modifier = Modifier.padding(
              start = 16.dp,
              end = 16.dp,
              top = innerPadding.calculateTopPadding() + 10.dp,
            ),
          ) {
            AioaCard {
              Text("Save Your One-Time Recovery Key", style = MaterialTheme.typography.titleMedium.copy(color = colors.ink))
              Spacer(Modifier.height(4.dp))
              Text(
                text = key,
                style = MaterialTheme.typography.bodySmall.copy(color = colors.sageInk, fontFamily = FontFamily.Monospace),
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = "Needed only if you forget your Master Password when unlocking a locked vault.",
                style = MaterialTheme.typography.bodySmall.copy(color = colors.muted),
              )
              Spacer(Modifier.height(10.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AioaSecondaryButton(
                  label = "Copy Key",
                  onClick = { clipboard.setText(AnnotatedString(key)) },
                  modifier = Modifier.weight(1f),
                )
                AioaPrimaryButton(
                  label = "I Saved It",
                  onClick = vm::dismissRecoveryKey,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }

        state.error?.let { err ->
          Box(
            modifier = Modifier.padding(
              start = 16.dp,
              end = 16.dp,
              top = if (state.createdRecoveryKey == null) innerPadding.calculateTopPadding() + 8.dp else 6.dp,
            ),
          ) {
            InlineErrorBanner(err)
          }
        }

        AnimatedContent(
          targetState = selectedTab,
          transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
          label = "tabTransition",
        ) { tab ->
          when (tab) {
            "dashboard" -> DashboardScreen(
              state = state,
              contentPadding = listContentPadding,
              onAddTransactionClick = { showCreateTx = true },
              onOpenBudgetsClick = { selectedTab = "budgets" },
              onRefresh = vm::loadAllWorkspaceData,
            )

            "budgets" -> BudgetsScreen(
              state = state,
              contentPadding = listContentPadding,
              onChangeMonth = vm::changeBudgetMonth,
              onSetBudgetAmount = vm::setBudgetAmount,
              onCopyPrevMonth = vm::copyPreviousMonthBudgets,
              onSetAverage = { vm.setAverageBudgets(3) },
              onToggleCarryover = vm::toggleCarryover,
              onHoldForNextMonth = vm::holdForNextMonth,
            )

            "ledger" -> TransactionsScreen(
              state = state,
              contentPadding = listContentPadding,
              showCreateDialog = false,
              onOpenCreateDialog = { showCreateTx = true },
              onOpenImportPdf = { showImportPdf = true },
              onDismissCreateDialog = { showCreateTx = false },
              onFilter = vm::filterTransactions,
              onCreateTransaction = vm::createTransaction,
              onToggleCleared = vm::toggleCleared,
              onDeleteTransaction = vm::deleteTransaction,
            )

            "accounts" -> AccountsScreen(
              state = state,
              contentPadding = listContentPadding,
              onCreateAccount = vm::createAccount,
              onReconcileAccount = vm::reconcileAccount,
            )
          }
        }
      }

      if (showCreateTx) {
        CreateTransactionDialog(
          state = state,
          onDismiss = { showCreateTx = false },
          onSave = { type, amt, accId, catId, transferId, date, note ->
            vm.createTransaction(type, amt, accId, catId, transferId, date, note)
            showCreateTx = false
          },
        )
      }

      if (showImportPdf) {
        ImportStatementDialog(
          state = state,
          onDismiss = { showImportPdf = false },
          onStartPdfImport = vm::startPdfImport,
          onSubmitPassword = vm::submitPdfPassword,
          onCommitImport = vm::commitPdfImport,
          onCancelJob = vm::cancelPdfImport,
          onDeleteSession = vm::deleteImportSession,
        )
      }
    }
  }
}
