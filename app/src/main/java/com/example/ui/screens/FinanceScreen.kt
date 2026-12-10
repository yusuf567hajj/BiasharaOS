package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BiasharaFormatters
import com.example.data.model.Business
import com.example.data.model.DateRangeFilter
import com.example.data.model.EXPENSE_CATEGORIES
import com.example.data.model.Expense
import com.example.data.model.FinancialSummary
import com.example.data.model.Sale
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.WarningAmber

@Composable
fun FinanceScreen(
    business: Business,
    dateFilter: DateRangeFilter,
    summary: FinancialSummary,
    sales: List<Sale>,
    expenses: List<Expense>,
    onAddExpense: (Expense) -> Unit
) {
    val context = LocalContext.current
    var showAddExpense by remember { mutableStateOf(false) }
    val cur = business.currency

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddExpense = true },
                modifier = Modifier.testTag("add_expense_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add expense")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Profit & Loss Statement Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Profit & Loss (${dateFilter.label})", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(
                                onClick = {
                                    val pnlText = buildString {
                                        appendLine("${business.name} - Profit & Loss (${dateFilter.label})")
                                        appendLine("Gross Sales: ${BiasharaFormatters.formatMoney(summary.grossSales, cur)}")
                                        appendLine("COGS: ${BiasharaFormatters.formatMoney(summary.cogsTotal, cur)}")
                                        appendLine("Gross Profit: ${BiasharaFormatters.formatMoney(summary.grossProfit, cur)}")
                                        appendLine("Operating Expenses: ${BiasharaFormatters.formatMoney(summary.operatingExpenses, cur)}")
                                        appendLine("Net Operating Profit: ${BiasharaFormatters.formatMoney(summary.netOperatingProfit, cur)}")
                                        appendLine("Cash/M-PESA Collected: ${BiasharaFormatters.formatMoney(summary.cashAndMpesaReceived, cur)}")
                                        appendLine("Outstanding Receivables: ${BiasharaFormatters.formatMoney(summary.outstandingReceivables, cur)}")
                                    }
                                    BiasharaFormatters.shareText(context, "${business.name} P&L Report", pnlText)
                                }
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Export")
                            }
                        }

                        LedgerRow("Gross Sales Revenue", BiasharaFormatters.formatMoney(summary.grossSales, cur), PrimaryBlue)
                        LedgerRow("Cost of Goods Sold (COGS)", "-${BiasharaFormatters.formatMoney(summary.cogsTotal, cur)}", WarningAmber)
                        HorizontalDivider()
                        LedgerRow("Estimated Gross Profit", BiasharaFormatters.formatMoney(summary.grossProfit, cur), EmeraldGreen)
                        LedgerRow("Operating Expenses", "-${BiasharaFormatters.formatMoney(summary.operatingExpenses, cur)}", ErrorRed)
                        HorizontalDivider()
                        LedgerRow(
                            "Net Operating Profit",
                            BiasharaFormatters.formatMoney(summary.netOperatingProfit, cur),
                            if (summary.netOperatingProfit >= 0) EmeraldGreen else ErrorRed,
                            bold = true
                        )
                        if (business.inventoryEnabled) {
                            Text(
                                "Accounting note: 'Stock Purchases' expenses are excluded from OpEx above to prevent double-counting alongside inventory COGS.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Cash Flow & Balances Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Cash Flow & Balances", style = MaterialTheme.typography.titleMedium)
                        LedgerRow("Cash / M-PESA / Bank Received", BiasharaFormatters.formatMoney(summary.cashAndMpesaReceived, cur), EmeraldGreen)
                        LedgerRow("Credit Issued (Unpaid Sales)", BiasharaFormatters.formatMoney(summary.creditSalesTotal, cur), WarningAmber)
                        LedgerRow("Accounts Receivable (Customer Debts)", BiasharaFormatters.formatMoney(summary.outstandingReceivables, cur), WarningAmber)
                        LedgerRow("Accounts Payable (Suppliers)", BiasharaFormatters.formatMoney(summary.supplierPayables, cur), ErrorRed)
                    }
                }
            }

            // KRA / Tax Readiness Card
            item {
                val periodTax = remember(sales) { sales.filter { it.status != "REFUNDED" }.sumOf { it.taxAmount } }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = PrimaryBlue)
                            Text("Tax & KRA eTIMS Readiness", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            "Configured Rate: ${business.taxRatePercent}% (${if (business.taxInclusive) "Tax-Inclusive" else "Tax-Exclusive"}) • Period VAT: ${BiasharaFormatters.formatMoney(periodTax, cur)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "Invoice numbering and tax categories are KRA eTIMS-ready. Formal KRA eTIMS certification requires approved VSCU/OSCU credentials.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Expenses List
            item {
                Text("Expenses (${expenses.size})", style = MaterialTheme.typography.titleMedium)
            }

            if (expenses.isEmpty()) {
                item {
                    Text(
                        "No expenses recorded in this period. Tap + to log rent, electricity, salaries, or transport.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(expenses, key = { it.id }) { exp ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${exp.category} • ${exp.paymentMethod}${if (exp.recurring) " • Recurring" else ""} • ${BiasharaFormatters.formatShortDate(exp.createdAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                BiasharaFormatters.formatMoney(exp.amount, cur),
                                style = MaterialTheme.typography.titleSmall,
                                color = ErrorRed
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showAddExpense) {
        AddExpenseDialog(
            currency = cur,
            onDismiss = { showAddExpense = false },
            onSave = { exp ->
                showAddExpense = false
                onAddExpense(exp)
            }
        )
    }
}

@Composable
private fun LedgerRow(
    label: String,
    amount: String,
    color: Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium
        )
        Text(
            amount,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = color,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddExpenseDialog(
    currency: String,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(EXPENSE_CATEGORIES.first()) }
    var amountText by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("MPESA") }
    var reference by remember { mutableStateOf("") }
    var recurring by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Business Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Description *") }, singleLine = true)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currency) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EXPENSE_CATEGORIES.forEach { cat ->
                        FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CASH", "MPESA", "BANK").forEach { m ->
                        FilterChip(selected = paymentMethod == m, onClick = { paymentMethod = m }, label = { Text(m) })
                    }
                }
                OutlinedTextField(value = reference, onValueChange = { reference = it }, label = { Text("Reference / Receipt #") }, singleLine = true)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recurring Monthly Expense")
                    Switch(checked = recurring, onCheckedChange = { recurring = it })
                }
            }
        },
        confirmButton = {
            val amt = amountText.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    onSave(
                        Expense(
                            title = title.trim(),
                            category = selectedCategory,
                            amount = amt,
                            paymentMethod = paymentMethod,
                            reference = reference.trim().takeIf { it.isNotBlank() },
                            recurring = recurring
                        )
                    )
                },
                enabled = title.isNotBlank() && amt > 0
            ) { Text("Save Expense") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
