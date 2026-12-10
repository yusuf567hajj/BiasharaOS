package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class BusinessCategory(
    val displayName: String,
    val industryModuleTitle: String,
    val defaultItemsLabel: String,
    val defaultUnit: String
) {
    RETAIL_KIOSK("Retail & Kiosk", "Quick Shelf & Bundle Deals", "Products", "Pcs"),
    SUPERMARKET("Supermarket & Wholesale", "Branch Stock & Bulk Tiers", "SKUs", "Pcs"),
    RESTAURANT("Restaurant & Cafe", "Tables & Kitchen Tickets", "Menu & Ingredients", "Plate"),
    HOTEL("Hotel & Accommodation", "Rooms & Guest Check-In", "Rooms & Services", "Night"),
    SALON("Salon & Barbershop", "Bookings & Staff Commissions", "Services", "Session"),
    PHARMACY("Pharmacy & Chemist", "Batch & Expiry Compliance", "Medicines & Items", "Pack"),
    HARDWARE("Hardware Store", "Bulk Quotes & Contractor Accounts", "Materials", "Unit"),
    AGRICULTURE("Agriculture & Produce", "Crop Batches & Harvests", "Produce", "Kg"),
    SERVICES("Professional Services", "Client Projects & Time Logs", "Services", "Hr");

    companion object {
        fun fromLabel(label: String): BusinessCategory =
            entries.firstOrNull {
                it.displayName.equals(label, ignoreCase = true) ||
                    it.name.equals(label, ignoreCase = true)
            } ?: RETAIL_KIOSK
    }
}

enum class CountryConfig(
    val code: String,
    val displayName: String,
    val currency: String,
    val defaultTaxPercent: Double
) {
    KENYA("KE", "Kenya", "KES", 16.0),
    UGANDA("UG", "Uganda", "UGX", 18.0),
    TANZANIA("TZ", "Tanzania", "TZS", 18.0),
    RWANDA("RW", "Rwanda", "RWF", 18.0);

    companion object {
        fun fromCode(code: String): CountryConfig =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: KENYA
    }
}

enum class SubscriptionPlan(
    val id: String,
    val title: String,
    val monthlyKes: Double,
    val annualKes: Double,
    val aiMonthlyLimit: Int,
    val highlights: List<String>
) {
    STARTER(
        id = "STARTER",
        title = "Starter",
        monthlyKes = 0.0,
        annualKes = 0.0,
        aiMonthlyLimit = 10,
        highlights = listOf("1 business", "Basic POS & sales", "Expense tracking", "Customer records")
    ),
    BASIC(
        id = "BASIC",
        title = "Basic",
        monthlyKes = 199.0,
        annualKes = 1990.0,
        aiMonthlyLimit = 40,
        highlights = listOf("Full inventory & alerts", "POS & discounts", "Customer debts", "Digital receipts")
    ),
    BUSINESS(
        id = "BUSINESS",
        title = "Business",
        monthlyKes = 499.0,
        annualKes = 4990.0,
        aiMonthlyLimit = 200,
        highlights = listOf("Biashara AI assistant", "Suppliers & POs", "Employee roles", "P&L + Cash-flow reports")
    ),
    GROWTH(
        id = "GROWTH",
        title = "Growth",
        monthlyKes = 999.0,
        annualKes = 9990.0,
        aiMonthlyLimit = 1000,
        highlights = listOf("Multiple branches", "Stock transfers", "Advanced permissions", "Priority support")
    ),
    ENTERPRISE(
        id = "ENTERPRISE",
        title = "Enterprise",
        monthlyKes = 4999.0,
        annualKes = 49990.0,
        aiMonthlyLimit = 10000,
        highlights = listOf("Custom workflows", "Multi-branch consolidation", "Dedicated onboarding", "Enterprise SLA")
    );

    companion object {
        fun fromId(id: String): SubscriptionPlan =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: STARTER
    }
}

