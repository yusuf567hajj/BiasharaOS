package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BiasharaFormatters
import com.example.data.model.Business
import com.example.data.model.CartItem
import com.example.data.model.Customer
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PosScreen(
    business: Business,
    products: List<Product>,
    customers: List<Customer>,
    sales: List<Sale>,
    cart: List<CartItem>,
    lastReceiptSale: Sale?,
    isSubmitting: Boolean,
    onAddToCart: (Product) -> Unit,
    onUpdateQty: (String, Double) -> Unit,
    onClearCart: () -> Unit,
    onCheckout: (
        discountAmount: Double,
        paymentMethod: String,
        paymentReference: String?,
        amountPaid: Double,
        customer: Customer?
    ) -> Unit,
    onDismissReceipt: () -> Unit,
    onRefundSale: (Sale) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var showBarcodeDialog by remember { mutableStateOf(false) }

    val cur = business.currency
    val categories = remember(products) {
        listOf("All") + products.map { it.category }.distinct().sorted()
    }
    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        products.filter { prod ->
            (selectedCategory == "All" || prod.category == selectedCategory) &&
                (q.isEmpty() ||
                    prod.name.lowercase().contains(q) ||
                    prod.sku.lowercase().contains(q) ||
                    (prod.barcode?.lowercase()?.contains(q) == true))
        }
    }

    val cartSubtotal = remember(cart) { BiasharaFormatters.round2(cart.sumOf { it.lineTotal }) }
    val cartItemCount = remember(cart) { cart.sumOf { it.qty.toInt().coerceAtLeast(1) } }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("POS Register") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Receipts (${sales.size})") }
            )
        }

        if (selectedTab == 0) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search item, SKU or barcode") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pos_search_input")
                    )
                    OutlinedButton(
                        onClick = { showBarcodeDialog = true },
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "Barcode lookup")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filteredProducts.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(20.dp)) {
                                    Text("No products available in catalog", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Add products in Inventory to ring up sales here in seconds.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredProducts, key = { it.id }) { prod ->
                            val inCart = cart.firstOrNull { it.product.id == prod.id }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAddToCart(prod) },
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
                                            "${prod.sku} • Stock: ${prod.quantity} ${prod.unit}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (prod.quantity <= prod.minStock) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            BiasharaFormatters.formatMoney(prod.sellingPrice, cur),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = PrimaryBlue,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (inCart != null) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { onUpdateQty(prod.id, inCart.qty - 1.0) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                                                }
                                                Text(
                                                    inCart.qty.toInt().toString(),
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                                IconButton(
                                                    onClick = { onUpdateQty(prod.id, inCart.qty + 1.0) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Filled.Add, contentDescription = "Increase")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sticky POS Cart Summary Bar
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "$cartItemCount item(s) in cart",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            BiasharaFormatters.formatMoney(cartSubtotal, cur),
                            style = MaterialTheme.typography.titleLarge,
                            color = EmeraldGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (cart.isNotEmpty()) {
                            TextButton(onClick = onClearCart) { Text("Clear") }
                        }
                        Button(
                            onClick = { showCheckoutDialog = true },
                            enabled = cart.isNotEmpty() && !isSubmitting,
                            modifier = Modifier.testTag("pos_checkout_button")
                        ) {
                            Icon(Icons.Filled.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Checkout")
                        }
                    }
                }
            }
        } else {
            // Transaction History & Refunds
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (sales.isEmpty()) {
                    item {
                        Text(
                            "No completed receipts yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(sales, key = { it.id }) { sale ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(sale.receiptNumber, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        BiasharaFormatters.formatMoney(sale.totalAmount, cur),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (sale.status == "REFUNDED") ErrorRed else EmeraldGreen
                                    )
                                }
                                Text(
                                    sale.itemsSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${sale.paymentMethod} • Status: ${sale.status} • ${BiasharaFormatters.formatTimestamp(sale.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            BiasharaFormatters.shareText(
                                                context,
                                                "Receipt ${sale.receiptNumber}",
                                                BiasharaFormatters.buildReceiptText(business, sale)
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share")
                                    }
                                    if (sale.status != "REFUNDED") {
                                        TextButton(onClick = { onRefundSale(sale) }) {
                                            Text("Refund", color = ErrorRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCheckoutDialog) {
        CheckoutDialog(
            business = business,
            cartSubtotal = cartSubtotal,
            customers = customers,
            isSubmitting = isSubmitting,
            onDismiss = { showCheckoutDialog = false },
            onConfirm = { discount, method, ref, paid, customer ->
                showCheckoutDialog = false
                onCheckout(discount, method, ref, paid, customer)
            }
        )
    }

    if (showBarcodeDialog) {
        BarcodeLookupDialog(
            products = products,
            onDismiss = { showBarcodeDialog = false },
            onSelectProduct = { prod ->
                onAddToCart(prod)
                showBarcodeDialog = false
            }
        )
    }

    if (lastReceiptSale != null) {
        AlertDialog(
            onDismissRequest = onDismissReceipt,
            icon = { Icon(Icons.Filled.Receipt, contentDescription = null, tint = EmeraldGreen) },
            title = { Text("Receipt ${lastReceiptSale.receiptNumber}") },
            text = {
                Text(
                    BiasharaFormatters.buildReceiptText(business, lastReceiptSale),
                    style = MaterialTheme.typography.labelSmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        BiasharaFormatters.shareText(
                            context,
                            "Receipt ${lastReceiptSale.receiptNumber}",
                            BiasharaFormatters.buildReceiptText(business, lastReceiptSale)
                        )
                    }
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share WhatsApp")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissReceipt) { Text("Done") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckoutDialog(
    business: Business,
    cartSubtotal: Double,
    customers: List<Customer>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Double, String, String?, Double, Customer?) -> Unit
) {
    var discountText by remember { mutableStateOf("0") }
    var selectedMethod by remember { mutableStateOf(business.paymentMethods.firstOrNull() ?: "CASH") }
    var mpesaRef by remember { mutableStateOf("") }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }

    val discount = discountText.toDoubleOrNull()?.coerceIn(0.0, cartSubtotal) ?: 0.0
    val afterDiscount = (cartSubtotal - discount).coerceAtLeast(0.0)
    val (taxAmt, finalTotal) = BiasharaFormatters.calculateTaxPortion(
        afterDiscount, business.taxRatePercent, business.taxInclusive
    )
    var amountPaidText by remember(finalTotal, selectedMethod) {
        mutableStateOf(if (selectedMethod == "CREDIT") "0" else finalTotal.toString())
    }

    val cur = business.currency
    val methods = (business.paymentMethods + listOf("SPLIT")).distinct()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Complete POS Sale") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Total Due: ${BiasharaFormatters.formatMoney(finalTotal, cur)} (Tax: ${BiasharaFormatters.formatMoney(taxAmt, cur)})",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryBlue
                )
                OutlinedTextField(
                    value = discountText,
                    onValueChange = { discountText = it },
                    label = { Text("Discount ($cur)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    methods.forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            label = { Text(method) }
                        )
                    }
                }
                if (selectedMethod == "MPESA" || selectedMethod == "BANK" || selectedMethod == "SPLIT") {
                    OutlinedTextField(
                        value = mpesaRef,
                        onValueChange = { mpesaRef = it },
                        label = { Text("M-PESA / Bank Transaction Ref") },
                        placeholder = { Text("e.g. SJK9A821P") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = amountPaidText,
                    onValueChange = { amountPaidText = it },
                    label = { Text("Amount Paid Now ($cur)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (customers.isNotEmpty()) {
                    Text("Customer (Required for Credit)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedCustomer == null,
                            onClick = { selectedCustomer = null },
                            label = { Text("Walk-in") }
                        )
                        customers.take(6).forEach { cust ->
                            FilterChip(
                                selected = selectedCustomer?.id == cust.id,
                                onClick = { selectedCustomer = cust },
                                label = { Text(cust.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val paid = amountPaidText.toDoubleOrNull()?.coerceIn(0.0, finalTotal) ?: 0.0
                    onConfirm(discount, selectedMethod, mpesaRef, paid, selectedCustomer)
                },
                enabled = !isSubmitting,
                modifier = Modifier.testTag("confirm_sale_button")
            ) {
                if (isSubmitting) CircularProgressIndicator(modifier = Modifier.size(18.dp))
                else Text("Record Sale")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun BarcodeLookupDialog(
    products: List<Product>,
    onDismiss: () -> Unit,
    onSelectProduct: (Product) -> Unit
) {
    var code by remember { mutableStateOf("") }
    val match = remember(code, products) {
        val c = code.trim()
        if (c.isEmpty()) null
        else products.firstOrNull {
            it.barcode.equals(c, ignoreCase = true) || it.sku.equals(c, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Barcode / SKU Scanner") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Scan or Enter Barcode / SKU") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (code.isNotBlank()) {
                    // Render visual barcode stripes for quick verification
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                    ) {
                        var x = 8f
                        code.forEachIndexed { idx, ch ->
                            val w = ((ch.code % 4) + 2) * 3f
                            if (x + w < size.width - 8f) {
                                drawRect(
                                    color = if (idx % 2 == 0) Color.Black else Color.DarkGray,
                                    topLeft = Offset(x, 4f),
                                    size = Size(w, size.height - 8f)
                                )
                            }
                            x += w + 5f
                        }
                    }
                }
                if (match != null) {
                    Text("Matched: ${match.name}", style = MaterialTheme.typography.titleSmall, color = EmeraldGreen)
                } else if (code.isNotBlank()) {
                    Text("No exact barcode match yet.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (match != null) onSelectProduct(match) },
                enabled = match != null
            ) {
                Text("Add to Cart")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
