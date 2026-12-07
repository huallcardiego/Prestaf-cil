package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.PrecisionManufacturing
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.engine.FinancialEngine
import com.example.domain.engine.RiskTier
import com.example.domain.engine.SectorExposure
import com.example.domain.model.BusinessSector
import com.example.domain.model.Loan
import com.example.domain.model.LoanStatus
import com.example.ui.theme.StatusCriticalRisk
import com.example.ui.theme.StatusCriticalRiskContainer
import com.example.ui.theme.StatusHighRisk
import com.example.ui.theme.StatusHighRiskContainer
import com.example.ui.theme.StatusLowRisk
import com.example.ui.theme.StatusLowRiskContainer
import com.example.ui.theme.StatusMediumRisk
import com.example.ui.theme.StatusMediumRiskContainer
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatCurrency(amount: Double, symbol: String): String {
    val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    return "$symbol ${formatter.format(amount)}"
}

fun formatDateShort(millis: Long): String {
    if (millis <= 0L) return "Sin fecha"
    return SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("es")).format(Date(millis))
}

fun formatDueStatusText(daysUntil: Int): String = when {
    daysUntil < -1 -> "Atraso de ${-daysUntil} días"
    daysUntil == -1 -> "Venció ayer"
    daysUntil == 0 -> "Vence hoy"
    daysUntil == 1 -> "Vence mañana"
    else -> "En $daysUntil días"
}

fun sectorIcon(sector: BusinessSector): ImageVector = when (sector) {
    BusinessSector.COMERCIO -> Icons.Outlined.Storefront
    BusinessSector.ALIMENTOS -> Icons.Outlined.Fastfood
    BusinessSector.SERVICIOS -> Icons.Outlined.Handyman
    BusinessSector.MANUFACTURA -> Icons.Outlined.PrecisionManufacturing
    BusinessSector.TECNOLOGIA -> Icons.Outlined.LaptopMac
    BusinessSector.OTRO -> Icons.Outlined.WorkOutline
}

fun riskColors(tier: RiskTier): Pair<Color, Color> = when (tier) {
    RiskTier.BAJO -> StatusLowRisk to StatusLowRiskContainer
    RiskTier.MEDIO -> StatusMediumRisk to StatusMediumRiskContainer
    RiskTier.ALTO -> StatusHighRisk to StatusHighRiskContainer
    RiskTier.CRITICO -> StatusCriticalRisk to StatusCriticalRiskContainer
}

fun loanStatusColors(status: LoanStatus): Pair<Color, Color> = when (status) {
    LoanStatus.ACTIVO -> StatusLowRisk to StatusLowRiskContainer
    LoanStatus.POR_VENCER -> StatusMediumRisk to StatusMediumRiskContainer
    LoanStatus.MOROSO -> StatusCriticalRisk to StatusCriticalRiskContainer
    LoanStatus.PAGADO -> Color(0xFF335C67) to Color(0xFFDCEEF2)
    LoanStatus.REESTRUCTURADO -> Color(0xFF4C4391) to Color(0xFFE7E4FA)
}

@Composable
fun RiskBadge(
    tier: RiskTier,
    score: Int? = null,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = riskColors(tier)
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (score != null) "${tier.shortLabel} • $score" else tier.shortLabel,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun LoanStatusChip(
    status: LoanStatus,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = loanStatusColors(status)
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = status.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PortfolioGaugeCanvas(
    riskScore: Int,
    tier: RiskTier,
    modifier: Modifier = Modifier
) {
    val (tierColor, _) = riskColors(tier)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val sweepFraction = (riskScore.coerceIn(0, 100) / 100f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(164.dp)
    ) {
        Canvas(modifier = Modifier.size(152.dp)) {
            val strokeWidth = 14.dp.toPx()
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            drawArc(
                color = tierColor,
                startAngle = 140f,
                sweepAngle = 260f * sweepFraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$riskScore",
                style = MaterialTheme.typography.displaySmall,
                color = tierColor
            )
            Text(
                text = "Índice de riesgo",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            RiskBadge(tier = tier)
        }
    }
}

@Composable
fun SectorExposureChart(
    exposures: List<SectorExposure>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val maxPending = exposures.maxOfOrNull { it.totalPending }?.coerceAtLeast(1.0) ?: 1.0
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        exposures.forEach { item ->
            val ratio = (item.totalPending / maxPending).toFloat().coerceIn(0.04f, 1f)
            val barColor = if (item.overdueCount > 0) StatusMediumRisk else MaterialTheme.colorScheme.primary
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${item.sectorName} (${item.loanCount})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = formatCurrency(item.totalPending, currencySymbol),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio)
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(barColor)
                    )
                }
                if (item.overdueCount > 0) {
                    Text(
                        text = "${item.overdueCount} préstamo(s) con atraso en este rubro",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusHighRisk
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyPortfolioState(
    title: String,
    subtitle: String,
    ctaLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_portfolio_1796659461783),
            contentDescription = "Ilustración de cartera de préstamos",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .height(180.dp)
                .clip(RoundedCornerShape(22.dp))
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onAction,
            modifier = Modifier.testTag("empty_state_cta_button")
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(ctaLabel)
        }
    }
}

fun shareCollectionReminder(
    context: Context,
    borrowerName: String,
    businessName: String,
    loan: Loan,
    currencySymbol: String
) {
    val days = FinancialEngine.daysUntilDue(loan.nextDueDateMillis, System.currentTimeMillis())
    val dueText = formatDueStatusText(days).lowercase(Locale.forLanguageTag("es"))
    val cuota = formatCurrency(loan.installmentAmount, currencySymbol)
    val saldo = formatCurrency(loan.remainingBalance(), currencySymbol)
    val message = "Hola $borrowerName ($businessName), te saludamos cordialmente desde Prestafácil. " +
        "Te recordamos tu cuota #${loan.paidInstallments + 1} por $cuota ($dueText, fecha ${formatDateShort(loan.nextDueDateMillis)}). " +
        "Saldo pendiente total: $saldo. ¡Gracias por tu puntualidad!"

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Recordatorio de cuota - $businessName")
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(intent, "Enviar recordatorio de pago"))
}
