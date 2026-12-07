package com.example

import com.example.domain.engine.FinancialEngine
import com.example.domain.engine.RiskTier
import com.example.domain.model.Borrower
import com.example.domain.model.BusinessSector
import com.example.domain.model.Loan
import com.example.domain.model.LoanPayment
import com.example.domain.model.LoanStatus
import com.example.domain.model.PaymentFrequency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class FinancialEngineTest {

    private val dayMs = TimeUnit.DAYS.toMillis(1)

    @Test
    fun `calculateLoanSchedule computes exact interest, total, and installment`() {
        val now = 1_700_000_000_000L
        val calc = FinancialEngine.calculateLoanSchedule(
            principal = 1000.0,
            interestRatePercent = 12.0,
            frequency = PaymentFrequency.SEMANAL,
            termCount = 8,
            disbursedAtMillis = now
        )

        assertEquals(120.0, calc.totalInterest, 0.01)
        assertEquals(1120.0, calc.totalPayable, 0.01)
        assertEquals(140.0, calc.installmentAmount, 0.01)
        assertEquals(now + 7 * dayMs, calc.firstDueDateMillis)
    }

    @Test
    fun `effectiveLoanStatus flags overdue and due soon loans accurately`() {
        val now = 1_700_000_000_000L
        val overdueLoan = Loan(
            id = "l1",
            totalPayable = 1000.0,
            amountPaid = 200.0,
            nextDueDateMillis = now - 2 * dayMs,
            status = LoanStatus.ACTIVO.name
        )
        val dueSoonLoan = Loan(
            id = "l2",
            totalPayable = 1000.0,
            amountPaid = 200.0,
            nextDueDateMillis = now + 1 * dayMs,
            status = LoanStatus.ACTIVO.name
        )
        val paidLoan = Loan(
            id = "l3",
            totalPayable = 1000.0,
            amountPaid = 1000.0,
            nextDueDateMillis = now - 5 * dayMs,
            status = LoanStatus.PAGADO.name
        )

        assertEquals(LoanStatus.MOROSO, FinancialEngine.effectiveLoanStatus(overdueLoan, now, leadDays = 2))
        assertEquals(LoanStatus.POR_VENCER, FinancialEngine.effectiveLoanStatus(dueSoonLoan, now, leadDays = 2))
        assertEquals(LoanStatus.PAGADO, FinancialEngine.effectiveLoanStatus(paidLoan, now, leadDays = 2))
    }

    @Test
    fun `evaluateBorrowerRisk differentiates reliable low-risk merchant vs overdue high-dti merchant`() {
        val now = 1_700_000_000_000L

        val safeBorrower = Borrower(
            id = "b_safe",
            fullName = "Lucía Vega",
            businessName = "Panadería Vega",
            businessSector = BusinessSector.ALIMENTOS.name,
            monthlyRevenue = 8000.0,
            monthlyExpenses = 3000.0,
            yearsInBusiness = 6L,
            hasGuarantor = true
        )
        val safeLoan = Loan(
            id = "l_safe",
            borrowerId = "b_safe",
            principalAmount = 1000.0,
            totalPayable = 1100.0,
            amountPaid = 550.0,
            installmentAmount = 137.5,
            frequency = PaymentFrequency.SEMANAL.name,
            nextDueDateMillis = now + 5 * dayMs,
            collateralDescription = "Horno industrial"
        )
        val safePayments = listOf(
            LoanPayment(id = "p1", borrowerId = "b_safe", paidOnTime = true, daysLate = 0),
            LoanPayment(id = "p2", borrowerId = "b_safe", paidOnTime = true, daysLate = 0),
            LoanPayment(id = "p3", borrowerId = "b_safe", paidOnTime = true, daysLate = 0)
        )

        val safeRisk = FinancialEngine.evaluateBorrowerRisk(safeBorrower, listOf(safeLoan), safePayments, now)

        val riskyBorrower = Borrower(
            id = "b_risky",
            fullName = "Jorge Pérez",
            businessName = "Taller Rápido",
            businessSector = BusinessSector.OTRO.name,
            monthlyRevenue = 2000.0,
            monthlyExpenses = 1800.0,
            yearsInBusiness = 0L,
            hasGuarantor = false
        )
        val riskyLoan = Loan(
            id = "l_risky",
            borrowerId = "b_risky",
            principalAmount = 2500.0,
            totalPayable = 3000.0,
            amountPaid = 0.0,
            installmentAmount = 300.0,
            frequency = PaymentFrequency.SEMANAL.name,
            nextDueDateMillis = now - 15 * dayMs
        )
        val latePayments = listOf(
            LoanPayment(id = "p4", borrowerId = "b_risky", paidOnTime = false, daysLate = 8)
        )

        val highRisk = FinancialEngine.evaluateBorrowerRisk(riskyBorrower, listOf(riskyLoan), latePayments, now)

        assertTrue("Safe borrower should have lower risk score", safeRisk.riskScore < highRisk.riskScore)
        assertEquals(RiskTier.BAJO, safeRisk.tier)
        assertTrue(highRisk.tier == RiskTier.ALTO || highRisk.tier == RiskTier.CRITICO)
        assertTrue(safeRisk.suggestedCreditLimit > highRisk.suggestedCreditLimit)
    }

    @Test
    fun `evaluateLoanRisk scores loan from payment history and days past due`() {
        val now = 1_700_000_000_000L

        val punctualLoan = Loan(
            id = "loan_ok",
            totalPayable = 1000.0,
            amountPaid = 500.0,
            nextDueDateMillis = now + 5 * dayMs,
            status = LoanStatus.ACTIVO.name
        )
        val punctualPayments = listOf(
            LoanPayment(id = "ok1", loanId = "loan_ok", paidOnTime = true, daysLate = 0),
            LoanPayment(id = "ok2", loanId = "loan_ok", paidOnTime = true, daysLate = 0),
            LoanPayment(id = "ok3", loanId = "loan_ok", paidOnTime = true, daysLate = 0)
        )
        val lowRisk = FinancialEngine.evaluateLoanRisk(punctualLoan, punctualPayments, now)
        assertEquals(RiskTier.BAJO, lowRisk.tier)
        assertEquals(0, lowRisk.daysPastDue)
        assertEquals(100, lowRisk.onTimeRatePercent)

        val moderateLateLoan = Loan(
            id = "loan_mod",
            totalPayable = 1000.0,
            amountPaid = 250.0,
            nextDueDateMillis = now - 5 * dayMs,
            status = LoanStatus.ACTIVO.name
        )
        val mixedPayments = listOf(
            LoanPayment(id = "m1", loanId = "loan_mod", paidOnTime = true, daysLate = 0),
            LoanPayment(id = "m2", loanId = "loan_mod", paidOnTime = false, daysLate = 2)
        )
        val mediumOrHighRisk = FinancialEngine.evaluateLoanRisk(moderateLateLoan, mixedPayments, now)
        assertEquals(5, mediumOrHighRisk.daysPastDue)
        assertEquals(LoanStatus.MOROSO, mediumOrHighRisk.evaluatedStatus)
        assertTrue(mediumOrHighRisk.riskScore > lowRisk.riskScore)
        assertTrue(mediumOrHighRisk.tier == RiskTier.ALTO || mediumOrHighRisk.tier == RiskTier.MEDIO)

        val severeLoan = Loan(
            id = "loan_crit",
            totalPayable = 1000.0,
            amountPaid = 100.0,
            nextDueDateMillis = now - 20 * dayMs,
            status = LoanStatus.ACTIVO.name
        )
        val latePayments = listOf(
            LoanPayment(id = "c1", loanId = "loan_crit", paidOnTime = false, daysLate = 12),
            LoanPayment(id = "c2", loanId = "loan_crit", paidOnTime = false, daysLate = 14)
        )
        val criticalRisk = FinancialEngine.evaluateLoanRisk(severeLoan, latePayments, now)
        assertEquals(RiskTier.CRITICO, criticalRisk.tier)
        assertEquals(20, criticalRisk.daysPastDue)
        assertTrue(criticalRisk.riskScore > 75)

        val paidLoan = Loan(
            id = "loan_paid",
            totalPayable = 1000.0,
            amountPaid = 1000.0,
            nextDueDateMillis = now - 10 * dayMs,
            status = LoanStatus.PAGADO.name
        )
        val paidAssessment = FinancialEngine.evaluateLoanRisk(paidLoan, latePayments, now)
        assertEquals(0, paidAssessment.riskScore)
        assertEquals(RiskTier.BAJO, paidAssessment.tier)
    }
}
