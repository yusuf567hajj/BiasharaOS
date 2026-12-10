package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Business
import com.example.data.model.BusinessCategory
import com.example.data.model.CountryConfig
import com.example.data.model.Product

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingWizardScreen(
    ownerId: String,
    isSubmitting: Boolean,
    allowCancel: Boolean,
    onCancel: () -> Unit,
    onComplete: (Business, Product?) -> Unit
) {
    var step by remember { mutableIntStateOf(1) }

    // Step 1: Details
    var businessName by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(BusinessCategory.RETAIL_KIOSK) }
    var selectedCountry by remember { mutableStateOf(CountryConfig.KENYA) }
    var county by remember { mutableStateOf("Nairobi") }
    var town by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    // Step 2: Operations
    var taxRateText by remember { mutableStateOf(selectedCountry.defaultTaxPercent.toString()) }
    var taxInclusive by remember { mutableStateOf(true) }
    var inventoryEnabled by remember { mutableStateOf(true) }
    var mpesaPaybill by remember { mutableStateOf("") }

    // Step 3: Branches & Payment Methods
    var branchInput by remember { mutableStateOf("Main Branch") }
    var secondBranch by remember { mutableStateOf("") }
    var acceptCash by remember { mutableStateOf(true) }
    var acceptMpesa by remember { mutableStateOf(true) }
    var acceptCredit by remember { mutableStateOf(true) }
    var acceptBank by remember { mutableStateOf(false) }

    // Step 4: Optional First Product / Service
    var firstItemName by remember { mutableStateOf("") }
    var firstItemBuyPrice by remember { mutableStateOf("") }
    var firstItemSellPrice by remember { mutableStateOf("") }
    var firstItemQty by remember { mutableStateOf("10") }

    var validationError by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = step > 1 || allowCancel) {
        if (step > 1) step-- else if (allowCancel) onCancel()
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (step > 1 || allowCancel) {
                            IconButton(onClick = { if (step > 1) step-- else onCancel() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        } else {
                            Icon(
                                Icons.Filled.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Business Onboarding",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Step $step of 4",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (allowCancel) {
                        TextButton(onClick = onCancel) { Text("Cancel") }
                    }
                }

                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { step / 4f },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))

                if (!validationError.isNullOrBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = validationError!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (step) {
                        1 -> {
                            Text("1. Business Identity & Industry", style = MaterialTheme.typography.headlineSmall)
                            OutlinedTextField(
                                value = businessName,
                                onValueChange = { businessName = it; validationError = null },
                                label = { Text("Business Name *") },
                                placeholder = { Text("e.g. Mama Njeri Minimart") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_business_name")
                            )

                            Text("Select Industry Workflow", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BusinessCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        label = { Text(cat.displayName) }
                                    )
                                }
                            }

                            Text("Country & Currency", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CountryConfig.entries.forEach { c ->
                                    FilterChip(
                                        selected = selectedCountry == c,
                                        onClick = {
                                            selectedCountry = c
                                            taxRateText = c.defaultTaxPercent.toString()
                                        },
                                        label = { Text("${c.displayName} (${c.currency})") }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = county,
                                    onValueChange = { county = it },
                                    label = { Text("County / Region") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = town,
                                    onValueChange = { town = it },
                                    label = { Text("Town / Estate") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Business Phone (optional)") },
                                placeholder = { Text("2547...") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        2 -> {
                            Text("2. Tax, Stock & M-PESA Setup", style = MaterialTheme.typography.headlineSmall)
                            OutlinedTextField(
                                value = taxRateText,
                                onValueChange = { taxRateText = it },
                                label = { Text("Default VAT / Tax % (${selectedCountry.displayName})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Tax-Inclusive Pricing", style = MaterialTheme.typography.titleSmall)
                                    Text("Shelf prices already include VAT", style = MaterialTheme.typography.bodySmall)
                                }
                                Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Track Stock Inventory", style = MaterialTheme.typography.titleSmall)
                                    Text("Auto-deduct stock on every POS sale", style = MaterialTheme.typography.bodySmall)
                                }
                                Switch(checked = inventoryEnabled, onCheckedChange = { inventoryEnabled = it })
                            }
                            OutlinedTextField(
                                value = mpesaPaybill,
                                onValueChange = { mpesaPaybill = it },
                                label = { Text("Business M-PESA Paybill / Till (optional)") },
                                placeholder = { Text("e.g. Till 512345 or Paybill 400200") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        3 -> {
                            Text("3. Branches & Payment Methods", style = MaterialTheme.typography.headlineSmall)
                            OutlinedTextField(
                                value = branchInput,
                                onValueChange = { branchInput = it },
                                label = { Text("Primary Branch Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = secondBranch,
                                onValueChange = { secondBranch = it },
                                label = { Text("Second Branch (optional)") },
                                placeholder = { Text("e.g. Westlands Annex") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Accepted Payment Modes", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(selected = acceptCash, onClick = { acceptCash = !acceptCash }, label = { Text("Cash") })
                                FilterChip(selected = acceptMpesa, onClick = { acceptMpesa = !acceptMpesa }, label = { Text("M-PESA") })
                                FilterChip(selected = acceptCredit, onClick = { acceptCredit = !acceptCredit }, label = { Text("Customer Credit") })
                                FilterChip(selected = acceptBank, onClick = { acceptBank = !acceptBank }, label = { Text("Bank Transfer") })
                            }
                        }

                        4 -> {
                            Text("4. First ${selectedCategory.defaultItemsLabel} (Optional)", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Add an opening product or service right now, or skip and add your catalog later.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = firstItemName,
                                onValueChange = { firstItemName = it },
                                label = { Text("Product / Service Name") },
                                placeholder = { Text("e.g. Maize Flour 2kg / Haircut / Consultation") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = firstItemBuyPrice,
                                    onValueChange = { firstItemBuyPrice = it },
                                    label = { Text("Buying Cost (${selectedCountry.currency})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = firstItemSellPrice,
                                    onValueChange = { firstItemSellPrice = it },
                                    label = { Text("Selling Price (${selectedCountry.currency})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (inventoryEnabled) {
                                OutlinedTextField(
                                    value = firstItemQty,
                                    onValueChange = { firstItemQty = it },
                                    label = { Text("Opening Quantity (${selectedCategory.defaultUnit})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (step > 1) {
                        OutlinedButton(
                            onClick = { step-- },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Text("Previous")
                        }
                    }
                    Button(
                        onClick = {
                            if (step == 1 && businessName.isBlank()) {
                                validationError = "Please enter your business name to continue."
                                return@Button
                            }
                            if (step < 4) {
                                step++
                            } else {
                                val branches = listOfNotNull(
                                    branchInput.trim().ifBlank { "Main Branch" },
                                    secondBranch.trim().takeIf { it.isNotBlank() }
                                ).distinct()
                                val methods = buildList {
                                    if (acceptCash) add("CASH")
                                    if (acceptMpesa) add("MPESA")
                                    if (acceptCredit) add("CREDIT")
                                    if (acceptBank) add("BANK")
                                }.ifEmpty { listOf("CASH", "MPESA") }

                                val biz = Business(
                                    ownerId = ownerId,
                                    memberUids = listOf(ownerId),
                                    name = businessName.trim(),
                                    category = selectedCategory.displayName,
                                    country = selectedCountry.code,
                                    county = county.trim().takeIf { it.isNotBlank() },
                                    town = town.trim().takeIf { it.isNotBlank() },
                                    phone = phone.trim().takeIf { it.isNotBlank() },
                                    currency = selectedCountry.currency,
                                    taxRatePercent = taxRateText.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 16.0,
                                    taxInclusive = taxInclusive,
                                    inventoryEnabled = inventoryEnabled,
                                    mpesaPaybillOrTill = mpesaPaybill.trim().takeIf { it.isNotBlank() },
                                    paymentMethods = methods,
                                    branches = branches,
                                    onboardingCompleted = true
                                )
                                val openingProd = if (firstItemName.isNotBlank()) {
                                    Product(
                                        name = firstItemName.trim(),
                                        sku = "SKU-${System.currentTimeMillis() % 10000}",
                                        category = selectedCategory.displayName,
                                        unit = selectedCategory.defaultUnit,
                                        buyingPrice = firstItemBuyPrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                        sellingPrice = firstItemSellPrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                        quantity = if (inventoryEnabled) firstItemQty.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0 else 0.0
                                    )
                                } else null
                                onComplete(biz, openingProd)
                            }
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                            .testTag("onboarding_next_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else if (step < 4) {
                            Text("Continue")
                        } else {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Launch Dashboard")
                        }
                    }
                }
            }
        }
    }
}
