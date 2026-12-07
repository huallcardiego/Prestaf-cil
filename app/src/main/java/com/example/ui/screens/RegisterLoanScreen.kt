package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.engine.FinancialEngine
import com.example.domain.model.Borrower
import com.example.domain.model.PaymentFrequency
import com.example.ui.components.RiskBadge
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatDateShort
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientStart
import com.example.ui.viewmodel.PortfolioData
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterLoanScreen(
    data: PortfolioData,
    preselectedBorrowerId: String?,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onRegisterLoan: (
        existingBorrower: Borrower?,
        clientName: String,
        businessName: String,
        phone: String,
        principal: Double,
        ratePercent: Double,
        frequency: PaymentFrequency,
        termCount: Int,
        disbursedAtMillis: Long,
        collateral: String,
        purpose: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = data.preferences.currencySymbol
    val initialBorrower = remember(preselectedBorrowerId, data.borrowers) {
        preselectedBorrowerId?.let { id -> data.borrowers.firstOrNull { it.id == id } }
    }
    val dateFormatter = remember {
        SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("es")).apply {
            isLenient = false
        }
    }

    var selectedBorrower by remember(initialBorrower?.id) { mutableStateOf(initialBorrower) }
    var clientName by remember(initialBorrower?.id) { mutableStateOf(initialBorrower?.fullName ?: "") }
    var businessName by remember(initialBorrower?.id) { mutableStateOf(initialBorrower?.businessName ?: "") }
    var phone by remember(initialBorrower?.id) { mutableStateOf(initialBorrower?.phone ?: "") }

    var amountText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf(dateFormatter.format(Date(System.currentTimeMillis()))) }
    var rateText by remember { mutableStateOf("12") }
    var termText by remember { mutableStateOf("8") }
    var frequency by remember { mutableStateOf(PaymentFrequency.SEMANAL) }
    var purpose by remember { mutableStateOf("Capital de trabajo") }
    var collateral by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedDateMillis = remember(dateText) {
        parseLocalDateMillis(dateText, dateFormatter)
    }
    val effectiveDateMillis = parsedDateMillis ?: System.currentTimeMillis()
    val parsedAmount = amountText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val parsedRate = rateText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val parsedTerms = termText.toIntOrNull()?.coerceIn(1, 365) ?: 1

    val schedule = remember(parsedAmount, parsedRate, frequency, parsedTerms, effectiveDateMillis) {
        FinancialEngine.calculateLoanSchedule(
            principal = parsedAmount,
            interestRatePercent = parsedRate,
            frequency = frequency,
            termCount = parsedTerms,
            disbursedAtMillis = effectiveDateMillis
        )
    }

    val projectedRisk = remember(selectedBorrower, schedule, data.loans, data.payments) {
        selectedBorrower?.let { borrower ->
            FinancialEngine.evaluateBorrowerRisk(
                borrower = borrower,
                borrowerLoans = data.loans.filter { it.borrowerId == borrower.id },
                borrowerPayments = data.payments.filter { it.borrowerId == borrower.id },
                nowMillis = System.currentTimeMillis(),
                simulatedMonthlyBurden = schedule.monthlyDebtBurden,
                simulatedPrincipal = parsedAmount
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Registrar nuevo préstamo") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("register_loan_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Live Financial Summary Hero Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(HeroGradientStart, HeroGradientEnd)))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Cuota ${frequency.displayName.lowercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                            Text(
                                text = formatCurrency(schedule.installmentAmount, currency),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (projectedRisk != null) {
                            RiskBadge(tier = projectedRisk.tier, score = projectedRisk.riskScore)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Total a cobrar: ${formatCurrency(schedule.totalPayable, currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Text(
                            text = "1.er cobro: ${formatDateShort(schedule.firstDueDateMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            // Section 1: Client Information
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
                    Text(
                        text = "Datos del cliente",
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (data.borrowers.isNotEmpty()) {
                        Text(
                            text = "Elegir existente o escribir nombre nuevo",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedBorrower == null,
                                    onClick = {
                                        selectedBorrower = null
                                        clientName = ""
                                        businessName = ""
                                        phone = ""
                                    },
                                    label = { Text("Cliente nuevo") }
                                )
                            }
                            items(data.borrowers, key = { it.id }) { item ->
                                FilterChip(
                                    selected = selectedBorrower?.id == item.id,
                                    onClick = {
                                        selectedBorrower = item
                                        clientName = item.fullName
                                        businessName = item.businessName
                                        phone = item.phone
                                        validationError = null
                                    },
                                    label = { Text(item.fullName) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = clientName,
                        onValueChange = { updated ->
                            clientName = updated
                            validationError = null
                            if (selectedBorrower != null && !updated.equals(selectedBorrower?.fullName, ignoreCase = true)) {
                                selectedBorrower = null
                            }
                        },
                        label = { Text("Nombre del cliente *") },
                        placeholder = { Text("ej. María Elena Quispe") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Person, contentDescription = null)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("register_loan_client_name_input")
                    )

                    AnimatedVisibility(visible = selectedBorrower == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = businessName,
                                onValueChange = { businessName = it },
                                label = { Text("Negocio (opcional)") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Storefront, contentDescription = null)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("register_loan_business_input")
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Teléfono") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Phone, contentDescription = null)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .testTag("register_loan_phone_input")
                            )
                        }
                    }
                }
            }

            // Section 2: Loan Amount, Date & Schedule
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
                    Text(
                        text = "Monto, fecha y condiciones",
                        style = MaterialTheme.typography.titleMedium
                    )

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            validationError = null
                        },
                        label = { Text("Monto del préstamo ($currency) *") },
                        placeholder = { Text("ej. 1500.00") },
                        leadingIcon = {
                            Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("register_loan_amount_input")
                    )

                    OutlinedTextField(
                        value = dateText,
                        onValueChange = {
                            dateText = it
                            validationError = null
                        },
                        label = { Text("Fecha del préstamo (dd/MM/yyyy) *") },
                        placeholder = { Text("ej. 07/12/2026") },
                        leadingIcon = {
                            Icon(Icons.Outlined.CalendarToday, contentDescription = null)
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.testTag("register_loan_date_picker_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DateRange,
                                    contentDescription = "Seleccionar fecha en calendario"
                                )
                            }
                        },
                        isError = dateText.isNotBlank() && parsedDateMillis == null,
                        supportingText = {
                            if (dateText.isNotBlank() && parsedDateMillis == null) {
                                Text("Usa el formato dd/MM/yyyy, por ejemplo 07/12/2026.")
                            } else {
                                Text("Toca el ícono del calendario o escribe la fecha.")
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("register_loan_date_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = {
                                rateText = it
                                validationError = null
                            },
                            label = { Text("Interés (%)") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("register_loan_rate_input")
                        )
                        OutlinedTextField(
                            value = termText,
                            onValueChange = {
                                termText = it
                                validationError = null
                            },
                            label = { Text("Cuotas") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("register_loan_term_input")
                        )
                    }

                    Text(
                        text = "Frecuencia de pago",
                        style = MaterialTheme.typography.labelLarge
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PaymentFrequency.entries) { freq ->
                            FilterChip(
                                selected = frequency == freq,
                                onClick = { frequency = freq },
                                label = { Text(freq.displayName) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = purpose,
                        onValueChange = { purpose = it },
                        label = { Text("Concepto o destino") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = collateral,
                        onValueChange = { collateral = it },
                        label = { Text("Garantía o respaldo (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (validationError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onBack,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.45f)
                        .height(52.dp)
                ) {
                    Text("Cancelar")
                }

                Button(
                    onClick = {
                        val trimmedName = clientName.trim()
                        val amount = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0
                        val rate = rateText.replace(",", ".").toDoubleOrNull() ?: -1.0
                        val terms = termText.toIntOrNull() ?: 0
                        val dateMs = parseLocalDateMillis(dateText, dateFormatter)
                        when {
                            trimmedName.length < 2 -> {
                                validationError = "Ingresa el nombre del cliente (mínimo 2 caracteres)."
                            }
                            amount <= 0.0 -> {
                                validationError = "Ingresa un monto válido mayor a 0."
                            }
                            dateMs == null -> {
                                validationError = "Ingresa una fecha válida con formato dd/MM/yyyy."
                            }
                            rate < 0.0 || rate > 200.0 -> {
                                validationError = "La tasa de interés debe estar entre 0% y 200%."
                            }
                            terms !in 1..365 -> {
                                validationError = "El número de cuotas debe estar entre 1 y 365."
                            }
                            else -> {
                                validationError = null
                                onRegisterLoan(
                                    selectedBorrower,
                                    trimmedName,
                                    businessName,
                                    phone,
                                    amount,
                                    rate,
                                    frequency,
                                    terms,
                                    dateMs,
                                    collateral,
                                    purpose
                                )
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(0.55f)
                        .height(52.dp)
                        .testTag("register_loan_submit_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Guardando...")
                    } else {
                        Text(
                            text = "Guardar préstamo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showDatePicker) {
        val initialUtcMillis = remember(effectiveDateMillis) {
            localMillisToUtcPickerMillis(effectiveDateMillis)
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            val localMillis = utcPickerMillisToLocalMillis(utcMillis)
                            dateText = dateFormatter.format(Date(localMillis))
                            validationError = null
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private fun parseLocalDateMillis(input: String, formatter: SimpleDateFormat): Long? {
    val clean = input.trim()
    if (!clean.matches(Regex("^\\d{2}/\\d{2}/\\d{4}$"))) return null
    return try {
        formatter.parse(clean)?.time
    } catch (_: Exception) {
        null
    }
}

private fun localMillisToUtcPickerMillis(localMillis: Long): Long {
    val localCal = Calendar.getInstance().apply { timeInMillis = localMillis }
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            localCal.get(Calendar.YEAR),
            localCal.get(Calendar.MONTH),
            localCal.get(Calendar.DAY_OF_MONTH),
            0,
            0,
            0
        )
    }
    return utcCal.timeInMillis
}

private fun utcPickerMillisToLocalMillis(utcMillis: Long): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    val localCal = Calendar.getInstance().apply {
        clear()
        set(
            utcCal.get(Calendar.YEAR),
            utcCal.get(Calendar.MONTH),
            utcCal.get(Calendar.DAY_OF_MONTH),
            12,
            0,
            0
        )
    }
    return localCal.timeInMillis
}
