package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BiasharaFormatters
import com.example.data.model.AuditLog
import com.example.data.model.Business
import com.example.data.model.BusinessCategory
import com.example.data.model.Customer
import com.example.data.model.FinancialSummary
import com.example.data.model.IndustryRecord
import com.example.data.model.MarketplaceListing
import com.example.data.model.Sale
import com.example.data.model.StaffMember
import com.example.data.model.StaffRole
import com.example.data.model.SubscriptionOrder
import com.example.data.model.SubscriptionPlan
import com.example.data.model.UserProfile
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue

enum class HubSubModule {
    MENU,
    BIASHARA_AI,
    CUSTOMERS,
    INDUSTRY,
    MARKETPLACE,
    SUBSCRIPTIONS,
    STAFF_AND_AUDIT,
    SETTINGS,
    PLATFORM_ADMIN
}

@Composable
fun ModulesHubScreen(
    activeSubModule: HubSubModule,
    onSelectSubModule: (HubSubModule) -> Unit,
    business: Business,
    userProfile: UserProfile?,
    isPlatformAdmin: Boolean,
    isSubmitting: Boolean,
    customers: List<Customer>,
    industryRecords: List<IndustryRecord>,
    marketplaceListings: List<MarketplaceListing>,
    subscriptionOrders: List<SubscriptionOrder>,
    staffMembers: List<StaffMember>,
    auditLogs: List<AuditLog>,
    sales: List<Sale>,
    summary: FinancialSummary,
    onAddCustomer: (Customer) -> Unit,
    onRecordRepayment: (Customer, Double, String) -> Unit,
    onAddIndustryRecord: (IndustryRecord) -> Unit,
    onUpdateIndustryStatus: (String, String) -> Unit,
    onPublishListing: (String, String, String, Double, Int) -> Unit,
    onSubmitSubscriptionOrder: (SubscriptionPlan, String, String, String?) -> Unit,
    onAddStaffMember: (StaffMember) -> Unit,
    onAddBranch: (String) -> Unit,
    onUpdateBusinessSettings: (String, Double, Boolean, String?, Boolean) -> Unit,
    onRequestDpaDeletion: (UserProfile) -> Unit,
    onAdminReconcileOrder: (String, SubscriptionOrder, String) -> Unit,
    onAdminVerifyListing: (String) -> Unit,
    onOpenNewBusinessWizard: () -> Unit,
    onSignOut: () -> Unit,
    biasharaAiContent: @Composable (onBack: () -> Unit) -> Unit
) {
    when (activeSubModule) {
        HubSubModule.BIASHARA_AI -> {
            BackHandler { onSelectSubModule(HubSubModule.MENU) }
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onSelectSubModule(HubSubModule.MENU) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to modules")
                    }
                    Text("Biashara AI", style = MaterialTheme.typography.titleMedium)
                }
                biasharaAiContent { onSelectSubModule(HubSubModule.MENU) }
            }
        }
        HubSubModule.CUSTOMERS -> CustomersCrmScreen(
            business = business,
            customers = customers,
            onBack = { onSelectSubModule(HubSubModule.MENU) },
            onAddCustomer = onAddCustomer,
            onRecordRepayment = onRecordRepayment
        )
        HubSubModule.INDUSTRY -> IndustryWorkspaceScreen(
            business = business,
            records = industryRecords,
            onBack = { onSelectSubModule(HubSubModule.MENU) },
            onAddRecord = onAddIndustryRecord,
            onUpdateStatus = onUpdateIndustryStatus
        )
        HubSubModule.MARKETPLACE -> MarketplaceScreen(
            business = business,
            listings = marketplaceListings,
            onBack = { onSelectSubModule(HubSubModule.MENU) },
            onPublishListing = onPublishListing
        )
        HubSubModule.SUBSCRIPTIONS -> SubscriptionsBillingScreen(
            business = business,
            orders = subscriptionOrders,
            isSubmitting = isSubmitting,
            onBack = { onSelectSubModule(HubSubModule.MENU) },
            onSubmitOrder = onSubmitSubscriptionOrder
        )
        HubSubModule.STAFF_AND_AUDIT -> StaffAndAuditScreen(
            business = business,
            staffMembers = staffMembers,
            auditLogs = auditLogs,
            onBack = { onSelectSubModule(HubSubModule.MENU) },
            onAddStaffMember = onAddStaffMember
        )
        HubSubModule.SETTINGS -> BusinessSettingsScreen(
            business = business,
            userProfile = userProfile,
            sales = sales,
            summary = summary,
            onBack = { onSelectSubModule(HubSubModule.MENU) },
            onAddBranch = onAddBranch,
            onUpdateBusinessSettings = onUpdateBusinessSettings,
            onRequestDpaDeletion = onRequestDpaDeletion,
            onOpenNewBusinessWizard = onOpenNewBusinessWizard,
            onSignOut = onSignOut
        )
        HubSubModule.PLATFORM_ADMIN -> PlatformAdminScreen(
            businessId = business.id,
            orders = subscriptionOrders,
            listings = marketplaceListings,
            onBack = { onSelectSubModule(HubSubModule.MENU) },
            onReconcileOrder = onAdminReconcileOrder,
            onVerifyListing = onAdminVerifyListing
        )
        HubSubModule.MENU -> {
            val category = remember(business.category) { BusinessCategory.fromLabel(business.category) }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text("Business Modules", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${business.name} • ${business.subscriptionPlan} Plan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                item {
                    HubTile(
                        icon = Icons.Filled.AutoAwesome,
                        title = "Biashara AI Assistant",
                        subtitle = "Ask questions & generate executive financial briefs",
                        tag = "hub_ai_tile",
                        onClick = { onSelectSubModule(HubSubModule.BIASHARA_AI) }
                    )
                }
                item {
                    HubTile(
                        icon = Icons.Filled.Groups,
                        title = "Customers & Credit CRM",
                        subtitle = "${customers.size} customer(s) • Debts, loyalty & WhatsApp statements",
                        tag = "hub_customers_tile",
                        onClick = { onSelectSubModule(HubSubModule.CUSTOMERS) }
                    )
                }
                item {
                    HubTile(
                        icon = Icons.Filled.Workspaces,
                        title = category.industryModuleTitle,
                        subtitle = "${category.displayName} workflow • ${industryRecords.size} record(s)",
                        tag = "hub_industry_tile",
                        onClick = { onSelectSubModule(HubSubModule.INDUSTRY) }
                    )
                }
                item {
                    HubTile(
                        icon = Icons.Filled.Store,
                        title = "B2B Supplier Marketplace",
                        subtitle = "Discover wholesale suppliers or publish your catalog",
                        tag = "hub_marketplace_tile",
                        onClick = { onSelectSubModule(HubSubModule.MARKETPLACE) }
                    )
                }
                item {
                    HubTile(
                        icon = Icons.Filled.CreditCard,
                        title = "M-PESA Plans & Billing",
                        subtitle = "Current: ${business.subscriptionPlan} (${business.subscriptionStatus})",
                        tag = "hub_billing_tile",
                        onClick = { onSelectSubModule(HubSubModule.SUBSCRIPTIONS) }
                    )
                }
                item {
                    HubTile(
                        icon = Icons.Filled.Badge,
                        title = "Staff, RBAC Roles & Audit Logs",
                        subtitle = "${staffMembers.size} team member(s) • ${auditLogs.size} audit event(s)",
                        tag = "hub_staff_tile",
                        onClick = { onSelectSubModule(HubSubModule.STAFF_AND_AUDIT) }
                    )
                }
                item {
                    HubTile(
                        icon = Icons.Filled.Settings,
                        title = "Settings, Branches & Kenya DPA",
                        subtitle = "${business.branches.size} branch(es), VAT tax rules, CSV export & sign out",
                        tag = "hub_settings_tile",
                        onClick = { onSelectSubModule(HubSubModule.SETTINGS) }
                    )
                }
                if (isPlatformAdmin) {
                    item {
                        HubTile(
                            icon = Icons.Filled.AdminPanelSettings,
                            title = "Platform Admin Portal",
                            subtitle = "Reconcile M-PESA subscription orders & verify marketplace",
                            tag = "hub_admin_tile",
                            onClick = { onSelectSubModule(HubSubModule.PLATFORM_ADMIN) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HubTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(tag),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(icon, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(26.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun StaffAndAuditScreen(
    business: Business,
    staffMembers: List<StaffMember>,
    auditLogs: List<AuditLog>,
    onBack: () -> Unit,
    onAddStaffMember: (StaffMember) -> Unit
) {
    BackHandler(onBack = onBack)
    var tabIndex by remember { mutableIntStateOf(0) }
    var showAddStaff by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Staff & Audit Trail") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            if (tabIndex == 0) {
                FloatingActionButton(
                    onClick = { showAddStaff = true },
                    modifier = Modifier.testTag("add_staff_fab")
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = "Add Staff Member")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Team (${staffMembers.size})") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Audit Logs (${auditLogs.size})") })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (tabIndex == 0) {
                    items(staffMembers, key = { it.id }) { member ->
                        val role = StaffRole.fromName(member.role)
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(member.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(role.title, style = MaterialTheme.typography.labelMedium, color = PrimaryBlue)
                                }
                                Text("${member.email} • ${member.branchName}", style = MaterialTheme.typography.bodySmall)
                                val perms = listOfNotNull(
                                    if (role.canRecordSales) "POS Sales" else null,
                                    if (role.canManageStock) "Inventory" else null,
                                    if (role.canViewFinance) "Finance" else null,
                                    if (role.canManageStaff) "Staff" else null
                                ).joinToString(" • ")
                                Text("Permissions: $perms", style = MaterialTheme.typography.bodySmall, color = EmeraldGreen)
                            }
                        }
                    }
                } else {
                    items(auditLogs, key = { it.id }) { log ->
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${log.module} • ${log.action}", style = MaterialTheme.typography.labelLarge)
                                    Text(BiasharaFormatters.formatShortDate(log.createdAt), style = MaterialTheme.typography.bodySmall)
                                }
                                Text(log.summary, style = MaterialTheme.typography.bodySmall)
                                Text("By ${log.actorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddStaff) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(StaffRole.CASHIER) }
        var branch by remember { mutableStateOf(business.branches.firstOrNull() ?: "Main Branch") }

        AlertDialog(
            onDismissRequest = { showAddStaff = false },
            title = { Text("Add Staff Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Staff Google Email *") }, singleLine = true)
                    Text("Role", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StaffRole.entries.filter { it != StaffRole.OWNER }.forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.title) })
                        }
                    }
                    Text("Branch", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        business.branches.forEach { b ->
                            FilterChip(selected = branch == b, onClick = { branch = b }, label = { Text(b) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank() && email.isNotBlank()) {
                            onAddStaffMember(
                                StaffMember(
                                    displayName = name.trim(),
                                    email = email.trim(),
                                    role = role.name,
                                    branchName = branch
                                )
                            )
                            showAddStaff = false
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddStaff = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BusinessSettingsScreen(
    business: Business,
    userProfile: UserProfile?,
    sales: List<Sale>,
    summary: FinancialSummary,
    onBack: () -> Unit,
    onAddBranch: (String) -> Unit,
    onUpdateBusinessSettings: (String, Double, Boolean, String?, Boolean) -> Unit,
    onRequestDpaDeletion: (UserProfile) -> Unit,
    onOpenNewBusinessWizard: () -> Unit,
    onSignOut: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var name by remember(business.id) { mutableStateOf(business.name) }
    var taxRate by remember(business.id) { mutableStateOf(business.taxRatePercent.toString()) }
    var taxInclusive by remember(business.id) { mutableStateOf(business.taxInclusive) }
    var inventoryEnabled by remember(business.id) { mutableStateOf(business.inventoryEnabled) }
    var paybill by remember(business.id) { mutableStateOf(business.mpesaPaybillOrTill.orEmpty()) }
    var newBranchName by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings & Kenya DPA") },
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
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Business Configuration", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Business Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = taxRate,
                            onValueChange = { taxRate = it },
                            label = { Text("VAT / Tax Rate %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(value = paybill, onValueChange = { paybill = it }, label = { Text("M-PESA Paybill / Till") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Tax-Inclusive Shelf Prices")
                            Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Track Stock Inventory")
                            Switch(checked = inventoryEnabled, onCheckedChange = { inventoryEnabled = it })
                        }
                        Button(
                            onClick = {
                                if (name.isNotBlank()) {
                                    onUpdateBusinessSettings(
                                        name.trim(),
                                        taxRate.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: business.taxRatePercent,
                                        taxInclusive,
                                        paybill.trim().takeIf { it.isNotBlank() },
                                        inventoryEnabled
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_business_settings_button")
                        ) {
                            Text("Save Business Settings")
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Branches (${business.branches.joinToString(", ")})", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newBranchName,
                                onValueChange = { newBranchName = it },
                                label = { Text("New Branch Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (newBranchName.isNotBlank()) {
                                        onAddBranch(newBranchName.trim())
                                        newBranchName = ""
                                    }
                                }
                            ) { Text("Add") }
                        }
                        OutlinedButton(onClick = onOpenNewBusinessWizard, modifier = Modifier.fillMaxWidth()) {
                            Text("Create Another Business Workspace")
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Kenya Data Protection Act (ODPC) & Exports", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Export your business financial ledger anytime, or submit a formal data deletion request.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                val report = buildString {
                                    appendLine("BiasharaOS Business Export - ${business.name}")
                                    appendLine("Gross Sales: ${BiasharaFormatters.formatMoney(summary.grossSales, business.currency)}")
                                    appendLine("Net Profit: ${BiasharaFormatters.formatMoney(summary.netOperatingProfit, business.currency)}")
                                    appendLine()
                                    append(BiasharaFormatters.buildSalesAndFinanceCsv(business, sales))
                                }
                                BiasharaFormatters.shareText(context, "${business.name} Data Export", report)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export Business Data & Sales CSV")
                        }
                        if (userProfile != null) {
                            OutlinedButton(
                                onClick = { onRequestDpaDeletion(userProfile) },
                                enabled = !userProfile.deletionRequested,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (userProfile.deletionRequested) "DPA Deletion Request Logged"
                                    else "Request Kenya DPA Account Deletion"
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}
