package com.example.domain.engine

import com.example.domain.model.Borrower
import com.example.domain.model.Loan
import com.example.domain.model.LoanPayment
import com.example.domain.model.LoanStatus
import com.example.domain.model.PaymentFrequency
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class RiskTier(val label: String, val shortLabel: String, val guidance: String) {
    BAJO("Riesgo Bajo", "Bajo", "Cliente confiable; elegible para renovación preferencial."),
    MEDIO("Riesgo Moderado", "Moderado", "Mantener recordatorios preventivos antes de cada cuota."),
    ALTO("Riesgo Alto", "Alto", "Reforzar seguimiento semanal y evitar ampliar exposición."),
    CRITICO("Riesgo Crítico", "Crítico", "Requiere gestión inmediata de cobro o reestructuración.")
}

data class LoanCalculation(
    val principal: Double,
    val totalInterest: Double,
    val totalPayable: Double,
    val installmentAmount: Double,
    val firstDueDateMillis: Long,
    val monthlyDebtBurden: Double
)

data class RiskFactorBreakdown(
    val name: String,
    val points: Int,
    val maxPoints: Int,
    val detail: String
) {
    val ratio: Float get() = if (maxPoints == 0) 0f else (points.toFloat() / maxPoints.toFloat()).coerceIn(0f, 1f)
}

data class BorrowerRiskAssessment(
    val borrowerId: String,
    val riskScore: Int, // 0..100 (lower = safer)
    val reliabilityScore: Int, // 100 - riskScore
    val tier: RiskTier,
    val monthlyDebtLoad: Double,
    val debtToSurplusRatioPercent: Int,
    val onTimePaymentRatePercent: Int,
    val activeExposure: Double,
    val maxOverdueDays: Int,
    val suggestedCreditLimit: Double,
    val factors: List<RiskFactorBreakdown>,
    val recommendations: List<String>
)

data class LoanRiskAssessment(
    val loanId: String,
    val riskScore: Int, // 0..100 (higher = higher risk)
    val tier: RiskTier,
    val evaluatedStatus: LoanStatus,
    val daysPastDue: Int,
    val totalPayments: Int,
    val onTimePayments: Int,
    val latePayments: Int,
    val onTimeRatePercent: Int,
    val maxHistoricalDaysLate: Long,
    val dueUrgencyPoints: Int,
    val paymentHistoryPoints: Int,
    val summaryReason: String
)

data class SectorExposure(
    val sectorName: String,
    val totalPending: Double,
    val loanCount: Int,
    val overdueCount: Int
)

data class PortfolioRiskSummary(
    val totalPlacedPrincipal: Double,
    val totalCollected: Double,
    val totalPendingBalance: Double,
    val overdueBalance: Double,
    val portfolioAtRiskPercent: Double,
    val activeLoansCount: Int,
    val overdueLoansCount: Int,
    val dueSoonLoansCount: Int,
    val paidLoansCount: Int,
    val averageRiskScore: Int,
    val averageTier: RiskTier,
    val lowRiskCount: Int,
    val mediumRiskCount: Int,
    val highRiskCount: Int,
    val criticalRiskCount: Int,
    val sectorExposures: List<SectorExposure>
)

object FinancialEngine {

    private val DAY_MS = TimeUnit.DAYS.toMillis(1)

