package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.local.OfflineOutboxDao
import com.example.data.local.OfflineSaleEntity
import com.example.data.model.AuditLog
import com.example.data.model.Business
import com.example.data.model.CartItem
import com.example.data.model.Customer
import com.example.data.model.Expense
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class BiasharaRepository(
    private val db: FirebaseFirestore,
    private val offlineDao: OfflineOutboxDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, offlineDao: OfflineOutboxDao) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        offlineDao = offlineDao
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun currentDisplayName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email?.substringBefore("@")
            ?: "Owner"

    private fun <T> Flow<List<T>>.guardSnapshots(uid: String, path: String): Flow<List<T>> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, OperationType.LIST, path)
            }
            throw error
        }

    // --- USER PROFILE & KENYA DPA COMPLIANCE ---

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "user_profiles/$uid"
        emitAll(
            db.collection("user_profiles").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        fullName: String,
        email: String,
        phone: String?,
        country: String,
        language: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "user_profiles/$uid"
        return try {
            val docRef = db.collection("user_profiles").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val profile = UserProfile(
                    userId = uid,
                    fullName = fullName.ifBlank { "Biashara User" },
                    email = email.ifBlank { "user@biasharaos.com" },
                    phone = phone,
                    country = country,
                    language = language,
                    consentAccepted = true,
                    deletionRequested = false
                )
                docRef.set(profile.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfilePreferences(
        fullName: String,
        phone: String?,
        country: String,
        language: String,
        activeBusinessId: String? = null,
        deletionRequested: Boolean? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "user_profiles/$uid"
        return try {
            require(fullName.isNotBlank()) { "Full name is required" }
            val updates = mutableMapOf<String, Any>(
                "fullName" to fullName.trim().take(120),
                "country" to country,
                "language" to language,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!phone.isNullOrBlank()) updates["phone"] = phone.trim().take(30)
            if (!activeBusinessId.isNullOrBlank()) updates["activeBusinessId"] = activeBusinessId
            if (deletionRequested != null) updates["deletionRequested"] = deletionRequested
            db.collection("user_profiles").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- MULTI-TENANT BUSINESSES ---

    fun observeBusinesses(uid: String): Flow<List<Business>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "businesses"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Business::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: com.google.firebase.Timestamp(0, 0) }
                }
                .guardSnapshots(uid, path)
        )
    }

    suspend fun createBusinessWithOnboarding(
        business: Business,
        openingProduct: Product? = null
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val bizRef = db.collection("businesses").document()
        val bizId = bizRef.id
        return try {
            require(business.name.isNotBlank()) { "Business name is required" }
            val readyBusiness = business.copy(
                ownerId = uid,
                memberUids = listOf(uid),
                onboardingCompleted = true
            )
            bizRef.set(readyBusiness.toCreateMap()).await()

            // Create owner staff record & audit log
            val staffRef = bizRef.collection("staff_members").document()
            val ownerStaff = StaffMember(
                businessId = bizId,
                ownerId = uid,
                memberUids = listOf(uid),
                staffUid = uid,
                displayName = currentDisplayName(),
                email = auth.currentUser?.email ?: "owner@biasharaos.com",
                role = "OWNER",
                branchName = readyBusiness.branches.firstOrNull() ?: "Main Branch",
                active = true
            )
            staffRef.set(ownerStaff.toCreateMap()).await()

            if (openingProduct != null && openingProduct.name.isNotBlank()) {
                addProduct(
                    businessId = bizId,
                    ownerId = uid,
                    memberUids = listOf(uid),
                    product = openingProduct
                )
            }

            // Update activeBusinessId on profile
            db.collection("user_profiles").document(uid).update(
                mapOf(
                    "activeBusinessId" to bizId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            logAudit(
                businessId = bizId,
                ownerId = uid,
                memberUids = listOf(uid),
                action = "BUSINESS_CREATED",
                module = "ONBOARDING",
                summary = "Onboarded ${readyBusiness.name} (${readyBusiness.category}, ${readyBusiness.currency})"
            )

            Result.success(bizId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, bizRef.path)
            Result.failure(e)
        }
    }

    suspend fun addBranchToBusiness(business: Business, branchName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val trimmed = branchName.trim()
        val path = "businesses/${business.id}"
        return try {
            require(trimmed.isNotBlank() && trimmed.length <= 60) { "Invalid branch name" }
            val updatedBranches = (business.branches + trimmed).distinct().take(20)
            db.document(path).update(
                mapOf(
                    "branches" to updatedBranches,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(business.id, business.ownerId, business.memberUids, "BRANCH_ADDED", "SETTINGS", "Added branch $trimmed")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBusinessSettings(
        business: Business,
        name: String,
        taxRatePercent: Double,
        taxInclusive: Boolean,
        mpesaPaybillOrTill: String?,
        inventoryEnabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "businesses/${business.id}"
        return try {
            require(name.isNotBlank() && name.length <= 120) { "Business name must be 1-120 chars" }
            require(taxRatePercent in 0.0..50.0) { "Tax rate must be 0-50%" }
            val updates = mutableMapOf<String, Any>(
                "name" to name.trim(),
                "taxRatePercent" to taxRatePercent,
                "taxInclusive" to taxInclusive,
                "inventoryEnabled" to inventoryEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!mpesaPaybillOrTill.isNullOrBlank()) {
                updates["mpesaPaybillOrTill"] = mpesaPaybillOrTill.trim().take(40)
            }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PRODUCTS & STOCK MOVEMENTS ---

    fun observeProducts(businessId: String, uid: String): Flow<List<Product>> = flow {
        requireUserId()
        val path = "businesses/$businessId/products"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { !it.archived }
                        .sortedBy { it.name.lowercase() }
                }
                .guardSnapshots(uid, path)
        )
    }

    fun observeStockMovements(businessId: String, uid: String): Flow<List<StockMovement>> = flow {
        requireUserId()
        val path = "businesses/$businessId/stock_movements"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StockMovement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: com.google.firebase.Timestamp(0, 0) }
                }
                .guardSnapshots(uid, path)
        )
    }

    suspend fun addProduct(
        businessId: String,
        ownerId: String,
        memberUids: List<String>,
        product: Product
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val prodRef = db.collection("businesses").document(businessId).collection("products").document()
        return try {
            require(product.name.isNotBlank()) { "Product name is required" }
            require(product.sellingPrice >= 0 && product.buyingPrice >= 0) { "Prices must be non-negative" }
            val ready = product.copy(
                businessId = businessId,
                ownerId = ownerId,
                memberUids = memberUids.ifEmpty { listOf(ownerId) },
                sku = product.sku.ifBlank { "SKU-${System.currentTimeMillis() % 100000}" },
                archived = false
            )
            prodRef.set(ready.toCreateMap()).await()

            if (ready.quantity > 0) {
                val movRef = db.collection("businesses").document(businessId)
                    .collection("stock_movements").document()
                val movement = StockMovement(
                    businessId = businessId,
                    ownerId = ownerId,
                    memberUids = ready.memberUids,
                    productId = prodRef.id,
                    productName = ready.name,
                    movementType = "OPENING_STOCK",
                    quantityDelta = ready.quantity,
                    previousQty = 0.0,
                    newQty = ready.quantity,
                    reason = "Initial product stock",
                    actorUid = uid,
                    actorName = currentDisplayName()
                )
                movRef.set(movement.toCreateMap()).await()
            }
            logAudit(businessId, ownerId, ready.memberUids, "PRODUCT_CREATED", "INVENTORY", "Added ${ready.name} (${ready.quantity} ${ready.unit})")
            Result.success(prodRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, prodRef.path)
            Result.failure(e)
        }
    }

    suspend fun adjustStockTraceably(
        businessId: String,
        product: Product,
        delta: Double,
        movementType: String,
        reason: String,
        branchName: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val prodRef = db.collection("businesses").document(businessId)
            .collection("products").document(product.id)
        return try {
            require(reason.isNotBlank()) { "Audit reason is required for stock changes" }
            require(delta != 0.0) { "Adjustment quantity cannot be zero" }
            db.runTransaction { txn ->
                val snap = txn.get(prodRef)
                val currentQty = (snap.getDouble("quantity") ?: 0.0)
                val newQty = (currentQty + delta).coerceAtLeast(0.0)
                txn.update(
                    prodRef,
                    mapOf(
                        "quantity" to newQty,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val movRef = db.collection("businesses").document(businessId)
                    .collection("stock_movements").document()
                val movement = StockMovement(
                    businessId = businessId,
                    ownerId = product.ownerId,
                    memberUids = product.memberUids,
                    productId = product.id,
                    productName = product.name,
                    movementType = movementType,
                    quantityDelta = delta,
                    previousQty = currentQty,
                    newQty = newQty,
                    reason = reason.trim(),
                    branchName = branchName,
                    actorUid = uid,
                    actorName = currentDisplayName()
                )
                txn.set(movRef, movement.toCreateMap())
            }.await()
            logAudit(businessId, product.ownerId, product.memberUids, "STOCK_$movementType", "INVENTORY", "${product.name}: $delta (${reason.trim()})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, prodRef.path)
            Result.failure(e)
        }
    }

    suspend fun archiveProduct(businessId: String, product: Product): Result<Unit> {
        val path = "businesses/$businessId/products/${product.id}"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "archived" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SALES & ATOMIC POS CHECKOUT + OFFLINE SYNC ---

    fun observeSales(businessId: String, uid: String): Flow<List<Sale>> = flow {
        requireUserId()
        val path = "businesses/$businessId/sales"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Sale::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: com.google.firebase.Timestamp(0, 0) }
                }
                .guardSnapshots(uid, path)
        )
    }

    fun observeOfflineOutbox(businessId: String): Flow<List<OfflineSaleEntity>> =
        offlineDao.observeOutbox(businessId)

    suspend fun recordPosSale(
        business: Business,
        cartItems: List<CartItem>,
        subtotal: Double,
        discountAmount: Double,
        taxAmount: Double,
        totalAmount: Double,
        cogsTotal: Double,
        amountPaid: Double,
        paymentMethod: String,
        paymentReference: String?,
        customer: Customer?,
        branchName: String,
        clientTxnId: String = UUID.randomUUID().toString(),
        receiptNumber: String = "RCP-${(System.currentTimeMillis() % 1_000_000)}"
    ): Result<Sale> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val salesCol = db.collection("businesses").document(business.id).collection("sales")
        return try {
            require(cartItems.isNotEmpty()) { "Cart cannot be empty" }
            // Duplicate prevention via clientTxnId
            val existingQuery = salesCol
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("clientTxnId", clientTxnId)
                .limit(1)
                .get()
                .await()
            if (!existingQuery.isEmpty) {
                val existingSale = existingQuery.documents.first()
                    .toObject(Sale::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existingSale != null) return Result.success(existingSale)
            }

            val itemsSummary = cartItems.joinToString(", ") {
                val qLabel = if (it.qty % 1.0 == 0.0) it.qty.toInt().toString() else it.qty.toString()
                "${qLabel}x ${it.product.name}"
            }.take(580)
            val totalItemCount = cartItems.sumOf { it.qty.toInt().coerceAtLeast(1) }
            val balanceDue = (totalAmount - amountPaid).coerceAtLeast(0.0)
            val status = if (balanceDue > 0.01) "CREDIT_PARTIAL" else "COMPLETED"
            val cashierName = currentDisplayName()

            val saleObj = Sale(
                businessId = business.id,
                ownerId = business.ownerId,
                memberUids = business.memberUids,
                clientTxnId = clientTxnId,
                receiptNumber = receiptNumber,
                itemsSummary = itemsSummary,
                itemCount = totalItemCount,
                subtotal = subtotal,
                discountAmount = discountAmount,
                taxAmount = taxAmount,
                totalAmount = totalAmount,
                cogsTotal = cogsTotal,
                amountPaid = amountPaid,
                balanceDue = balanceDue,
                paymentMethod = paymentMethod,
                paymentReference = paymentReference?.takeIf { it.isNotBlank() },
                customerId = customer?.id,
                customerName = customer?.name,
                branchName = branchName,
                cashierUid = uid,
                cashierName = cashierName,
                status = status,
                syncStatus = "SYNCED"
            )

            val newSaleRef = salesCol.document()
            db.runTransaction { txn ->
                // 1. ALL READS FIRST
                val productSnaps = if (business.inventoryEnabled) {
                    cartItems.mapNotNull { item ->
                        if (item.product.id.isNotBlank()) {
                            item to txn.get(
                                db.collection("businesses").document(business.id)
                                    .collection("products").document(item.product.id)
                            )
                        } else null
                    }
                } else emptyList()

                val customerSnap = if (customer != null && customer.id.isNotBlank()) {
                    txn.get(
                        db.collection("businesses").document(business.id)
                            .collection("customers").document(customer.id)
                    )
                } else null

                // 2. ALL WRITES AFTER READS
                txn.set(newSaleRef, saleObj.toCreateMap())

                productSnaps.forEach { (cartItem, prodSnap) ->
                    if (prodSnap.exists()) {
                        val prevQty = prodSnap.getDouble("quantity") ?: 0.0
                        val newQty = (prevQty - cartItem.qty).coerceAtLeast(0.0)
                        txn.update(
                            prodSnap.reference,
                            mapOf(
                                "quantity" to newQty,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        val movRef = db.collection("businesses").document(business.id)
                            .collection("stock_movements").document()
                        val movement = StockMovement(
                            businessId = business.id,
                            ownerId = business.ownerId,
                            memberUids = business.memberUids,
                            productId = cartItem.product.id,
                            productName = cartItem.product.name,
                            movementType = "SALE_DEDUCTION",
                            quantityDelta = -cartItem.qty,
                            previousQty = prevQty,
                            newQty = newQty,
                            reason = "POS Sale $receiptNumber",
                            branchName = branchName,
                            referenceId = newSaleRef.id,
                            actorUid = uid,
                            actorName = cashierName
                        )
                        txn.set(movRef, movement.toCreateMap())
                    }
                }

                if (customerSnap != null && customerSnap.exists()) {
                    val prevBal = customerSnap.getDouble("outstandingBalance") ?: 0.0
                    val prevSpent = customerSnap.getDouble("totalSpent") ?: 0.0
                    val prevPoints = (customerSnap.getLong("loyaltyPoints") ?: 0L).toInt()
                    val earnedPoints = (amountPaid / 100.0).toInt().coerceAtLeast(0)
                    txn.update(
                        customerSnap.reference,
                        mapOf(
                            "outstandingBalance" to (prevBal + balanceDue),
                            "totalSpent" to (prevSpent + totalAmount),
                            "loyaltyPoints" to (prevPoints + earnedPoints),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val auditRef = db.collection("businesses").document(business.id)
                    .collection("audit_logs").document()
                val log = AuditLog(
                    businessId = business.id,
                    ownerId = business.ownerId,
                    memberUids = business.memberUids,
                    action = "POS_SALE",
                    module = "POS",
                    summary = "$receiptNumber • $paymentMethod • Total $totalAmount (Paid $amountPaid)",
                    actorUid = uid,
                    actorName = cashierName
                )
                txn.set(auditRef, log.toCreateMap())
            }.await()

            Result.success(saleObj.copy(id = newSaleRef.id))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, salesCol.path)
            Result.failure(e)
        }
    }

    suspend fun queueSaleOffline(
        business: Business,
        cartItems: List<CartItem>,
        subtotal: Double,
        discountAmount: Double,
        taxAmount: Double,
        totalAmount: Double,
        cogsTotal: Double,
        amountPaid: Double,
        paymentMethod: String,
        paymentReference: String?,
        customer: Customer?,
        branchName: String
    ): Result<OfflineSaleEntity> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val clientTxnId = UUID.randomUUID().toString()
            val receiptNumber = "OFF-${(System.currentTimeMillis() % 1_000_000)}"
            val itemsSummary = cartItems.joinToString(", ") {
                val qLabel = if (it.qty % 1.0 == 0.0) it.qty.toInt().toString() else it.qty.toString()
                "${qLabel}x ${it.product.name}"
            }.take(580)
            val itemsJson = JSONArray().apply {
                cartItems.forEach { item ->
                    put(
                        JSONObject().apply {
                            put("productId", item.product.id)
                            put("productName", item.product.name)
                            put("qty", item.qty)
                            put("sellingPrice", item.product.sellingPrice)
                            put("buyingPrice", item.product.buyingPrice)
                        }
                    )
                }
            }.toString()
            val entity = OfflineSaleEntity(
                clientTxnId = clientTxnId,
                businessId = business.id,
                ownerId = business.ownerId,
                receiptNumber = receiptNumber,
                itemsSummary = itemsSummary,
                itemCount = cartItems.sumOf { it.qty.toInt().coerceAtLeast(1) },
                itemsJson = itemsJson,
                subtotal = subtotal,
                discountAmount = discountAmount,
                taxAmount = taxAmount,
                totalAmount = totalAmount,
                cogsTotal = cogsTotal,
                amountPaid = amountPaid,
                balanceDue = (totalAmount - amountPaid).coerceAtLeast(0.0),
                paymentMethod = paymentMethod,
                paymentReference = paymentReference,
                customerId = customer?.id,
                customerName = customer?.name,
                branchName = branchName,
                cashierUid = uid,
                cashierName = currentDisplayName(),
                syncState = "PENDING_SYNC",
                errorMessage = null,
                createdAtEpochMs = System.currentTimeMillis()
            )
            offlineDao.upsert(entity)
            Result.success(entity)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncOfflineSales(
        business: Business,
        products: List<Product>,
        customers: List<Customer>
    ): Result<Int> {
        val pending = offlineDao.getPendingForSync(business.id)
        if (pending.isEmpty()) return Result.success(0)
        var syncedCount = 0
        for (item in pending) {
            try {
                val arr = JSONArray(item.itemsJson)
                val cartItems = (0 until arr.length()).map { idx ->
                    val obj = arr.getJSONObject(idx)
                    val pid = obj.optString("productId")
                    val matchedProd = products.firstOrNull { it.id == pid } ?: Product(
                        id = pid,
                        businessId = business.id,
                        ownerId = business.ownerId,
                        memberUids = business.memberUids,
                        name = obj.optString("productName", "Item"),
                        buyingPrice = obj.optDouble("buyingPrice", 0.0),
                        sellingPrice = obj.optDouble("sellingPrice", 0.0)
                    )
                    CartItem(product = matchedProd, qty = obj.optDouble("qty", 1.0))
                }
                val matchedCustomer = item.customerId?.let { cid -> customers.firstOrNull { it.id == cid } }
                val res = recordPosSale(
                    business = business,
                    cartItems = cartItems,
                    subtotal = item.subtotal,
                    discountAmount = item.discountAmount,
                    taxAmount = item.taxAmount,
                    totalAmount = item.totalAmount,
                    cogsTotal = item.cogsTotal,
                    amountPaid = item.amountPaid,
                    paymentMethod = item.paymentMethod,
                    paymentReference = item.paymentReference,
                    customer = matchedCustomer,
                    branchName = item.branchName ?: "Main Branch",
                    clientTxnId = item.clientTxnId,
                    receiptNumber = item.receiptNumber
                )
                if (res.isSuccess) {
                    offlineDao.updateSyncState(item.clientTxnId, "SYNCED", null)
                    syncedCount++
                } else {
                    offlineDao.updateSyncState(
                        item.clientTxnId,
                        "FAILED",
                        res.exceptionOrNull()?.localizedMessage ?: "Sync error"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                offlineDao.updateSyncState(item.clientTxnId, "REQUIRES_REVIEW", e.localizedMessage)
            }
        }
        return Result.success(syncedCount)
    }

    suspend fun refundSale(business: Business, sale: Sale): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "businesses/${business.id}/sales/${sale.id}"
        return try {
            require(sale.status != "REFUNDED") { "Sale already refunded" }
            db.document(path).update(
                mapOf(
                    "status" to "REFUNDED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(business.id, business.ownerId, business.memberUids, "SALE_REFUNDED", "POS", "Refunded ${sale.receiptNumber} (${sale.totalAmount})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- EXPENSES ---

    fun observeExpenses(businessId: String, uid: String): Flow<List<Expense>> = flow {
        requireUserId()
        val path = "businesses/$businessId/expenses"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: com.google.firebase.Timestamp(0, 0) }
                }
                .guardSnapshots(uid, path)
        )
    }

    suspend fun addExpense(business: Business, expense: Expense): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val expRef = db.collection("businesses").document(business.id).collection("expenses").document()
        return try {
            require(expense.title.isNotBlank()) { "Expense title is required" }
            require(expense.amount > 0) { "Amount must be greater than zero" }
            val ready = expense.copy(
                businessId = business.id,
                ownerId = business.ownerId,
                memberUids = business.memberUids,
                recordedByUid = uid,
                recordedByName = currentDisplayName()
            )
            expRef.set(ready.toCreateMap()).await()
            logAudit(business.id, business.ownerId, business.memberUids, "EXPENSE_RECORDED", "FINANCE", "${ready.category}: ${ready.title} (${ready.amount})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, expRef.path)
            Result.failure(e)
        }
    }

    // --- CUSTOMERS & DEBT PAYMENTS ---

    fun observeCustomers(businessId: String, uid: String): Flow<List<Customer>> = flow {
        requireUserId()
        val path = "businesses/$businessId/customers"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.outstandingBalance }
                }
                .guardSnapshots(uid, path)
        )
    }

    suspend fun addCustomer(business: Business, customer: Customer): Result<Unit> {
        requireUserId()
        val ref = db.collection("businesses").document(business.id).collection("customers").document()
        return try {
            require(customer.name.isNotBlank() && customer.phone.length >= 3) { "Name and phone required" }
            val ready = customer.copy(
                businessId = business.id,
                ownerId = business.ownerId,
                memberUids = business.memberUids
            )
            ref.set(ready.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun recordCustomerDebtPayment(
        business: Business,
        customer: Customer,
        paymentAmount: Double,
        method: String
    ): Result<Unit> {
        requireUserId()
        val path = "businesses/${business.id}/customers/${customer.id}"
        return try {
            require(paymentAmount > 0) { "Payment amount must be positive" }
            val newBal = (customer.outstandingBalance - paymentAmount).coerceAtLeast(0.0)
            db.document(path).update(
                mapOf(
                    "outstandingBalance" to newBal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(
                business.id,
                business.ownerId,
                business.memberUids,
                "DEBT_REPAYMENT",
                "CRM",
                "${customer.name} paid $paymentAmount via $method (New bal: $newBal)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SUPPLIERS & PURCHASE ORDERS ---

    fun observeSuppliers(businessId: String, uid: String): Flow<List<Supplier>> = flow {
        requireUserId()
        val path = "businesses/$businessId/suppliers"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Supplier::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .guardSnapshots(uid, path)
        )
    }

    suspend fun addSupplier(business: Business, supplier: Supplier): Result<Unit> {
        requireUserId()
        val ref = db.collection("businesses").document(business.id).collection("suppliers").document()
        return try {
            require(supplier.name.isNotBlank() && supplier.phone.length >= 3) { "Supplier name & phone required" }
            val ready = supplier.copy(
                businessId = business.id,
                ownerId = business.ownerId,
                memberUids = business.memberUids
            )
            ref.set(ready.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    fun observePurchaseOrders(businessId: String, uid: String): Flow<List<PurchaseOrder>> = flow {
        requireUserId()
        val path = "businesses/$businessId/purchase_orders"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PurchaseOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: com.google.firebase.Timestamp(0, 0) }
                }
                .guardSnapshots(uid, path)
        )
    }

    suspend fun createPurchaseOrder(business: Business, po: PurchaseOrder): Result<Unit> {
        requireUserId()
        val ref = db.collection("businesses").document(business.id).collection("purchase_orders").document()
        return try {
            require(po.totalCost > 0 && po.itemsSummary.isNotBlank()) { "Items & total cost required" }
            val ready = po.copy(
                businessId = business.id,
                ownerId = business.ownerId,
                memberUids = business.memberUids,
                status = "ORDERED"
            )
            ref.set(ready.toCreateMap()).await()
            logAudit(business.id, business.ownerId, business.memberUids, "PO_CREATED", "SUPPLIERS", "PO to ${ready.supplierName}: ${ready.totalCost}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun advancePurchaseOrderStatus(business: Business, po: PurchaseOrder, newStatus: String): Result<Unit> {
        requireUserId()
        val path = "businesses/${business.id}/purchase_orders/${po.id}"
        return try {
            require(po.status != "PAID") { "Paid PO cannot be modified" }
            db.document(path).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(business.id, business.ownerId, business.memberUids, "PO_$newStatus", "SUPPLIERS", "PO ${po.supplierName} -> $newStatus")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- INDUSTRY-SPECIFIC MODULE RECORDS ---

    fun observeIndustryRecords(businessId: String, uid: String): Flow<List<IndustryRecord>> = flow {
        requireUserId()
        val path = "businesses/$businessId/industry_records"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(IndustryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: com.google.firebase.Timestamp(0, 0) }
                }
                .guardSnapshots(uid, path)
        )
    }

    suspend fun addIndustryRecord(business: Business, record: IndustryRecord): Result<Unit> {
        requireUserId()
        val ref = db.collection("businesses").document(business.id).collection("industry_records").document()
        return try {
            require(record.title.isNotBlank()) { "Title is required" }
            val ready = record.copy(
                businessId = business.id,
                ownerId = business.ownerId,
                memberUids = business.memberUids
            )
            ref.set(ready.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateIndustryRecordStatus(business: Business, recordId: String, newStatus: String): Result<Unit> {
        requireUserId()
        val path = "businesses/${business.id}/industry_records/$recordId"
        return try {
            db.document(path).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- STAFF & AUDIT LOGS ---

    fun observeStaffMembers(businessId: String, uid: String): Flow<List<StaffMember>> = flow {
        requireUserId()
        val path = "businesses/$businessId/staff_members"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .guardSnapshots(uid, path)
        )
    }

    suspend fun addStaffMember(business: Business, member: StaffMember): Result<Unit> {
        requireUserId()
        val ref = db.collection("businesses").document(business.id).collection("staff_members").document()
        return try {
            require(member.displayName.isNotBlank() && member.email.contains("@")) { "Valid name and email required" }
            val ready = member.copy(
                businessId = business.id,
                ownerId = business.ownerId,
                memberUids = business.memberUids,
                staffUid = member.staffUid.ifBlank { "pending_${UUID.randomUUID().toString().take(8)}" }
            )
            ref.set(ready.toCreateMap()).await()
            logAudit(business.id, business.ownerId, business.memberUids, "STAFF_ADDED", "ACCESS", "Added ${ready.displayName} as ${ready.role}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    fun observeAuditLogs(businessId: String, uid: String): Flow<List<AuditLog>> = flow {
        requireUserId()
        val path = "businesses/$businessId/audit_logs"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: com.google.firebase.Timestamp(0, 0) }
                }
                .guardSnapshots(uid, path)
        )
    }

    // --- SUBSCRIPTIONS & M-PESA DARAJA WORKFLOW ---

    fun observeSubscriptionOrders(businessId: String, uid: String): Flow<List<SubscriptionOrder>> = flow {
        requireUserId()
        val path = "businesses/$businessId/subscription_orders"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SubscriptionOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: com.google.firebase.Timestamp(0, 0) }
                }
                .guardSnapshots(uid, path)
        )
    }

    suspend fun submitSubscriptionPaymentRequest(
        business: Business,
        plan: SubscriptionPlan,
        billingCycle: String,
        mpesaPhone: String,
        manualReceiptCode: String?
    ): Result<SubscriptionOrder> {
        requireUserId()
        val ref = db.collection("businesses").document(business.id)
            .collection("subscription_orders").document()
        return try {
            require(mpesaPhone.trim().length >= 9) { "Enter a valid M-PESA phone number (e.g. 2547...)" }
            val amount = if (billingCycle == "ANNUAL") plan.annualKes else plan.monthlyKes
            val status = if (manualReceiptCode.isNullOrBlank()) "PENDING_DARAJA_CALLBACK" else "MANUAL_REVIEW"
            val order = SubscriptionOrder(
                businessId = business.id,
                ownerId = business.ownerId,
                memberUids = business.memberUids,
                planId = plan.id,
                billingCycle = billingCycle,
                amount = amount,
                currency = "KES",
                mpesaPhone = mpesaPhone.trim(),
                checkoutRequestId = "ws_CO_${System.currentTimeMillis()}",
                mpesaReceipt = manualReceiptCode?.trim()?.takeIf { it.isNotBlank() },
                status = status,
                notes = if (status == "PENDING_DARAJA_CALLBACK") {
                    "Awaiting Safaricom Daraja STK callback verification on backend."
                } else {
                    "Submitted M-PESA reference for admin reconciliation."
                }
            )
            ref.set(order.toCreateMap()).await()
            logAudit(
                business.id,
                business.ownerId,
                business.memberUids,
                "SUBSCRIPTION_REQUESTED",
                "BILLING",
                "${plan.title} ($billingCycle) • KSh $amount • $status"
            )
            Result.success(order.copy(id = ref.id))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    // Verified Platform Admin reconciliation only (enforced by firestore.rules!)
    suspend fun adminVerifySubscriptionOrder(
        businessId: String,
        order: SubscriptionOrder,
        mpesaReceipt: String
    ): Result<Unit> {
        requireUserId()
        val orderPath = "businesses/$businessId/subscription_orders/${order.id}"
        val bizPath = "businesses/$businessId"
        return try {
            require(mpesaReceipt.isNotBlank()) { "M-PESA receipt code required for reconciliation" }
            db.document(orderPath).update(
                mapOf(
                    "status" to "VERIFIED",
                    "mpesaReceipt" to mpesaReceipt.trim(),
                    "notes" to "Verified & reconciled by Platform Admin",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.document(bizPath).update(
                mapOf(
                    "subscriptionPlan" to order.planId,
                    "subscriptionStatus" to "ACTIVE",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, orderPath)
            Result.failure(e)
        }
    }

    // --- B2B MARKETPLACE ---

    fun observeMarketplaceListings(uid: String): Flow<List<MarketplaceListing>> = flow {
        requireUserId()
        val path = "marketplace_listings"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MarketplaceListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: com.google.firebase.Timestamp(0, 0) }
                }
                .guardSnapshots(uid, path)
        )
    }

    suspend fun publishMarketplaceListing(
        business: Business,
        productName: String,
        category: String,
        unit: String,
        wholesalePrice: Double,
        minOrderQty: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("marketplace_listings").document()
        return try {
            require(productName.isNotBlank() && wholesalePrice > 0) { "Product name and price required" }
            val listing = MarketplaceListing(
                supplierBusinessId = business.id,
                ownerId = uid,
                supplierName = business.name,
                productName = productName.trim(),
                category = category.ifBlank { "Wholesale" },
                unit = unit.ifBlank { "Unit" },
                wholesalePrice = wholesalePrice,
                currency = business.currency,
                minOrderQty = minOrderQty.coerceAtLeast(1),
                county = business.county?.ifBlank { "Nairobi" } ?: "Nairobi",
                verified = false,
                rating = 4.6
            )
            ref.set(listing.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun adminVerifyMarketplaceListing(listingId: String): Result<Unit> {
        requireUserId()
        val path = "marketplace_listings/$listingId"
        return try {
            db.document(path).update(
                mapOf(
                    "verified" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementAiUsage(business: Business) {
        try {
            if (business.id.isBlank()) return
            db.collection("businesses").document(business.id).update(
                mapOf(
                    "aiQueriesUsedMonth" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "businesses/${business.id}")
        }
    }

    private suspend fun logAudit(
        businessId: String,
        ownerId: String,
        memberUids: List<String>,
        action: String,
        module: String,
        summary: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        val logRef = db.collection("businesses").document(businessId).collection("audit_logs").document()
        val log = AuditLog(
            businessId = businessId,
            ownerId = ownerId,
            memberUids = memberUids.ifEmpty { listOf(ownerId) },
            action = action,
            module = module,
            summary = summary,
            actorUid = uid,
            actorName = currentDisplayName()
        )
        logRef.set(log.toCreateMap()).await()
    }
}
