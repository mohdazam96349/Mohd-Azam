package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.domain.model.AppLanguage
import com.example.domain.model.TransactionType
import com.example.localization.LocalStrings
import com.example.localization.stringsFor
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.AddEditTransactionScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SavingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.UdharScreen
import com.example.ui.theme.HisabTheme
import com.example.ui.viewmodel.HisabViewModel
import com.example.ui.viewmodel.SecurityBackupViewModel
import kotlinx.serialization.Serializable

@Serializable object RouteHome
@Serializable object RouteTransactions
@Serializable data class RouteAddEditTransaction(
    val transactionId: String? = null,
    val initialType: String = TransactionType.EXPENSE.name,
    val initialPersonId: String? = null
)
@Serializable object RouteUdhar
@Serializable object RouteReports
@Serializable object RouteAccounts
@Serializable object RouteSavings
@Serializable object RouteCalendar
@Serializable object RouteSettings

class MainActivity : FragmentActivity() {

    private val hisabViewModel: HisabViewModel by viewModels {
        HisabViewModel.factory(application as HisabApplication)
    }

    private val securityBackupViewModel: SecurityBackupViewModel by viewModels {
        SecurityBackupViewModel.factory(application as HisabApplication)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP && !isChangingConfigurations) {
                    securityBackupViewModel.lockIfEnabled()
                }
            }
        )

        setContent {
            val prefs by securityBackupViewModel.preferences.collectAsStateWithLifecycle()
            val isUnlocked by securityBackupViewModel.isUnlocked.collectAsStateWithLifecycle()
            val strings = stringsFor(prefs.language)

            CompositionLocalProvider(LocalStrings provides strings) {
                HisabTheme(themeMode = prefs.themeMode) {
                    if (prefs.hasPinConfigured && !isUnlocked) {
                        PinLockScreen(
                            prefs = prefs,
                            onUnlockPin = securityBackupViewModel::unlockWithPin,
                            onBiometricSuccess = securityBackupViewModel::unlockWithBiometric,
                            onVerifyRecoveryAnswer = securityBackupViewModel::verifyRecoveryAnswer,
                            onResetPin = securityBackupViewModel::setupOrUpdatePin
                        )
                    } else {
                        HisabMainShell(
                            hisabViewModel = hisabViewModel,
                            securityBackupViewModel = securityBackupViewModel
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HisabMainShell(
    hisabViewModel: HisabViewModel,
    securityBackupViewModel: SecurityBackupViewModel
) {
    val strings = LocalStrings.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    val prefs by hisabViewModel.preferences.collectAsStateWithLifecycle()
    val summary by hisabViewModel.dashboardSummary.collectAsStateWithLifecycle()
    val monthlySeries by hisabViewModel.monthlySeries.collectAsStateWithLifecycle()
    val expenseBreakdown by hisabViewModel.expenseCategoryBreakdown.collectAsStateWithLifecycle()
    val allTransactions by hisabViewModel.transactionDetails.collectAsStateWithLifecycle()
    val filteredTransactions by hisabViewModel.filteredTransactions.collectAsStateWithLifecycle()
    val txFilter by hisabViewModel.txFilter.collectAsStateWithLifecycle()
    val accounts by hisabViewModel.accountsWithBalance.collectAsStateWithLifecycle()
    val persons by hisabViewModel.personsWithBalance.collectAsStateWithLifecycle()
    val categories by hisabViewModel.categories.collectAsStateWithLifecycle()
    val savingsGoals by hisabViewModel.savingsGoals.collectAsStateWithLifecycle()
    val reminders by hisabViewModel.reminders.collectAsStateWithLifecycle()
    val report by hisabViewModel.currentReport.collectAsStateWithLifecycle()

    val backupHistory by securityBackupViewModel.backupHistory.collectAsStateWithLifecycle()
    val driveBackups by securityBackupViewModel.driveBackups.collectAsStateWithLifecycle()
    val driveActionState by securityBackupViewModel.driveActionState.collectAsStateWithLifecycle()

    val showBottomOrRail = destination?.let { d ->
        d.hasRoute<RouteHome>() ||
            d.hasRoute<RouteTransactions>() ||
            d.hasRoute<RouteUdhar>() ||
            d.hasRoute<RouteReports>()
    } ?: true

    fun navigateTopTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBottomOrRail && !useRail) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = destination?.hasRoute<RouteHome>() == true,
                            onClick = { navigateTopTab(RouteHome) },
                            icon = {
                                Icon(
                                    if (destination?.hasRoute<RouteHome>() == true) Icons.Filled.Home else Icons.Outlined.Home,
                                    contentDescription = strings.navHome
                                )
                            },
                            label = { Text(strings.navHome, maxLines = 1) },
                            modifier = Modifier.testTag("nav_home")
                        )
                        NavigationBarItem(
                            selected = destination?.hasRoute<RouteTransactions>() == true,
                            onClick = { navigateTopTab(RouteTransactions) },
                            icon = {
                                Icon(
                                    if (destination?.hasRoute<RouteTransactions>() == true) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong,
                                    contentDescription = strings.navTransactions
                                )
                            },
                            label = { Text(strings.navTransactions, maxLines = 1) },
                            modifier = Modifier.testTag("nav_transactions")
                        )
                        NavigationBarItem(
                            selected = false,
                            onClick = {
                                navController.navigate(RouteAddEditTransaction())
                            },
                            icon = {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Add,
                                        contentDescription = strings.navAdd,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            },
                            label = { Text(strings.navAdd, maxLines = 1) },
                            modifier = Modifier.testTag("nav_add")
                        )
                        NavigationBarItem(
                            selected = destination?.hasRoute<RouteUdhar>() == true,
                            onClick = { navigateTopTab(RouteUdhar) },
                            icon = {
                                Icon(
                                    if (destination?.hasRoute<RouteUdhar>() == true) Icons.Filled.People else Icons.Outlined.People,
                                    contentDescription = strings.navUdhar
                                )
                            },
                            label = { Text(strings.navUdhar, maxLines = 1) },
                            modifier = Modifier.testTag("nav_udhar")
                        )
                        NavigationBarItem(
                            selected = destination?.hasRoute<RouteReports>() == true,
                            onClick = { navigateTopTab(RouteReports) },
                            icon = {
                                Icon(
                                    if (destination?.hasRoute<RouteReports>() == true) Icons.Filled.Assessment else Icons.Outlined.Assessment,
                                    contentDescription = strings.navReports
                                )
                            },
                            label = { Text(strings.navReports, maxLines = 1) },
                            modifier = Modifier.testTag("nav_reports")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showBottomOrRail && useRail) {
                    NavigationRail {
                        NavigationRailItem(
                            selected = destination?.hasRoute<RouteHome>() == true,
                            onClick = { navigateTopTab(RouteHome) },
                            icon = { Icon(Icons.Filled.Home, contentDescription = strings.navHome) },
                            label = { Text(strings.navHome) }
                        )
                        NavigationRailItem(
                            selected = destination?.hasRoute<RouteTransactions>() == true,
                            onClick = { navigateTopTab(RouteTransactions) },
                            icon = { Icon(Icons.Filled.ReceiptLong, contentDescription = strings.navTransactions) },
                            label = { Text(strings.navTransactions) }
                        )
                        NavigationRailItem(
                            selected = false,
                            onClick = { navController.navigate(RouteAddEditTransaction()) },
                            icon = { Icon(Icons.Filled.Add, contentDescription = strings.navAdd) },
                            label = { Text(strings.navAdd) }
                        )
                        NavigationRailItem(
                            selected = destination?.hasRoute<RouteUdhar>() == true,
                            onClick = { navigateTopTab(RouteUdhar) },
                            icon = { Icon(Icons.Filled.People, contentDescription = strings.navUdhar) },
                            label = { Text(strings.navUdhar) }
                        )
                        NavigationRailItem(
                            selected = destination?.hasRoute<RouteReports>() == true,
                            onClick = { navigateTopTab(RouteReports) },
                            icon = { Icon(Icons.Filled.Assessment, contentDescription = strings.navReports) },
                            label = { Text(strings.navReports) }
                        )
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = RouteHome,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<RouteHome> {
                        DashboardScreen(
                            summary = summary,
                            monthlySeries = monthlySeries,
                            expenseBreakdown = expenseBreakdown,
                            recentTransactions = allTransactions,
                            prefs = prefs,
                            onQuickAdd = { type ->
                                navController.navigate(RouteAddEditTransaction(initialType = type.name))
                            },
                            onOpenTransaction = { txId ->
                                navController.navigate(RouteAddEditTransaction(transactionId = txId))
                            },
                            onViewAllTransactions = { navigateTopTab(RouteTransactions) },
                            onOpenAccounts = { navController.navigate(RouteAccounts) },
                            onOpenUdhar = { navigateTopTab(RouteUdhar) },
                            onOpenSavings = { navController.navigate(RouteSavings) },
                            onOpenCalendar = { navController.navigate(RouteCalendar) },
                            onOpenSettings = { navController.navigate(RouteSettings) },
                            onToggleLanguage = {
                                val next = if (prefs.language == AppLanguage.HINDI) AppLanguage.ENGLISH else AppLanguage.HINDI
                                securityBackupViewModel.setLanguage(next)
                            }
                        )
                    }

                    composable<RouteTransactions> {
                        TransactionsScreen(
                            transactions = filteredTransactions,
                            filterState = txFilter,
                            accounts = accounts,
                            categories = categories,
                            prefs = prefs,
                            onUpdateFilter = hisabViewModel::updateTxFilter,
                            onClearFilters = hisabViewModel::clearTxFilters,
                            onEditTransaction = { txId ->
                                navController.navigate(RouteAddEditTransaction(transactionId = txId))
                            },
                            onDuplicateTransaction = hisabViewModel::duplicateTransaction,
                            onDeleteTransaction = hisabViewModel::deleteTransaction,
                            onAddTransaction = { navController.navigate(RouteAddEditTransaction()) }
                        )
                    }

                    composable<RouteAddEditTransaction> { entry ->
                        val args = entry.toRoute<RouteAddEditTransaction>()
                        val existing = args.transactionId?.let { id ->
                            allTransactions.firstOrNull { it.transaction.id == id }
                        }
                        val initialType = TransactionType.entries.firstOrNull { it.name == args.initialType }
                            ?: TransactionType.EXPENSE

                        AddEditTransactionScreen(
                            existing = existing,
                            initialType = initialType,
                            initialPersonId = args.initialPersonId,
                            accounts = accounts,
                            categories = categories,
                            persons = persons,
                            prefs = prefs,
                            onCopyAttachment = hisabViewModel::copyAttachmentFromUri,
                            onSave = hisabViewModel::saveTransaction,
                            onDelete = hisabViewModel::deleteTransaction,
                            onQuickAddCategory = hisabViewModel::saveCustomCategory,
                            onQuickAddPerson = { name, phone ->
                                hisabViewModel.savePerson(null, name, phone, "", 0L, null, false, "")
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteUdhar> {
                        UdharScreen(
                            persons = persons,
                            allTransactions = allTransactions,
                            accounts = accounts,
                            prefs = prefs,
                            onSavePerson = hisabViewModel::savePerson,
                            onDeletePerson = hisabViewModel::deletePerson,
                            onRecordSettlement = hisabViewModel::recordUdharSettlement,
                            onAddLoanTransaction = { type, personId ->
                                navController.navigate(
                                    RouteAddEditTransaction(
                                        initialType = type.name,
                                        initialPersonId = personId
                                    )
                                )
                            },
                            onExportPersonPdf = hisabViewModel::exportPersonStatementPdf
                        )
                    }

                    composable<RouteReports> {
                        ReportsScreen(
                            report = report,
                            prefs = prefs,
                            onSelectPeriod = hisabViewModel::updateReportPeriod,
                            onSelectCustomRange = hisabViewModel::updateCustomReportRange,
                            onExportPdf = hisabViewModel::exportReportPdf,
                            onExportExcel = hisabViewModel::exportReportExcel
                        )
                    }

                    composable<RouteAccounts> {
                        AccountsScreen(
                            accounts = accounts,
                            allTransactions = allTransactions,
                            prefs = prefs,
                            onSaveAccount = hisabViewModel::saveAccount,
                            onDeleteAccount = hisabViewModel::deleteAccount,
                            onStartTransfer = {
                                navController.navigate(
                                    RouteAddEditTransaction(initialType = TransactionType.TRANSFER.name)
                                )
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteSavings> {
                        SavingsScreen(
                            goals = savingsGoals,
                            prefs = prefs,
                            onSaveGoal = hisabViewModel::saveSavingsGoal,
                            onDeleteGoal = hisabViewModel::deleteSavingsGoal,
                            onAddContribution = hisabViewModel::addSavingsContribution,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteCalendar> {
                        CalendarScreen(
                            transactions = allTransactions,
                            persons = persons,
                            reminders = reminders,
                            prefs = prefs,
                            onSaveReminder = hisabViewModel::saveReminder,
                            onToggleReminder = hisabViewModel::toggleReminderComplete,
                            onDeleteReminder = hisabViewModel::deleteReminder,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteSettings> {
                        SettingsScreen(
                            prefs = prefs,
                            categories = categories,
                            backupHistory = backupHistory,
                            driveBackups = driveBackups,
                            driveActionState = driveActionState,
                            onSetLanguage = securityBackupViewModel::setLanguage,
                            onSetThemeMode = securityBackupViewModel::setThemeMode,
                            onSetCurrency = securityBackupViewModel::setCurrency,
                            onSetDateFormat = securityBackupViewModel::setDateFormat,
                            onSetupPin = securityBackupViewModel::setupOrUpdatePin,
                            onRemovePin = securityBackupViewModel::removePin,
                            onSetBiometric = securityBackupViewModel::setBiometricEnabled,
                            onSetAutoLock = securityBackupViewModel::setAutoLockEnabled,
                            onSetAutoDailyBackup = securityBackupViewModel::setAutoDailyBackup,
                            onSetIncludeAttachments = securityBackupViewModel::setIncludeAttachments,
                            onSetNotifications = securityBackupViewModel::setNotificationsEnabled,
                            onConnectDrive = securityBackupViewModel::connectGoogleDrive,
                            onDisconnectDrive = securityBackupViewModel::disconnectGoogleDrive,
                            onBackupNow = securityBackupViewModel::backupNowToDrive,
                            onFetchDriveBackups = securityBackupViewModel::fetchDriveBackups,
                            onRestoreDriveFile = securityBackupViewModel::restoreFromDriveFile,
                            onHandleDriveIntentResult = securityBackupViewModel::handleAuthorizationIntentResult,
                            onClearDriveState = securityBackupViewModel::clearDriveActionState,
                            onExportLocalBackup = securityBackupViewModel::createLocalEncryptedBackupBytes,
                            onImportLocalBackup = securityBackupViewModel::restoreLocalBackupBytes,
                            onAddCustomCategory = hisabViewModel::saveCustomCategory,
                            onDeleteCustomCategory = hisabViewModel::deleteCustomCategory,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
