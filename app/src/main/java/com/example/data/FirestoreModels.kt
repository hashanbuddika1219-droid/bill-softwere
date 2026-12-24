package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class BusinessType(val label: String) {
    SUPERMARKET("Supermarket"),
    GROCERY("Grocery Shop"),
    HARDWARE("Hardware Shop"),
    MOBILE("Mobile Phone Shop"),
    CLOTHING("Clothing Shop"),
    PHARMACY("Pharmacy"),
    GENERAL("General Retail");

    companion object {
        fun safeValueOf(raw: String?): BusinessType =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

enum class PrinterType {
    NONE, BLUETOOTH, BLE, WIFI, USB;

    companion object {
        fun safeValueOf(raw: String?): PrinterType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class SubscriptionStatus {
    TRIAL, ACTIVE, EXPIRED, SUSPENDED;

    companion object {
        fun safeValueOf(raw: String?): SubscriptionStatus =
            entries.firstOrNull { it.name == raw } ?: TRIAL
    }
}

enum class SubscriptionPlan {
    STARTER, PRO, ENTERPRISE;

    companion object {
        fun safeValueOf(raw: String?): SubscriptionPlan =
            entries.firstOrNull { it.name == raw } ?: PRO
    }
}

enum class PaymentMethod {
    CASH, CARD, BANK_TRANSFER, SPLIT, CREDIT;

    companion object {
        fun safeValueOf(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class InvoiceStatus {
    COMPLETED, PARTIAL, CREDIT, PARTIAL_RETURN, RETURNED, CANCELLED;

    companion object {
        fun safeValueOf(raw: String?): InvoiceStatus =
            entries.firstOrNull { it.name == raw } ?: COMPLETED
    }
}

enum class MovementType {
    SALE, PURCHASE, RETURN, PURCHASE_RETURN, ADJUSTMENT, CANCEL_RESTORE, TRANSFER_OUT, TRANSFER_IN, EXCHANGE
}

enum class PurchaseStatus {
    DRAFT, ORDERED, CONFIRMED, RETURNED;

    companion object {
        fun safeValueOf(raw: String?): PurchaseStatus =
            entries.firstOrNull { it.name == raw } ?: CONFIRMED
    }
}

enum class CashDrawerEntryType {
    OPENING, CASH_IN, CASH_OUT, EXPENSE, REFUND, CLOSING;

    companion object {
        fun safeValueOf(raw: String?): CashDrawerEntryType =
            entries.firstOrNull { it.name == raw } ?: CASH_IN
    }
}

enum class ExpenseCategory(val label: String) {
    ELECTRICITY("Electricity"),
    RENT("Rent"),
    SALARY("Salary"),
    TRANSPORT("Transport"),
    SUPPLIES("Supplies"),
    OTHER("Other");

    companion object {
        fun safeValueOf(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class StaffRole(val label: String) {
    OWNER("Owner"),
    MANAGER("Manager"),
    CASHIER("Cashier"),
    STOCK_MANAGER("Inventory Manager"),
    CUSTOM("Custom Role");

    companion object {
        fun safeValueOf(raw: String?): StaffRole =
            entries.firstOrNull { it.name == raw } ?: CASHIER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val language: String = "en",
    val activeShopId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Shop(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val businessType: String = BusinessType.GROCERY.name,
    val address: String = "",
    val phone: String = "",
    val brn: String = "",
    val tin: String = "",
    val currency: String = "LKR",
    val taxEnabled: Boolean = false,
    val taxRate: Double = 0.0,
    val timeZone: String = "Asia/Colombo",
    val dateFormat: String = "dd/MM/yyyy",
    val invoicePrefix: String = "INV",
    val defaultPaymentMethod: String = PaymentMethod.CASH.name,
    val activeBranchName: String = "Main Branch",
    val receiptHeader: String = "",
    val receiptFooter: String = "Thank you! Come again.\nස්තූතියි! නැවත එන්න!",
    val paperWidthMm: Long = 58L,
    val autoPrint: Boolean = false,
    val printerType: String = PrinterType.NONE.name,
    val printerName: String = "",
    val printerAddress: String = "",
    val printerPort: Long = 9100L,
    val subscriptionStatus: String = SubscriptionStatus.TRIAL.name,
    val subscriptionPlan: String = SubscriptionPlan.PRO.name,
    val trialEndsAt: Timestamp? = null,
    val staffCount: Long = 1L,
    val lastBillNumber: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /** Tax applies only when explicitly enabled by the business and rate > 0. */
    val effectiveTaxRate: Double get() = if (taxEnabled && taxRate > 0.0) taxRate else 0.0
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val barcode: String = "",
    val extraBarcodes: List<String> = emptyList(),
    val sku: String = "",
    val category: String = "General",
    val brand: String = "",
    val description: String = "",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val wholesalePrice: Double = 0.0,
    val specialPrice: Double = 0.0,
    val wholesaleMinQty: Double = 0.0,
    val stockQty: Double = 0.0,
    val minStock: Double = 5.0,
    val maxStock: Double = 500.0,
    val unit: String = "pcs",
    val conversionUnit: String = "",
    val conversionFactor: Double = 0.0,
    val variant: String = "",
    val batchNumber: String = "",
    val manufacturingDateMillis: Long? = null,
    val expiryDateMillis: Long? = null,
    val supplierName: String = "",
    val branchId: String = "",
    val imageUri: String = "",
    val soldCount: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val productId: String = "",
    val productName: String = "",
    val type: String = MovementType.ADJUSTMENT.name,
    val qtyDelta: Double = 0.0,
    val reason: String = "",
    val referenceId: String = "",
    val branchId: String = "",
    val actorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BillLineItem(
    val productId: String = "",
    val name: String = "",
    val barcode: String = "",
    val unit: String = "pcs",
    val qty: Double = 1.0,
    val purchasePrice: Double = 0.0,
    val unitPrice: Double = 0.0,
    val discount: Double = 0.0,
    val discountPercent: Double = 0.0,
    val total: Double = 0.0
)

fun BillLineItem.toFirestoreMap(): Map<String, Any> = mapOf(
    "productId" to productId,
    "name" to name,
    "barcode" to barcode,
    "unit" to unit,
    "qty" to qty,
    "purchasePrice" to purchasePrice,
    "unitPrice" to unitPrice,
    "discount" to discount,
    "total" to total
)

fun mapToBillLineItem(raw: Any?): BillLineItem? {
    val map = raw as? Map<*, *> ?: return null
    return BillLineItem(
        productId = map["productId"] as? String ?: "",
        name = map["name"] as? String ?: "",
        barcode = map["barcode"] as? String ?: "",
        unit = map["unit"] as? String ?: "pcs",
        qty = (map["qty"] as? Number)?.toDouble() ?: 0.0,
        purchasePrice = (map["purchasePrice"] as? Number)?.toDouble() ?: 0.0,
        unitPrice = (map["unitPrice"] as? Number)?.toDouble() ?: 0.0,
        discount = (map["discount"] as? Number)?.toDouble() ?: 0.0,
        discountPercent = (map["discountPercent"] as? Number)?.toDouble() ?: 0.0,
        total = (map["total"] as? Number)?.toDouble() ?: 0.0
    )
}

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val invoiceNumber: String = "",
    val status: String = InvoiceStatus.COMPLETED.name,
    val customerId: String = "",
    val customerName: String = "",
    val cashierUid: String = "",
    val cashierName: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val items: List<Map<String, Any>> = emptyList(),
    val subtotal: Double = 0.0,
    val itemDiscountTotal: Double = 0.0,
    val billDiscount: Double = 0.0,
    val billDiscountPercent: Double = 0.0,
    val taxAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val totalCost: Double = 0.0,
    val profit: Double = 0.0,
    val returnedTotal: Double = 0.0,
    val returnedItemQtys: Map<String, Double> = emptyMap(),
    val paymentMethod: String = PaymentMethod.CASH.name,
    val cashPaid: Double = 0.0,
    val cardPaid: Double = 0.0,
    val bankPaid: Double = 0.0,
    val paidAmount: Double = 0.0,
    val creditAmount: Double = 0.0,
    val changeAmount: Double = 0.0,
    val exchangeRefInvoiceId: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedItems(): List<BillLineItem> = items.mapNotNull(::mapToBillLineItem)
    fun alreadyReturnedQty(index: Int): Double = returnedItemQtys[index.toString()] ?: 0.0
}

@Keep
@IgnoreExtraProperties
data class HeldBill(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val label: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val items: List<Map<String, Any>> = emptyList(),
    val billDiscount: Double = 0.0,
    val estimatedTotal: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun parsedItems(): List<BillLineItem> = items.mapNotNull(::mapToBillLineItem)
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val creditLimit: Double = 0.0,
    val discountPercent: Double = 0.0,
    val totalPurchases: Double = 0.0,
    val totalPaid: Double = 0.0,
    val outstandingBalance: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val totalPurchased: Double = 0.0,
    val totalPaid: Double = 0.0,
    val outstandingBalance: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Purchase(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val purchaseNumber: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val items: List<Map<String, Any>> = emptyList(),
    val discount: Double = 0.0,
    val additionalExpenses: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val outstandingAmount: Double = 0.0,
    val status: String = PurchaseStatus.CONFIRMED.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedItems(): List<BillLineItem> = items.mapNotNull(::mapToBillLineItem)
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val category: String = ExpenseCategory.OTHER.name,
    val title: String = "",
    val amount: Double = 0.0,
    val notes: String = "",
    val recordedBy: String = "",
    val deductFromDrawer: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val partyType: String = "CUSTOMER",
    val partyId: String = "",
    val partyName: String = "",
    val entryType: String = "DEBT_PAYMENT",
    val amount: Double = 0.0,
    val balanceAfter: Double = 0.0,
    val reference: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val userUid: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = StaffRole.CASHIER.name,
    val pinHash: String = "",
    val pinSalt: String = "",
    val canOverridePrice: Boolean = false,
    val canApplyDiscount: Boolean = true,
    val maxDiscountPercent: Double = 10.0,
    val canCancelBills: Boolean = false,
    val canDeleteProducts: Boolean = false,
    val canManageStock: Boolean = true,
    val canViewReports: Boolean = false,
    val canManageExpenses: Boolean = false,
    val canManageSettings: Boolean = false,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Shift(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val cashierUid: String = "",
    val cashierName: String = "",
    val branchId: String = "",
    val status: String = "OPEN",
    val openingCash: Double = 0.0,
    val closingCash: Double? = null,
    val expectedCash: Double? = null,
    val cashSales: Double = 0.0,
    val cashIn: Double = 0.0,
    val cashOut: Double = 0.0,
    val refundTotal: Double = 0.0,
    val variance: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val openedAt: Timestamp? = null,
    val closedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CashDrawerEntry(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val shiftId: String = "",
    val type: String = CashDrawerEntryType.CASH_IN.name,
    val amount: Double = 0.0,
    val reason: String = "",
    val actorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Branch(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val address: String = "",
    val phone: String = "",
    val isDefault: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProductBatch(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val productId: String = "",
    val productName: String = "",
    val branchId: String = "",
    val batchNumber: String = "",
    val qty: Double = 0.0,
    val purchasePrice: Double = 0.0,
    val manufacturingDateMillis: Long? = null,
    val expiryDateMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockTransfer(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val fromBranchId: String = "",
    val fromBranchName: String = "",
    val toBranchId: String = "",
    val toBranchName: String = "",
    val productId: String = "",
    val productName: String = "",
    val qty: Double = 0.0,
    val notes: String = "",
    val actorName: String = "",
    val status: String = "COMPLETED",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val shopId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val actorUid: String = "",
    val actorName: String = "",
    val action: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
