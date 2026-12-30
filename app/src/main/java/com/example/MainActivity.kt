package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.presentation.budget.BudgetScreen
import com.example.presentation.components.BottomNavTab
import com.example.presentation.components.FloatingBottomNavigationBar
import com.example.presentation.dashboard.DashboardScreen
import com.example.presentation.permissions.OnboardingPermissionScreen
import com.example.presentation.settings.CategoriesScreen
import com.example.presentation.settings.SettingsAndSyncScreen
import com.example.presentation.settings.UnrecognizedAlertsScreen
import com.example.presentation.statistics.InsightScreen
import com.example.presentation.transactions.AddEntryScreen
import com.example.presentation.transactions.TransactionDetailsScreen
import com.example.presentation.transactions.TransactionHistoryScreen
import com.example.presentation.viewmodel.MainViewModel
import com.example.ui.theme.AppColors
import com.example.ui.theme.RupeeTrackTheme

object RupeeTrackRoutes {
  const val HOME = "home"
  const val INSIGHT = "insight"
  const val BUDGET = "budget"
  const val SETTINGS = "settings"
  const val ADD_ENTRY = "add_entry"
  const val HISTORY = "history"
  const val DETAILS = "details/{txId}"
  const val CATEGORIES = "categories"
  const val REVIEW_QUEUE = "review_queue"
  const val ONBOARDING = "onboarding"

  fun detailsRoute(txId: Long): String = "details/$txId"
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val app = application as RupeeTrackApplication
    setContent {
      val vm: MainViewModel = viewModel(
        factory = MainViewModel.Factory(app.container, applicationContext)
      )
      val themeMode by vm.themeMode.collectAsStateWithLifecycle()
      RupeeTrackTheme(themeMode = themeMode) {
        RupeeTrackAppRoot(vm = vm, activity = this)
      }
    }
  }
}

