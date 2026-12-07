package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AlertType
import com.example.domain.model.ReminderAlert
import com.example.notifications.PaymentReminderManager
import com.example.ui.components.formatDateShort
import com.example.ui.components.shareCollectionReminder
import com.example.ui.theme.StatusCriticalRisk
import com.example.ui.theme.StatusMediumRisk
import com.example.ui.viewmodel.PortfolioData

@Composable
fun AlertsScreen(
    data: PortfolioData,
    isSubmitting: Boolean,
    onToggleAutoNotifications: (Boolean) -> Unit,
    onChangeLeadDays: (Int) -> Unit,
    onToggleOverdueAlerts: (Boolean) -> Unit,
    onChangeCurrency: (String) -> Unit,
    onRunManualScan: () -> Unit,
    onMarkAlertRead: (String) -> Unit,
    onDeleteAlert: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(PaymentReminderManager.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    val prefs = data.preferences
    val currencies = listOf("$", "S/", "€", "Q", "Bs.")

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Column {
                Text(
                    text = "Notificaciones y Cobranza",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Recordatorios automáticos de cuotas y centro de alertas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Android 13+ Notification Permission Card
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Habilita las notificaciones del sistema",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = "Para recibir avisos automáticos en segundo plano cuando una cuota esté por vencer o entre en mora, concede el permiso de notificaciones.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Button(
                            onClick = {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            modifier = Modifier.testTag("request_notification_permission_button")
                        ) {
                            Text("Permitir notificaciones")
                        }
                    }
                }
            }
        }

        // Automation & Currency Settings Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Alertas automáticas", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Revisión periódica en segundo plano cada 12 horas",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.autoNotificationsEnabled,
                            onCheckedChange = onToggleAutoNotifications,
                            modifier = Modifier.testTag("auto_notifications_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Avisar cuotas vencidas (mora)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Genera alerta diaria para créditos con atraso",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.notifyOnOverdue,
                            onCheckedChange = onToggleOverdueAlerts
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Anticipación del aviso previo", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf(1, 2, 3, 5)) { days ->
                                FilterChip(
                                    selected = prefs.leadDaysBeforeDue == days,
                                    onClick = { onChangeLeadDays(days) },
                                    label = { Text("$days día(s) antes") }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Símbolo de moneda", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(currencies) { symbol ->
                                FilterChip(
                                    selected = prefs.currencySymbol == symbol,
                                    onClick = { onChangeCurrency(symbol) },
                                    label = { Text(symbol) }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onRunManualScan,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("run_reminder_scan_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Analizar vencimientos y notificar ahora")
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Historial de alertas (${data.alerts.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }

        if (data.alerts.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No hay alertas pendientes. Pulsa \"Analizar vencimientos y notificar ahora\" para revisar tus créditos activos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(data.alerts, key = { it.id }) { alert ->
                val linkedLoan = data.loans.firstOrNull { it.id == alert.loanId }
                AlertCard(
                    alert = alert,
                    onMarkRead = { onMarkAlertRead(alert.id) },
                    onDelete = { onDeleteAlert(alert.id) },
                    onShareReminder = if (linkedLoan != null) {
                        {
                            shareCollectionReminder(
                                context = context,
                                borrowerName = linkedLoan.borrowerName,
                                businessName = linkedLoan.businessName,
                                loan = linkedLoan,
                                currencySymbol = prefs.currencySymbol
                            )
                        }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun AlertCard(
    alert: ReminderAlert,
    onMarkRead: () -> Unit,
    onDelete: () -> Unit,
    onShareReminder: (() -> Unit)?
) {
    val accent = when (alert.alertTypeEnum()) {
        AlertType.MORA_ACTIVA, AlertType.RIESGO_ALTO -> StatusCriticalRisk
        AlertType.VENCE_HOY -> StatusMediumRisk
        AlertType.PROXIMO_VENCIMIENTO -> MaterialTheme.colorScheme.primary
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (alert.readFlag) {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (alert.readFlag) 0.dp else 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = accent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = alert.alertTypeEnum().displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = formatDateShort(alert.createdAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = alert.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (alert.readFlag) FontWeight.Medium else FontWeight.Bold
            )

            Text(
                text = alert.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onShareReminder != null) {
                    OutlinedButton(
                        onClick = onShareReminder,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Enviar al cliente")
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                Row {
                    if (!alert.readFlag) {
                        IconButton(onClick = onMarkRead) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircleOutline,
                                contentDescription = "Marcar como leída",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Eliminar alerta"
                        )
                    }
                }
            }
        }
    }
}
