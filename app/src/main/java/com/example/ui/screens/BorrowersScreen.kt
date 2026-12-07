package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.RiskTier
import com.example.domain.model.Borrower
import com.example.domain.model.LoanStatus
import com.example.ui.components.EmptyPortfolioState
import com.example.ui.components.RiskBadge
import com.example.ui.components.formatCurrency
import com.example.ui.components.sectorIcon
import com.example.ui.viewmodel.PortfolioData

private enum class BorrowerFilter(val label: String) {
    TODOS("Todos"),
    BAJO("Riesgo Bajo"),
    MEDIO("Riesgo Medio"),
    ALTO_CRITICO("Alto / Crítico")
}

@Composable
fun BorrowersScreen(
    data: PortfolioData,
    onAddBorrower: () -> Unit,
    onSelectBorrower: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(BorrowerFilter.TODOS) }
    val currency = data.preferences.currencySymbol

    val filteredBorrowers = remember(data.borrowers, data.assessments, query, selectedFilter) {
        data.borrowers.filter { borrower ->
            val matchesQuery = query.isBlank() ||
                borrower.fullName.contains(query, ignoreCase = true) ||
                borrower.businessName.contains(query, ignoreCase = true) ||
                borrower.phone.contains(query, ignoreCase = true)
            val tier = data.assessments[borrower.id]?.tier ?: RiskTier.BAJO
            val matchesTier = when (selectedFilter) {
                BorrowerFilter.TODOS -> true
                BorrowerFilter.BAJO -> tier == RiskTier.BAJO
                BorrowerFilter.MEDIO -> tier == RiskTier.MEDIO
                BorrowerFilter.ALTO_CRITICO -> tier == RiskTier.ALTO || tier == RiskTier.CRITICO
            }
            matchesQuery && matchesTier
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddBorrower,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_borrower_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Registrar comerciante")
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Comerciantes y Emprendedores",
                    style = MaterialTheme.typography.headlineSmall
                )

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar por nombre, negocio o teléfono...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_borrower_input")
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(BorrowerFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }

            if (data.borrowers.isEmpty()) {
                EmptyPortfolioState(
                    title = "Aún no tienes comerciantes",
                    subtitle = "Registra datos básicos del negocio, ingresos y garantías para habilitar préstamos y scoring automático.",
                    ctaLabel = "Agregar primer comerciante",
                    onAction = onAddBorrower
                )
            } else if (filteredBorrowers.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                ) {
                    Text(
                        text = "No se encontraron comerciantes con ese criterio.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredBorrowers, key = { it.id }) { borrower ->
                        val assessment = data.assessments[borrower.id]
                        val borrowerLoans = data.loans.filter { it.borrowerId == borrower.id }
                        val activeLoans = borrowerLoans.filter { it.statusEnum() != LoanStatus.PAGADO && it.remainingBalance() > 0.01 }
                        val pendingTotal = activeLoans.sumOf { it.remainingBalance() }

                        BorrowerCard(
                            borrower = borrower,
                            activeLoanCount = activeLoans.size,
                            pendingBalance = pendingTotal,
                            riskTier = assessment?.tier ?: RiskTier.BAJO,
                            riskScore = assessment?.riskScore ?: 0,
                            currency = currency,
                            onClick = { onSelectBorrower(borrower.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BorrowerCard(
    borrower: Borrower,
    activeLoanCount: Int,
    pendingBalance: Double,
    riskTier: RiskTier,
    riskScore: Int,
    currency: String,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("borrower_card_${borrower.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = sectorIcon(borrower.sectorEnum()),
                        contentDescription = borrower.sectorEnum().displayName,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = borrower.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    RiskBadge(tier = riskTier, score = riskScore)
                }

                Text(
                    text = "${borrower.businessName} • ${borrower.sectorEnum().displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Phone,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = borrower.phone,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = if (activeLoanCount > 0) {
                            "$activeLoanCount activo(s) • ${formatCurrency(pendingBalance, currency)}"
                        } else {
                            "Sin deuda activa"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (activeLoanCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
