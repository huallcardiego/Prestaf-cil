package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.LocalAuthRepository
import com.example.data.local.LocalPortfolioRepository
import com.example.data.local.LocalSession
import com.example.data.preferences.NotificationPreferencesRepository
import com.example.domain.model.Borrower
import com.example.domain.model.Loan
import com.example.notifications.PaymentReminderManager
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BorrowerDetailScreen
import com.example.ui.screens.BorrowerFormSheet
import com.example.ui.screens.BorrowersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LoanDetailScreen
import com.example.ui.screens.RecordPaymentSheet
import com.example.ui.screens.RegisterLoanScreen
import com.example.ui.screens.RestructureLoanSheet
import com.example.ui.screens.RiskAnalysisScreen
import com.example.ui.viewmodel.PortfolioData
import com.example.ui.viewmodel.PortfolioViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private object Routes {
    const val DASHBOARD = "dashboard"
    const val BORROWERS = "borrowers"
    const val RISK = "risk"
    const val ALERTS = "alerts"
    const val CREATE_LOAN = "create_loan?borrowerId={borrowerId}"
    const val BORROWER_DETAIL = "borrower_detail/{borrowerId}"
    const val LOAN_DETAIL = "loan_detail/{loanId}"
    fun borrowerDetail(borrowerId: String) = "borrower_detail/$borrowerId"
    fun loanDetail(loanId: String) = "loan_detail/$loanId"
    fun createLoan(borrowerId: String? = null) =
        if (borrowerId.isNullOrBlank()) "create_loan" else "create_loan?borrowerId=$borrowerId"
}