    fun roundCurrency(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    fun calculateLoanSchedule(
        principal: Double,
        interestRatePercent: Double,
        frequency: PaymentFrequency,
        termCount: Int,
        disbursedAtMillis: Long
    ): LoanCalculation {
        val safePrincipal = principal.coerceAtLeast(0.0)
        val safeRate = interestRatePercent.coerceAtLeast(0.0)
        val safeTerms = termCount.coerceAtLeast(1)

        val totalInterest = roundCurrency(safePrincipal * (safeRate / 100.0))
        val totalPayable = roundCurrency(safePrincipal + totalInterest)
        val installment = roundCurrency(totalPayable / safeTerms.toDouble())
        val firstDue = disbursedAtMillis + frequency.intervalDays * DAY_MS
        val monthlyBurden = roundCurrency(installment * frequency.installmentsPerMonth)

        return LoanCalculation(
            principal = safePrincipal,
            totalInterest = totalInterest,
            totalPayable = totalPayable,
            installmentAmount = installment,
            firstDueDateMillis = firstDue,
            monthlyDebtBurden = monthlyBurden
        )
    }

    fun computeNextDueDate(
        currentDueMillis: Long,
        frequency: PaymentFrequency
    ): Long = currentDueMillis + frequency.intervalDays * DAY_MS

    fun daysUntilDue(dueDateMillis: Long, nowMillis: Long): Int {
        val diff = dueDateMillis - nowMillis
        return if (diff >= 0L) {
            (diff / DAY_MS).toInt()
        } else {
            -(((-diff) + DAY_MS - 1L) / DAY_MS).toInt()
        }
    }

    fun effectiveLoanStatus(loan: Loan, nowMillis: Long, leadDays: Int = 2): LoanStatus {
        val persisted = loan.statusEnum()
        if (persisted == LoanStatus.PAGADO || loan.remainingBalance() <= 0.01) {
            return LoanStatus.PAGADO
        }
        val daysLeft = daysUntilDue(loan.nextDueDateMillis, nowMillis)
        return when {
            daysLeft < 0 -> LoanStatus.MOROSO
            daysLeft <= leadDays -> LoanStatus.POR_VENCER
            persisted == LoanStatus.REESTRUCTURADO -> LoanStatus.REESTRUCTURADO
            else -> LoanStatus.ACTIVO
        }
    }

    fun evaluateBorrowerRisk(
        borrower: Borrower,
        borrowerLoans: List<Loan>,
        borrowerPayments: List<LoanPayment>,
        nowMillis: Long,
        simulatedMonthlyBurden: Double = 0.0,
        simulatedPrincipal: Double = 0.0
    ): BorrowerRiskAssessment {
        val activeLoans = borrowerLoans.filter { it.statusEnum() != LoanStatus.PAGADO && it.remainingBalance() > 0.01 }

        val activeMonthlyLoad = activeLoans.sumOf { loan ->
            loan.installmentAmount * loan.frequencyEnum().installmentsPerMonth
        } + simulatedMonthlyBurden

        val activeExposure = activeLoans.sumOf { it.remainingBalance() } + simulatedPrincipal
        val netSurplus = borrower.netMonthlyMargin()

        // 1. Capacidad de pago / DTI sobre excedente neto (max 30 pts)
        val dtiRatio = when {
            activeMonthlyLoad <= 0.0 -> 0.0
            netSurplus <= 0.0 -> 1.5
            else -> activeMonthlyLoad / netSurplus
        }
        val dtiPercent = (dtiRatio * 100.0).roundToInt().coerceIn(0, 200)
        val dtiPoints = when {
            activeMonthlyLoad <= 0.0 -> 4
            netSurplus <= 0.0 -> 30
            dtiRatio <= 0.25 -> 5
            dtiRatio <= 0.45 -> 12
            dtiRatio <= 0.65 -> 20
            dtiRatio <= 0.85 -> 26
            else -> 30
        }
        val dtiDetail = when {
            netSurplus <= 0.0 -> "Sin margen mensual positivo (ingresos <= egresos)"
            activeMonthlyLoad <= 0.0 -> "Sin carga de cuotas activa actualmente"
            else -> "Cuotas equivalen al $dtiPercent% del excedente neto mensual"
        }

        // 2. Puntualidad histórica y mora vigente (max 30 pts)
        val totalPayments = borrowerPayments.size
        val onTimePayments = borrowerPayments.count { it.paidOnTime }
        val onTimeRate = if (totalPayments == 0) 100 else ((onTimePayments * 100.0) / totalPayments).roundToInt()

        val maxOverdue = activeLoans.maxOfOrNull { loan ->
            val d = daysUntilDue(loan.nextDueDateMillis, nowMillis)
            if (d < 0) -d else 0
        } ?: 0

        val lateHistoryPenalty = if (totalPayments == 0) {
            8 // Incertidumbre inicial por falta de historial
        } else {
            val lateRatio = 1.0 - (onTimePayments.toDouble() / totalPayments.toDouble())
            (lateRatio * 16.0).roundToInt()
        }
        val currentOverduePenalty = when {
            maxOverdue == 0 -> 0
            maxOverdue <= 3 -> 6
            maxOverdue <= 10 -> 10
            else -> 14
        }
        val punctualityPoints = (lateHistoryPenalty + currentOverduePenalty).coerceIn(0, 30)
        val punctualityDetail = when {
            maxOverdue > 0 -> "Presenta $maxOverdue día(s) de atraso activo • Puntualidad histórica $onTimeRate%"
            totalPayments == 0 -> "Cliente sin historial previo de abonos registrados"
            else -> "$onTimePayments de $totalPayments pagos realizados a tiempo ($onTimeRate%)"
        }

        // 3. Exposición vs Capacidad Mensual (max 15 pts)
        val exposureToRevenue = if (borrower.monthlyRevenue <= 0.0) {
            if (activeExposure > 0.0) 3.0 else 0.5
        } else {
            activeExposure / borrower.monthlyRevenue
        }
        val exposurePoints = when {
            activeExposure <= 0.0 -> 2
            exposureToRevenue <= 0.6 -> 4
            exposureToRevenue <= 1.2 -> 8
            exposureToRevenue <= 2.0 -> 12
            else -> 15
        }
        val exposureDetail = if (borrower.monthlyRevenue > 0.0) {
            "Exposición de ${(exposureToRevenue * 100).roundToInt()}% respecto a ventas mensuales"
        } else {
            "Ventas mensuales no declaradas frente a saldo vigente"
        }

        // 4. Antigüedad y estabilidad del negocio (max 15 pts)
        val baseTenurePoints = when {
            borrower.yearsInBusiness >= 5L -> 2
            borrower.yearsInBusiness >= 3L -> 5
            borrower.yearsInBusiness >= 1L -> 9
            else -> 13
        }
        val sectorAdjustment = borrower.sectorEnum().resilienceBonus
        val stabilityPoints = (baseTenurePoints + (4 - sectorAdjustment)).coerceIn(2, 15)
        val stabilityDetail = "${borrower.yearsInBusiness} año(s) de antigüedad en ${borrower.sectorEnum().displayName}"

        // 5. Respaldo y garantías (max 10 pts)
        val hasCollateralOnLoans = activeLoans.any { it.collateralDescription.isNotBlank() }
        val guaranteePoints = when {
            borrower.hasGuarantor && hasCollateralOnLoans -> 1
            borrower.hasGuarantor || hasCollateralOnLoans -> 4
            else -> 10
        }
        val guaranteeDetail = when {
            borrower.hasGuarantor && hasCollateralOnLoans -> "Cuenta con aval y garantía registrada"
            borrower.hasGuarantor -> "Cuenta con aval solidario registrado"
            hasCollateralOnLoans -> "Respaldo de garantía en préstamo activo"
            else -> "Sin aval ni garantía física registrada"
        }

        val totalScore = (dtiPoints + punctualityPoints + exposurePoints + stabilityPoints + guaranteePoints)
            .coerceIn(0, 100)

        val tier = tierFromScore(totalScore)

        val suggestedLimit = if (netSurplus <= 0.0) {
            0.0
        } else {
            val multiplier = when (tier) {
                RiskTier.BAJO -> 2.8
                RiskTier.MEDIO -> 1.8
                RiskTier.ALTO -> 0.9
                RiskTier.CRITICO -> 0.0
            }
            roundCurrency(netSurplus * multiplier)
        }

        val recommendations = buildList {
            if (maxOverdue > 0) {
                add("Priorizar cobro inmediato ($maxOverdue días en mora) o acordar reestructuración.")
            }
            if (dtiRatio > 0.55) {
                add("La cuota supera el 55% del margen libre; evitar nuevos desembolsos hasta amortizar.")
            }
            if (!borrower.hasGuarantor && !hasCollateralOnLoans) {
                add("Solicitar aval o garantía prendaria para próximos créditos.")
            }
            if (totalPayments >= 3 && onTimeRate >= 90 && maxOverdue == 0) {
                add("Excelente disciplina de pago; elegible para tasa preferencial o ampliación.")
            }
            if (isEmpty()) {
                add(tier.guidance)
            }
        }

        return BorrowerRiskAssessment(
            borrowerId = borrower.id,
            riskScore = totalScore,
            reliabilityScore = 100 - totalScore,
            tier = tier,
            monthlyDebtLoad = roundCurrency(activeMonthlyLoad),
            debtToSurplusRatioPercent = dtiPercent,
            onTimePaymentRatePercent = onTimeRate,
            activeExposure = roundCurrency(activeExposure),
            maxOverdueDays = maxOverdue,
            suggestedCreditLimit = suggestedLimit,
            factors = listOf(
                RiskFactorBreakdown("Capacidad de pago (DTI)", dtiPoints, 30, dtiDetail),
                RiskFactorBreakdown("Puntualidad y mora", punctualityPoints, 30, punctualityDetail),
                RiskFactorBreakdown("Exposición de capital", exposurePoints, 15, exposureDetail),
                RiskFactorBreakdown("Estabilidad del negocio", stabilityPoints, 15, stabilityDetail),
                RiskFactorBreakdown("Aval y garantías", guaranteePoints, 10, guaranteeDetail)
            ),
            recommendations = recommendations
        )
    }

    fun evaluatePortfolioRisk(
        borrowers: List<Borrower>,
        loans: List<Loan>,
        assessments: Map<String, BorrowerRiskAssessment>,
        nowMillis: Long,
        leadDays: Int = 2
    ): PortfolioRiskSummary {
        val totalPlaced = roundCurrency(loans.sumOf { it.principalAmount })
        val totalCollected = roundCurrency(loans.sumOf { it.amountPaid })
        val unpaidLoans = loans.filter { effectiveLoanStatus(it, nowMillis, leadDays) != LoanStatus.PAGADO }
        val totalPending = roundCurrency(unpaidLoans.sumOf { it.remainingBalance() })

        val overdueLoans = unpaidLoans.filter { effectiveLoanStatus(it, nowMillis, leadDays) == LoanStatus.MOROSO }
        val dueSoonLoans = unpaidLoans.filter { effectiveLoanStatus(it, nowMillis, leadDays) == LoanStatus.POR_VENCER }
        val paidLoansCount = loans.count { effectiveLoanStatus(it, nowMillis, leadDays) == LoanStatus.PAGADO }

        val overdueBalance = roundCurrency(overdueLoans.sumOf { it.remainingBalance() })
        val parPercent = if (totalPending <= 0.0) 0.0 else roundCurrency((overdueBalance / totalPending) * 100.0)

        val avgScore = if (assessments.isEmpty()) 0 else assessments.values.map { it.riskScore }.average().roundToInt()

        val borrowerMap = borrowers.associateBy { it.id }
        val sectorGroups = unpaidLoans.groupBy { loan ->
            borrowerMap[loan.borrowerId]?.sectorEnum()?.displayName ?: "Comercio / Bodega"
        }
        val sectorExposures = sectorGroups.map { (sector, sectorLoans) ->
            SectorExposure(
                sectorName = sector,
                totalPending = roundCurrency(sectorLoans.sumOf { it.remainingBalance() }),
                loanCount = sectorLoans.size,
                overdueCount = sectorLoans.count { effectiveLoanStatus(it, nowMillis, leadDays) == LoanStatus.MOROSO }
            )
        }.sortedByDescending { it.totalPending }

        return PortfolioRiskSummary(
            totalPlacedPrincipal = totalPlaced,
            totalCollected = totalCollected,
            totalPendingBalance = totalPending,
            overdueBalance = overdueBalance,
            portfolioAtRiskPercent = parPercent,
            activeLoansCount = unpaidLoans.size,
            overdueLoansCount = overdueLoans.size,
            dueSoonLoansCount = dueSoonLoans.size,
            paidLoansCount = paidLoansCount,
            averageRiskScore = avgScore,
            averageTier = tierFromScore(avgScore),
            lowRiskCount = assessments.values.count { it.tier == RiskTier.BAJO },
            mediumRiskCount = assessments.values.count { it.tier == RiskTier.MEDIO },
            highRiskCount = assessments.values.count { it.tier == RiskTier.ALTO },
            criticalRiskCount = assessments.values.count { it.tier == RiskTier.CRITICO },
            sectorExposures = sectorExposures
        )
    }

    fun evaluateLoanRisk(
        loan: Loan,
        loanPayments: List<LoanPayment>,
        nowMillis: Long,
        leadDays: Int = 2
    ): LoanRiskAssessment {
        val status = effectiveLoanStatus(loan, nowMillis, leadDays)
        val totalPayments = loanPayments.size
        val onTimePayments = loanPayments.count { it.paidOnTime }
        val latePayments = totalPayments - onTimePayments
        val onTimeRate = if (totalPayments == 0) 100 else ((onTimePayments * 100.0) / totalPayments).roundToInt()
        val maxHistLate = loanPayments.maxOfOrNull { it.daysLate.coerceAtLeast(0L) } ?: 0L

        if (status == LoanStatus.PAGADO) {
            return LoanRiskAssessment(
                loanId = loan.id,
                riskScore = 0,
                tier = RiskTier.BAJO,
                evaluatedStatus = LoanStatus.PAGADO,
                daysPastDue = 0,
                totalPayments = totalPayments,
                onTimePayments = onTimePayments,
                latePayments = latePayments,
                onTimeRatePercent = onTimeRate,
                maxHistoricalDaysLate = maxHistLate,
                dueUrgencyPoints = 0,
                paymentHistoryPoints = 0,
                summaryReason = "Préstamo liquidado al 100%; sin saldo ni riesgo pendiente."
            )
        }

        val daysLeft = daysUntilDue(loan.nextDueDateMillis, nowMillis)
        val daysPastDue = if (daysLeft < 0) -daysLeft else 0

        // 1. Días de atraso / urgencia de vencimiento (max 55 pts)
        val dueUrgencyPoints = when {
            daysPastDue == 0 -> when {
                daysLeft <= leadDays -> 14
                loan.statusEnum() == LoanStatus.REESTRUCTURADO -> 24
                else -> 4
            }
            daysPastDue <= 3 -> 28
            daysPastDue <= 7 -> 38
            daysPastDue <= 15 -> 46
            else -> 55
        }

        // 2. Historial de pagos del préstamo (max 45 pts)
        val paymentHistoryPoints = if (totalPayments == 0) {
            if (daysPastDue > 0) 22 else 12
        } else {
            val lateRatio = latePayments.toDouble() / totalPayments.toDouble()
            val ratioPenalty = (lateRatio * 28.0).roundToInt()
            val severityPenalty = when {
                maxHistLate <= 0L -> 0
                maxHistLate <= 3L -> 6
                maxHistLate <= 10L -> 11
                else -> 17
            }
            (ratioPenalty + severityPenalty).coerceIn(0, 45)
        }

        val totalScore = (dueUrgencyPoints + paymentHistoryPoints).coerceIn(0, 100)
        val tier = tierFromScore(totalScore)

        val reason = when {
            daysPastDue > 15 && latePayments > 0 ->
                "Mora crítica de $daysPastDue días con $latePayments pago(s) atrasado(s) en el historial."
            daysPastDue > 0 ->
                "Presenta $daysPastDue día(s) de atraso vigente sobre la cuota actual."
            latePayments > 0 ->
                "Cuota vigente al día, pero registra $latePayments pago(s) tardío(s) previos ($onTimeRate% puntualidad)."
            totalPayments == 0 ->
                if (daysLeft <= leadDays) "Primer cobro próximo ($daysLeft día(s)); aún sin abonos registrados."
                else "Crédito vigente sin abonos registrados todavía."
            else ->
                "Historial impecable: $onTimePayments/$totalPayments abonos puntuales y sin días de atraso."
        }

        return LoanRiskAssessment(
            loanId = loan.id,
            riskScore = totalScore,
            tier = tier,
            evaluatedStatus = status,
            daysPastDue = daysPastDue,
            totalPayments = totalPayments,
            onTimePayments = onTimePayments,
            latePayments = latePayments,
            onTimeRatePercent = onTimeRate,
            maxHistoricalDaysLate = maxHistLate,
            dueUrgencyPoints = dueUrgencyPoints,
            paymentHistoryPoints = paymentHistoryPoints,
            summaryReason = reason
        )
    }

    fun tierFromScore(score: Int): RiskTier = when {
        score <= 25 -> RiskTier.BAJO
        score <= 50 -> RiskTier.MEDIO
        score <= 75 -> RiskTier.ALTO
        else -> RiskTier.CRITICO
    }
}
