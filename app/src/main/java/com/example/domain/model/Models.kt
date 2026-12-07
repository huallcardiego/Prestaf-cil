package com.example.domain.model

enum class BusinessSector(val displayName: String, val resilienceBonus: Int) {
    ALIMENTOS("Alimentos y Bebidas", 4),
    COMERCIO("Comercio / Bodega", 3),
    SERVICIOS("Servicios", 2),
    MANUFACTURA("Manufactura / Taller", 2),
    TECNOLOGIA("Tecnología", 1),
    OTRO("Otro giro", 0)
}

enum class PaymentFrequency(val displayName: String, val intervalDays: Int, val installmentsPerMonth: Double) {
    DIARIO("Diario", 1, 26.0),
    SEMANAL("Semanal", 7, 4.33),
    QUINCENAL("Quincenal", 15, 2.0),
    MENSUAL("Mensual", 30, 1.0)
}

enum class LoanStatus(val displayName: String) {
    ACTIVO("Al día"),
    POR_VENCER("Por vencer"),
    MOROSO("En mora"),
    PAGADO("Liquidado"),
    REESTRUCTURADO("Reestructurado")
}

enum class PaymentMethod(val displayName: String) {
    EFECTIVO("Efectivo"),
    TRANSFERENCIA("Transferencia"),
    BILLETERA_DIGITAL("Billetera digital"),
    TARJETA("Tarjeta"),
    OTRO("Otro")
}

enum class AlertType(val displayName: String) {
    PROXIMO_VENCIMIENTO("Próximo vencimiento"),
    VENCE_HOY("Vence hoy"),
    MORA_ACTIVA("Mora activa"),
    RIESGO_ALTO("Riesgo financiero elevado")
}

enum class AlertChannel(val displayName: String) {
    NOTIFICACION_PUSH("Notificación automática"),
    WHATSAPP_LISTO("Mensaje listo para enviar"),
    RECORDATORIO_INTERNO("Agenda del gestor")
}

inline fun <reified T : Enum<T>> safeEnumValueOf(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
}

data class Borrower(
    val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val businessName: String = "",
    val businessSector: String = BusinessSector.COMERCIO.name,
    val phone: String = "",
    val documentIdNumber: String = "",
    val address: String = "",
    val monthlyRevenue: Double = 0.0,
    val monthlyExpenses: Double = 0.0,
    val yearsInBusiness: Long = 0L,
    val hasGuarantor: Boolean = false,
    val notes: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    fun sectorEnum(): BusinessSector = safeEnumValueOf(businessSector, BusinessSector.COMERCIO)
    fun netMonthlyMargin(): Double = (monthlyRevenue - monthlyExpenses).coerceAtLeast(0.0)
}

data class Loan(
    val id: String = "",
    val userId: String = "",
    val borrowerId: String = "",
    val borrowerName: String = "",
    val businessName: String = "",
    val principalAmount: Double = 0.0,
    val interestRatePercent: Double = 0.0,
    val frequency: String = PaymentFrequency.SEMANAL.name,
    val termCount: Long = 1L,
    val installmentAmount: Double = 0.0,
    val totalPayable: Double = 0.0,
    val amountPaid: Double = 0.0,
    val paidInstallments: Long = 0L,
    val disbursedAtMillis: Long = 0L,
    val nextDueDateMillis: Long = 0L,
    val collateralDescription: String = "",
    val purpose: String = "",
    val status: String = LoanStatus.ACTIVO.name,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    fun frequencyEnum(): PaymentFrequency = safeEnumValueOf(frequency, PaymentFrequency.SEMANAL)
    fun statusEnum(): LoanStatus = safeEnumValueOf(status, LoanStatus.ACTIVO)
    fun remainingBalance(): Double = (totalPayable - amountPaid).coerceAtLeast(0.0)
    fun progressFraction(): Float =
        if (totalPayable <= 0.0) 0f else (amountPaid / totalPayable).toFloat().coerceIn(0f, 1f)
}

data class LoanPayment(
    val id: String = "",
    val userId: String = "",
    val loanId: String = "",
    val borrowerId: String = "",
    val borrowerName: String = "",
    val installmentNumber: Long = 1L,
    val amount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.EFECTIVO.name,
    val paidOnTime: Boolean = true,
    val daysLate: Long = 0L,
    val paidAtMillis: Long = 0L,
    val note: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    fun methodEnum(): PaymentMethod = safeEnumValueOf(paymentMethod, PaymentMethod.EFECTIVO)
}

data class ReminderAlert(
    val id: String = "",
    val userId: String = "",
    val loanId: String = "",
    val borrowerId: String = "",
    val borrowerName: String = "",
    val alertType: String = AlertType.PROXIMO_VENCIMIENTO.name,
    val channel: String = AlertChannel.NOTIFICACION_PUSH.name,
    val title: String = "",
    val message: String = "",
    val readFlag: Boolean = false,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    fun alertTypeEnum(): AlertType = safeEnumValueOf(alertType, AlertType.PROXIMO_VENCIMIENTO)
    fun channelEnum(): AlertChannel = safeEnumValueOf(channel, AlertChannel.NOTIFICACION_PUSH)
}
