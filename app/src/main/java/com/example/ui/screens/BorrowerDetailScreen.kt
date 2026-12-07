package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.engine.BorrowerRiskAssessment
import com.example.domain.engine.FinancialEngine
import com.example.domain.model.Borrower
import com.example.domain.model.Loan
import com.example.domain.model.LoanPayment
import com.example.domain.model.LoanStatus
import com.example.ui.components.LoanStatusChip
import com.example.ui.components.RiskBadge
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatDateShort
import com.example.ui.components.formatDueStatusText
import com.example.ui.components.riskColors
import com.example.ui.components.shareCollectionReminder
import com.example.ui.theme.StatusCriticalRisk
import com.example.ui.theme.StatusLowRisk
import com.example.ui.viewmodel.PortfolioData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BorrowerDetailScreen(
    borrowerId: String,
    data: PortfolioData,
    onBack: () -> Unit,
    onEditBorrower: (Borrower) -> Unit,
    onNewLoan: (Borrower) -> Unit,
    onOpenLoanDetail: (String) -> Unit,
    onRecordPayment: (Loan) -> Unit,
    onRestructureLoan: (Loan) -> Unit,
    onDeleteLoan: (Loan) -> Unit,
    onDeleteBorrower: (Borrower) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val borrower = data.borrowers.firstOrNull { it.id == borrowerId }
    val assessment = data.assessments[borrowerId]
    val loans = data.loans.filter { it.borrowerId == borrowerId }
    val payments = data.payments.filter { it.borrowerId == borrowerId }
    val currency = data.preferences.currencySymbol
    val now = System.currentTimeMillis()
    var loanPendingDelete by remember { mutableStateOf<Loan?>(null) }
    var showDeleteBorrowerDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(borrower?.fullName ?: "Detalle de comerciante") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    if (borrower != null) {
                        IconButton(
                            onClick = { onEditBorrower(borrower) },
                            modifier = Modifier.testTag("edit_borrower_button")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Editar comerciante")
                        }
                        IconButton(
                            onClick = { showDeleteBorrowerDialog = true },
                            modifier = Modifier.testTag("delete_borrower_button")
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Eliminar comerciante",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        if (borrower == null || assessment == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp)
            ) {
                Text("Comerciante no encontrado en la cartera.")
            }
            return@Scaffold
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Merchant Profile Header
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(borrower.businessName, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "${borrower.sectorEnum().displayName} • ${borrower.yearsInBusiness} año(s) de actividad",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            RiskBadge(tier = assessment.tier, score = assessment.riskScore)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricMiniBox("Ingresos/mes", formatCurrency(borrower.monthlyRevenue, currency), Modifier.weight(1f))
                            MetricMiniBox("Margen neto", formatCurrency(borrower.netMonthlyMargin(), currency), Modifier.weight(1f))
                            MetricMiniBox("Cupo sugerido", formatCurrency(assessment.suggestedCreditLimit, currency), Modifier.weight(1f))
                        }

                        if (borrower.address.isNotBlank() || borrower.documentIdNumber.isNotBlank()) {
                            Text(
                                text = listOfNotNull(
                                    borrower.documentIdNumber.takeIf { it.isNotBlank() }?.let { "Doc: $it" },
                                    borrower.address.takeIf { it.isNotBlank() },
                                    "Tel: ${borrower.phone}"
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Button(
                            onClick = { onNewLoan(borrower) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("detail_new_loan_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Otorgar nuevo préstamo")
                        }
                    }
                }
            }

            // Risk Factor Breakdown Card
            item {
                BorrowerRiskCard(assessment = assessment)
            }

            // Loans Section
            item {
                Text(
                    text = "Préstamos (${loans.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            if (loans.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Este comerciante aún no tiene préstamos registrados.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(loans, key = { it.id }) { loan ->
                    val effectiveStatus = FinancialEngine.effectiveLoanStatus(
                        loan,
                        now,
                        data.preferences.leadDaysBeforeDue
                    )
                    val daysUntil = FinancialEngine.daysUntilDue(loan.nextDueDateMillis, now)

                    val loanRisk = data.loanRiskAssessments[loan.id]

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenLoanDetail(loan.id) }
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Capital ${formatCurrency(loan.principalAmount, currency)} (${loan.interestRatePercent}%)",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${loan.frequencyEnum().displayName} • ${loan.paidInstallments}/${loan.termCount} cuotas",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (loanRisk != null) {
                                        RiskBadge(tier = loanRisk.tier, score = loanRisk.riskScore)
                                    }
                                    LoanStatusChip(status = effectiveStatus)
                                    IconButton(
                                        onClick = { loanPendingDelete = loan },
                                        modifier = Modifier.testTag("delete_loan_${loan.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Eliminar préstamo",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            LinearProgressIndicator(
                                progress = { loan.progressFraction() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Pagado: ${formatCurrency(loan.amountPaid, currency)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = "Saldo: ${formatCurrency(loan.remainingBalance(), currency)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (effectiveStatus == LoanStatus.PAGADO) {
                                OutlinedButton(
                                    onClick = { loanPendingDelete = loan },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("borrower_detail_delete_cancelled_${loan.id}")
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Eliminar préstamo cancelado")
                                }
                            } else {
                                Text(
                                    text = "Próxima cuota (${formatCurrency(loan.installmentAmount, currency)}): ${formatDueStatusText(daysUntil)} • ${formatDateShort(loan.nextDueDateMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (daysUntil < 0) StatusCriticalRisk else MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            shareCollectionReminder(
                                                context = context,
                                                borrowerName = borrower.fullName,
                                                businessName = borrower.businessName,
                                                loan = loan,
                                                currencySymbol = currency
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.Send, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Recordar", maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = { onRestructureLoan(loan) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.EventRepeat, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Prórroga", maxLines = 1)
                                    }
                                    Button(
                                        onClick = { onRecordPayment(loan) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Payments, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Cobrar", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Payment History Ledger
            item {
                Text(
                    text = "Historial de abonos (${payments.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            if (payments.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Sin abonos registrados todavía.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(payments, key = { it.id }) { payment ->
                    PaymentHistoryRow(payment = payment, currency = currency)
                }
            }
        }

        val targetLoanToDelete = loanPendingDelete
        if (targetLoanToDelete != null) {
            AlertDialog(
                onDismissRequest = { loanPendingDelete = null },
                title = { Text("Eliminar préstamo") },
                text = {
                    Text(
                        "Se eliminará este préstamo de ${formatCurrency(targetLoanToDelete.principalAmount, currency)} junto con su historial de abonos y alertas asociadas en la base de datos local."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            loanPendingDelete = null
                            onDeleteLoan(targetLoanToDelete)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("confirm_delete_loan_button")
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

        if (showDeleteBorrowerDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteBorrowerDialog = false },
                title = { Text("Eliminar comerciante") },
                text = {
                    Text(
                        "¿Deseas eliminar a ${borrower.fullName} y todos sus préstamos y abonos registrados?"
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showDeleteBorrowerDialog = false
                            onDeleteBorrower(borrower)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("confirm_delete_borrower_button")
                    ) {
                        Text("Eliminar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteBorrowerDialog = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }
}

@Composable
private fun MetricMiniBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BorrowerRiskCard(assessment: BorrowerRiskAssessment) {
    val (tierColor, _) = riskColors(assessment.tier)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = tierColor
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Análisis de riesgo financiero",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = "Puntaje ${assessment.riskScore}/100",
                    style = MaterialTheme.typography.labelLarge,
                    color = tierColor
                )
            }

            assessment.factors.forEach { factor ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(factor.name, style = MaterialTheme.typography.labelMedium)
                        Text(
                            "${factor.points}/${factor.maxPoints} pts riesgo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { factor.ratio },
                        color = if (factor.ratio > 0.65f) StatusCriticalRisk else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Text(
                        text = factor.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text(
                        text = "Recomendaciones para el gestor",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    assessment.recommendations.forEach { rec ->
                        Text(
                            text = "• $rec",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentHistoryRow(
    payment: LoanPayment,
    currency: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Cuota #${payment.installmentNumber} • ${payment.methodEnum().displayName}",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = formatDateShort(payment.paidAtMillis) +
                        if (payment.paidOnTime) " • Puntual" else " • ${payment.daysLate} día(s) tarde",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (payment.paidOnTime) StatusLowRisk else StatusCriticalRisk
                )
                if (payment.note.isNotBlank()) {
                    Text(
                        text = payment.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = formatCurrency(payment.amount, currency),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
