package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BiasharaFormatters
import com.example.data.model.Business
import com.example.data.model.BusinessCategory
import com.example.data.model.Customer
import com.example.data.model.IndustryRecord
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomersCrmScreen(
    business: Business,
    customers: List<Customer>,
    onBack: () -> Unit,
    onAddCustomer: (Customer) -> Unit,
    onRecordRepayment: (Customer, Double, String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val cur = business.currency
    var showAddDialog by remember { mutableStateOf(false) }
    var repayTarget by remember { mutableStateOf<Customer?>(null) }
    var filterDebtorsOnly by remember { mutableStateOf(false) }

    val displayed = remember(customers, filterDebtorsOnly) {
        if (filterDebtorsOnly) customers.filter { it.outstandingBalance > 0 } else customers
    }
    val totalReceivables = remember(customers) { customers.sumOf { it.outstandingBalance } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Customers & Credit CRM") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = "Add Customer")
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
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Total Receivables", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = BiasharaFormatters.formatMoney(totalReceivables, cur),
                                style = MaterialTheme.typography.headlineSmall,
                                color = if (totalReceivables > 0) WarningAmber else EmeraldGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FilterChip(
                            selected = filterDebtorsOnly,
                            onClick = { filterDebtorsOnly = !filterDebtorsOnly },
                            label = { Text("Debtors (${customers.count { it.outstandingBalance > 0 }})") }
                        )
                    }
                }
            }

            if (displayed.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (filterDebtorsOnly) "No customers with outstanding balances." else "No customers added yet. Tap + to create a customer record.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(displayed, key = { it.id }) { cust ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cust.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${cust.phone} • ${cust.segment} • ${cust.loyaltyPoints} pts",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (cust.outstandingBalance > 0) {
                                    Text(
                                        "Owes ${BiasharaFormatters.formatMoney(cust.outstandingBalance, cur)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ErrorRed
                                    )
                                } else {
                                    Text(
                                        "Paid Up",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldGreen
                                    )
                                }
                            }
                            Text(
                                "Lifetime Spend: ${BiasharaFormatters.formatMoney(cust.totalSpent, cur)} • Credit Limit: ${BiasharaFormatters.formatMoney(cust.creditLimit, cur)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (cust.outstandingBalance > 0) {
                                    Button(
                                        onClick = { repayTarget = cust },
                                        modifier = Modifier.testTag("repay_debt_button")
                                    ) {
                                        Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Record Payment")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val statement = buildString {
                                            appendLine("${business.name} - Customer Statement")
                                            appendLine("Customer: ${cust.name} (${cust.phone})")
                                            appendLine("Total Purchases: ${BiasharaFormatters.formatMoney(cust.totalSpent, cur)}")
                                            appendLine("Loyalty Points: ${cust.loyaltyPoints}")
                                            appendLine("Outstanding Balance: ${BiasharaFormatters.formatMoney(cust.outstandingBalance, cur)}")
                                            if (!business.mpesaPaybillOrTill.isNullOrBlank()) {
                                                appendLine("Pay via M-PESA: ${business.mpesaPaybillOrTill}")
                                            }
                                        }
                                        BiasharaFormatters.shareText(context, "${cust.name} Statement", statement)
                                    }
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Statement")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var segment by remember { mutableStateOf("REGULAR") }
        var limitText by remember { mutableStateOf("5000") }
        var openingDebtText by remember { mutableStateOf("0") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Customer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true)
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("REGULAR", "VIP", "WHOLESALE", "CREDIT").forEach { seg ->
                            FilterChip(selected = segment == seg, onClick = { segment = seg }, label = { Text(seg) })
                        }
                    }
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = { Text("Credit Limit ($cur)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = openingDebtText,
                        onValueChange = { openingDebtText = it },
                        label = { Text("Opening Balance Owed ($cur)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank() && phone.isNotBlank()) {
                            onAddCustomer(
                                Customer(
                                    name = name.trim(),
                                    phone = phone.trim(),
                                    segment = segment,
                                    creditLimit = limitText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 5000.0,
                                    outstandingBalance = openingDebtText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                )
                            )
                            showAddDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }

    repayTarget?.let { target ->
        var amountText by remember { mutableStateOf(target.outstandingBalance.toString()) }
        var method by remember { mutableStateOf("MPESA") }
        AlertDialog(
            onDismissRequest = { repayTarget = null },
            title = { Text("Record Debt Repayment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${target.name} owes ${BiasharaFormatters.formatMoney(target.outstandingBalance, cur)}")
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount Paid ($cur)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MPESA", "CASH", "BANK").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull() ?: 0.0
                        if (amt > 0) {
                            onRecordRepayment(target, amt, method)
                            repayTarget = null
                        }
                    }
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { repayTarget = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndustryWorkspaceScreen(
    business: Business,
    records: List<IndustryRecord>,
    onBack: () -> Unit,
    onAddRecord: (IndustryRecord) -> Unit,
    onUpdateStatus: (String, String) -> Unit
) {
    BackHandler(onBack = onBack)
    val category = remember(business.category) { BusinessCategory.fromLabel(business.category) }
    val cur = business.currency
    var showAddDialog by remember { mutableStateOf(false) }

    val (itemNoun, statuses, hintTitle) = remember(category) {
        when (category) {
            BusinessCategory.RESTAURANT -> Triple("Table / Kitchen Ticket", listOf("OPEN", "PREPARING", "SERVED", "PAID"), "Table 4 - Nyama Choma")
            BusinessCategory.HOTEL -> Triple("Room / Guest Stay", listOf("BOOKED", "CHECKED_IN", "CHECKED_OUT"), "Room 102 - Deluxe")
            BusinessCategory.SALON -> Triple("Booking / Commission", listOf("BOOKED", "IN_SERVICE", "COMPLETED"), "Braiding - Stylist Amina")
            BusinessCategory.PHARMACY -> Triple("Batch / Prescription", listOf("ACTIVE", "NEAR_EXPIRY", "DISPENSED"), "Amoxicillin Batch #24B")
            BusinessCategory.HARDWARE -> Triple("Contractor Quote", listOf("DRAFT", "APPROVED", "DISPATCHED"), "Roofing Sheets Quote")
            BusinessCategory.AGRICULTURE -> Triple("Harvest / Crop Batch", listOf("HARVESTED", "GRADED", "SOLD"), "Hass Avocado Lot 12")
            BusinessCategory.SERVICES -> Triple("Client Engagement", listOf("PROPOSAL", "IN_PROGRESS", "BILLED"), "Annual Tax Audit")
            else -> Triple("Shelf / Bundle Task", listOf("OPEN", "ACTIVE", "CLOSED"), "Weekend Sugar Bundle")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(category.industryModuleTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_industry_record_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add $itemNoun")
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
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("${category.displayName} Workflow", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tailored operational tracker for ${business.name}. Tap any record's status chip to advance workflow stage.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            if (records.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No $itemNoun records yet. Tap + to create your first entry.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(records, key = { it.id }) { rec ->
                    val nextStatus = statuses.getOrElse((statuses.indexOf(rec.status) + 1) % statuses.size) { statuses.first() }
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
                                Text(rec.title, style = MaterialTheme.typography.titleSmall)
                                if (rec.subtitle.isNotBlank()) {
                                    Text(rec.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (rec.amount > 0) {
                                    Text(
                                        BiasharaFormatters.formatMoney(rec.amount, cur),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldGreen
                                    )
                                }
                                if (!rec.assigneeName.isNullOrBlank() || !rec.scheduledLabel.isNullOrBlank()) {
                                    Text(
                                        listOfNotNull(rec.assigneeName, rec.scheduledLabel).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(onClick = { onUpdateStatus(rec.id, nextStatus) }) {
                                Text(rec.status)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var subtitle by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("0") }
        var assignee by remember { mutableStateOf("") }
        var schedule by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New $itemNoun") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title *") },
                        placeholder = { Text(hintTitle) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = subtitle,
                        onValueChange = { subtitle = it },
                        label = { Text("Details / Reference") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Value / Quote ($cur)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = assignee,
                        onValueChange = { assignee = it },
                        label = { Text("Assigned Staff / Client") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = schedule,
                        onValueChange = { schedule = it },
                        label = { Text("Schedule / Expiry / Due") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onAddRecord(
                                IndustryRecord(
                                    moduleType = category.name,
                                    title = title.trim(),
                                    subtitle = subtitle.trim(),
                                    status = statuses.first(),
                                    amount = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                    assigneeName = assignee.trim().takeIf { it.isNotBlank() },
                                    scheduledLabel = schedule.trim().takeIf { it.isNotBlank() }
                                )
                            )
                            showAddDialog = false
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}
