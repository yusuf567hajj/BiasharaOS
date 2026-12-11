package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.BiasharaFormatters
import com.example.core.unwrapFirestoreMessage
import com.example.data.ai.AiInsightReport
import com.example.data.ai.BiasharaAiService
import com.example.data.local.OfflineSaleEntity
import com.example.data.model.AppNotificationItem
import com.example.data.model.AuditLog
import com.example.data.model.Business
import com.example.data.model.CartItem
import com.example.data.model.Customer
import com.example.data.model.DateRangeFilter
import com.example.data.model.Expense
import com.example.data.model.FinancialSummary
import com.example.data.model.IndustryRecord
import com.example.data.model.MarketplaceListing
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.Sale
import com.example.data.model.StaffMember
import com.example.data.model.StockMovement
import com.example.data.model.SubscriptionOrder
import com.example.data.model.SubscriptionPlan
import com.example.data.model.Supplier
import com.example.data.model.UserProfile
import com.example.data.repository.BiasharaRepository
import com.google.firebase.Timestamp
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

sealed interface WorkspaceState {
    data object Loading : WorkspaceState
    data object NeedsOnboarding : WorkspaceState
    data class Ready(val businesses: List<Business>, val activeBusiness: Business) : WorkspaceState
    data class Error(val message: String) : WorkspaceState
}

sealed interface AiChatUiState {
    data object Idle : AiChatUiState
    data object Loading : AiChatUiState
    data class Streaming(val partialText: String) : AiChatUiState
    data class Error(val message: String) : AiChatUiState
}

