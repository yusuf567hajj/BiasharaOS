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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BiasharaFormatters
import com.example.data.model.Business
import com.example.data.model.MarketplaceListing
import com.example.data.model.SubscriptionOrder
import com.example.data.model.SubscriptionPlan
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketplaceScreen(
    business: Business,
    listings: List<MarketplaceListing>,
    onBack: () -> Unit,
    onPublishListing: (String, String, String, Double, Int) -> Unit
) {
    BackHandler(onBack = onBack)
    var showPublishDialog by remember { mutableStateOf(false) }
    var verifiedOnly by remember { mutableStateOf(false) }

    val displayed = remember(listings, verifiedOnly) {
        if (verifiedOnly) listings.filter { it.verified } else listings
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("B2B Supplier Marketplace") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showPublishDialog = true },
                modifier = Modifier.testTag("publish_marketplace_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Publish Wholesale Listing")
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Discover verified East African wholesale suppliers", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    FilterChip(
                        selected = verifiedOnly,
                        onClick = { verifiedOnly = !verifiedOnly },
                        label = { Text("Verified Only") }
                    )
                }
            }

            if (displayed.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No wholesale listings published yet. Tap + to publish your own products to the BiasharaOS B2B network.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(displayed, key = { it.id }) { listing ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(listing.productName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                if (listing.verified) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Filled.Verified, contentDescription = "Verified supplier", tint = EmeraldGreen, modifier = Modifier.size(16.dp))
                                        Text("Verified", style = MaterialTheme.typography.labelSmall, color = EmeraldGreen)
                                    }
                                }
                            }
                            Text(
                                "${listing.supplierName} • ${listing.category} • ${listing.county.ifBlank { "Regional" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "${BiasharaFormatters.formatMoney(listing.wholesalePrice, listing.currency)} / ${listing.unit} • Min order ${listing.minOrderQty}",
                                style = MaterialTheme.typography.labelLarge,
                                color = PrimaryBlue
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPublishDialog) {
        var productName by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(business.category) }
        var unit by remember { mutableStateOf("Carton") }
        var priceText by remember { mutableStateOf("") }
        var moqText by remember { mutableStateOf("10") }

        AlertDialog(
            onDismissRequest = { showPublishDialog = false },
            title = { Text("Publish Wholesale Listing") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = productName, onValueChange = { productName = it }, label = { Text("Product Name *") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(
                            value = moqText,
                            onValueChange = { moqText = it },
                            label = { Text("Min Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Wholesale Price (${business.currency}) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val price = priceText.toDoubleOrNull() ?: 0.0
                        val moq = moqText.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        if (productName.isNotBlank() && price > 0) {
                            onPublishListing(productName.trim(), category.trim(), unit.trim().ifBlank { "Unit" }, price, moq)
                            showPublishDialog = false
                        }
                    }
                ) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showPublishDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubscriptionsBillingScreen(
    business: Business,
    orders: List<SubscriptionOrder>,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSubmitOrder: (SubscriptionPlan, String, String, String?) -> Unit
) {
    BackHandler(onBack = onBack)
    var billingCycle by remember { mutableStateOf("MONTHLY") }
    var selectedPlan by remember { mutableStateOf<SubscriptionPlan?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("M-PESA Plans & Billing") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Active Plan: ${business.subscriptionPlan} (${business.subscriptionStatus})", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Safaricom Daraja STK Push & Paybill verification never self-activate on device. " +
                                "Orders stay in PENDING_DARAJA_CALLBACK or MANUAL_REVIEW until server callback / platform verification confirms payment.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = billingCycle == "MONTHLY", onClick = { billingCycle = "MONTHLY" }, label = { Text("Monthly") })
                            FilterChip(selected = billingCycle == "ANNUAL", onClick = { billingCycle = "ANNUAL" }, label = { Text("Annual (Save 16%)") })
                        }
                    }
                }
            }

            items(SubscriptionPlan.entries) { plan ->
                val price = if (billingCycle == "ANNUAL") plan.annualKes else plan.monthlyKes
                val isCurrent = business.subscriptionPlan.equals(plan.id, ignoreCase = true)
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
                            Column {
                                Text(plan.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("${plan.aiMonthlyLimit} Biashara AI queries / month", style = MaterialTheme.typography.bodySmall, color = PrimaryBlue)
                            }
                            Text(
                                text = if (price == 0.0) "FREE" else "KSh ${price.toInt()} / ${if (billingCycle == "ANNUAL") "yr" else "mo"}",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        plan.highlights.forEach { h ->
                            Text("• $h", style = MaterialTheme.typography.bodySmall)
                        }
                        if (isCurrent) {
                            OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Current Plan")
                            }
                        } else if (price > 0) {
                            Button(
                                onClick = { selectedPlan = plan },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("select_plan_${plan.id.lowercase()}")
                            ) {
                                Text("Upgrade with M-PESA")
                            }
                        }
                    }
                }
            }

            if (orders.isNotEmpty()) {
                item {
                    Text("Subscription Payment Orders", style = MaterialTheme.typography.titleMedium)
                }
                items(orders, key = { it.id }) { order ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${order.planId} (${order.billingCycle})", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    order.status,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (order.status == "VERIFIED") EmeraldGreen else WarningAmber
                                )
                            }
                            Text(
                                "${BiasharaFormatters.formatMoney(order.amount, order.currency)} • Phone: ${order.mpesaPhone}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            order.mpesaReceipt?.let {
                                Text("M-PESA Receipt: $it", style = MaterialTheme.typography.bodySmall, color = PrimaryBlue)
                            }
                            order.checkoutRequestId?.let {
                                Text("Daraja Checkout ID: $it", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }

    selectedPlan?.let { plan ->
        var phone by remember { mutableStateOf(business.phone ?: "2547") }
        var manualCode by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { selectedPlan = null },
            title = { Text("Pay for ${plan.title} (${billingCycle})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val amount = if (billingCycle == "ANNUAL") plan.annualKes else plan.monthlyKes
                    Text("Amount: KSh ${amount.toInt()}")
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Safaricom M-PESA Number *") },
                        placeholder = { Text("254712345678") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = manualCode,
                        onValueChange = { manualCode = it },
                        label = { Text("M-PESA Transaction Code (if paid via Paybill)") },
                        placeholder = { Text("Leave blank to queue STK Push") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSubmitting && phone.isNotBlank(),
                    onClick = {
                        onSubmitOrder(plan, billingCycle, phone.trim(), manualCode.trim().takeIf { it.isNotBlank() })
                        selectedPlan = null
                    }
                ) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { selectedPlan = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlatformAdminScreen(
    businessId: String,
    orders: List<SubscriptionOrder>,
    listings: List<MarketplaceListing>,
    onBack: () -> Unit,
    onReconcileOrder: (String, SubscriptionOrder, String) -> Unit,
    onVerifyListing: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    var orderToVerify by remember { mutableStateOf<SubscriptionOrder?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Platform Admin Portal") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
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
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = EmeraldGreen)
                        Column {
                            Text("Verified Platform Admin Session", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Reconcile M-PESA subscription orders and verify B2B supplier marketplace listings.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            item { Text("Pending Subscription Orders", style = MaterialTheme.typography.titleMedium) }
            val pendingOrders = orders.filter { it.status != "VERIFIED" }
            if (pendingOrders.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text("No pending subscription orders in active workspace.", modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                items(pendingOrders, key = { it.id }) { order ->
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${order.planId} • ${BiasharaFormatters.formatMoney(order.amount, order.currency)}", style = MaterialTheme.typography.titleSmall)
                                Text("${order.status} • ${order.mpesaPhone}", style = MaterialTheme.typography.bodySmall)
                                order.mpesaReceipt?.let { Text("Ref: $it", style = MaterialTheme.typography.bodySmall) }
                            }
                            Button(onClick = { orderToVerify = order }) {
                                Text("Verify")
                            }
                        }
                    }
                }
            }

            item { Text("Unverified Marketplace Listings", style = MaterialTheme.typography.titleMedium) }
            val unverified = listings.filter { !it.verified }
            if (unverified.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text("All B2B marketplace listings are verified.", modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                items(unverified, key = { it.id }) { l ->
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(l.productName, style = MaterialTheme.typography.titleSmall)
                                Text("${l.supplierName} • ${BiasharaFormatters.formatMoney(l.wholesalePrice, l.currency)}", style = MaterialTheme.typography.bodySmall)
                            }
                            Button(onClick = { onVerifyListing(l.id) }) {
                                Text("Approve")
                            }
                        }
                    }
                }
            }
        }
    }

    orderToVerify?.let { ord ->
        var receipt by remember { mutableStateOf(ord.mpesaReceipt ?: "") }
        AlertDialog(
            onDismissRequest = { orderToVerify = null },
            title = { Text("Reconcile M-PESA Payment") },
            text = {
                OutlinedTextField(
                    value = receipt,
                    onValueChange = { receipt = it },
                    label = { Text("Confirmed M-PESA Receipt Code *") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (receipt.isNotBlank()) {
                            onReconcileOrder(businessId, ord, receipt.trim())
                            orderToVerify = null
                        }
                    }
                ) { Text("Activate Plan") }
            },
            dismissButton = { TextButton(onClick = { orderToVerify = null }) { Text("Cancel") } }
        )
    }
}
