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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BiasharaFormatters
import com.example.data.model.Business
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.StockMovement
import com.example.data.model.Supplier
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.WarningAmber

@Composable
fun InventoryScreen(
    business: Business,
    products: List<Product>,
    stockMovements: List<StockMovement>,
    suppliers: List<Supplier>,
    purchaseOrders: List<PurchaseOrder>,
    onAddProduct: (Product) -> Unit,
    onAdjustStock: (Product, Double, String, String) -> Unit,
    onArchiveProduct: (Product) -> Unit,
    onAddSupplier: (Supplier) -> Unit,
    onCreatePo: (PurchaseOrder) -> Unit,
    onAdvancePo: (PurchaseOrder, String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddProduct by remember { mutableStateOf(false) }
    var productToAdjust by remember { mutableStateOf<Product?>(null) }
    var showAddSupplier by remember { mutableStateOf(false) }
    var showCreatePo by remember { mutableStateOf(false) }

    val cur = business.currency
    val costVal = remember(products) { products.sumOf { it.buyingPrice * it.quantity } }
    val retailVal = remember(products) { products.sumOf { it.sellingPrice * it.quantity } }

    Scaffold(
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = { showAddProduct = true },
                    modifier = Modifier.testTag("add_product_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add product")
                }
            } else if (selectedTab == 2) {
                FloatingActionButton(
                    onClick = { showAddSupplier = true },
                    modifier = Modifier.testTag("add_supplier_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add supplier")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Stock (${products.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Movements") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Suppliers") })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Stock Cost Value", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            BiasharaFormatters.formatMoney(costVal, cur),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = PrimaryBlue,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Retail Valuation", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            BiasharaFormatters.formatMoney(retailVal, cur),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = EmeraldGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        if (products.isEmpty()) {
                            item {
                                Text(
                                    "Tap + to add your first product or service.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(products, key = { it.id }) { prod ->
                                val isLow = prod.quantity <= prod.minStock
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
                                            Text(prod.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "SKU: ${prod.sku} • Buy ${BiasharaFormatters.formatMoney(prod.buyingPrice, cur)} • Sell ${BiasharaFormatters.formatMoney(prod.sellingPrice, cur)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                "On Hand: ${prod.quantity} ${prod.unit} (Min ${prod.minStock})${if (!prod.expiryDateLabel.isNullOrBlank()) " • Exp: ${prod.expiryDateLabel}" else ""}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isLow) ErrorRed else EmeraldGreen
                                            )
                                        }
                                        Row {
                                            IconButton(onClick = { productToAdjust = prod }) {
                                                Icon(Icons.Filled.SwapVert, contentDescription = "Adjust stock", tint = PrimaryBlue)
                                            }
                                            IconButton(onClick = { onArchiveProduct(prod) }) {
                                                Icon(Icons.Filled.Archive, contentDescription = "Archive product", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(64.dp)) }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (stockMovements.isEmpty()) {
                            item {
                                Text(
                                    "Every stock adjustment, restock, transfer, and sale deduction is logged here immutably.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        } else {
                            items(stockMovements, key = { it.id }) { mov ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${mov.productName} (${mov.movementType})", style = MaterialTheme.typography.titleSmall)
                                            Text(mov.reason, style = MaterialTheme.typography.bodySmall)
                                            Text(
                                                "By ${mov.actorName} • ${BiasharaFormatters.formatTimestamp(mov.createdAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = if (mov.quantityDelta >= 0) "+${mov.quantityDelta}" else "${mov.quantityDelta}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (mov.quantityDelta >= 0) EmeraldGreen else ErrorRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Suppliers & Price Comparison", style = MaterialTheme.typography.titleMedium)
                                if (suppliers.isNotEmpty()) {
                                    OutlinedButton(onClick = { showCreatePo = true }) {
                                        Text("New PO")
                                    }
                                }
                            }
                        }
                        if (suppliers.isEmpty()) {
                            item {
                                Text("Tap + to register your first supplier.", style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            items(suppliers, key = { it.id }) { sup ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(sup.name, style = MaterialTheme.typography.titleMedium)
                                            Text("★ ${sup.rating}", color = WarningAmber, style = MaterialTheme.typography.labelLarge)
                                        }
                                        Text("${sup.category} • ${sup.phone}", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            "Supplies: ${sup.productsSummary} (Ref price: ${BiasharaFormatters.formatMoney(sup.unitPriceHint, cur)})",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }

                        if (purchaseOrders.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(6.dp))
                                Text("Purchase Orders", style = MaterialTheme.typography.titleMedium)
                            }
                            items(purchaseOrders, key = { it.id }) { po ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(po.supplierName, style = MaterialTheme.typography.titleSmall)
                                            Text(po.status, color = PrimaryBlue, style = MaterialTheme.typography.labelLarge)
                                        }
                                        Text("${po.itemsSummary} • ${BiasharaFormatters.formatMoney(po.totalCost, cur)}", style = MaterialTheme.typography.bodySmall)
                                        if (po.status == "ORDERED") {
                                            Button(onClick = { onAdvancePo(po, "RECEIVED") }) { Text("Mark Goods Received") }
                                        } else if (po.status == "RECEIVED") {
                                            Button(onClick = { onAdvancePo(po, "PAID") }) { Text("Mark Paid") }
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(64.dp)) }
                    }
                }
            }
        }
    }

    if (showAddProduct) {
        AddProductDialog(
            currency = cur,
            onDismiss = { showAddProduct = false },
            onSave = { prod ->
                showAddProduct = false
                onAddProduct(prod)
            }
        )
    }

    productToAdjust?.let { target ->
        AdjustStockDialog(
            product = target,
            onDismiss = { productToAdjust = null },
            onConfirm = { delta, type, reason ->
                productToAdjust = null
                onAdjustStock(target, delta, type, reason)
            }
        )
    }

    if (showAddSupplier) {
        AddSupplierDialog(
            currency = cur,
            onDismiss = { showAddSupplier = false },
            onSave = { sup ->
                showAddSupplier = false
                onAddSupplier(sup)
            }
        )
    }

    if (showCreatePo && suppliers.isNotEmpty()) {
        CreatePoDialog(
            currency = cur,
            suppliers = suppliers,
            onDismiss = { showCreatePo = false },
            onSave = { po ->
                showCreatePo = false
                onCreatePo(po)
            }
        )
    }
}

@Composable
private fun AddProductDialog(
    currency: String,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var sku by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("General") }
    var unit by remember { mutableStateOf("Pcs") }
    var buyPrice by remember { mutableStateOf("") }
    var sellPrice by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("10") }
    var minStock by remember { mutableStateOf("5") }
    var batch by remember { mutableStateOf("") }
    var expiry by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Inventory Item") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name *") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("Barcode") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = buyPrice, onValueChange = { buyPrice = it }, label = { Text("Buy ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sellPrice, onValueChange = { sellPrice = it }, label = { Text("Sell ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Opening Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minStock, onValueChange = { minStock = it }, label = { Text("Min Alert") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text("Batch # (opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = expiry, onValueChange = { expiry = it }, label = { Text("Expiry (opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        Product(
                            name = name.trim(),
                            sku = sku.trim(),
                            barcode = barcode.trim().takeIf { it.isNotBlank() },
                            category = category.trim().ifBlank { "General" },
                            unit = unit.trim().ifBlank { "Pcs" },
                            buyingPrice = buyPrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            sellingPrice = sellPrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            quantity = qty.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            minStock = minStock.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 5.0,
                            batchNumber = batch.trim().takeIf { it.isNotBlank() },
                            expiryDateLabel = expiry.trim().takeIf { it.isNotBlank() }
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) { Text("Save Product") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdjustStockDialog(
    product: Product,
    onDismiss: () -> Unit,
    onConfirm: (Double, String, String) -> Unit
) {
    var deltaText by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("RESTOCK") }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Traceable Stock Adjustment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${product.name} (Current: ${product.quantity} ${product.unit})", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("RESTOCK", "ADJUSTMENT", "TRANSFER", "RETURN").forEach { type ->
                        FilterChip(selected = selectedType == type, onClick = { selectedType = type }, label = { Text(type) })
                    }
                }
                OutlinedTextField(
                    value = deltaText,
                    onValueChange = { deltaText = it },
                    label = { Text("Qty Change (e.g. +10 or -2)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Audit Reason *") },
                    placeholder = { Text("e.g. Restock from supplier / Damaged") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            val delta = deltaText.toDoubleOrNull() ?: 0.0
            Button(
                onClick = { onConfirm(delta, selectedType, reason) },
                enabled = delta != 0.0 && reason.isNotBlank()
            ) { Text("Apply & Audit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddSupplierDialog(
    currency: String,
    onDismiss: () -> Unit,
    onSave: (Supplier) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Wholesale") }
    var products by remember { mutableStateOf("") }
    var priceHint by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register Supplier") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Supplier Name *") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone *") }, singleLine = true)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(value = products, onValueChange = { products = it }, label = { Text("Products Supplied *") }, singleLine = true)
                OutlinedTextField(value = priceHint, onValueChange = { priceHint = it }, label = { Text("Reference Unit Price ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        Supplier(
                            name = name.trim(),
                            phone = phone.trim(),
                            category = category.trim().ifBlank { "Wholesale" },
                            productsSummary = products.trim().ifBlank { "General goods" },
                            unitPriceHint = priceHint.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        )
                    )
                },
                enabled = name.isNotBlank() && phone.length >= 3
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreatePoDialog(
    currency: String,
    suppliers: List<Supplier>,
    onDismiss: () -> Unit,
    onSave: (PurchaseOrder) -> Unit
) {
    var selectedSup by remember { mutableStateOf(suppliers.first()) }
    var items by remember { mutableStateOf("") }
    var totalCost by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Purchase Order") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select Supplier", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    suppliers.take(6).forEach { s ->
                        FilterChip(selected = selectedSup.id == s.id, onClick = { selectedSup = s }, label = { Text(s.name) })
                    }
                }
                OutlinedTextField(value = items, onValueChange = { items = it }, label = { Text("Items & Quantities *") }, singleLine = true)
                OutlinedTextField(value = totalCost, onValueChange = { totalCost = it }, label = { Text("Total PO Cost ($currency) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            }
        },
        confirmButton = {
            val cost = totalCost.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    onSave(
                        PurchaseOrder(
                            supplierId = selectedSup.id,
                            supplierName = selectedSup.name,
                            itemsSummary = items.trim(),
                            totalCost = cost
                        )
                    )
                },
                enabled = items.isNotBlank() && cost > 0
            ) { Text("Issue PO") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
