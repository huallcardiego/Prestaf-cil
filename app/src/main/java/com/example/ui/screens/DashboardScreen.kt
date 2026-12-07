package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.engine.FinancialEngine
import com.example.domain.engine.RiskTier
import com.example.domain.model.Loan
import com.example.domain.model.LoanStatus
import com.example.ui.components.EmptyPortfolioState
import com.example.ui.components.LoanStatusChip
import com.example.ui.components.RiskBadge
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatDateShort
import com.example.ui.components.formatDueStatusText
import com.example.ui.components.shareCollectionReminder
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientStart
import com.example.ui.theme.StatusCriticalRisk
import com.example.ui.viewmodel.PortfolioData

private enum class ActiveLoanFilter(val label: String) {
    TODOS("Activos"),
    MOROSO("En mora"),
    POR_VENCER("Por vencer"),
    ACTIVO("Al día"),
    CANCELADOS("Cancelados")
}

@Composable
fun DashboardScreen(
    managerName: String,
    data: PortfolioData,
    onAddBorrower: () -> Unit,
    onCreateLoan: () -> Unit,
    onOpenRiskSimulator: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenBorrowerDetail: (String) -> Unit,
    onOpenLoanDetail: (String) -> Unit,
    onRecordPayment: (Loan) -> Unit,
    onDeleteLoan: (Loan) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currency = data.preferences.currencySymbol
    val unreadAlerts = data.alerts.count { !it.readFlag }
    val now = System.currentTimeMillis()
    val firstName = managerName.trim().split(" ").firstOrNull().orEmpty().ifBlank { "Gestor" }

    var selectedFilter by remember { mutableStateOf(ActiveLoanFilter.TODOS) }
    var loanPendingDelete by remember { mutableStateOf<Loan?>(null) }

    val cancelledLoans = remember(data.loans, data.preferences.leadDaysBeforeDue) {
        data.loans.filter { loan ->
            FinancialEngine.effectiveLoanStatus(loan, now, data.preferences.leadDaysBeforeDue) == LoanStatus.PAGADO
        }
    }

    val filteredLoans = remember(data.priorityLoans, cancelledLoans, selectedFilter, data.preferences.leadDaysBeforeDue) {
        if (selectedFilter == ActiveLoanFilter.CANCELADOS) {
            cancelledLoans
        } else {
            data.priorityLoans.filter { loan ->
                val status = FinancialEngine.effectiveLoanStatus(loan, now, data.preferences.leadDaysBeforeDue)
                when (selectedFilter) {
                    ActiveLoanFilter.TODOS -> true
                    ActiveLoanFilter.MOROSO -> status == LoanStatus.MOROSO
                    ActiveLoanFilter.POR_VENCER -> status == LoanStatus.POR_VENCER
                    ActiveLoanFilter.ACTIVO -> status == LoanStatus.ACTIVO || status == LoanStatus.REESTRUCTURADO
                    ActiveLoanFilter.CANCELADOS -> false
                }
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen")
    ) {
        // Header bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = 1.dp,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_prestafacil_logo),
                            contentDescription = "Logo de Prestafácil",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column {
                        Text(
                            text = "Hola, $firstName",
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Prestafácil · Préstamos activos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (unreadAlerts > 0) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onOpenAlerts)
                            .testTag("dashboard_alerts_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Alertas",
                                tint = if (unreadAlerts > 0) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            if (unreadAlerts > 0) {
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "$unreadAlerts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Cerrar sesión"
                        )
                    }
                }
            }
        }

        // Hero Financial Summary Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(HeroGradientStart, HeroGradientEnd)))
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Monto pendiente total",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                            Text(
                                text = formatCurrency(data.summary.totalPendingBalance, currency),
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "En riesgo (PAR)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = "${data.summary.portfolioAtRiskPercent}%",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (data.summary.portfolioAtRiskPercent > 15.0) Color(0xFFFFD180) else Color(0xFFA7F3D0)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroMetricTile(
                            label = "Colocado",
                            value = formatCurrency(data.summary.totalPlacedPrincipal, currency),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricTile(
                            label = "Recuperado",
                            value = formatCurrency(data.summary.totalCollected, currency),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricTile(
                            label = "Activos",
                            value = "${data.summary.activeLoansCount}",
                            modifier = Modifier.weight(0.65f)
                        )
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionCard(
                    icon = Icons.Outlined.PersonAdd,
                    label = "Comerciante",
                    onClick = onAddBorrower,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_borrower")
                )
                QuickActionCard(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    label = "Préstamo",
                    onClick = onCreateLoan,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_loan")
                )
                QuickActionCard(
                    icon = Icons.Outlined.Calculate,
                    label = "Simular riesgo",
                    onClick = onOpenRiskSimulator,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_risk_simulator")
                )
            }
        }

        // Active Loans List Section
        if (data.borrowers.isEmpty()) {
            item {
                EmptyPortfolioState(
                    title = "Tu cartera está lista para iniciar",
                    subtitle = "Registra a tu primer pequeño comerciante o emprendedor para otorgar créditos, ver su monto pendiente y controlar tus cobros.",
                    ctaLabel = "Registrar comerciante",
                    onAction = onAddBorrower
                )
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Préstamos activos (${data.priorityLoans.size})",
                            style = MaterialTheme.typography.titleLarge
                        )
                        RiskBadge(
                            tier = data.summary.averageTier,
                            score = data.summary.averageRiskScore
                        )
                    }

                    if (data.loans.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ActiveLoanFilter.entries) { filter ->
                                val label = if (filter == ActiveLoanFilter.CANCELADOS && cancelledLoans.isNotEmpty()) {
                                    "${filter.label} (${cancelledLoans.size})"
                                } else {
                                    filter.label
                                }
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("loan_filter_${filter.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            if (data.loans.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp)
                        ) {
                            Text(
                                text = "Sin préstamos registrados aún",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Tienes ${data.borrowers.size} comerciante(s) registrado(s). Otorga un nuevo crédito para visualizarlo aquí.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(14.dp))
                            FilledTonalButton(onClick = onCreateLoan) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Otorgar préstamo")
                            }
                        }
                    }
                }
            } else if (filteredLoans.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No hay préstamos en la categoría \"${selectedFilter.label}\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(filteredLoans, key = { it.id }) { loan ->
                    val effectiveStatus = FinancialEngine.effectiveLoanStatus(
                        loan,
                        now,
                        data.preferences.leadDaysBeforeDue
                    )
                    val daysUntil = FinancialEngine.daysUntilDue(loan.nextDueDateMillis, now)
                    val loanRisk = data.loanRiskAssessments[loan.id]

                    ActiveLoanCard(
                        loan = loan,
                        effectiveStatus = effectiveStatus,
                        daysUntil = daysUntil,
                        riskTier = loanRisk?.tier ?: data.assessments[loan.borrowerId]?.tier,
                        riskScore = loanRisk?.riskScore,
                        currency = currency,
                        onOpenDetail = { onOpenLoanDetail(loan.id) },
                        onRecordPayment = { onRecordPayment(loan) },
                        onDeleteCancelledLoan = { loanPendingDelete = loan },
                        onSendReminder = {
                            shareCollectionReminder(
                                context = context,
                                borrowerName = loan.borrowerName,
                                businessName = loan.businessName,
                                loan = loan,
                                currencySymbol = currency
                            )
                        }
                    )
                }
            }
        }
    }

    val targetToDelete = loanPendingDelete
    if (targetToDelete != null) {
        AlertDialog(
            onDismissRequest = { loanPendingDelete = null },
            title = { Text("Eliminar préstamo cancelado") },
            text = {
                Text(
                    "Se eliminará el préstamo liquidado de ${targetToDelete.borrowerName} por ${formatCurrency(targetToDelete.principalAmount, currency)} junto con su historial de abonos."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        loanPendingDelete = null
                        onDeleteLoan(targetToDelete)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_cancelled_loan_button")
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { loanPendingDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.13f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionCard(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActiveLoanCard(
    loan: Loan,
    effectiveStatus: LoanStatus,
    daysUntil: Int,
    riskTier: RiskTier?,
    riskScore: Int?,
    currency: String,
    onOpenDetail: () -> Unit,
    onRecordPayment: () -> Unit,
    onDeleteCancelledLoan: () -> Unit,
    onSendReminder: () -> Unit
) {
    val initials = remember(loan.borrowerName) {
        loan.borrowerName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "CL" }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail)
            .testTag("active_loan_card_${loan.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            // Client Name & Status Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = loan.borrowerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = loan.businessName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                LoanStatusChip(status = effectiveStatus)
            }

            // Prominent Pending Balance & Next Installment Box
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Monto pendiente",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatCurrency(loan.remainingBalance(), currency),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        if (effectiveStatus == LoanStatus.PAGADO) {
                            Text(
                                text = "${loan.termCount}/${loan.termCount} cuotas pagadas",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Préstamo cancelado",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = "Cuota ${loan.paidInstallments + 1}/${loan.termCount} • ${formatCurrency(loan.installmentAmount, currency)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${formatDueStatusText(daysUntil)} • ${formatDateShort(loan.nextDueDateMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (daysUntil < 0) StatusCriticalRisk else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Repayment Progress & Risk Tier
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(
                    progress = { loan.progressFraction() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pagado ${formatCurrency(loan.amountPaid, currency)} de ${formatCurrency(loan.totalPayable, currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (riskTier != null) {
                        RiskBadge(tier = riskTier, score = riskScore)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            // Quick Action Buttons
            if (effectiveStatus == LoanStatus.PAGADO) {
                OutlinedButton(
                    onClick = onDeleteCancelledLoan,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delete_cancelled_loan_${loan.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Eliminar préstamo cancelado")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSendReminder,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Recordar", maxLines = 1)
                    }
                    Button(
                        onClick = onRecordPayment,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Payments,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Cobrar", maxLines = 1)
                    }
                }
            }
        }
    }
}
