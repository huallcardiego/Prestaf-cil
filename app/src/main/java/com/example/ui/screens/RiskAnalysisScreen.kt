package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.engine.FinancialEngine
import com.example.domain.engine.RiskTier
import com.example.domain.model.Borrower
import com.example.domain.model.PaymentFrequency
import com.example.ui.components.PortfolioGaugeCanvas
import com.example.ui.components.RiskBadge
import com.example.ui.components.SectorExposureChart
import com.example.ui.components.formatCurrency
import com.example.ui.theme.StatusCriticalRisk
import com.example.ui.theme.StatusLowRisk
import com.example.ui.viewmodel.PortfolioData

@Composable
fun RiskAnalysisScreen(
    data: PortfolioData,
    onOpenBorrowerDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = data.preferences.currencySymbol
    val watchlist = remember(data.borrowers, data.assessments) {
        data.borrowers
            .mapNotNull { borrower ->
                val assessment = data.assessments[borrower.id] ?: return@mapNotNull null
                borrower to assessment
            }
            .filter { (_, assessment) ->
                assessment.tier == RiskTier.ALTO || assessment.tier == RiskTier.CRITICO || assessment.maxOverdueDays > 0
            }
            .sortedByDescending { it.second.riskScore }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Column {
                Text(
                    text = "Análisis de Riesgo Financiero",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Evaluación integral de morosidad, capacidad de pago y exposición",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Portfolio Risk Gauge Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    PortfolioGaugeCanvas(
                        riskScore = data.summary.averageRiskScore,
                        tier = data.summary.averageTier
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        RiskStatLine(
                            label = "Cartera en riesgo (PAR)",
                            value = "${data.summary.portfolioAtRiskPercent}%",
                            highlight = data.summary.portfolioAtRiskPercent > 15.0
                        )
                        RiskStatLine(
                            label = "Saldo vencido",
                            value = formatCurrency(data.summary.overdueBalance, currency),
                            highlight = data.summary.overdueBalance > 0.0
                        )
                        RiskStatLine(
                            label = "Créditos en mora",
                            value = "${data.summary.overdueLoansCount} de ${data.summary.activeLoansCount}",
                            highlight = data.summary.overdueLoansCount > 0
                        )
                        RiskStatLine(
                            label = "Por vencer pronto",
                            value = "${data.summary.dueSoonLoansCount}",
                            highlight = false
                        )
                    }
                }
            }
        }

        // Sector Exposure Chart
        if (data.summary.sectorExposures.isNotEmpty()) {
            item {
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
                        Text(
                            text = "Exposición de capital por rubro",
                            style = MaterialTheme.typography.titleMedium
                        )
                        SectorExposureChart(
                            exposures = data.summary.sectorExposures,
                            currencySymbol = currency
                        )
                    }
                }
            }
        }

        // Watchlist Section
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = if (watchlist.isEmpty()) StatusLowRisk else StatusCriticalRisk
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Vigilancia prioritaria (${watchlist.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }

        if (watchlist.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (data.borrowers.isEmpty()) {
                            "Registra comerciantes y créditos para monitorear su nivel de riesgo aquí."
                        } else {
                            "Excelente: ningún comerciante presenta riesgo alto ni mora activa en este momento."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(watchlist, key = { it.first.id }) { (borrower, assessment) ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenBorrowerDetail(borrower.id) }
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(borrower.fullName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    borrower.businessName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            RiskBadge(tier = assessment.tier, score = assessment.riskScore)
                        }
                        Text(
                            text = assessment.recommendations.firstOrNull() ?: assessment.tier.guidance,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Pre-Approval Risk & Installment Simulator
        item {
            RiskSimulatorCard(
                borrowers = data.borrowers,
                loans = data.loans,
                payments = data.payments,
                currency = currency
            )
        }
    }
}

@Composable
private fun RiskStatLine(
    label: String,
    value: String,
    highlight: Boolean
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (highlight) StatusCriticalRisk else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun RiskSimulatorCard(
    borrowers: List<Borrower>,
    loans: List<com.example.domain.model.Loan>,
    payments: List<com.example.domain.model.LoanPayment>,
    currency: String
) {
    var selectedBorrowerId by remember(borrowers) { mutableStateOf(borrowers.firstOrNull()?.id) }
    var customRevenueText by remember { mutableStateOf("3500") }
    var customExpenseText by remember { mutableStateOf("1800") }
    var amountText by remember { mutableStateOf("1200") }
    var rateText by remember { mutableStateOf("12") }
    var termText by remember { mutableStateOf("8") }
    var frequency by remember { mutableStateOf(PaymentFrequency.SEMANAL) }

    val selectedBorrower = borrowers.firstOrNull { it.id == selectedBorrowerId }
    val principal = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val rate = rateText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val terms = termText.toIntOrNull()?.coerceIn(1, 365) ?: 1
    val now = System.currentTimeMillis()

    val calc = remember(principal, rate, frequency, terms, now) {
        FinancialEngine.calculateLoanSchedule(principal, rate, frequency, terms, now)
    }

    val simulatedAssessment = remember(
        selectedBorrower,
        customRevenueText,
        customExpenseText,
        calc,
        loans,
        payments
    ) {
        val targetBorrower = selectedBorrower ?: Borrower(
            id = "sim",
            fullName = "Simulación",
            businessName = "Evaluación previa",
            monthlyRevenue = customRevenueText.toDoubleOrNull() ?: 0.0,
            monthlyExpenses = customExpenseText.toDoubleOrNull() ?: 0.0,
            yearsInBusiness = 2L,
            hasGuarantor = false
        )
        FinancialEngine.evaluateBorrowerRisk(
            borrower = targetBorrower,
            borrowerLoans = if (selectedBorrower != null) loans.filter { it.borrowerId == selectedBorrower.id } else emptyList(),
            borrowerPayments = if (selectedBorrower != null) payments.filter { it.borrowerId == selectedBorrower.id } else emptyList(),
            nowMillis = now,
            simulatedMonthlyBurden = calc.monthlyDebtBurden,
            simulatedPrincipal = principal
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("risk_simulator_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Calculate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Simulador pre-aprobación", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Calcula cuota y proyección de riesgo antes de desembolsar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (borrowers.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(borrowers, key = { it.id }) { b ->
                        FilterChip(
                            selected = b.id == selectedBorrowerId,
                            onClick = { selectedBorrowerId = b.id },
                            label = { Text(b.fullName) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedBorrowerId == null,
                            onClick = { selectedBorrowerId = null },
                            label = { Text("Prospecto nuevo") }
                        )
                    }
                }
            }

            if (selectedBorrower == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customRevenueText,
                        onValueChange = { customRevenueText = it },
                        label = { Text("Ventas/mes ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customExpenseText,
                        onValueChange = { customExpenseText = it },
                        label = { Text("Gastos/mes ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Capital ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("Interés (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.75f)
                )
                OutlinedTextField(
                    value = termText,
                    onValueChange = { termText = it },
                    label = { Text("Cuotas") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.65f)
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PaymentFrequency.entries) { freq ->
                    FilterChip(
                        selected = frequency == freq,
                        onClick = { frequency = freq },
                        label = { Text(freq.displayName) }
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Cuota estimada", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = formatCurrency(calc.installmentAmount, currency),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        RiskBadge(tier = simulatedAssessment.tier, score = simulatedAssessment.riskScore)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Total a pagar: ${formatCurrency(calc.totalPayable, currency)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "DTI proyectado: ${simulatedAssessment.debtToSurplusRatioPercent}%",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = simulatedAssessment.tier.guidance,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