private enum class TopDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD(Routes.DASHBOARD, "Inicio", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    BORROWERS(Routes.BORROWERS, "Clientes", Icons.Filled.Group, Icons.Outlined.Group, "nav_borrowers"),
    RISK(Routes.RISK, "Riesgo", Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_risk"),
    ALERTS(Routes.ALERTS, "Alertas", Icons.Filled.Notifications, Icons.Outlined.Notifications, "nav_alerts")
}

private sealed interface SessionState {
    data object Loading : SessionState
    data object Unauthenticated : SessionState
    data class Authenticated(val session: LocalSession) : SessionState
}

@Composable
fun CrediGestorApp() {
    val context = LocalContext.current
    val authRepository = remember(context) { LocalAuthRepository(context.applicationContext) }
    val sessionFlow = remember(authRepository) {
        authRepository.activeSessionFlow.map { session ->
            if (session == null) SessionState.Unauthenticated else SessionState.Authenticated(session)
        }
    }
    val sessionState by sessionFlow.collectAsStateWithLifecycle(initialValue = SessionState.Loading)

    when (val state = sessionState) {
        SessionState.Loading -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                CircularProgressIndicator()
            }
        }
        SessionState.Unauthenticated -> {
            AuthScreen(authRepository = authRepository)
        }
        is SessionState.Authenticated -> {
            key(state.session.username) {
                AuthenticatedPortfolioShell(
                    session = state.session,
                    authRepository = authRepository
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedPortfolioShell(
    session: LocalSession,
    authRepository: LocalAuthRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val viewModel: PortfolioViewModel = viewModel(
        key = session.username,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                PortfolioViewModel(
                    repository = LocalPortfolioRepository(app),
                    prefsRepository = NotificationPreferencesRepository(app),
                    currentUserId = session.username
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(session.username) {
        PaymentReminderManager.ensureNotificationChannel(context)
        val prefs = NotificationPreferencesRepository(context).getSnapshot()
        PaymentReminderManager.schedulePeriodicReminderWorker(context, prefs.autoNotificationsEnabled)
        if (prefs.autoNotificationsEnabled) {
            PaymentReminderManager.runImmediateScan(context)
        }
    }

    var showBorrowerSheet by remember { mutableStateOf(false) }
    var editingBorrower by remember { mutableStateOf<Borrower?>(null) }
    var paymentTargetLoan by remember { mutableStateOf<Loan?>(null) }
    var restructureTargetLoan by remember { mutableStateOf<Loan?>(null) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD
    val showTopLevelNav = TopDestination.entries.any { it.route == currentRoute }

    val unreadAlertsCount = (uiState as? UiState.Success<PortfolioData>)?.data?.alerts?.count { !it.readFlag } ?: 0

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars,
            floatingActionButton = {
                if (currentRoute == Routes.DASHBOARD && uiState is UiState.Success<PortfolioData>) {
                    ExtendedFloatingActionButton(
                        onClick = { navController.navigate(Routes.createLoan()) },
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        text = { Text("Nuevo préstamo") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("dashboard_fab_new_loan")
                    )
                }
            },
            bottomBar = {
                if (showTopLevelNav && !useNavigationRail) {
                    NavigationBar {
                        TopDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = { DestinationIcon(dest, selected, unreadAlertsCount) },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useNavigationRail) {
                    NavigationRail {
                        TopDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = { DestinationIcon(dest, selected, unreadAlertsCount) },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                    ) {
                        when (val state = uiState) {
                            is UiState.Loading -> {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    CircularProgressIndicator()
                                }
                            }

                            is UiState.Error -> {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "No se pudo cargar la cartera",
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
                                        )
                                        Button(
                                            onClick = { scope.launch { authRepository.logout() } }
                                        ) {
                                            Text("Volver al acceso")
                                        }
                                    }
                                }
                            }

                            is UiState.Success -> {
                                val data = state.data
                                NavHost(
                                    navController = navController,
                                    startDestination = Routes.DASHBOARD,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    composable(Routes.DASHBOARD) {
                                        DashboardScreen(
                                            managerName = session.displayName,
                                            data = data,
                                            onAddBorrower = {
                                                editingBorrower = null
                                                showBorrowerSheet = true
                                            },
                                            onCreateLoan = {
                                                navController.navigate(Routes.createLoan())
                                            },
                                            onOpenRiskSimulator = { navigateTopLevel(Routes.RISK) },
                                            onOpenAlerts = { navigateTopLevel(Routes.ALERTS) },
                                            onOpenBorrowerDetail = { borrowerId ->
                                                navController.navigate(Routes.borrowerDetail(borrowerId))
                                            },
                                            onOpenLoanDetail = { loanId ->
                                                navController.navigate(Routes.loanDetail(loanId))
                                            },
                                            onRecordPayment = { loan -> paymentTargetLoan = loan },
                                            onDeleteLoan = { loan -> viewModel.deleteLoan(loan.id) },
                                            onSignOut = { scope.launch { authRepository.logout() } }
                                        )
                                    }

                                    composable(
                                        route = Routes.CREATE_LOAN,
                                        arguments = listOf(
                                            navArgument("borrowerId") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            }
                                        )
                                    ) { entry ->
                                        val preselectedId = entry.arguments?.getString("borrowerId")
                                        RegisterLoanScreen(
                                            data = data,
                                            preselectedBorrowerId = preselectedId,
                                            isSubmitting = isSubmitting,
                                            onBack = { navController.popBackStack() },
                                            onRegisterLoan = { existingBorrower, clientName, businessName, phone, principal, rate, freq, terms, disbursedAtMillis, collateral, purpose ->
                                                viewModel.registerNewLoan(
                                                    existingBorrower = existingBorrower,
                                                    clientName = clientName,
                                                    businessName = businessName,
                                                    phone = phone,
                                                    principalAmount = principal,
                                                    interestRatePercent = rate,
                                                    frequency = freq,
                                                    termCount = terms,
                                                    disbursedAtMillis = disbursedAtMillis,
                                                    collateralDescription = collateral,
                                                    purpose = purpose,
                                                    onSuccess = { navController.popBackStack() }
                                                )
                                            }
                                        )
                                    }

                                    composable(Routes.BORROWERS) {
                                        BorrowersScreen(
                                            data = data,
                                            onAddBorrower = {
                                                editingBorrower = null
                                                showBorrowerSheet = true
                                            },
                                            onSelectBorrower = { borrowerId ->
                                                navController.navigate(Routes.borrowerDetail(borrowerId))
                                            }
                                        )
                                    }

                                    composable(Routes.RISK) {
                                        RiskAnalysisScreen(
                                            data = data,
                                            onOpenBorrowerDetail = { borrowerId ->
                                                navController.navigate(Routes.borrowerDetail(borrowerId))
                                            }
                                        )
                                    }

                                    composable(Routes.ALERTS) {
                                        AlertsScreen(
                                            data = data,
                                            isSubmitting = isSubmitting,
                                            onToggleAutoNotifications = { viewModel.setAutoNotificationsEnabled(context, it) },
                                            onChangeLeadDays = { viewModel.setLeadDaysBeforeDue(it) },
                                            onToggleOverdueAlerts = { viewModel.setNotifyOnOverdue(it) },
                                            onChangeCurrency = { viewModel.setCurrencySymbol(it) },
                                            onRunManualScan = { viewModel.runManualReminderScan(context) },
                                            onMarkAlertRead = { viewModel.markAlertRead(it) },
                                            onDeleteAlert = { viewModel.deleteAlert(it) }
                                        )
                                    }

                                    composable(
                                        route = Routes.BORROWER_DETAIL,
                                        arguments = listOf(navArgument("borrowerId") { type = NavType.StringType })
                                    ) { entry ->
                                        val borrowerId = entry.arguments?.getString("borrowerId").orEmpty()
                                        BorrowerDetailScreen(
                                            borrowerId = borrowerId,
                                            data = data,
                                            onBack = { navController.popBackStack() },
                                            onEditBorrower = { borrower ->
                                                editingBorrower = borrower
                                                showBorrowerSheet = true
                                            },
                                            onNewLoan = { borrower ->
                                                navController.navigate(Routes.createLoan(borrower.id))
                                            },
                                            onOpenLoanDetail = { loanId ->
                                                navController.navigate(Routes.loanDetail(loanId))
                                            },
                                            onRecordPayment = { loan -> paymentTargetLoan = loan },
                                            onRestructureLoan = { loan -> restructureTargetLoan = loan },
                                            onDeleteLoan = { loan -> viewModel.deleteLoan(loan.id) },
                                            onDeleteBorrower = { borrower ->
                                                viewModel.deleteBorrower(borrower.id) {
                                                    navController.popBackStack()
                                                }
                                            }
                                        )
                                    }

                                    composable(
                                        route = Routes.LOAN_DETAIL,
                                        arguments = listOf(navArgument("loanId") { type = NavType.StringType })
                                    ) { entry ->
                                        val loanId = entry.arguments?.getString("loanId").orEmpty()
                                        LoanDetailScreen(
                                            loanId = loanId,
                                            data = data,
                                            onBack = { navController.popBackStack() },
                                            onOpenBorrowerDetail = { borrowerId ->
                                                navController.navigate(Routes.borrowerDetail(borrowerId))
                                            },
                                            onRecordPayment = { loan -> paymentTargetLoan = loan },
                                            onRestructureLoan = { loan -> restructureTargetLoan = loan },
                                            onDeleteLoan = { loan ->
                                                viewModel.deleteLoan(loan.id) {
                                                    navController.popBackStack()
                                                }
                                            }
                                        )
                                    }
                                }

                                if (showBorrowerSheet) {
                                    BorrowerFormSheet(
                                        existingBorrower = editingBorrower,
                                        isSubmitting = isSubmitting,
                                        currency = data.preferences.currencySymbol,
                                        onDismiss = {
                                            showBorrowerSheet = false
                                            editingBorrower = null
                                        },
                                        onSave = { name, business, sector, phone, docId, addr, rev, exp, yrs, guarantor, notes ->
                                            viewModel.saveBorrower(
                                                existingId = editingBorrower?.id,
                                                fullName = name,
                                                businessName = business,
                                                sector = sector,
                                                phone = phone,
                                                documentIdNumber = docId,
                                                address = addr,
                                                monthlyRevenue = rev,
                                                monthlyExpenses = exp,
                                                yearsInBusiness = yrs,
                                                hasGuarantor = guarantor,
                                                notes = notes,
                                                onSuccess = {
                                                    showBorrowerSheet = false
                                                    editingBorrower = null
                                                }
                                            )
                                        }
                                    )
                                }

                                val activePaymentLoan = paymentTargetLoan
                                if (activePaymentLoan != null) {
                                    RecordPaymentSheet(
                                        loan = activePaymentLoan,
                                        isSubmitting = isSubmitting,
                                        currency = data.preferences.currencySymbol,
                                        onDismiss = { paymentTargetLoan = null },
                                        onConfirmPayment = { amount, method, note ->
                                            viewModel.recordPayment(
                                                loan = activePaymentLoan,
                                                amount = amount,
                                                method = method,
                                                note = note,
                                                onSuccess = { paymentTargetLoan = null }
                                            )
                                        }
                                    )
                                }

                                val activeRestructureLoan = restructureTargetLoan
                                if (activeRestructureLoan != null) {
                                    RestructureLoanSheet(
                                        loan = activeRestructureLoan,
                                        isSubmitting = isSubmitting,
                                        onDismiss = { restructureTargetLoan = null },
                                        onConfirmRestructure = { extraDays, notePurpose ->
                                            viewModel.restructureLoan(
                                                loan = activeRestructureLoan,
                                                extraDays = extraDays,
                                                notePurpose = notePurpose,
                                                onSuccess = { restructureTargetLoan = null }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DestinationIcon(
    dest: TopDestination,
    selected: Boolean,
    unreadAlertsCount: Int
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest == TopDestination.ALERTS && unreadAlertsCount > 0) {
        BadgedBox(badge = { Badge { Text("$unreadAlertsCount") } }) {
            Icon(imageVector = icon, contentDescription = dest.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = dest.label)
    }
}
