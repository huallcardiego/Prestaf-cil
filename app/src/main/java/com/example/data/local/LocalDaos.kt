package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ManagerAccountDao {
    @Query("SELECT COUNT(*) FROM manager_accounts")
    fun observeAccountCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM manager_accounts")
    suspend fun getAccountCount(): Int

    @Query("SELECT * FROM manager_accounts WHERE username = :username LIMIT 1")
    suspend fun findByUsername(username: String): ManagerAccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: ManagerAccountEntity)
}

@Dao
interface BorrowerDao {
    @Query("SELECT * FROM borrowers WHERE userId = :userId ORDER BY fullName COLLATE NOCASE ASC")
    fun observeBorrowers(userId: String): Flow<List<BorrowerEntity>>

    @Query("SELECT * FROM borrowers WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getById(id: String, userId: String): BorrowerEntity?

    @Upsert
    suspend fun upsertBorrower(borrower: BorrowerEntity)

    @Query("DELETE FROM borrowers WHERE id = :borrowerId AND userId = :userId")
    suspend fun deleteBorrowerById(borrowerId: String, userId: String)
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans WHERE userId = :userId ORDER BY nextDueDateMillis ASC")
    fun observeLoans(userId: String): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE userId = :userId AND borrowerId = :borrowerId ORDER BY nextDueDateMillis ASC")
    fun observeLoansForBorrower(userId: String, borrowerId: String): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE id = :loanId AND userId = :userId LIMIT 1")
    fun observeLoanById(loanId: String, userId: String): Flow<LoanEntity?>

    @Query("SELECT * FROM loans WHERE userId = :userId AND status != 'PAGADO'")
    suspend fun getActiveLoansOnce(userId: String): List<LoanEntity>

    @Upsert
    suspend fun upsertLoan(loan: LoanEntity)

    @Update
    suspend fun updateLoan(loan: LoanEntity)

    @Query(
        "UPDATE loans SET amountPaid = :amountPaid, paidInstallments = :paidInstallments, " +
            "nextDueDateMillis = :nextDueDateMillis, status = :status, updatedAtMillis = :updatedAtMillis " +
            "WHERE id = :loanId AND userId = :userId"
    )
    suspend fun updateLoanPaymentProgress(
        loanId: String,
        userId: String,
        amountPaid: Double,
        paidInstallments: Long,
        nextDueDateMillis: Long,
        status: String,
        updatedAtMillis: Long
    )

    @Query(
        "UPDATE loans SET status = :status, nextDueDateMillis = :nextDueDateMillis, " +
            "purpose = :purpose, updatedAtMillis = :updatedAtMillis " +
            "WHERE id = :loanId AND userId = :userId"
    )
    suspend fun restructureLoan(
        loanId: String,
        userId: String,
        status: String,
        nextDueDateMillis: Long,
        purpose: String,
        updatedAtMillis: Long
    )

    @Query("DELETE FROM loans WHERE id = :loanId AND userId = :userId")
    suspend fun deleteLoanById(loanId: String, userId: String)

    @Query("DELETE FROM loans WHERE borrowerId = :borrowerId AND userId = :userId")
    suspend fun deleteLoansByBorrower(borrowerId: String, userId: String)
}

@Dao
interface LoanPaymentDao {
    @Query("SELECT * FROM payments WHERE userId = :userId ORDER BY paidAtMillis DESC")
    fun observePayments(userId: String): Flow<List<LoanPaymentEntity>>

    @Query("SELECT * FROM payments WHERE userId = :userId AND loanId = :loanId ORDER BY paidAtMillis DESC")
    fun observePaymentsForLoan(userId: String, loanId: String): Flow<List<LoanPaymentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: LoanPaymentEntity)

    @Query("DELETE FROM payments WHERE loanId = :loanId AND userId = :userId")
    suspend fun deletePaymentsByLoan(loanId: String, userId: String)

    @Query("DELETE FROM payments WHERE borrowerId = :borrowerId AND userId = :userId")
    suspend fun deletePaymentsByBorrower(borrowerId: String, userId: String)
}

@Dao
interface ReminderAlertDao {
    @Query("SELECT * FROM alerts WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeAlerts(userId: String): Flow<List<ReminderAlertEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM alerts WHERE id = :id AND userId = :userId)")
    suspend fun exists(id: String, userId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlert(alert: ReminderAlertEntity)

    @Query("UPDATE alerts SET readFlag = :readFlag, updatedAtMillis = :updatedAtMillis WHERE id = :id AND userId = :userId")
    suspend fun markRead(id: String, userId: String, readFlag: Boolean, updatedAtMillis: Long)

    @Query("DELETE FROM alerts WHERE id = :id AND userId = :userId")
    suspend fun deleteAlert(id: String, userId: String)

    @Query("DELETE FROM alerts WHERE loanId = :loanId AND userId = :userId")
    suspend fun deleteAlertsByLoan(loanId: String, userId: String)

    @Query("DELETE FROM alerts WHERE borrowerId = :borrowerId AND userId = :userId")
    suspend fun deleteAlertsByBorrower(borrowerId: String, userId: String)
}

@Dao
interface PortfolioTransactionDao {
    @Transaction
    suspend fun createBorrowerAndLoan(
        borrowerDao: BorrowerDao,
        loanDao: LoanDao,
        borrower: BorrowerEntity,
        loan: LoanEntity
    ) {
        borrowerDao.upsertBorrower(borrower)
        loanDao.upsertLoan(loan)
    }

    @Transaction
    suspend fun recordPaymentAndUpdateLoan(
        paymentDao: LoanPaymentDao,
        loanDao: LoanDao,
        payment: LoanPaymentEntity,
        newAmountPaid: Double,
        newPaidInstallments: Long,
        newNextDueDateMillis: Long,
        newStatus: String,
        updatedAtMillis: Long
    ) {
        paymentDao.insertPayment(payment)
        loanDao.updateLoanPaymentProgress(
            loanId = payment.loanId,
            userId = payment.userId,
            amountPaid = newAmountPaid,
            paidInstallments = newPaidInstallments,
            nextDueDateMillis = newNextDueDateMillis,
            status = newStatus,
            updatedAtMillis = updatedAtMillis
        )
    }

    @Transaction
    suspend fun deleteLoanCascade(
        loanDao: LoanDao,
        paymentDao: LoanPaymentDao,
        alertDao: ReminderAlertDao,
        loanId: String,
        userId: String
    ) {
        paymentDao.deletePaymentsByLoan(loanId, userId)
        alertDao.deleteAlertsByLoan(loanId, userId)
        loanDao.deleteLoanById(loanId, userId)
    }

    @Transaction
    suspend fun deleteBorrowerCascade(
        borrowerDao: BorrowerDao,
        loanDao: LoanDao,
        paymentDao: LoanPaymentDao,
        alertDao: ReminderAlertDao,
        borrowerId: String,
        userId: String
    ) {
        paymentDao.deletePaymentsByBorrower(borrowerId, userId)
        alertDao.deleteAlertsByBorrower(borrowerId, userId)
        loanDao.deleteLoansByBorrower(borrowerId, userId)
        borrowerDao.deleteBorrowerById(borrowerId, userId)
    }
}
