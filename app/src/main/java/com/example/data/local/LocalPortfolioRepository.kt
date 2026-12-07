package com.example.data.local

import android.content.Context
import com.example.domain.engine.FinancialEngine
import com.example.domain.model.AlertChannel
import com.example.domain.model.AlertType
import com.example.domain.model.Borrower
import com.example.domain.model.BusinessSector
import com.example.domain.model.Loan
import com.example.domain.model.LoanPayment
import com.example.domain.model.LoanStatus
import com.example.domain.model.PaymentFrequency
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ReminderAlert
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import kotlin.math.min

class LocalPortfolioRepository(private val db: AppDatabase) {

    constructor(context: Context) : this(AppDatabase.getInstance(context.applicationContext))

    private val borrowerDao = db.borrowerDao()
    private val loanDao = db.loanDao()
    private val paymentDao = db.loanPaymentDao()
    private val alertDao = db.reminderAlertDao()
    private val transactionDao = db.portfolioTransactionDao()

    fun observeBorrowers(userId: String): Flow<List<Borrower>> =
        borrowerDao.observeBorrowers(userId).map { list -> list.map { it.toDomain() } }

    fun observeLoans(userId: String): Flow<List<Loan>> =
        loanDao.observeLoans(userId).map { list -> list.map { it.toDomain() } }

    fun observePayments(userId: String): Flow<List<LoanPayment>> =
        paymentDao.observePayments(userId).map { list -> list.map { it.toDomain() } }

    fun observeAlerts(userId: String): Flow<List<ReminderAlert>> =
        alertDao.observeAlerts(userId).map { list -> list.map { it.toDomain() } }

