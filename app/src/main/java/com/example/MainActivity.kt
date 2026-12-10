package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.ai.BiasharaAiService
import com.example.data.local.OfflineDatabase
import com.example.data.repository.BiasharaRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutBiashara
import com.example.ui.onboarding.OnboardingWizardScreen
import com.example.ui.screens.BiasharaAiScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.HubSubModule
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.ModulesHubScreen
import com.example.ui.screens.OverviewDashboardScreen
import com.example.ui.screens.PosScreen
import com.example.ui.theme.BiasharaTheme
import com.example.ui.viewmodel.BiasharaViewModel
import com.example.ui.viewmodel.WorkspaceState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class MainTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    OVERVIEW("Home", Icons.Filled.Dashboard, "nav_home"),
    POS("POS", Icons.Filled.PointOfSale, "nav_pos"),
    INVENTORY("Stock", Icons.Filled.Inventory2, "nav_stock"),
    FINANCE("Finance", Icons.Filled.AccountBalanceWallet, "nav_finance"),
    MORE("More", Icons.Filled.Apps, "nav_more")
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    trySend(currentUser)
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            BiasharaTheme {
                BiasharaRootApp(application = application)
            }
        }
    }
}

@Composable
private fun BiasharaRootApp(application: Application) {
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { })
        return
    }

    key(user.uid) {
        val viewModel: BiasharaViewModel = viewModel(
            key = user.uid,
            factory = viewModelFactory {
                initializer {
                    val dao = OfflineDatabase.getInstance(application).offlineOutboxDao()
                    val repo = BiasharaRepository(application, dao)
                    val aiService = BiasharaAiService()
                    BiasharaViewModel(
                        repository = repo,
                        aiService = aiService,
                        currentUserId = user.uid,
                        userEmail = user.email.orEmpty(),
                        userDisplayName = user.displayName?.takeIf { it.isNotBlank() }
                            ?: user.email?.substringBefore("@")
                            ?: "Business Owner"
                    )
                }
            }
        )
        AuthenticatedWorkspaceHost(viewModel = viewModel, userId = user.uid)
    }
}

