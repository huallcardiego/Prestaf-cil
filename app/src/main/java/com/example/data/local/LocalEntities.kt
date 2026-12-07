package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.Borrower
import com.example.domain.model.Loan
import com.example.domain.model.LoanPayment
import com.example.domain.model.ReminderAlert

@Entity(tableName = "manager_accounts")
data class ManagerAccountEntity(
    @PrimaryKey val username: String,
    val displayName: String,
    val passwordHashBase64: String,
    val saltBase64: String,
    val createdAtMillis: Long
)

@Entity(
    tableName = "borrowers",
    indices = [
        Index(value = ["userId"], name = "index_borrowers_userId")
    ]
)
data class BorrowerEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val fullName: String,
    val businessName: String,
    val businessSector: String,
    val phone: String,
    val documentIdNumber: String,
    val address: String,
    val monthlyRevenue: Double,
    val monthlyExpenses: Double,
    val yearsInBusiness: Long,
    val hasGuarantor: Boolean,
    val notes: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): Borrower = Borrower(
        id = id,
        userId = userId,
        fullName = fullName,
        businessName = businessName,
        businessSector = businessSector,
        phone = phone,
        documentIdNumber = documentIdNumber,
        address = address,
        monthlyRevenue = monthlyRevenue,
        monthlyExpenses = monthlyExpenses,
        yearsInBusiness = yearsInBusiness,
        hasGuarantor = hasGuarantor,
        notes = notes,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(
    tableName = "loans",
    indices = [
        Index(value = ["userId"], name = "index_loans_userId"),
        Index(value = ["borrowerId"], name = "index_loans_borrowerId"),
        Index(value = ["userId", "status"], name = "index_loans_userId_status")
    ]
)
data class LoanEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val borrowerId: String,
    val borrowerName: String,
    val businessName: String,
    val principalAmount: Double,
    val interestRatePercent: Double,
    val frequency: String,
    val termCount: Long,
    val installmentAmount: Double,
    val totalPayable: Double,
    val amountPaid: Double,
    val paidInstallments: Long,
    val disbursedAtMillis: Long,
    val nextDueDateMillis: Long,
    val collateralDescription: String,
    val purpose: String,
    val status: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): Loan = Loan(
        id = id,
        userId = userId,
        borrowerId = borrowerId,
        borrowerName = borrowerName,
        businessName = businessName,
        principalAmount = principalAmount,
        interestRatePercent = interestRatePercent,
        frequency = frequency,
        termCount = termCount,
        installmentAmount = installmentAmount,
        totalPayable = totalPayable,
        amountPaid = amountPaid,
        paidInstallments = paidInstallments,
        disbursedAtMillis = disbursedAtMillis,
        nextDueDateMillis = nextDueDateMillis,
        collateralDescription = collateralDescription,
        purpose = purpose,
        status = status,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(
    tableName = "payments",
    indices = [
        Index(value = ["userId"], name = "index_payments_userId"),
        Index(value = ["loanId"], name = "index_payments_loanId"),
        Index(value = ["borrowerId"], name = "index_payments_borrowerId")
    ]
)
data class LoanPaymentEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val loanId: String,
    val borrowerId: String,
    val borrowerName: String,
    val installmentNumber: Long,
    val amount: Double,
    val paymentMethod: String,
    val paidOnTime: Boolean,
    val daysLate: Long,
    val paidAtMillis: Long,
    val note: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): LoanPayment = LoanPayment(
        id = id,
        userId = userId,
        loanId = loanId,
        borrowerId = borrowerId,
        borrowerName = borrowerName,
        installmentNumber = installmentNumber,
        amount = amount,
        paymentMethod = paymentMethod,
        paidOnTime = paidOnTime,
        daysLate = daysLate,
        paidAtMillis = paidAtMillis,
        note = note,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(
    tableName = "alerts",
    indices = [
        Index(value = ["userId"], name = "index_alerts_userId"),
        Index(value = ["loanId"], name = "index_alerts_loanId"),
        Index(value = ["borrowerId"], name = "index_alerts_borrowerId")
    ]
)
data class ReminderAlertEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val loanId: String,
    val borrowerId: String,
    val borrowerName: String,
    val alertType: String,
    val channel: String,
    val title: String,
    val message: String,
    val readFlag: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): ReminderAlert = ReminderAlert(
        id = id,
        userId = userId,
        loanId = loanId,
        borrowerId = borrowerId,
        borrowerName = borrowerName,
        alertType = alertType,
        channel = channel,
        title = title,
        message = message,
        readFlag = readFlag,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}
