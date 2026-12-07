package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.FinancialEngine
import com.example.domain.engine.LoanRiskAssessment
import com.example.domain.engine.RiskTier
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
import com.example.ui.theme.StatusHighRisk
import com.example.ui.theme.StatusLowRisk
import com.example.ui.theme.StatusMediumRisk
import com.example.ui.viewmodel.PortfolioData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanDetailScreen(
    loanId: String,
    data: PortfolioData,
    onBack: () -> Unit,
    onOpenBorrowerDetail: (String) -> Unit,
    onRecordPayment: (Loan) -> Unit,
    onRestructureLoan: (Loan) -> Unit,
    onDeleteLoan: (Loan) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val loan = data.loans.firstOrNull { it.id == loanId }
    val loanPayments = data.payments.filter { it.loanId == loanId }
    val currency = data.preferences.currencySymbol
    val now = System.currentTimeMillis()
    var showDeleteDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detalle del préstamo") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("loan_detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    if (loan != null) {
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.testTag("loan_detail_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Eliminar préstamo",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        if (loan == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp)
            ) {
                Text("Préstamo no encontrado en la cartera.")
            }
            return@Scaffold
        }

        val assessment = data.loanRiskAssessments[loan.id]
            ?: FinancialEngine.evaluateLoanRisk(loan, loanPayments, now, data.preferences.leadDaysBeforeDue)
        val effectiveStatus = assessment.evaluatedStatus
        val daysUntil = FinancialEngine.daysUntilDue(loan.nextDueDateMillis, now)

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("loan_detail_screen")
        ) {
            // Visual Risk Level Indicator Card
            item {
                LoanRiskLevelCard(assessment = assessment)
            }

            // Financial Overview Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp),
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = loan.borrowerName,
                                    style = MaterialTheme.typography.titleLarge,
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
                            LoanStatusChip(status = effectiveStatus)
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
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
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Pagado",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatCurrency(loan.amountPaid, currency),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                    text = "Cuotas: ${loan.paidInstallments}/${loan.termCount} (${loan.frequencyEnum().displayName})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${(loan.progressFraction() * 100).toInt()}% recuperado",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LoanMetricBox("Capital", formatCurrency(loan.principalAmount, currency), Modifier.weight(1f))
                            LoanMetricBox("Interés", "${loan.interestRatePercent}%", Modifier.weight(0.75f))
                            LoanMetricBox("Cuota", formatCurrency(loan.installmentAmount, currency), Modifier.weight(1f))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LoanMetricBox("Desembolso", formatDateShort(loan.disbursedAtMillis), Modifier.weight(1f))
                            LoanMetricBox(
                                label = "Próximo cobro",
                                value = if (effectiveStatus == LoanStatus.PAGADO) "Liquidado"
                                else "${formatDateShort(loan.nextDueDateMillis)} (${formatDueStatusText(daysUntil)})",
                                modifier = Modifier.weight(1.3f)
                            )
                        }

                        if (loan.purpose.isNotBlank() || loan.collateralDescription.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (loan.purpose.isNotBlank()) {
                                    Text(
                                        text = "Destino: ${loan.purpose}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (loan.collateralDescription.isNotBlank()) {
                                    Text(
                                        text = "Garantía: ${loan.collateralDescription}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { onOpenBorrowerDetail(loan.borrowerId) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("loan_detail_open_borrower")
                        ) {
                            Icon(Icons.Outlined.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Ver ficha completa del cliente")
                        }

                        if (effectiveStatus == LoanStatus.PAGADO) {
                            OutlinedButton(
                                onClick = { showDeleteDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("loan_detail_delete_cancelled_button")
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Eliminar préstamo cancelado")
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        shareCollectionReminder(
                                            context = context,
                                            borrowerName = loan.borrowerName,
                                            businessName = loan.businessName,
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
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("loan_detail_record_payment")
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

            // Payment History Section
            item {
                Text(
                    text = "Historial de pagos del préstamo (${loanPayments.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            if (loanPayments.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Aún no se registran abonos para este préstamo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(loanPayments, key = { it.id }) { payment ->
                    LoanPaymentHistoryItem(payment = payment, currency = currency)
                }
            }
        }

        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text("Eliminar préstamo") },
                text = {
                    Text(
                        "Se eliminará este préstamo de ${formatCurrency(loan.principalAmount, currency)} junto con su historial de abonos y alertas asociadas."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showDeleteDialog = false
                            onDeleteLoan(loan)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("confirm_delete_loan_detail_button")
                    ) {
                        Text("Eliminar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }
}

@Composable
private fun LoanRiskLevelCard(assessment: LoanRiskAssessment) {
    val (tierFg, tierBg) = riskColors(assessment.tier)
    val tiers = listOf(RiskTier.BAJO, RiskTier.MEDIO, RiskTier.ALTO, RiskTier.CRITICO)
    val activeTierIndex = tiers.indexOf(assessment.tier).coerceAtLeast(0)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("loan_risk_level_indicator")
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
                    Surface(
                        color = tierBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (assessment.tier == RiskTier.ALTO || assessment.tier == RiskTier.CRITICO) {
                                    Icons.Outlined.WarningAmber
                                } else {
                                    Icons.Outlined.Shield
                                },
                                contentDescription = "Nivel de riesgo",
                                tint = tierFg,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Nivel de riesgo",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = assessment.tier.label,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = tierFg
                        )
                    }
                }
                RiskBadge(tier = assessment.tier, score = assessment.riskScore)
            }

            // Visual 4-tier segmented gauge bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tiers.forEachIndexed { index, tier ->
                        val segmentColor = when (tier) {
                            RiskTier.BAJO -> StatusLowRisk
                            RiskTier.MEDIO -> StatusMediumRisk
                            RiskTier.ALTO -> StatusHighRisk
                            RiskTier.CRITICO -> StatusCriticalRisk
                        }
                        val filled = index <= activeTierIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (filled) segmentColor else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    tiers.forEach { tier ->
                        Text(
                            text = tier.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (tier == assessment.tier) FontWeight.Bold else FontWeight.Normal,
                            color = if (tier == assessment.tier) tierFg else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LoanMetricBox(
                    label = "Días en atraso",
                    value = if (assessment.daysPastDue == 0) "0 días (al día)"
                    else "${assessment.daysPastDue} día(s) mora",
                    modifier = Modifier.weight(1f)
                )
                LoanMetricBox(
                    label = "Historial de pagos",
                    value = if (assessment.totalPayments == 0) "Sin abonos aún"
                    else "${assessment.onTimePayments}/${assessment.totalPayments} puntuales (${assessment.onTimeRatePercent}%)",
                    modifier = Modifier.weight(1.2f)
                )
            }

            Surface(
                color = tierBg.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = assessment.summaryReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = tierFg,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun LoanMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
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
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LoanPaymentHistoryItem(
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