sealed interface AiInsightUiState {
    data object Idle : AiInsightUiState
    data object Loading : AiInsightUiState
    data class Ready(val report: AiInsightReport) : AiInsightUiState
    data class Error(val message: String) : AiInsightUiState
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class BiasharaViewModel(
    private val repository: BiasharaRepository,
    private val aiService: BiasharaAiService,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String
) : ViewModel() {

    private val _selectedBusinessId = MutableStateFlow<String?>(null)
    private val _selectedBranch = MutableStateFlow("Main Branch")
    val selectedBranch: StateFlow<String> = _selectedBranch.asStateFlow()

    private val _dateFilter = MutableStateFlow(DateRangeFilter.THIRTY_DAYS)
    val dateFilter: StateFlow<DateRangeFilter> = _dateFilter.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
    val cart: StateFlow<List<CartItem>> = _cart.asStateFlow()

    private val _lastReceiptSale = MutableStateFlow<Sale?>(null)
    val lastReceiptSale: StateFlow<Sale?> = _lastReceiptSale.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _aiChatMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiChatMessages: StateFlow<List<AiChatMessage>> = _aiChatMessages.asStateFlow()

    private val _aiChatState = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
    val aiChatState: StateFlow<AiChatUiState> = _aiChatState.asStateFlow()

    private val _aiInsightState = MutableStateFlow<AiInsightUiState>(AiInsightUiState.Idle)
    val aiInsightState: StateFlow<AiInsightUiState> = _aiInsightState.asStateFlow()

    private val aiHistory = mutableListOf<Content>()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureUserProfile(
                fullName = userDisplayName,
                email = userEmail,
                phone = null,
                country = "KE",
                language = "en"
            )
        }
    }

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val businessesFlow: Flow<Result<List<Business>>> = repository.observeBusinesses(currentUserId)
        .map { Result.success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(Result.failure(fsErr ?: error))
        }

    val workspaceState: StateFlow<WorkspaceState> = combine(
        businessesFlow,
        userProfile,
        _selectedBusinessId
    ) { bizResult, profile, manualSelection ->
        bizResult.fold(
            onSuccess = { list ->
                if (list.isEmpty()) {
                    WorkspaceState.NeedsOnboarding
                } else {
                    val chosen = list.firstOrNull { it.id == manualSelection }
                        ?: list.firstOrNull { it.id == profile?.activeBusinessId }
                        ?: list.first()
                    if (_selectedBranch.value !in chosen.branches) {
                        _selectedBranch.value = chosen.branches.firstOrNull() ?: "Main Branch"
                    }
                    WorkspaceState.Ready(list, chosen)
                }
            },
            onFailure = { err ->
                WorkspaceState.Error(unwrapFirestoreMessage(err, "Failed to load businesses"))
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WorkspaceState.Loading)

    private val activeBusinessIdFlow: Flow<String?> = workspaceState.map { state ->
        (state as? WorkspaceState.Ready)?.activeBusiness?.id
    }

    private fun <T> safeSubcollectionFlow(
        loader: (String) -> Flow<List<T>>
    ): StateFlow<List<T>> = activeBusinessIdFlow
        .flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else loader(bizId).catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                Log.w("BiasharaVM", "Stream error", fsErr ?: error)
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val products: StateFlow<List<Product>> = safeSubcollectionFlow { bizId ->
        repository.observeProducts(bizId, currentUserId)
    }

    val stockMovements: StateFlow<List<StockMovement>> = safeSubcollectionFlow { bizId ->
        repository.observeStockMovements(bizId, currentUserId)
    }

    val sales: StateFlow<List<Sale>> = safeSubcollectionFlow { bizId ->
        repository.observeSales(bizId, currentUserId)
    }

    val offlineOutbox: StateFlow<List<OfflineSaleEntity>> = safeSubcollectionFlow { bizId ->
        repository.observeOfflineOutbox(bizId)
    }

    val expenses: StateFlow<List<Expense>> = safeSubcollectionFlow { bizId ->
        repository.observeExpenses(bizId, currentUserId)
    }

    val customers: StateFlow<List<Customer>> = safeSubcollectionFlow { bizId ->
        repository.observeCustomers(bizId, currentUserId)
    }

    val suppliers: StateFlow<List<Supplier>> = safeSubcollectionFlow { bizId ->
        repository.observeSuppliers(bizId, currentUserId)
    }

    val purchaseOrders: StateFlow<List<PurchaseOrder>> = safeSubcollectionFlow { bizId ->
        repository.observePurchaseOrders(bizId, currentUserId)
    }

    val industryRecords: StateFlow<List<IndustryRecord>> = safeSubcollectionFlow { bizId ->
        repository.observeIndustryRecords(bizId, currentUserId)
    }

    val staffMembers: StateFlow<List<StaffMember>> = safeSubcollectionFlow { bizId ->
        repository.observeStaffMembers(bizId, currentUserId)
    }

    val auditLogs: StateFlow<List<AuditLog>> = safeSubcollectionFlow { bizId ->
        repository.observeAuditLogs(bizId, currentUserId)
    }

    val subscriptionOrders: StateFlow<List<SubscriptionOrder>> = safeSubcollectionFlow { bizId ->
        repository.observeSubscriptionOrders(bizId, currentUserId)
    }

    val marketplaceListings: StateFlow<List<MarketplaceListing>> =
        repository.observeMarketplaceListings(currentUserId)
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val filteredSales: StateFlow<List<Sale>> = combine(sales, _dateFilter) { all, filter ->
        filterByDate(all, filter) { it.createdAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val filteredExpenses: StateFlow<List<Expense>> = combine(expenses, _dateFilter) { all, filter ->
        filterByDate(all, filter) { it.createdAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val financialSummary: StateFlow<FinancialSummary> = combine(
        workspaceState,
        filteredSales,
        filteredExpenses,
        products,
        customers,
        suppliers
    ) { values ->
        val ws = values[0] as WorkspaceState
        @Suppress("UNCHECKED_CAST")
        val periodSales = values[1] as List<Sale>
        @Suppress("UNCHECKED_CAST")
        val periodExpenses = values[2] as List<Expense>
        @Suppress("UNCHECKED_CAST")
        val prodList = values[3] as List<Product>
        @Suppress("UNCHECKED_CAST")
        val custList = values[4] as List<Customer>
        @Suppress("UNCHECKED_CAST")
        val supList = values[5] as List<Supplier>

        val biz = (ws as? WorkspaceState.Ready)?.activeBusiness
        val activeSales = periodSales.filter { it.status != "REFUNDED" }
        val grossSales = activeSales.sumOf { it.totalAmount }
        val cogsTotal = activeSales.sumOf { it.cogsTotal }
        val grossProfit = grossSales - cogsTotal

        // Accounting rule: avoid double-counting "Stock Purchases" when inventory COGS is already tracked
        val operatingExpenses = periodExpenses
            .filter { exp ->
                if (biz?.inventoryEnabled == true) !exp.category.equals("Stock Purchases", ignoreCase = true)
                else true
            }
            .sumOf { it.amount }

        val netOperatingProfit = grossProfit - operatingExpenses
        val cashCollected = activeSales.sumOf { it.amountPaid }
        val creditSales = activeSales.sumOf { it.balanceDue }
        val receivables = custList.sumOf { it.outstandingBalance }
        val payables = supList.sumOf { it.balanceOwed }
        val stockCost = prodList.sumOf { it.buyingPrice * it.quantity }
        val stockRetail = prodList.sumOf { it.sellingPrice * it.quantity }
        val lowStockCount = prodList.count { it.quantity <= it.minStock }

        FinancialSummary(
            grossSales = grossSales,
            cogsTotal = cogsTotal,
            grossProfit = grossProfit,
            operatingExpenses = operatingExpenses,
            netOperatingProfit = netOperatingProfit,
            cashAndMpesaReceived = cashCollected,
            creditSalesTotal = creditSales,
            outstandingReceivables = receivables,
            supplierPayables = payables,
            stockValuationCost = stockCost,
            stockValuationRetail = stockRetail,
            lowStockCount = lowStockCount,
            totalTransactions = activeSales.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), FinancialSummary())

    val notifications: StateFlow<List<AppNotificationItem>> = combine(
        workspaceState,
        products,
        customers,
        offlineOutbox,
        subscriptionOrders
    ) { ws, prodList, custList, outbox, subOrders ->
        val list = mutableListOf<AppNotificationItem>()
        val biz = (ws as? WorkspaceState.Ready)?.activeBusiness ?: return@combine emptyList()

        val lowStock = prodList.filter { it.quantity <= it.minStock }
        if (lowStock.isNotEmpty()) {
            list += AppNotificationItem(
                id = "low_stock",
                title = "${lowStock.size} Low-Stock Alert${if (lowStock.size > 1) "s" else ""}",
                body = lowStock.take(3).joinToString(", ") { "${it.name} (${it.quantity} ${it.unit})" },
                severity = "WARNING",
                category = "Inventory"
            )
        }

        val expiring = prodList.filter { !it.expiryDateLabel.isNullOrBlank() }
        if (expiring.isNotEmpty()) {
            list += AppNotificationItem(
                id = "expiry_watch",
                title = "${expiring.size} Batch/Expiry Tracked Items",
                body = expiring.take(2).joinToString(", ") { "${it.name} (${it.expiryDateLabel})" },
                severity = "INFO",
                category = "Compliance"
            )
        }

        val debtors = custList.filter { it.outstandingBalance > 0 }
        if (debtors.isNotEmpty()) {
            val totalDebt = debtors.sumOf { it.outstandingBalance }
            list += AppNotificationItem(
                id = "customer_debts",
                title = "Outstanding Customer Debts",
                body = "${debtors.size} customer(s) owe ${BiasharaFormatters.formatMoney(totalDebt, biz.currency)}",
                severity = "WARNING",
                category = "Receivables"
            )
        }

        val pendingOffline = outbox.filter { it.syncState != "SYNCED" }
        if (pendingOffline.isNotEmpty()) {
            list += AppNotificationItem(
                id = "offline_sync",
                title = "${pendingOffline.size} Offline Sale(s) Queued",
                body = "Tap Sync Now when online to upload queued POS receipts safely.",
                severity = "CRITICAL",
                category = "Sync"
            )
        }

        val pendingSub = subOrders.firstOrNull { it.status == "PENDING_DARAJA_CALLBACK" || it.status == "MANUAL_REVIEW" }
        if (pendingSub != null) {
            list += AppNotificationItem(
                id = "sub_pending",
                title = "M-PESA Subscription Awaiting Verification",
                body = "${pendingSub.planId} plan (${BiasharaFormatters.formatMoney(pendingSub.amount, pendingSub.currency)}) • ${pendingSub.status}",
                severity = "INFO",
                category = "Billing"
            )
        }

        list
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val isPlatformAdmin: Boolean
        get() = userEmail.equals("yusufmasoud522@gmail.com", ignoreCase = true)

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun selectBusiness(businessId: String) {
        _selectedBusinessId.value = businessId
        aiHistory.clear()
        _aiChatMessages.value = emptyList()
        _aiInsightState.value = AiInsightUiState.Idle
        viewModelScope.launch {
            val prof = userProfile.value
            if (prof != null) {
                repository.updateUserProfilePreferences(
                    fullName = prof.fullName,
                    phone = prof.phone,
                    country = prof.country,
                    language = prof.language,
                    activeBusinessId = businessId
                )
            }
        }
    }

    fun selectBranch(branch: String) {
        _selectedBranch.value = branch
    }

    fun setDateFilter(filter: DateRangeFilter) {
        _dateFilter.value = filter
    }

    fun dismissReceiptModal() {
        _lastReceiptSale.value = null
    }

    // --- ONBOARDING ---

    fun completeBusinessOnboarding(
        business: Business,
        openingProduct: Product?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val res = repository.createBusinessWithOnboarding(business, openingProduct)
            _isSubmitting.value = false
            res.onSuccess { newBizId ->
                _selectedBusinessId.value = newBizId
                _statusBanner.value = "Workspace '${business.name}' created!"
                onDone()
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to create business"
            }
        }
    }

    // --- POS CART & CHECKOUT ---

    fun addToCart(product: Product) {
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id }
        if (idx >= 0) {
            val existing = current[idx]
            current[idx] = existing.copy(qty = existing.qty + 1.0)
        } else {
            current += CartItem(product = product, qty = 1.0)
        }
        _cart.value = current
    }

    fun updateCartQty(productId: String, newQty: Double) {
        if (newQty <= 0.0) {
            _cart.value = _cart.value.filterNot { it.product.id == productId }
        } else {
            _cart.value = _cart.value.map {
                if (it.product.id == productId) it.copy(qty = newQty) else it
            }
        }
    }

    fun clearCart() {
        _cart.value = emptyList()
    }

    fun completeCheckout(
        context: Context,
        business: Business,
        discountAmount: Double,
        paymentMethod: String,
        paymentReference: String?,
        amountPaid: Double,
        customer: Customer?
    ) {
        val items = _cart.value
        if (items.isEmpty()) {
            _statusBanner.value = "Add at least one item to cart"
            return
        }
        viewModelScope.launch {
            _isSubmitting.value = true
            val subtotal = BiasharaFormatters.round2(items.sumOf { it.lineTotal })
            val validDiscount = discountAmount.coerceIn(0.0, subtotal)
            val afterDiscount = (subtotal - validDiscount).coerceAtLeast(0.0)
            val (taxAmount, totalAmount) = BiasharaFormatters.calculateTaxPortion(
                netAfterDiscount = afterDiscount,
                taxRatePercent = business.taxRatePercent,
                taxInclusive = business.taxInclusive
            )
            val cogsTotal = BiasharaFormatters.round2(items.sumOf { it.lineCogs })
            val clampedPaid = when (paymentMethod) {
                "CREDIT" -> amountPaid.coerceIn(0.0, totalAmount)
                else -> amountPaid.coerceIn(0.0, totalAmount)
            }

            if (BiasharaFormatters.isOnline(context)) {
                val res = repository.recordPosSale(
                    business = business,
                    cartItems = items,
                    subtotal = subtotal,
                    discountAmount = validDiscount,
                    taxAmount = taxAmount,
                    totalAmount = totalAmount,
                    cogsTotal = cogsTotal,
                    amountPaid = clampedPaid,
                    paymentMethod = paymentMethod,
                    paymentReference = paymentReference,
                    customer = customer,
                    branchName = _selectedBranch.value
                )
                res.onSuccess { sale ->
                    _cart.value = emptyList()
                    _lastReceiptSale.value = sale
                    _statusBanner.value = "Sale ${sale.receiptNumber} recorded & synced!"
                }.onFailure { err ->
                    // Fallback to offline queue if Firestore network failed
                    queueOfflineFallback(
                        business, items, subtotal, validDiscount, taxAmount,
                        totalAmount, cogsTotal, clampedPaid, paymentMethod, paymentReference, customer,
                        "Network error (${err.localizedMessage ?: "offline"}) — queued locally."
                    )
                }
            } else {
                queueOfflineFallback(
                    business, items, subtotal, validDiscount, taxAmount,
                    totalAmount, cogsTotal, clampedPaid, paymentMethod, paymentReference, customer,
                    "Offline mode: receipt queued locally for sync."
                )
            }
            _isSubmitting.value = false
        }
    }

    private suspend fun queueOfflineFallback(
        business: Business,
        items: List<CartItem>,
        subtotal: Double,
        discountAmount: Double,
        taxAmount: Double,
        totalAmount: Double,
        cogsTotal: Double,
        amountPaid: Double,
        paymentMethod: String,
        paymentReference: String?,
        customer: Customer?,
        banner: String
    ) {
        val offlineRes = repository.queueSaleOffline(
            business = business,
            cartItems = items,
            subtotal = subtotal,
            discountAmount = discountAmount,
            taxAmount = taxAmount,
            totalAmount = totalAmount,
            cogsTotal = cogsTotal,
            amountPaid = amountPaid,
            paymentMethod = paymentMethod,
            paymentReference = paymentReference,
            customer = customer,
            branchName = _selectedBranch.value
        )
        offlineRes.onSuccess { entity ->
            _cart.value = emptyList()
            _lastReceiptSale.value = Sale(
                id = entity.clientTxnId,
                businessId = business.id,
                receiptNumber = entity.receiptNumber,
                itemsSummary = entity.itemsSummary,
                itemCount = entity.itemCount,
                subtotal = entity.subtotal,
                discountAmount = entity.discountAmount,
                taxAmount = entity.taxAmount,
                totalAmount = entity.totalAmount,
                cogsTotal = entity.cogsTotal,
                amountPaid = entity.amountPaid,
                balanceDue = entity.balanceDue,
                paymentMethod = entity.paymentMethod,
                paymentReference = entity.paymentReference,
                customerName = entity.customerName,
                branchName = entity.branchName,
                cashierName = entity.cashierName,
                status = if (entity.balanceDue > 0) "CREDIT_PARTIAL" else "COMPLETED",
                syncStatus = "PENDING_SYNC"
            )
            _statusBanner.value = banner
        }.onFailure { err ->
            _statusBanner.value = err.localizedMessage ?: "Failed to save sale"
        }
    }

    fun syncPendingOfflineSales(business: Business) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val res = repository.syncOfflineSales(business, products.value, customers.value)
            _isSubmitting.value = false
            res.onSuccess { count ->
                _statusBanner.value = if (count > 0) "Synced $count queued offline sale(s)!" else "All offline sales already synced."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Sync failed"
            }
        }
    }

    fun refundSale(business: Business, sale: Sale) {
        viewModelScope.launch {
            val res = repository.refundSale(business, sale)
            _statusBanner.value = if (res.isSuccess) "Refunded ${sale.receiptNumber}" else res.exceptionOrNull()?.localizedMessage
        }
    }

    // --- INVENTORY & SUPPLIERS ---

    fun addProduct(business: Business, product: Product) {
        viewModelScope.launch {
            val res = repository.addProduct(business.id, business.ownerId, business.memberUids, product)
            _statusBanner.value = if (res.isSuccess) "Added ${product.name}" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun adjustStock(business: Business, product: Product, delta: Double, type: String, reason: String) {
        viewModelScope.launch {
            val res = repository.adjustStockTraceably(business.id, product, delta, type, reason, _selectedBranch.value)
            _statusBanner.value = if (res.isSuccess) "Stock updated & audited" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun archiveProduct(business: Business, product: Product) {
        viewModelScope.launch {
            val res = repository.archiveProduct(business.id, product)
            _statusBanner.value = if (res.isSuccess) "Archived ${product.name}" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun addExpense(business: Business, expense: Expense) {
        viewModelScope.launch {
            val res = repository.addExpense(business, expense.copy(branchName = _selectedBranch.value))
            _statusBanner.value = if (res.isSuccess) "Expense recorded" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun addCustomer(business: Business, customer: Customer) {
        viewModelScope.launch {
            val res = repository.addCustomer(business, customer)
            _statusBanner.value = if (res.isSuccess) "Customer saved" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun recordDebtPayment(business: Business, customer: Customer, amount: Double, method: String) {
        viewModelScope.launch {
            val res = repository.recordCustomerDebtPayment(business, customer, amount, method)
            _statusBanner.value = if (res.isSuccess) "Payment recorded for ${customer.name}" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun addSupplier(business: Business, supplier: Supplier) {
        viewModelScope.launch {
            val res = repository.addSupplier(business, supplier)
            _statusBanner.value = if (res.isSuccess) "Supplier saved" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun createPurchaseOrder(business: Business, po: PurchaseOrder) {
        viewModelScope.launch {
            val res = repository.createPurchaseOrder(business, po.copy(branchName = _selectedBranch.value))
            _statusBanner.value = if (res.isSuccess) "Purchase order created" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun advancePoStatus(business: Business, po: PurchaseOrder, newStatus: String) {
        viewModelScope.launch {
            val res = repository.advancePurchaseOrderStatus(business, po, newStatus)
            _statusBanner.value = if (res.isSuccess) "PO marked $newStatus" else res.exceptionOrNull()?.localizedMessage
        }
    }

    // --- INDUSTRY MODULE, STAFF, SETTINGS, SUBSCRIPTIONS, MARKETPLACE ---

    fun addIndustryRecord(business: Business, record: IndustryRecord) {
        viewModelScope.launch {
            val res = repository.addIndustryRecord(business, record)
            _statusBanner.value = if (res.isSuccess) "Record added" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun updateIndustryRecordStatus(business: Business, recordId: String, newStatus: String) {
        viewModelScope.launch {
            val res = repository.updateIndustryRecordStatus(business, recordId, newStatus)
            if (res.isFailure) _statusBanner.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun addStaffMember(business: Business, member: StaffMember) {
        viewModelScope.launch {
            val res = repository.addStaffMember(business, member)
            _statusBanner.value = if (res.isSuccess) "Staff member added" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun addBranch(business: Business, branchName: String) {
        viewModelScope.launch {
            val res = repository.addBranchToBusiness(business, branchName)
            _statusBanner.value = if (res.isSuccess) "Branch '$branchName' added" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun updateBusinessSettings(
        business: Business,
        name: String,
        taxRatePercent: Double,
        taxInclusive: Boolean,
        mpesaPaybillOrTill: String?,
        inventoryEnabled: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.updateBusinessSettings(
                business, name, taxRatePercent, taxInclusive, mpesaPaybillOrTill, inventoryEnabled
            )
            _statusBanner.value = if (res.isSuccess) "Settings updated" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun requestDpaDeletion(profile: UserProfile) {
        viewModelScope.launch {
            val res = repository.updateUserProfilePreferences(
                fullName = profile.fullName,
                phone = profile.phone,
                country = profile.country,
                language = profile.language,
                activeBusinessId = profile.activeBusinessId,
                deletionRequested = true
            )
            _statusBanner.value = if (res.isSuccess) {
                "Kenya DPA deletion request logged for compliance review."
            } else {
                res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun submitSubscriptionOrder(
        business: Business,
        plan: SubscriptionPlan,
        billingCycle: String,
        mpesaPhone: String,
        manualReceiptCode: String?
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val res = repository.submitSubscriptionPaymentRequest(
                business, plan, billingCycle, mpesaPhone, manualReceiptCode
            )
            _isSubmitting.value = false
            res.onSuccess { order ->
                _statusBanner.value = if (order.status == "PENDING_DARAJA_CALLBACK") {
                    "STK order queued (${order.checkoutRequestId}). Plan activates once Daraja backend callback verifies payment."
                } else {
                    "Reference ${order.mpesaReceipt} submitted for admin reconciliation."
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to submit subscription request"
            }
        }
    }

    fun adminReconcileOrder(businessId: String, order: SubscriptionOrder, mpesaReceipt: String) {
        viewModelScope.launch {
            val res = repository.adminVerifySubscriptionOrder(businessId, order, mpesaReceipt)
            _statusBanner.value = if (res.isSuccess) {
                "Verified ${order.planId} subscription (${mpesaReceipt})."
            } else {
                res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun publishMarketplaceListing(
        business: Business,
        productName: String,
        category: String,
        unit: String,
        wholesalePrice: Double,
        minOrderQty: Int
    ) {
        viewModelScope.launch {
            val res = repository.publishMarketplaceListing(
                business, productName, category, unit, wholesalePrice, minOrderQty
            )
            _statusBanner.value = if (res.isSuccess) "Listed on Biashara Marketplace!" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun adminVerifyListing(listingId: String) {
        viewModelScope.launch {
            val res = repository.adminVerifyMarketplaceListing(listingId)
            _statusBanner.value = if (res.isSuccess) "Listing verified" else res.exceptionOrNull()?.localizedMessage
        }
    }

    // --- BIASHARA AI (FIREBASE AI LOGIC) ---

    fun askBiasharaAi(business: Business, question: String) {
        val trimmed = question.trim()
        if (trimmed.isBlank()) return
        val plan = SubscriptionPlan.fromId(business.subscriptionPlan)
        if (business.aiQueriesUsedMonth >= plan.aiMonthlyLimit) {
            _aiChatState.value = AiChatUiState.Error(
                "Monthly Biashara AI quota (${plan.aiMonthlyLimit}) reached for ${plan.title} plan. Upgrade plan to unlock more queries."
            )
            return
        }

        val userMsg = AiChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = trimmed
        )
        _aiChatMessages.value = _aiChatMessages.value + userMsg
        _aiChatState.value = AiChatUiState.Loading

        val contextSnapshot = aiService.buildBusinessContextSnapshot(
            business = business,
            periodLabel = _dateFilter.value.label,
            summary = financialSummary.value,
            products = products.value,
            sales = filteredSales.value,
            expenses = filteredExpenses.value,
            customers = customers.value
        )

        viewModelScope.launch {
            try {
                val reply = aiService.streamChatReply(
                    history = aiHistory.toList(),
                    contextSnapshot = contextSnapshot,
                    userQuestion = trimmed,
                    onChunk = { partial ->
                        _aiChatState.value = AiChatUiState.Streaming(partial)
                    }
                )
                if (reply.isNotBlank()) {
                    aiHistory.add(content("user") { text(trimmed) })
                    aiHistory.add(content("model") { text(reply) })
                    _aiChatMessages.value = _aiChatMessages.value + AiChatMessage(
                        id = "m_${System.currentTimeMillis()}",
                        isUser = false,
                        text = reply
                    )
                    _aiChatState.value = AiChatUiState.Idle
                    repository.incrementAiUsage(business)
                } else {
                    _aiChatState.value = AiChatUiState.Error("Biashara AI returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("BiasharaAI", "Chat timed out after fallback", e)
                _aiChatState.value = AiChatUiState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BiasharaAI", "Chat failed", e)
                _aiChatState.value = AiChatUiState.Error(
                    e.localizedMessage ?: "Biashara AI request failed."
                )
            }
        }
    }

    fun generateAiExecutiveBrief(business: Business) {
        _aiInsightState.value = AiInsightUiState.Loading
        val contextSnapshot = aiService.buildBusinessContextSnapshot(
            business = business,
            periodLabel = _dateFilter.value.label,
            summary = financialSummary.value,
            products = products.value,
            sales = filteredSales.value,
            expenses = filteredExpenses.value,
            customers = customers.value
        )
        viewModelScope.launch {
            try {
                val report = aiService.generateStructuredInsights(contextSnapshot)
                _aiInsightState.value = AiInsightUiState.Ready(report)
                repository.incrementAiUsage(business)
            } catch (e: TimeoutCancellationException) {
                Log.e("BiasharaAI", "Structured insights timed out", e)
                _aiInsightState.value = AiInsightUiState.Error("AI brief timed out. Tap Retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BiasharaAI", "Structured insights failed", e)
                _aiInsightState.value = AiInsightUiState.Error(
                    e.localizedMessage ?: "Failed to generate AI brief."
                )
            }
        }
    }

    private fun <T> filterByDate(
        items: List<T>,
        filter: DateRangeFilter,
        tsSelector: (T) -> Timestamp?
    ): List<T> {
        val daysBack = filter.daysBack ?: return items
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (daysBack > 0) add(Calendar.DAY_OF_YEAR, -daysBack)
        }
        val cutoffMs = cal.timeInMillis
        return items.filter { item ->
            val ts = tsSelector(item) ?: return@filter true
            ts.toDate().time >= cutoffMs
        }
    }
}
