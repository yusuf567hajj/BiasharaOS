package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BiasharaFormatters
import com.example.data.local.OfflineSaleEntity
import com.example.data.model.AppNotificationItem
import com.example.data.model.Business
import com.example.data.model.BusinessCategory
import com.example.data.model.Customer
import com.example.data.model.DateRangeFilter
import com.example.data.model.Expense
import com.example.data.model.FinancialSummary
import com.example.data.model.IndustryRecord
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.data.model.Supplier
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.DeepNavyElevated
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverviewDashboardScreen(
    businesses: List<Business>,
    activeBusiness: Business,
    selectedBranch: String,
    dateFilter: DateRangeFilter,
    summary: FinancialSummary,
    sales: List<Sale>,
    expenses: List<Expense>,
    products: List<Product>,
    customers: List<Customer>,
    suppliers: List<Supplier>,
    industryRecords: List<IndustryRecord>,
    offlineOutbox: List<OfflineSaleEntity>,
    notifications: List<AppNotificationItem>,
    onSelectBusiness: (String) -> Unit,
    onSelectBranch: (String) -> Unit,
    onDateFilterChange: (DateRangeFilter) -> Unit,
    onSyncOffline: () -> Unit,
    onOpenNewBusinessWizard: () -> Unit,
    onNavigateToPos: () -> Unit,
    onNavigateToBiasharaAi: () -> Unit,
    onNavigateToIndustry: () -> Unit
) {
    val context = LocalContext.current
    var showBusinessMenu by remember { mutableStateOf(false) }
    var showBranchMenu by remember { mutableStateOf(false) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }

    val cur = activeBusiness.currency
    val category = remember(activeBusiness.category) { BusinessCategory.fromLabel(activeBusiness.category) }
    val pendingOffline = remember(offlineOutbox) { offlineOutbox.filter { it.syncState != "SYNCED" } }
    val lowStockProducts = remember(products) { products.filter { it.quantity <= it.minStock } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Card with Deep Navy brand styling + Business/Branch switchers
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.linearGradient(listOf(DeepNavy, DeepNavyElevated)),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Box {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clickable { showBusinessMenu = true }
                                        .testTag("business_switcher")
                                ) {
                                    Text(
                                        text = activeBusiness.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "  ▼",
                                        color = Color(0xFF93C5FD),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                DropdownMenu(
                                    expanded = showBusinessMenu,
                                    onDismissRequest = { showBusinessMenu = false }
                                ) {
                                    businesses.forEach { b ->
                                        DropdownMenuItem(
                                            text = { Text("${b.name} (${b.currency})") },
                                            onClick = {
                                                showBusinessMenu = false
                                                onSelectBusiness(b.id)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Filled.AddBusiness, contentDescription = null) },
                                        text = { Text("Add New Business") },
                                        onClick = {
                                            showBusinessMenu = false
                                            onOpenNewBusinessWizard()
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${activeBusiness.category} • ${activeBusiness.subscriptionPlan}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF93C5FD)
                                )
                                Box {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.clickable { showBranchMenu = true }
                                    ) {
                                        Text(
                                            text = "$selectedBranch ▾",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showBranchMenu,
                                        onDismissRequest = { showBranchMenu = false }
                                    ) {
                                        activeBusiness.branches.forEach { br ->
                                            DropdownMenuItem(
                                                text = { Text(br) },
                                                onClick = {
                                                    showBranchMenu = false
                                                    onSelectBranch(br)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row {
                            IconButton(
                                onClick = { showGlobalSearch = true },
                                modifier = Modifier.testTag("global_search_button")
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = "Global search", tint = Color.White)
                            }
                            IconButton(
                                onClick = { showNotificationsDialog = true },
                                modifier = Modifier.testTag("notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (notifications.isNotEmpty()) {
                                            Badge { Text(notifications.size.toString()) }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.Notifications, contentDescription = "Notifications", tint = Color.White)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onNavigateToPos,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_pos_button")
                        ) {
                            Icon(Icons.Filled.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Sale")
                        }
                        OutlinedButton(
                            onClick = onNavigateToBiasharaAi,
                            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_ai_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFF34D399))
                            Spacer(Modifier.width(6.dp))
                            Text("Ask Biashara AI")
                        }
                    }
                }
            }
        }

        // Offline Sync Alert Banner (only shown if queued offline sales exist)
        if (pendingOffline.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CloudOff, contentDescription = null, tint = WarningAmber)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${pendingOffline.size} Offline Sale(s) Pending Sync",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Stored safely in local queue",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Button(onClick = onSyncOffline, modifier = Modifier.testTag("sync_offline_button")) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sync")
                        }
                    }
                }
            }
        }

        // Date Range Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DateRangeFilter.entries) { filter ->
                    FilterChip(
                        selected = dateFilter == filter,
                        onClick = { onDateFilterChange(filter) },
                        label = { Text(filter.label) }
                    )
                }
            }
        }

        // Primary Financial KPIs (All computed from real Firestore records)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = "Total Sales (${dateFilter.label})",
                        value = BiasharaFormatters.formatCompactMoney(summary.grossSales, cur),
                        subtitle = "${summary.totalTransactions} receipt(s)",
                        accentColor = PrimaryBlue,
                        modifier = Modifier.weight(1f)
                    )
                    val profitPositive = summary.netOperatingProfit >= 0
                    KpiCard(
                        title = "Est. Net Profit",
                        value = BiasharaFormatters.formatCompactMoney(summary.netOperatingProfit, cur),
                        subtitle = "Gross profit ${BiasharaFormatters.formatCompactMoney(summary.grossProfit, cur)}",
                        accentColor = if (profitPositive) EmeraldGreen else ErrorRed,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = "Cash / M-PESA In",
                        value = BiasharaFormatters.formatCompactMoney(summary.cashAndMpesaReceived, cur),
                        subtitle = "Expenses: ${BiasharaFormatters.formatCompactMoney(summary.operatingExpenses, cur)}",
                        accentColor = EmeraldGreen,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Customer Credit",
                        value = BiasharaFormatters.formatCompactMoney(summary.outstandingReceivables, cur),
                        subtitle = "Stock cost: ${BiasharaFormatters.formatCompactMoney(summary.stockValuationCost, cur)}",
                        accentColor = if (summary.outstandingReceivables > 0) WarningAmber else PrimaryBlue,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Sales vs Expenses Trend Chart (Canvas)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Financial Pulse (${dateFilter.label})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Sales vs COGS vs Operating Expenses",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                val csv = BiasharaFormatters.buildSalesAndFinanceCsv(activeBusiness, sales)
                                BiasharaFormatters.shareText(
                                    context,
                                    "${activeBusiness.name} Sales CSV",
                                    csv
                                )
                            }
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV")
                        }
                    }

                    if (summary.grossSales == 0.0 && summary.operatingExpenses == 0.0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Record your first POS sale or expense to visualize live performance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val maxVal = maxOf(
                            summary.grossSales,
                            summary.cogsTotal,
                            summary.operatingExpenses,
                            summary.grossProfit.coerceAtLeast(0.0),
                            1.0
                        )
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                        ) {
                            val bars = listOf(
                                summary.grossSales to PrimaryBlue,
                                summary.cogsTotal to WarningAmber,
                                summary.operatingExpenses to ErrorRed,
                                summary.netOperatingProfit.coerceAtLeast(0.0) to EmeraldGreen
                            )
                            val slotW = size.width / bars.size
                            val barW = slotW * 0.48f
                            bars.forEachIndexed { idx, (value, color) ->
                                val ratio = (value / maxVal).toFloat().coerceIn(0.04f, 1f)
                                val barH = size.height * ratio
                                val left = idx * slotW + (slotW - barW) / 2f
                                drawRoundRect(
                                    color = color,
                                    topLeft = Offset(left, size.height - barH),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            LegendDot("Sales", PrimaryBlue)
                            LegendDot("COGS", WarningAmber)
                            LegendDot("Expenses", ErrorRed)
                            LegendDot("Net Profit", EmeraldGreen)
                        }
                    }
                }
            }
        }

        // Industry-Specific Quick Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToIndustry() },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${category.displayName} Module",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = category.industryModuleTitle,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${industryRecords.size} active record(s) • Tap to open workflow",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Low-Stock Alerts
        if (lowStockProducts.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = WarningAmber)
                            Text("Low-Stock Alerts (${lowStockProducts.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        lowStockProducts.take(4).forEach { prod ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(prod.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(
                                    "${prod.quantity} / min ${prod.minStock} ${prod.unit}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ErrorRed
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = PrimaryBlue)
                        Text("Recent Transactions", style = MaterialTheme.typography.titleMedium)
                    }
                    if (sales.isEmpty()) {
                        Text(
                            "No transactions recorded yet for this business.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        sales.take(5).forEach { sale ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${sale.receiptNumber} • ${sale.itemsSummary}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${sale.paymentMethod} • ${BiasharaFormatters.formatTimestamp(sale.createdAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    BiasharaFormatters.formatMoney(sale.totalAmount, cur),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (sale.status == "REFUNDED") ErrorRed else EmeraldGreen
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGlobalSearch) {
        GlobalSearchDialog(
            currency = cur,
            products = products,
            sales = sales,
            customers = customers,
            suppliers = suppliers,
            expenses = expenses,
            onDismiss = { showGlobalSearch = false }
        )
    }

    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            title = { Text("Business Notification Centre") },
            text = {
                if (notifications.isEmpty()) {
                    Text("All clear! No low-stock alerts, overdue debts, or pending syncs.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        notifications.forEach { n ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("[${n.category}] ${n.title}", style = MaterialTheme.typography.titleSmall)
                                    Text(n.body, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsDialog = false }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, RoundedCornerShape(3.dp))
        )
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun GlobalSearchDialog(
    currency: String,
    products: List<Product>,
    sales: List<Sale>,
    customers: List<Customer>,
    suppliers: List<Supplier>,
    expenses: List<Expense>,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val matchedProducts = remember(q, products) {
        if (q.isEmpty()) emptyList() else products.filter {
            it.name.lowercase().contains(q) || it.sku.lowercase().contains(q) || (it.barcode?.lowercase()?.contains(q) == true)
        }.take(4)
    }
    val matchedCustomers = remember(q, customers) {
        if (q.isEmpty()) emptyList() else customers.filter {
            it.name.lowercase().contains(q) || it.phone.lowercase().contains(q)
        }.take(4)
    }
    val matchedSales = remember(q, sales) {
        if (q.isEmpty()) emptyList() else sales.filter {
            it.receiptNumber.lowercase().contains(q) || it.itemsSummary.lowercase().contains(q)
        }.take(4)
    }
    val matchedSuppliers = remember(q, suppliers) {
        if (q.isEmpty()) emptyList() else suppliers.filter {
            it.name.lowercase().contains(q) || it.productsSummary.lowercase().contains(q)
        }.take(3)
    }
    val matchedExpenses = remember(q, expenses) {
        if (q.isEmpty()) emptyList() else expenses.filter {
            it.title.lowercase().contains(q) || it.category.lowercase().contains(q)
        }.take(3)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Global Business Search") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search products, receipts, customers, suppliers...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (q.isEmpty()) {
                    Text("Type a keyword, SKU, barcode, or receipt number.", style = MaterialTheme.typography.bodySmall)
                } else {
                    matchedProducts.forEach {
                        Text("• [Product] ${it.name} (${BiasharaFormatters.formatMoney(it.sellingPrice, currency)})", style = MaterialTheme.typography.bodySmall)
                    }
                    matchedSales.forEach {
                        Text("• [Receipt] ${it.receiptNumber} (${BiasharaFormatters.formatMoney(it.totalAmount, currency)})", style = MaterialTheme.typography.bodySmall)
                    }
                    matchedCustomers.forEach {
                        Text("• [Customer] ${it.name} (${it.phone})", style = MaterialTheme.typography.bodySmall)
                    }
                    matchedSuppliers.forEach {
                        Text("• [Supplier] ${it.name}", style = MaterialTheme.typography.bodySmall)
                    }
                    matchedExpenses.forEach {
                        Text("• [Expense] ${it.title} (${BiasharaFormatters.formatMoney(it.amount, currency)})", style = MaterialTheme.typography.bodySmall)
                    }
                    if (matchedProducts.isEmpty() && matchedSales.isEmpty() && matchedCustomers.isEmpty() && matchedSuppliers.isEmpty() && matchedExpenses.isEmpty()) {
                        Text("No matching records found.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