@Composable
private fun RupeeTrackAppRoot(vm: MainViewModel, activity: ComponentActivity) {
  val context = LocalContext.current
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }

  val onboardingCompleted by vm.onboardingCompleted.collectAsStateWithLifecycle()
  val permissionStatus by vm.permissionStatus.collectAsStateWithLifecycle()
  val permissionRequestedOnce by vm.permissionRequestedOnce.collectAsStateWithLifecycle()
  val feedbackMessage by vm.feedbackMessage.collectAsStateWithLifecycle()

  var showDeniedSettingsDialog by remember { mutableStateOf(false) }

  // Re-check SMS permission state whenever returning from Android Settings
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        vm.refreshPermissionStatus()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(feedbackMessage) {
    feedbackMessage?.let {
      snackbarHostState.showSnackbar(it)
      vm.clearFeedback()
    }
  }

  val openAppSettings: () -> Unit = {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
      data = Uri.fromParts("package", context.packageName, null)
    }
    context.startActivity(intent)
  }

  val smsPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { results ->
    vm.refreshPermissionStatus()
    vm.completeOnboarding()
    val readGranted = results[Manifest.permission.READ_SMS] == true
    val receiveGranted = results[Manifest.permission.RECEIVE_SMS] == true
    if (readGranted) {
      vm.startSmsSync(forceFullRescan = false)
    } else if (!readGranted && !receiveGranted) {
      val shouldShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.READ_SMS)
      if (!shouldShowRationale && permissionRequestedOnce) {
        showDeniedSettingsDialog = true
      }
    }
    if (navController.currentDestination?.route == RupeeTrackRoutes.ONBOARDING) {
      navController.navigate(RupeeTrackRoutes.HOME) {
        popUpTo(RupeeTrackRoutes.ONBOARDING) { inclusive = true }
      }
    }
  }

  val requestSmsPermissions: () -> Unit = {
    val shouldShowReadRationale = ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.READ_SMS)
    if (permissionRequestedOnce && !shouldShowReadRationale && !permissionStatus.canReadHistoricalSms) {
      showDeniedSettingsDialog = true
    } else {
      vm.markPermissionRequested()
      smsPermissionLauncher.launch(
        arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
      )
    }
  }

  val c = AppColors
  if (showDeniedSettingsDialog) {
    AlertDialog(
      onDismissRequest = { showDeniedSettingsDialog = false },
      containerColor = c.cardSurface,
      titleContentColor = c.inkPrimary,
      textContentColor = c.inkSecondary,
      title = { Text("Enable SMS Access in Settings") },
      text = {
        Text("SMS permissions were denied. To automatically import Indian Bank and Canara Bank transaction alerts, open App Settings → Permissions → SMS and allow access. You can keep using manual entry anytime.")
      },
      confirmButton = {
        Button(
          onClick = {
            showDeniedSettingsDialog = false
            openAppSettings()
          },
          colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = Color.White)
        ) { Text("Open Settings") }
      },
      dismissButton = {
        TextButton(onClick = { showDeniedSettingsDialog = false }) { Text("Not Now") }
      }
    )
  }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route
  val showBottomBar = currentRoute in setOf(
    RupeeTrackRoutes.HOME,
    RupeeTrackRoutes.INSIGHT,
    RupeeTrackRoutes.BUDGET,
    RupeeTrackRoutes.SETTINGS
  )

  val startDest = if (!onboardingCompleted) RupeeTrackRoutes.ONBOARDING else RupeeTrackRoutes.HOME

  Box(modifier = Modifier.fillMaxSize()) {
    NavHost(
      navController = navController,
      startDestination = startDest,
      modifier = Modifier.fillMaxSize()
    ) {
      composable(RupeeTrackRoutes.ONBOARDING) {
        OnboardingPermissionScreen(
          onEnableSmsSync = { requestSmsPermissions() },
          onSkipToManual = {
            vm.completeOnboarding()
            navController.navigate(RupeeTrackRoutes.HOME) {
              popUpTo(RupeeTrackRoutes.ONBOARDING) { inclusive = true }
            }
          }
        )
      }

      composable(RupeeTrackRoutes.HOME) {
        val state by vm.dashboardState.collectAsStateWithLifecycle()
        DashboardScreen(
          state = state,
          onPrevMonth = { vm.shiftSelectedMonth(-1) },
          onNextMonth = { vm.shiftSelectedMonth(1) },
          onOpenSearch = {
            vm.setHistoryPreset()
            navController.navigate(RupeeTrackRoutes.HISTORY)
          },
          onOpenSyncStatus = { navController.navigate(RupeeTrackRoutes.SETTINGS) },
          onOpenReviewQueue = { navController.navigate(RupeeTrackRoutes.REVIEW_QUEUE) },
          onTriggerSync = { vm.startSmsSync(forceFullRescan = true) },
          onRequestSmsPermission = requestSmsPermissions,
          onOpenBankHistory = { bank ->
            vm.setHistoryPreset(bankType = bank)
            navController.navigate(RupeeTrackRoutes.HISTORY)
          },
          onOpenCategoryHistory = { catId ->
            vm.setHistoryPreset(categoryId = catId)
            navController.navigate(RupeeTrackRoutes.HISTORY)
          },
          onOpenAllHistory = {
            vm.setHistoryPreset()
            navController.navigate(RupeeTrackRoutes.HISTORY)
          },
          onOpenTransactionDetails = { txId ->
            navController.navigate(RupeeTrackRoutes.detailsRoute(txId))
          },
          onOpenBudgetTab = {
            navController.navigate(RupeeTrackRoutes.BUDGET) {
              popUpTo(RupeeTrackRoutes.HOME) { saveState = true }
              launchSingleTop = true
              restoreState = true
            }
          },
          onOpenCategories = { navController.navigate(RupeeTrackRoutes.CATEGORIES) },
          onOpenAddEntry = { navController.navigate(RupeeTrackRoutes.ADD_ENTRY) }
        )
      }

      composable(RupeeTrackRoutes.INSIGHT) {
        val state by vm.insightState.collectAsStateWithLifecycle()
        InsightScreen(
          state = state,
          onSelectTab = vm::setInsightTab,
          onSelectRange = vm::setRangeFilter,
          onSelectCustomRange = vm::setCustomDateRange,
          onSelectBankFilter = vm::setInsightBankFilter,
          onCategoryClick = { catId ->
            vm.setHistoryPreset(bankType = state.selectedBankFilter, categoryId = catId)
            navController.navigate(RupeeTrackRoutes.HISTORY)
          }
        )
      }

      composable(RupeeTrackRoutes.BUDGET) {
        val state by vm.budgetState.collectAsStateWithLifecycle()
        BudgetScreen(
          state = state,
          onUpdateDefaultBudget = vm::updateDefaultDailyBudget,
          onUpdateCategoryLimit = vm::updateCategoryLimit
        )
      }

      composable(RupeeTrackRoutes.SETTINGS) {
        val autoSync by vm.smsAutoSyncEnabled.collectAsStateWithLifecycle()
        val telemetry by vm.syncTelemetry.collectAsStateWithLifecycle()
        val liveProgress by vm.liveImportProgress.collectAsStateWithLifecycle()
        val alerts by vm.pendingAlerts.collectAsStateWithLifecycle()
        val budgetState by vm.budgetState.collectAsStateWithLifecycle()
        val errorLogs by vm.errorLogs.collectAsStateWithLifecycle()
        val themeMode by vm.themeMode.collectAsStateWithLifecycle()

        SettingsAndSyncScreen(
          themeMode = themeMode,
          onSelectThemeMode = vm::setThemeMode,
          permissionStatus = permissionStatus,
          smsAutoSyncEnabled = autoSync,
          telemetry = telemetry,
          liveProgress = liveProgress,
          pendingAlertCount = alerts.size,
          defaultDailyBudgetPaise = budgetState.defaultDailyBudgetPaise,
          errorLogs = errorLogs,
          onRequestSmsPermission = requestSmsPermissions,
          onOpenAppSettings = openAppSettings,
          onToggleAutoSync = vm::setSmsAutoSyncEnabled,
          onRescanSms = { vm.startSmsSync(forceFullRescan = true) },
          onUpdateDailyBudget = vm::updateDefaultDailyBudget,
          onOpenReviewQueue = { navController.navigate(RupeeTrackRoutes.REVIEW_QUEUE) },
          onOpenCategories = { navController.navigate(RupeeTrackRoutes.CATEGORIES) },
          onExportJson = vm::exportBackupJson,
          onExportCsv = vm::exportBackupCsv,
          onClearErrorLogs = vm::clearErrorLogs
        )
      }

      composable(RupeeTrackRoutes.ADD_ENTRY) {
        val categories by vm.categories.collectAsStateWithLifecycle()
        AddEntryScreen(
          categories = categories,
          onBack = { navController.popBackStack() },
          onSave = { bank, type, amountText, catId, dateMillis, note, receiptUri ->
            vm.saveManualTransaction(
              bankType = bank,
              transactionType = type,
              amountText = amountText,
              categoryId = catId,
              dateMillis = dateMillis,
              note = note,
              receiptUri = receiptUri,
              onSuccess = { navController.popBackStack() }
            )
          }
        )
      }

      composable(RupeeTrackRoutes.HISTORY) {
        val filter by vm.historyFilter.collectAsStateWithLifecycle()
        val categories by vm.categories.collectAsStateWithLifecycle()
        TransactionHistoryScreen(
          pagedFlow = vm.pagedHistory,
          filter = filter,
          categories = categories,
          onUpdateFilter = vm::updateHistoryFilter,
          onBack = { navController.popBackStack() },
          onTransactionClick = { txId ->
            navController.navigate(RupeeTrackRoutes.detailsRoute(txId))
          }
        )
      }

      composable(
        route = RupeeTrackRoutes.DETAILS,
        arguments = listOf(navArgument("txId") { type = NavType.LongType })
      ) { entry ->
        val txId = entry.arguments?.getLong("txId") ?: 0L
        val details by vm.observeTransactionDetails(txId).collectAsStateWithLifecycle(initialValue = null)
        val categories by vm.categories.collectAsStateWithLifecycle()
        TransactionDetailsScreen(
          details = details,
          categories = categories,
          onBack = { navController.popBackStack() },
          onUpdateCategory = { catId -> vm.updateTransactionCategory(txId, catId) },
          onUpdateType = { t -> vm.updateTransactionType(txId, t) },
          onUpdateNote = { n -> vm.updateTransactionNote(txId, n) },
          onDelete = { vm.deleteTransaction(txId) { navController.popBackStack() } }
        )
      }

      composable(RupeeTrackRoutes.CATEGORIES) {
        val categories by vm.categories.collectAsStateWithLifecycle()
        CategoriesScreen(
          categories = categories,
          onBack = { navController.popBackStack() },
          onCategoryClick = { catId ->
            vm.setHistoryPreset(categoryId = catId)
            navController.navigate(RupeeTrackRoutes.HISTORY)
          },
          onUpdateLimit = vm::updateCategoryLimit
        )
      }

      composable(RupeeTrackRoutes.REVIEW_QUEUE) {
        val alerts by vm.pendingAlerts.collectAsStateWithLifecycle()
        UnrecognizedAlertsScreen(
          alerts = alerts,
          onBack = { navController.popBackStack() },
          onConfirmAlert = vm::confirmReviewAlert,
          onDismissAlert = vm::dismissReviewAlert
        )
      }
    }

    if (showBottomBar) {
      FloatingBottomNavigationBar(
        currentRoute = currentRoute,
        onNavigateTab = { tab: BottomNavTab ->
          navController.navigate(tab.route) {
            popUpTo(RupeeTrackRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
          }
        },
        onAddClick = { navController.navigate(RupeeTrackRoutes.ADD_ENTRY) },
        modifier = Modifier.align(Alignment.BottomCenter)
      )
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = if (showBottomBar) 98.dp else 20.dp)
    )
  }
}
