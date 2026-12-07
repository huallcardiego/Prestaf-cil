package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import com.example.data.local.LocalAuthRepository
import com.example.data.local.LocalPortfolioRepository
import com.example.data.preferences.NotificationPreferencesRepository
import com.example.domain.engine.FinancialEngine
import com.example.domain.model.AlertChannel
import com.example.domain.model.AlertType
import com.example.domain.model.Loan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object PaymentReminderManager {

    const val CHANNEL_ID = "credigestor_cobranzas"
    private const val PERIODIC_WORK_NAME = "credigestor_periodic_payment_scan"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Alertas de Cobranza y Vencimientos"
            val descriptionText = "Recordatorios automáticos de cuotas próximas a vencer y préstamos en mora."
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun schedulePeriodicReminderWorker(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<PaymentCheckWorker>(12, TimeUnit.HOURS).build()
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun runImmediateScan(context: Context) {
        val request = OneTimeWorkRequestBuilder<PaymentCheckWorker>().build()
        WorkManager.getInstance(context.applicationContext).enqueue(request)
    }

    suspend fun evaluateAndDispatchReminders(context: Context): Int {
        ensureNotificationChannel(context)
        val session = LocalAuthRepository(context).getActiveSessionSnapshot() ?: return 0
        val prefs = NotificationPreferencesRepository(context).getSnapshot()
        if (!prefs.autoNotificationsEnabled) return 0

        val repo = LocalPortfolioRepository(context)
        val activeLoans = repo.fetchActiveLoansOnce(session.username)
        val now = System.currentTimeMillis()
        val dayStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
        val dateDisplay = SimpleDateFormat("dd MMM", Locale.forLanguageTag("es")).format(Date(now))
        var alertsTriggered = 0

        for (loan in activeLoans) {
            val daysUntil = FinancialEngine.daysUntilDue(loan.nextDueDateMillis, now)
            val alertSpec = buildAlertSpec(loan, daysUntil, prefs.leadDaysBeforeDue, prefs.notifyOnOverdue, prefs.currencySymbol, dateDisplay)
                ?: continue

            val deterministicId = "${loan.id}_${alertSpec.first.name}_$dayStamp"
            repo.saveAlert(
                userId = session.username,
                alertId = deterministicId,
                loanId = loan.id,
                borrowerId = loan.borrowerId,
                borrowerName = loan.borrowerName,
                alertType = alertSpec.first,
                channel = AlertChannel.NOTIFICACION_PUSH,
                title = alertSpec.second,
                message = alertSpec.third
            )
            alertsTriggered++

            if (hasNotificationPermission(context)) {
                postLocalNotification(
                    context = context,
                    notificationId = deterministicId.hashCode(),
                    title = alertSpec.second,
                    body = alertSpec.third
                )
            }
        }
        return alertsTriggered
    }

    private fun buildAlertSpec(
        loan: Loan,
        daysUntil: Int,
        leadDays: Int,
        notifyOverdue: Boolean,
        currency: String,
        @Suppress("UNUSED_PARAMETER") dateDisplay: String
    ): Triple<AlertType, String, String>? {
        val cuota = String.format(Locale.US, "%.2f", loan.installmentAmount)
        return when {
            daysUntil < 0 && notifyOverdue -> {
                val overdueDays = -daysUntil
                Triple(
                    AlertType.MORA_ACTIVA,
                    "Mora activa: ${loan.borrowerName}",
                    "${loan.businessName} presenta $overdueDays día(s) de atraso. Cuota pendiente: $currency $cuota."
                )
            }
            daysUntil == 0 -> Triple(
                AlertType.VENCE_HOY,
                "Cuota vence hoy: ${loan.borrowerName}",
                "Recuerda cobrar la cuota #${loan.paidInstallments + 1} de ${loan.businessName} por $currency $cuota."
            )
            daysUntil in 1..leadDays -> Triple(
                AlertType.PROXIMO_VENCIMIENTO,
                "Vence en $daysUntil día(s): ${loan.borrowerName}",
                "Cuota de ${loan.businessName} por $currency $cuota programada próximamente."
            )
            else -> null
        }
    }

    fun postLocalNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }
}