    suspend fun saveBorrower(
        userId: String,
        existingId: String?,
        fullName: String,
        businessName: String,
        sector: BusinessSector,
        phone: String,
        documentIdNumber: String,
        address: String,
        monthlyRevenue: Double,
        monthlyExpenses: Double,
        yearsInBusiness: Int,
        hasGuarantor: Boolean,
        notes: String
    ): Result<String> {
        return try {
            val cleanName = fullName.trim().take(80)
            val cleanBusiness = businessName.trim().take(80)
            val cleanPhone = phone.trim().take(25)
            require(cleanName.length >= 2) { "El nombre debe tener al menos 2 caracteres." }
            require(cleanBusiness.length >= 2) { "El nombre del negocio debe tener al menos 2 caracteres." }
            require(cleanPhone.length >= 6) { "Ingresa un teléfono válido (mínimo 6 dígitos)." }
            require(monthlyRevenue >= 0.0 && monthlyExpenses >= 0.0) { "Ingresos y egresos deben ser positivos." }

            val now = System.currentTimeMillis()
            val id = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            val existing = if (!existingId.isNullOrBlank()) borrowerDao.getById(id, userId) else null

            val entity = BorrowerEntity(
                id = id,
                userId = userId,
                fullName = cleanName,
                businessName = cleanBusiness,
                businessSector = sector.name,
                phone = cleanPhone,
                documentIdNumber = documentIdNumber.trim().take(30),
                address = address.trim().take(140),
                monthlyRevenue = FinancialEngine.roundCurrency(monthlyRevenue),
                monthlyExpenses = FinancialEngine.roundCurrency(monthlyExpenses),
                yearsInBusiness = yearsInBusiness.coerceIn(0, 80).toLong(),
                hasGuarantor = hasGuarantor,
                notes = notes.trim().take(300),
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
            borrowerDao.upsertBorrower(entity)
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createLoan(
        userId: String,
        borrower: Borrower,
        principalAmount: Double,
        interestRatePercent: Double,
        frequency: PaymentFrequency,
        termCount: Int,
        collateralDescription: String,
        purpose: String,
        disbursedAtMillis: Long = System.currentTimeMillis()
    ): Result<String> {
        return try {
            require(borrower.id.isNotBlank()) { "Selecciona un comerciante válido." }
            require(principalAmount > 0.0 && principalAmount <= 10_000_000.0) { "El capital debe ser mayor a 0." }
            require(interestRatePercent >= 0.0 && interestRatePercent <= 200.0) { "La tasa debe estar entre 0% y 200%." }
            require(termCount in 1..365) { "El número de cuotas debe estar entre 1 y 365." }

            val calc = FinancialEngine.calculateLoanSchedule(
                principal = principalAmount,
                interestRatePercent = interestRatePercent,
                frequency = frequency,
                termCount = termCount,
                disbursedAtMillis = disbursedAtMillis
            )
            val now = System.currentTimeMillis()
            val id = UUID.randomUUID().toString()

            val entity = LoanEntity(
                id = id,
                userId = userId,
                borrowerId = borrower.id,
                borrowerName = borrower.fullName.take(80),
                businessName = borrower.businessName.take(80),
                principalAmount = calc.principal,
                interestRatePercent = FinancialEngine.roundCurrency(interestRatePercent),
                frequency = frequency.name,
                termCount = termCount.toLong(),
                installmentAmount = calc.installmentAmount,
                totalPayable = calc.totalPayable,
                amountPaid = 0.0,
                paidInstallments = 0L,
                disbursedAtMillis = disbursedAtMillis,
                nextDueDateMillis = calc.firstDueDateMillis,
                collateralDescription = collateralDescription.trim().take(160),
                purpose = purpose.trim().take(120),
                status = LoanStatus.ACTIVO.name,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            loanDao.upsertLoan(entity)
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun registerNewLoan(
        userId: String,
        existingBorrower: Borrower?,
        clientName: String,
        businessName: String,
        phone: String,
        principalAmount: Double,
        interestRatePercent: Double,
        frequency: PaymentFrequency,
        termCount: Int,
        disbursedAtMillis: Long,
        collateralDescription: String,
        purpose: String
    ): Result<String> {
        return try {
            val cleanClientName = (existingBorrower?.fullName ?: clientName).trim().take(80)
            require(cleanClientName.length >= 2) { "Ingresa el nombre del cliente (mínimo 2 caracteres)." }
            require(principalAmount > 0.0 && principalAmount <= 10_000_000.0) { "El monto del préstamo debe ser mayor a 0." }
            require(interestRatePercent >= 0.0 && interestRatePercent <= 200.0) { "La tasa debe estar entre 0% y 200%." }
            require(termCount in 1..365) { "El número de cuotas debe estar entre 1 y 365." }

            val calc = FinancialEngine.calculateLoanSchedule(
                principal = principalAmount,
                interestRatePercent = interestRatePercent,
                frequency = frequency,
                termCount = termCount,
                disbursedAtMillis = disbursedAtMillis
            )
            val now = System.currentTimeMillis()
            val loanId = UUID.randomUUID().toString()
            val daysUntil = FinancialEngine.daysUntilDue(calc.firstDueDateMillis, now)
            val initialStatus = when {
                daysUntil < 0 -> LoanStatus.MOROSO.name
                daysUntil <= 2 -> LoanStatus.POR_VENCER.name
                else -> LoanStatus.ACTIVO.name
            }

            if (existingBorrower != null && existingBorrower.id.isNotBlank()) {
                val loanEntity = LoanEntity(
                    id = loanId,
                    userId = userId,
                    borrowerId = existingBorrower.id,
                    borrowerName = existingBorrower.fullName.take(80),
                    businessName = existingBorrower.businessName.take(80),
                    principalAmount = calc.principal,
                    interestRatePercent = FinancialEngine.roundCurrency(interestRatePercent),
                    frequency = frequency.name,
                    termCount = termCount.toLong(),
                    installmentAmount = calc.installmentAmount,
                    totalPayable = calc.totalPayable,
                    amountPaid = 0.0,
                    paidInstallments = 0L,
                    disbursedAtMillis = disbursedAtMillis,
                    nextDueDateMillis = calc.firstDueDateMillis,
                    collateralDescription = collateralDescription.trim().take(160),
                    purpose = purpose.trim().take(120),
                    status = initialStatus,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
                loanDao.upsertLoan(loanEntity)
            } else {
                val borrowerId = UUID.randomUUID().toString()
                val cleanBusiness = businessName.trim().ifBlank { "Negocio de $cleanClientName" }.take(80)
                val cleanPhone = phone.trim().ifBlank { "Sin teléfono" }.take(25)
                val borrowerEntity = BorrowerEntity(
                    id = borrowerId,
                    userId = userId,
                    fullName = cleanClientName,
                    businessName = cleanBusiness,
                    businessSector = BusinessSector.COMERCIO.name,
                    phone = cleanPhone,
                    documentIdNumber = "",
                    address = "",
                    monthlyRevenue = 0.0,
                    monthlyExpenses = 0.0,
                    yearsInBusiness = 1L,
                    hasGuarantor = collateralDescription.isNotBlank(),
                    notes = "",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
                val loanEntity = LoanEntity(
                    id = loanId,
                    userId = userId,
                    borrowerId = borrowerId,
                    borrowerName = cleanClientName,
                    businessName = cleanBusiness,
                    principalAmount = calc.principal,
                    interestRatePercent = FinancialEngine.roundCurrency(interestRatePercent),
                    frequency = frequency.name,
                    termCount = termCount.toLong(),
                    installmentAmount = calc.installmentAmount,
                    totalPayable = calc.totalPayable,
                    amountPaid = 0.0,
                    paidInstallments = 0L,
                    disbursedAtMillis = disbursedAtMillis,
                    nextDueDateMillis = calc.firstDueDateMillis,
                    collateralDescription = collateralDescription.trim().take(160),
                    purpose = purpose.trim().take(120),
                    status = initialStatus,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
                transactionDao.createBorrowerAndLoan(
                    borrowerDao = borrowerDao,
                    loanDao = loanDao,
                    borrower = borrowerEntity,
                    loan = loanEntity
                )
            }
            Result.success(loanId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordPaymentAndUpdateLoan(
        userId: String,
        loan: Loan,
        paymentAmount: Double,
        method: PaymentMethod,
        note: String,
        paidAtMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        return try {
            require(loan.id.isNotBlank()) { "Préstamo no válido." }
            require(loan.statusEnum() != LoanStatus.PAGADO) { "Este préstamo ya fue liquidado." }
            require(paymentAmount > 0.0) { "El monto del pago debe ser mayor a cero." }

            val remaining = loan.remainingBalance()
            val appliedAmount = FinancialEngine.roundCurrency(min(paymentAmount, remaining))
            require(appliedAmount > 0.0) { "No queda saldo pendiente por cobrar." }

            val newAmountPaid = FinancialEngine.roundCurrency(min(loan.totalPayable, loan.amountPaid + appliedAmount))
            val isFullyPaid = (loan.totalPayable - newAmountPaid) <= 0.05

            val installmentsCovered = if (loan.installmentAmount > 0.0) {
                (appliedAmount / loan.installmentAmount).toLong().coerceAtLeast(1L)
            } else {
                1L
            }
            val newPaidInstallments = if (isFullyPaid) {
                loan.termCount.coerceAtLeast(loan.paidInstallments + 1L)
            } else {
                (loan.paidInstallments + installmentsCovered).coerceAtMost(loan.termCount)
            }

            val daysDiff = FinancialEngine.daysUntilDue(loan.nextDueDateMillis, paidAtMillis)
            val paidOnTime = daysDiff >= 0
            val daysLate = if (daysDiff < 0) (-daysDiff).toLong().coerceAtMost(3650L) else 0L

            var nextDue = loan.nextDueDateMillis
            if (!isFullyPaid) {
                repeat(installmentsCovered.toInt().coerceIn(1, 12)) {
                    nextDue = FinancialEngine.computeNextDueDate(nextDue, loan.frequencyEnum())
                }
            }

            val newStatus = if (isFullyPaid) {
                LoanStatus.PAGADO.name
            } else {
                val nextDays = FinancialEngine.daysUntilDue(nextDue, paidAtMillis)
                when {
                    nextDays < 0 -> LoanStatus.MOROSO.name
                    nextDays <= 2 -> LoanStatus.POR_VENCER.name
                    else -> LoanStatus.ACTIVO.name
                }
            }

            val now = System.currentTimeMillis()
            val paymentEntity = LoanPaymentEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                loanId = loan.id,
                borrowerId = loan.borrowerId,
                borrowerName = loan.borrowerName.take(80),
                installmentNumber = (loan.paidInstallments + 1L).coerceIn(1L, 500L),
                amount = appliedAmount,
                paymentMethod = method.name,
                paidOnTime = paidOnTime,
                daysLate = daysLate,
                paidAtMillis = paidAtMillis,
                note = note.trim().take(200),
                createdAtMillis = now,
                updatedAtMillis = now
            )

            transactionDao.recordPaymentAndUpdateLoan(
                paymentDao = paymentDao,
                loanDao = loanDao,
                payment = paymentEntity,
                newAmountPaid = newAmountPaid,
                newPaidInstallments = newPaidInstallments,
                newNextDueDateMillis = nextDue,
                newStatus = newStatus,
                updatedAtMillis = now
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restructureLoan(
        userId: String,
        loan: Loan,
        newNextDueDateMillis: Long,
        notePurpose: String
    ): Result<Unit> {
        return try {
            require(loan.statusEnum() != LoanStatus.PAGADO) { "No se puede reestructurar un préstamo liquidado." }
            loanDao.restructureLoan(
                loanId = loan.id,
                userId = userId,
                status = LoanStatus.REESTRUCTURADO.name,
                nextDueDateMillis = newNextDueDateMillis,
                purpose = notePurpose.trim().take(120),
                updatedAtMillis = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveAlert(
        userId: String,
        alertId: String,
        loanId: String,
        borrowerId: String,
        borrowerName: String,
        alertType: AlertType,
        channel: AlertChannel,
        title: String,
        message: String
    ): Result<Unit> {
        return try {
            if (alertDao.exists(alertId, userId)) return Result.success(Unit)
            val now = System.currentTimeMillis()
            alertDao.insertAlert(
                ReminderAlertEntity(
                    id = alertId,
                    userId = userId,
                    loanId = loanId,
                    borrowerId = borrowerId,
                    borrowerName = borrowerName.take(80),
                    alertType = alertType.name,
                    channel = channel.name,
                    title = title.take(120),
                    message = message.take(300),
                    readFlag = false,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAlertRead(userId: String, alertId: String, read: Boolean = true): Result<Unit> {
        return try {
            alertDao.markRead(alertId, userId, read, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAlert(userId: String, alertId: String): Result<Unit> {
        return try {
            alertDao.deleteAlert(alertId, userId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteLoan(userId: String, loanId: String): Result<Unit> {
        return try {
            require(loanId.isNotBlank()) { "Préstamo no válido." }
            transactionDao.deleteLoanCascade(
                loanDao = loanDao,
                paymentDao = paymentDao,
                alertDao = alertDao,
                loanId = loanId,
                userId = userId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteBorrower(userId: String, borrowerId: String): Result<Unit> {
        return try {
            require(borrowerId.isNotBlank()) { "Comerciante no válido." }
            transactionDao.deleteBorrowerCascade(
                borrowerDao = borrowerDao,
                loanDao = loanDao,
                paymentDao = paymentDao,
                alertDao = alertDao,
                borrowerId = borrowerId,
                userId = userId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchActiveLoansOnce(userId: String): List<Loan> =
        loanDao.getActiveLoansOnce(userId)
            .map { it.toDomain() }
            .filter { it.statusEnum() != LoanStatus.PAGADO && it.remainingBalance() > 0.01 }
}