@Composable
private fun AuthenticatedWorkspaceHost(
    viewModel: BiasharaViewModel,
    userId: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val workspaceState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val selectedBranch by viewModel.selectedBranch.collectAsStateWithLifecycle()
    val dateFilter by viewModel.dateFilter.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()

    val products by viewModel.products.collectAsStateWithLifecycle()
    val stockMovements by viewModel.stockMovements.collectAsStateWithLifecycle()
    val sales by viewModel.filteredSales.collectAsStateWithLifecycle()
    val allSales by viewModel.sales.collectAsStateWithLifecycle()
    val expenses by viewModel.filteredExpenses.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val purchaseOrders by viewModel.purchaseOrders.collectAsStateWithLifecycle()
    val industryRecords by viewModel.industryRecords.collectAsStateWithLifecycle()
    val staffMembers by viewModel.staffMembers.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val subscriptionOrders by viewModel.subscriptionOrders.collectAsStateWithLifecycle()
    val marketplaceListings by viewModel.marketplaceListings.collectAsStateWithLifecycle()
    val offlineOutbox by viewModel.offlineOutbox.collectAsStateWithLifecycle()
    val financialSummary by viewModel.financialSummary.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()

    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val lastReceiptSale by viewModel.lastReceiptSale.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiChatMessages.collectAsStateWithLifecycle()
    val aiChatState by viewModel.aiChatState.collectAsStateWithLifecycle()
    val aiInsightState by viewModel.aiInsightState.collectAsStateWithLifecycle()

    var showNewBusinessWizard by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf(MainTab.OVERVIEW) }
    var activeHubSubModule by remember { mutableStateOf(HubSubModule.MENU) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    when (val ws = workspaceState) {
        is WorkspaceState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text("Loading your BiasharaOS workspace...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        is WorkspaceState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.widthIn(max = 460.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Workspace Error", style = MaterialTheme.typography.titleLarge)
                        Text(ws.message, style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = { signOutBiashara(credentialManager, scope) }) {
                            Text("Sign Out & Retry")
                        }
                    }
                }
            }
        }

        is WorkspaceState.NeedsOnboarding -> {
            OnboardingWizardScreen(
                ownerId = userId,
                isSubmitting = isSubmitting,
                allowCancel = false,
                onCancel = {},
                onComplete = { biz, openingProd ->
                    viewModel.completeBusinessOnboarding(biz, openingProd)
                }
            )
        }

        is WorkspaceState.Ready -> {
            if (showNewBusinessWizard) {
                OnboardingWizardScreen(
                    ownerId = userId,
                    isSubmitting = isSubmitting,
                    allowCancel = true,
                    onCancel = { showNewBusinessWizard = false },
                    onComplete = { biz, openingProd ->
                        viewModel.completeBusinessOnboarding(biz, openingProd) {
                            showNewBusinessWizard = false
                            currentTab = MainTab.OVERVIEW
                            activeHubSubModule = HubSubModule.MENU
                        }
                    }
                )
                return
            }

            BackHandler(enabled = currentTab != MainTab.OVERVIEW && !(currentTab == MainTab.MORE && activeHubSubModule != HubSubModule.MENU)) {
                currentTab = MainTab.OVERVIEW
            }

            val biz = ws.activeBusiness

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 700.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar {
                                MainTab.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentTab == tab,
                                        onClick = {
                                            currentTab = tab
                                            if (tab == MainTab.MORE) activeHubSubModule = HubSubModule.MENU
                                        },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                Spacer(Modifier.height(12.dp))
                                MainTab.entries.forEach { tab ->
                                    NavigationRailItem(
                                        selected = currentTab == tab,
                                        onClick = {
                                            currentTab = tab
                                            if (tab == MainTab.MORE) activeHubSubModule = HubSubModule.MENU
                                        },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 960.dp)
                                    .fillMaxSize()
                            ) {
                                when (currentTab) {
                                    MainTab.OVERVIEW -> OverviewDashboardScreen(
                                        businesses = ws.businesses,
                                        activeBusiness = biz,
                                        selectedBranch = selectedBranch,
                                        dateFilter = dateFilter,
                                        summary = financialSummary,
                                        sales = sales,
                                        expenses = expenses,
                                        products = products,
                                        customers = customers,
                                        suppliers = suppliers,
                                        industryRecords = industryRecords,
                                        offlineOutbox = offlineOutbox,
                                        notifications = notifications,
                                        onSelectBusiness = { viewModel.selectBusiness(it) },
                                        onSelectBranch = { viewModel.selectBranch(it) },
                                        onDateFilterChange = { viewModel.setDateFilter(it) },
                                        onSyncOffline = { viewModel.syncPendingOfflineSales(biz) },
                                        onOpenNewBusinessWizard = { showNewBusinessWizard = true },
                                        onNavigateToPos = { currentTab = MainTab.POS },
                                        onNavigateToBiasharaAi = {
                                            currentTab = MainTab.MORE
                                            activeHubSubModule = HubSubModule.BIASHARA_AI
                                        },
                                        onNavigateToIndustry = {
                                            currentTab = MainTab.MORE
                                            activeHubSubModule = HubSubModule.INDUSTRY
                                        }
                                    )

                                    MainTab.POS -> PosScreen(
                                        business = biz,
                                        products = products,
                                        customers = customers,
                                        sales = allSales,
                                        cart = cart,
                                        lastReceiptSale = lastReceiptSale,
                                        isSubmitting = isSubmitting,
                                        onAddToCart = { viewModel.addToCart(it) },
                                        onUpdateQty = { id, qty -> viewModel.updateCartQty(id, qty) },
                                        onClearCart = { viewModel.clearCart() },
                                        onCheckout = { discount, method, ref, paid, cust ->
                                            viewModel.completeCheckout(
                                                context = context,
                                                business = biz,
                                                discountAmount = discount,
                                                paymentMethod = method,
                                                paymentReference = ref,
                                                amountPaid = paid,
                                                customer = cust
                                            )
                                        },
                                        onDismissReceipt = { viewModel.dismissReceiptModal() },
                                        onRefundSale = { viewModel.refundSale(biz, it) }
                                    )

                                    MainTab.INVENTORY -> InventoryScreen(
                                        business = biz,
                                        products = products,
                                        stockMovements = stockMovements,
                                        suppliers = suppliers,
                                        purchaseOrders = purchaseOrders,
                                        onAddProduct = { viewModel.addProduct(biz, it) },
                                        onAdjustStock = { prod, delta, type, reason ->
                                            viewModel.adjustStock(biz, prod, delta, type, reason)
                                        },
                                        onArchiveProduct = { viewModel.archiveProduct(biz, it) },
                                        onAddSupplier = { viewModel.addSupplier(biz, it) },
                                        onCreatePo = { viewModel.createPurchaseOrder(biz, it) },
                                        onAdvancePo = { po, nextStatus -> viewModel.advancePoStatus(biz, po, nextStatus) }
                                    )

                                    MainTab.FINANCE -> FinanceScreen(
                                        business = biz,
                                        dateFilter = dateFilter,
                                        summary = financialSummary,
                                        sales = sales,
                                        expenses = expenses,
                                        onAddExpense = { viewModel.addExpense(biz, it) }
                                    )

                                    MainTab.MORE -> ModulesHubScreen(
                                        activeSubModule = activeHubSubModule,
                                        onSelectSubModule = { activeHubSubModule = it },
                                        business = biz,
                                        userProfile = userProfile,
                                        isPlatformAdmin = viewModel.isPlatformAdmin,
                                        isSubmitting = isSubmitting,
                                        customers = customers,
                                        industryRecords = industryRecords,
                                        marketplaceListings = marketplaceListings,
                                        subscriptionOrders = subscriptionOrders,
                                        staffMembers = staffMembers,
                                        auditLogs = auditLogs,
                                        sales = sales,
                                        summary = financialSummary,
                                        onAddCustomer = { viewModel.addCustomer(biz, it) },
                                        onRecordRepayment = { cust, amt, method ->
                                            viewModel.recordDebtPayment(biz, cust, amt, method)
                                        },
                                        onAddIndustryRecord = { viewModel.addIndustryRecord(biz, it) },
                                        onUpdateIndustryStatus = { recId, next ->
                                            viewModel.updateIndustryRecordStatus(biz, recId, next)
                                        },
                                        onPublishListing = { name, cat, unit, price, moq ->
                                            viewModel.publishMarketplaceListing(biz, name, cat, unit, price, moq)
                                        },
                                        onSubmitSubscriptionOrder = { plan, cycle, phone, code ->
                                            viewModel.submitSubscriptionOrder(biz, plan, cycle, phone, code)
                                        },
                                        onAddStaffMember = { viewModel.addStaffMember(biz, it) },
                                        onAddBranch = { viewModel.addBranch(biz, it) },
                                        onUpdateBusinessSettings = { name, tax, inclusive, paybill, inv ->
                                            viewModel.updateBusinessSettings(biz, name, tax, inclusive, paybill, inv)
                                        },
                                        onRequestDpaDeletion = { viewModel.requestDpaDeletion(it) },
                                        onAdminReconcileOrder = { bId, ord, rec ->
                                            viewModel.adminReconcileOrder(bId, ord, rec)
                                        },
                                        onAdminVerifyListing = { viewModel.adminVerifyListing(it) },
                                        onOpenNewBusinessWizard = { showNewBusinessWizard = true },
                                        onSignOut = { signOutBiashara(credentialManager, scope) },
                                        biasharaAiContent = {
                                            BiasharaAiScreen(
                                                business = biz,
                                                periodLabel = dateFilter.label,
                                                messages = aiMessages,
                                                chatState = aiChatState,
                                                insightState = aiInsightState,
                                                onAskQuestion = { q -> viewModel.askBiasharaAi(biz, q) },
                                                onGenerateBrief = { viewModel.generateAiExecutiveBrief(biz) }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
