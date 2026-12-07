package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalPortfolioRepository
import com.example.data.preferences.NotificationPreferences
import com.example.data.preferences.NotificationPreferencesRepository
import com.example.domain.engine.BorrowerRiskAssessment
import com.example.domain.engine.FinancialEngine
import com.example.domain.engine.LoanRiskAssessment
import com.example.domain.engine.PortfolioRiskSummary
import com.example.domain.model.Borrower
import com.example.domain.model.BusinessSector
import com.example.domain.model.Loan
import com.example.domain.model.LoanPayment
import com.example.domain.model.LoanStatus
import com.example.domain.model.PaymentFrequency
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ReminderAlert
import com.example.notifications.PaymentReminderManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class PortfolioData(
    val borrowers: List<Borrower>,
    val loans: List<Loan>,
    val payments: List<LoanPayment>,
    val alerts: List<ReminderAlert>,
    val assessments: Map<String, BorrowerRiskAssessment>,
    val loanRiskAssessments: Map<String, LoanRiskAssessment>,
    val summary: PortfolioRiskSummary,
    val priorityLoans: List<Loan>,
    val preferences: NotificationPreferences
)

class PortfolioViewModel(
    private val repository: LocalPortfolioRepository,
    private val prefsRepository: NotificationPreferencesRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val uiState: StateFlow<UiState<PortfolioData>> = combine(
        repository.observeBorrowers(currentUserId),
        repository.observeLoans(currentUserId),
        repository.observePayments(currentUserId),
        repository.observeAlerts(currentUserId),
        prefsRepository.preferencesFlow
    ) { borrowers, loans, payments, alerts, prefs ->
        val now = System.currentTimeMillis()
        val sortedBorrowers = borrowers.sortedBy { it.fullName.lowercase() }
        val sortedLoans = loans.sortedBy { it.nextDueDateMillis }
        val sortedPayments = payments.sortedByDescending { it.paidAtMillis }
        val sortedAlerts = alerts.sortedByDescending { it.createdAtMillis }

        val loansByBorrower = sortedLoans.groupBy { it.borrowerId }
        val paymentsByBorrower = sortedPayments.groupBy { it.borrowerId }

        val assessments = sortedBorrowers.associate { borrower ->
            borrower.id to FinancialEngine.evaluateBorrowerRisk(
                borrower = borrower,
                borrowerLoans = loansByBorrower[borrower.id].orEmpty(),
                borrowerPayments = paymentsByBorrower[borrower.id].orEmpty(),
                nowMillis = now
            )
        }

        val paymentsByLoan = sortedPayments.groupBy { it.loanId }
        val loanRiskAssessments = sortedLoans.associate { loan ->
            loan.id to FinancialEngine.evaluateLoanRisk(
                loan = loan,
                loanPayments = paymentsByLoan[loan.id].orEmpty(),
                nowMillis = now,
                leadDays = prefs.leadDaysBeforeDue
            )
        }

        val summary = FinancialEngine.evaluatePortfolioRisk(
            borrowers = sortedBorrowers,
            loans = sortedLoans,
            assessments = assessments,
            nowMillis = now,
            leadDays = prefs.leadDaysBeforeDue
        )

        val priorityLoans = sortedLoans
            .filter {
                val eff = FinancialEngine.effectiveLoanStatus(it, now, prefs.leadDaysBeforeDue)
                eff == LoanStatus.MOROSO || eff == LoanStatus.POR_VENCER || eff == LoanStatus.ACTIVO || eff == LoanStatus.REESTRUCTURADO
            }
            .sortedWith(
                compareBy<Loan> {
                    when (FinancialEngine.effectiveLoanStatus(it, now, prefs.leadDaysBeforeDue)) {
                        LoanStatus.MOROSO -> 0
                        LoanStatus.POR_VENCER -> 1
                        LoanStatus.REESTRUCTURADO -> 2
                        LoanStatus.ACTIVO -> 3
                        LoanStatus.PAGADO -> 4
                    }
                }.thenBy { it.nextDueDateMillis }
            )

        PortfolioData(
            borrowers = sortedBorrowers,
            loans = sortedLoans,
            payments = sortedPayments,
            alerts = sortedAlerts,
            assessments = assessments,
            loanRiskAssessments = loanRiskAssessments,
            summary = summary,
            priorityLoans = priorityLoans,
            preferences = prefs
        )
    }
        .let { flow ->
            kotlinx.coroutines.flow.flow<UiState<PortfolioData>> {
                flow.collect { emit(UiState.Success(it)) }
            }.catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing local portfolio streams", error)
                emit(UiState.Error(error.localizedMessage ?: "No se pudo cargar la cartera local."))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun saveBorrower(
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
        notes: String,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.saveBorrower(
                userId = currentUserId,
                existingId = existingId,
                fullName = fullName,
                businessName = businessName,
                sector = sector,
                phone = phone,
                documentIdNumber = documentIdNumber,
                address = address,
                monthlyRevenue = monthlyRevenue,
                monthlyExpenses = monthlyExpenses,
                yearsInBusiness = yearsInBusiness,
                hasGuarantor = hasGuarantor,
                notes = notes
            )
            _isSubmitting.value = false
            result.onSuccess { id ->
                _feedbackMessage.value = if (existingId == null) {
                    "Comerciante registrado en tu cartera."
                } else {
                    "Ficha del comerciante actualizada."
                }
                onSuccess(id)
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "No se pudo guardar el comerciante."
            }
        }
    }

    fun createLoan(
        borrower: Borrower,
        principalAmount: Double,
        interestRatePercent: Double,
        frequency: PaymentFrequency,
        termCount: Int,
        collateralDescription: String,
        purpose: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.createLoan(
                userId = currentUserId,
                borrower = borrower,
                principalAmount = principalAmount,
                interestRatePercent = interestRatePercent,
                frequency = frequency,
                termCount = termCount,
                collateralDescription = collateralDescription,
                purpose = purpose
            )
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessage.value = "Préstamo desembolsado y plan de cuotas activo."
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Error al registrar el préstamo."
            }
        }
    }

    fun registerNewLoan(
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
        purpose: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.registerNewLoan(
                userId = currentUserId,
                existingBorrower = existingBorrower,
                clientName = clientName,
                businessName = businessName,
                phone = phone,
                principalAmount = principalAmount,
                interestRatePercent = interestRatePercent,
                frequency = frequency,
                termCount = termCount,
                disbursedAtMillis = disbursedAtMillis,
                collateralDescription = collateralDescription,
                purpose = purpose
            )
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessage.value = "Préstamo registrado en la base de datos."
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "No se pudo registrar el préstamo."
            }
        }
    }

    fun recordPayment(
        loan: Loan,
        amount: Double,
        method: PaymentMethod,
        note: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.recordPaymentAndUpdateLoan(
                userId = currentUserId,
                loan = loan,
                paymentAmount = amount,
                method = method,
                note = note
            )
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessage.value = "Pago registrado correctamente."
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "No se pudo registrar el pago."
            }
        }
    }

    fun restructureLoan(
        loan: Loan,
        extraDays: Int,
        notePurpose: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val base = maxOf(System.currentTimeMillis(), loan.nextDueDateMillis)
            val newDue = base + extraDays.coerceIn(1, 90) * 86_400_000L
            val result = repository.restructureLoan(currentUserId, loan, newDue, notePurpose)
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessage.value = "Acuerdo de reestructuración guardado."
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "No se pudo reestructurar el préstamo."
            }
        }
    }

    fun deleteLoan(loanId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.deleteLoan(currentUserId, loanId)
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessage.value = "Préstamo eliminado del registro."
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "No se pudo eliminar el préstamo."
            }
        }
    }

    fun deleteBorrower(borrowerId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.deleteBorrower(currentUserId, borrowerId)
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessage.value = "Comerciante eliminado de la cartera."
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "No se pudo eliminar el comerciante."
            }
        }
    }

    fun markAlertRead(alertId: String) {
        viewModelScope.launch {
            repository.markAlertRead(currentUserId, alertId, true)
        }
    }

    fun deleteAlert(alertId: String) {
        viewModelScope.launch {
            repository.deleteAlert(currentUserId, alertId)
        }
    }

    fun setAutoNotificationsEnabled(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setAutoNotificationsEnabled(enabled)
            PaymentReminderManager.schedulePeriodicReminderWorker(context, enabled)
            _feedbackMessage.value = if (enabled) {
                "Notificaciones automáticas activadas."
            } else {
                "Notificaciones automáticas pausadas."
            }
        }
    }

    fun setLeadDaysBeforeDue(days: Int) {
        viewModelScope.launch {
            prefsRepository.setLeadDaysBeforeDue(days)
        }
    }

    fun setNotifyOnOverdue(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setNotifyOnOverdue(enabled)
        }
    }

    fun setCurrencySymbol(symbol: String) {
        viewModelScope.launch {
            prefsRepository.setCurrencySymbol(symbol)
        }
    }

    fun runManualReminderScan(context: Context) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val count = try {
                PaymentReminderManager.evaluateAndDispatchReminders(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Manual scan error: ${e.message}", e)
                -1
            }
            _isSubmitting.value = false
            _feedbackMessage.value = when {
                count < 0 -> "No se pudo completar el análisis de vencimientos."
                count == 0 -> "Todo al día: sin cuotas por vencer ni moras pendientes."
                else -> "Se generaron $count recordatorio(s) de vencimiento o mora."
            }
        }
    }

    private companion object {
        const val TAG = "PortfolioVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