enum class StaffRole(
    val title: String,
    val canRecordSales: Boolean,
    val canManageStock: Boolean,
    val canViewFinance: Boolean,
    val canManageStaff: Boolean,
    val canManageSubscription: Boolean
) {
    OWNER("Business Owner", true, true, true, true, true),
    ADMIN("Business Admin", true, true, true, true, true),
    MANAGER("Manager", true, true, true, true, false),
    CASHIER("Cashier", true, false, false, false, false),
    ACCOUNTANT("Accountant", false, false, true, false, false),
    INVENTORY_MANAGER("Inventory Manager", false, true, false, false, false),
    SALES("Sales Employee", true, false, false, false, false);

    companion object {
        fun fromName(raw: String): StaffRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CASHIER
    }
}

enum class DateRangeFilter(val label: String, val daysBack: Int?) {
    TODAY("Today", 0),
    SEVEN_DAYS("7 Days", 7),
    THIRTY_DAYS("30 Days", 30),
    ALL("All Time", null)
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String? = null,
    val country: String = "KE",
    val language: String = "en",
    val activeBusinessId: String? = null,
    val consentAccepted: Boolean = true,
    val deletionRequested: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "userId" to userId,
            "fullName" to fullName.take(120),
            "email" to email.take(180),
            "phone" to phone?.takeIf { it.isNotBlank() }?.take(30),
            "country" to country,
            "language" to language,
            "activeBusinessId" to activeBusinessId?.takeIf { it.isNotBlank() },
            "consentAccepted" to consentAccepted,
            "deletionRequested" to deletionRequested,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class Business(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val category: String = BusinessCategory.RETAIL_KIOSK.displayName,
    val description: String? = null,
    val country: String = "KE",
    val county: String? = null,
    val town: String? = null,
    val address: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val currency: String = "KES",
    val taxRatePercent: Double = 16.0,
    val taxInclusive: Boolean = true,
    val inventoryEnabled: Boolean = true,
    val mpesaPaybillOrTill: String? = null,
    val openingHours: String? = null,
    val financialYearStart: String? = null,
    val paymentMethods: List<String> = listOf("CASH", "MPESA", "CREDIT"),
    val branches: List<String> = listOf("Main Branch"),
    val subscriptionPlan: String = "STARTER",
    val subscriptionStatus: String = "ACTIVE",
    val onboardingCompleted: Boolean = true,
    val aiQueriesUsedMonth: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "ownerId" to ownerId,
            "memberUids" to memberUids.ifEmpty { listOf(ownerId) },
            "name" to name.take(120),
            "category" to category.take(60),
            "description" to description?.takeIf { it.isNotBlank() }?.take(400),
            "country" to country,
            "county" to county?.takeIf { it.isNotBlank() }?.take(80),
            "town" to town?.takeIf { it.isNotBlank() }?.take(80),
            "address" to address?.takeIf { it.isNotBlank() }?.take(200),
            "phone" to phone?.takeIf { it.isNotBlank() }?.take(30),
            "email" to email?.takeIf { it.isNotBlank() }?.take(160),
            "currency" to currency,
            "taxRatePercent" to taxRatePercent.coerceIn(0.0, 50.0),
            "taxInclusive" to taxInclusive,
            "inventoryEnabled" to inventoryEnabled,
            "mpesaPaybillOrTill" to mpesaPaybillOrTill?.takeIf { it.isNotBlank() }?.take(40),
            "openingHours" to openingHours?.takeIf { it.isNotBlank() }?.take(80),
            "financialYearStart" to financialYearStart?.takeIf { it.isNotBlank() }?.take(30),
            "paymentMethods" to paymentMethods.ifEmpty { listOf("CASH", "MPESA") },
            "branches" to branches.ifEmpty { listOf("Main Branch") },
            "subscriptionPlan" to "STARTER",
            "subscriptionStatus" to "ACTIVE",
            "onboardingCompleted" to onboardingCompleted,
            "aiQueriesUsedMonth" to 0,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val sku: String = "",
    val barcode: String? = null,
    val description: String? = null,
    val category: String = "General",
    val brand: String? = null,
    val unit: String = "Pcs",
    val buyingPrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val quantity: Double = 0.0,
    val minStock: Double = 5.0,
    val reorderQty: Double = 20.0,
    val supplierName: String? = null,
    val batchNumber: String? = null,
    val expiryDateLabel: String? = null,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "businessId" to businessId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.ifEmpty { listOf(ownerId) },
            "name" to name.take(140),
            "sku" to sku.take(64),
            "barcode" to barcode?.takeIf { it.isNotBlank() }?.take(80),
            "description" to description?.takeIf { it.isNotBlank() }?.take(400),
            "category" to category.take(80),
            "brand" to brand?.takeIf { it.isNotBlank() }?.take(80),
            "unit" to unit.take(30),
            "buyingPrice" to buyingPrice.coerceAtLeast(0.0),
            "sellingPrice" to sellingPrice.coerceAtLeast(0.0),
            "quantity" to quantity.coerceAtLeast(0.0),
            "minStock" to minStock.coerceAtLeast(0.0),
            "reorderQty" to reorderQty.coerceAtLeast(0.0),
            "supplierName" to supplierName?.takeIf { it.isNotBlank() }?.take(120),
            "batchNumber" to batchNumber?.takeIf { it.isNotBlank() }?.take(60),
            "expiryDateLabel" to expiryDateLabel?.takeIf { it.isNotBlank() }?.take(40),
            "archived" to archived,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val productId: String = "",
    val productName: String = "",
    val movementType: String = "ADJUSTMENT",
    val quantityDelta: Double = 0.0,
    val previousQty: Double = 0.0,
    val newQty: Double = 0.0,
    val reason: String = "",
    val branchName: String? = null,
    val referenceId: String? = null,
    val actorUid: String = "",
    val actorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "businessId" to businessId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.ifEmpty { listOf(ownerId) },
            "productId" to productId,
            "productName" to productName.take(140),
            "movementType" to movementType,
            "quantityDelta" to quantityDelta,
            "previousQty" to previousQty.coerceAtLeast(0.0),
            "newQty" to newQty.coerceAtLeast(0.0),
            "reason" to reason.take(200),
            "branchName" to branchName?.takeIf { it.isNotBlank() }?.take(80),
            "referenceId" to referenceId?.takeIf { it.isNotBlank() }?.take(128),
            "actorUid" to actorUid,
            "actorName" to actorName.take(120),
            "createdAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class Sale(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val clientTxnId: String = "",
    val receiptNumber: String = "",
    val itemsSummary: String = "",
    val itemCount: Int = 1,
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val cogsTotal: Double = 0.0,
    val amountPaid: Double = 0.0,
    val balanceDue: Double = 0.0,
    val paymentMethod: String = "CASH",
    val paymentReference: String? = null,
    val customerId: String? = null,
    val customerName: String? = null,
    val branchName: String? = null,
    val cashierUid: String = "",
    val cashierName: String = "",
    val status: String = "COMPLETED",
    val syncStatus: String = "SYNCED",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "businessId" to businessId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.ifEmpty { listOf(ownerId) },
            "clientTxnId" to clientTxnId,
            "receiptNumber" to receiptNumber.take(64),
            "itemsSummary" to itemsSummary.take(600),
            "itemCount" to itemCount.coerceAtLeast(1),
            "subtotal" to subtotal.coerceAtLeast(0.0),
            "discountAmount" to discountAmount.coerceAtLeast(0.0),
            "taxAmount" to taxAmount.coerceAtLeast(0.0),
            "totalAmount" to totalAmount.coerceAtLeast(0.0),
            "cogsTotal" to cogsTotal.coerceAtLeast(0.0),
            "amountPaid" to amountPaid.coerceAtLeast(0.0),
            "balanceDue" to balanceDue.coerceAtLeast(0.0),
            "paymentMethod" to paymentMethod,
            "paymentReference" to paymentReference?.takeIf { it.isNotBlank() }?.take(80),
            "customerId" to customerId?.takeIf { it.isNotBlank() }?.take(128),
            "customerName" to customerName?.takeIf { it.isNotBlank() }?.take(120),
            "branchName" to branchName?.takeIf { it.isNotBlank() }?.take(80),
            "cashierUid" to cashierUid,
            "cashierName" to cashierName.take(120),
            "status" to status,
            "syncStatus" to syncStatus,
            "notes" to notes?.takeIf { it.isNotBlank() }?.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val category: String = "Other",
    val amount: Double = 0.0,
    val paymentMethod: String = "CASH",
    val reference: String? = null,
    val branchName: String? = null,
    val recurring: Boolean = false,
    val notes: String? = null,
    val recordedByUid: String = "",
    val recordedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "businessId" to businessId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.ifEmpty { listOf(ownerId) },
            "title" to title.take(140),
            "category" to category.take(60),
            "amount" to amount.coerceAtLeast(0.01),
            "paymentMethod" to paymentMethod.take(40),
            "reference" to reference?.takeIf { it.isNotBlank() }?.take(80),
            "branchName" to branchName?.takeIf { it.isNotBlank() }?.take(80),
            "recurring" to recurring,
            "notes" to notes?.takeIf { it.isNotBlank() }?.take(300),
            "recordedByUid" to recordedByUid,
            "recordedByName" to recordedByName.take(120),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val phone: String = "",
    val email: String? = null,
    val address: String? = null,
    val segment: String = "REGULAR",
    val creditLimit: Double = 5000.0,
    val outstandingBalance: Double = 0.0,
    val loyaltyPoints: Int = 0,
    val totalSpent: Double = 0.0,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "businessId" to businessId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.ifEmpty { listOf(ownerId) },
            "name" to name.take(120),
            "phone" to phone.take(30),
            "email" to email?.takeIf { it.isNotBlank() }?.take(160),
            "address" to address?.takeIf { it.isNotBlank() }?.take(200),
            "segment" to segment,
            "creditLimit" to creditLimit.coerceAtLeast(0.0),
            "outstandingBalance" to outstandingBalance.coerceAtLeast(0.0),
            "loyaltyPoints" to loyaltyPoints.coerceAtLeast(0),
            "totalSpent" to totalSpent.coerceAtLeast(0.0),
            "notes" to notes?.takeIf { it.isNotBlank() }?.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val phone: String = "",
    val email: String? = null,
    val category: String = "Wholesale",
    val productsSummary: String = "",
    val unitPriceHint: Double = 0.0,
    val balanceOwed: Double = 0.0,
    val rating: Double = 4.5,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "businessId" to businessId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.ifEmpty { listOf(ownerId) },
            "name" to name.take(120),
            "phone" to phone.take(30),
            "email" to email?.takeIf { it.isNotBlank() }?.take(160),
            "category" to category.take(80),
            "productsSummary" to productsSummary.take(300),
            "unitPriceHint" to unitPriceHint.coerceAtLeast(0.0),
            "balanceOwed" to balanceOwed.coerceAtLeast(0.0),
            "rating" to rating.coerceIn(0.0, 5.0),
            "notes" to notes?.takeIf { it.isNotBlank() }?.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class PurchaseOrder(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val supplierId: String = "",
    val supplierName: String = "",
    val itemsSummary: String = "",
    val totalCost: Double = 0.0,
    val status: String = "ORDERED",
    val branchName: String? = null,
    val invoiceRef: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "businessId" to businessId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.ifEmpty { listOf(ownerId) },
            "supplierId" to supplierId,
            "supplierName" to supplierName.take(120),
            "itemsSummary" to itemsSummary.take(400),
            "totalCost" to totalCost.coerceAtLeast(0.01),
            "status" to status,
            "branchName" to branchName?.takeIf { it.isNotBlank() }?.take(80),
            "invoiceRef" to invoiceRef?.takeIf { it.isNotBlank() }?.take(80),
            "notes" to notes?.takeIf { it.isNotBlank() }?.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class IndustryRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val moduleType: String = "",
    val title: String = "",
    val subtitle: String = "",
    val status: String = "OPEN",
    val amount: Double = 0.0,
    val scheduledLabel: String? = null,
    val assigneeName: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "businessId" to businessId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.ifEmpty { listOf(ownerId) },
            "moduleType" to moduleType.take(60),
            "title" to title.take(140),
            "subtitle" to subtitle.take(240),
            "status" to status.take(40),
            "amount" to amount.coerceAtLeast(0.0),
            "scheduledLabel" to scheduledLabel?.takeIf { it.isNotBlank() }?.take(80),
            "assigneeName" to assigneeName?.takeIf { it.isNotBlank() }?.take(100),
            "notes" to notes?.takeIf { it.isNotBlank() }?.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val staffUid: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "CASHIER",
    val branchName: String = "Main Branch",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        return mapOf(
            "businessId" to businessId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.ifEmpty { listOf(ownerId) },
            "staffUid" to staffUid,
            "displayName" to displayName.take(120),
            "email" to email.take(160),
            "role" to role,
            "branchName" to branchName.take(80),
            "active" to active,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val action: String = "",
    val module: String = "",
    val summary: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        return mapOf(
            "businessId" to businessId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.ifEmpty { listOf(ownerId) },
            "action" to action.take(80),
            "module" to module.take(60),
            "summary" to summary.take(320),
            "actorUid" to actorUid,
            "actorName" to actorName.take(120),
            "createdAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class SubscriptionOrder(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val planId: String = "BUSINESS",
    val billingCycle: String = "MONTHLY",
    val amount: Double = 499.0,
    val currency: String = "KES",
    val mpesaPhone: String = "",
    val checkoutRequestId: String? = null,
    val mpesaReceipt: String? = null,
    val status: String = "PENDING_DARAJA_CALLBACK",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf(
            "businessId" to businessId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.ifEmpty { listOf(ownerId) },
            "planId" to planId,
            "billingCycle" to billingCycle,
            "amount" to amount.coerceAtLeast(0.0),
            "currency" to currency,
            "mpesaPhone" to mpesaPhone.take(20),
            "checkoutRequestId" to checkoutRequestId?.takeIf { it.isNotBlank() }?.take(120),
            "mpesaReceipt" to mpesaReceipt?.takeIf { it.isNotBlank() }?.take(60),
            "status" to status,
            "notes" to notes?.takeIf { it.isNotBlank() }?.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class MarketplaceListing(
    @DocumentId val id: String = "",
    val supplierBusinessId: String = "",
    val ownerId: String = "",
    val supplierName: String = "",
    val productName: String = "",
    val category: String = "",
    val unit: String = "",
    val wholesalePrice: Double = 0.0,
    val currency: String = "KES",
    val minOrderQty: Int = 1,
    val county: String = "",
    val verified: Boolean = false,
    val rating: Double = 4.5,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        return mapOf(
            "supplierBusinessId" to supplierBusinessId,
            "ownerId" to ownerId,
            "supplierName" to supplierName.take(120),
            "productName" to productName.take(140),
            "category" to category.take(80),
            "unit" to unit.take(30),
            "wholesalePrice" to wholesalePrice.coerceAtLeast(0.01),
            "currency" to currency,
            "minOrderQty" to minOrderQty.coerceAtLeast(1),
            "county" to county.take(80),
            "verified" to false,
            "rating" to rating.coerceIn(0.0, 5.0),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

data class CartItem(
    val product: Product,
    val qty: Double
) {
    val lineTotal: Double get() = product.sellingPrice * qty
    val lineCogs: Double get() = product.buyingPrice * qty
}

data class FinancialSummary(
    val grossSales: Double = 0.0,
    val cogsTotal: Double = 0.0,
    val grossProfit: Double = 0.0,
    val operatingExpenses: Double = 0.0,
    val netOperatingProfit: Double = 0.0,
    val cashAndMpesaReceived: Double = 0.0,
    val creditSalesTotal: Double = 0.0,
    val outstandingReceivables: Double = 0.0,
    val supplierPayables: Double = 0.0,
    val stockValuationCost: Double = 0.0,
    val stockValuationRetail: Double = 0.0,
    val lowStockCount: Int = 0,
    val totalTransactions: Int = 0
)

data class AppNotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val severity: String, // INFO, WARNING, CRITICAL
    val category: String
)

val EXPENSE_CATEGORIES = listOf(
    "Rent",
    "Electricity",
    "Water",
    "Transport",
    "Salaries",
    "Internet",
    "Repairs",
    "Marketing",
    "Stock Purchases",
    "Other"
)
