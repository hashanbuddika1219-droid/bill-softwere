package com.example.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// Extension operations kept in a separate file to keep source modules under 500 lines
fun SmartShopRepository.observeCustomers(shopId: String): Flow<List<Customer>> = flow {
    val uid = requireUid()
    emitAll(
        db.collection("shops").document(shopId).collection("customers")
            .whereEqualTo("shopId", shopId)
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase(Locale.getDefault()) }
            }
            .logFirestoreErrors(uid, "shops/$shopId/customers")
    )
}

suspend fun SmartShopRepository.saveCustomer(
    shop: Shop,
    existingId: String?,
    name: String,
    phone: String,
    address: String,
    creditLimit: Double,
    discountPercent: Double = 0.0
): Result<Unit> = runSafeWrite("shops/${shop.id}/customers") {
    val id = existingId?.takeIf { it.isNotBlank() } ?: newId("cust")
    val ref = db.collection("shops").document(shop.id).collection("customers").document(id)
    val safeDisc = discountPercent.coerceIn(0.0, 100.0)
    if (existingId.isNullOrBlank()) {
        ref.set(
            mapOf(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "name" to name.trim().take(140),
                "phone" to phone.trim().take(40),
                "address" to address.trim().take(300),
                "creditLimit" to creditLimit.coerceAtLeast(0.0),
                "discountPercent" to safeDisc,
                "totalPurchases" to 0.0,
                "totalPaid" to 0.0,
                "outstandingBalance" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    } else {
        ref.update(
            mapOf(
                "name" to name.trim().take(140),
                "phone" to phone.trim().take(40),
                "address" to address.trim().take(300),
                "creditLimit" to creditLimit.coerceAtLeast(0.0),
                "discountPercent" to safeDisc,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }
}

suspend fun SmartShopRepository.recordCustomerPayment(
    shop: Shop,
    customer: Customer,
    amount: Double,
    notes: String,
    actorName: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/customers/${customer.id}") { uid ->
    require(amount > 0.0) { "Amount must be greater than 0" }
    val batch = db.batch()
    val shopRef = db.collection("shops").document(shop.id)
    batch.update(
        shopRef.collection("customers").document(customer.id),
        mapOf(
            "totalPaid" to FieldValue.increment(amount),
            "outstandingBalance" to FieldValue.increment(-amount),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )
    batch.set(
        shopRef.collection("ledgerEntries").document(newId("led")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "partyType" to "CUSTOMER",
            "partyId" to customer.id,
            "partyName" to customer.name.take(140),
            "entryType" to "DEBT_PAYMENT",
            "amount" to amount,
            "balanceAfter" to (customer.outstandingBalance - amount),
            "reference" to "PAY-${SimpleDateFormat("yyMMddHHmm", Locale.US).format(Date())}",
            "notes" to notes.trim().take(300),
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.set(
        shopRef.collection("auditLogs").document(newId("log")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "actorUid" to uid,
            "actorName" to actorName.take(120),
            "action" to "CUSTOMER_PAYMENT",
            "details" to "${customer.name} paid ${shop.currency} ${"%.2f".format(amount)}",
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.commit().await()
}

// ---------- Suppliers ----------
fun SmartShopRepository.observeSuppliers(shopId: String): Flow<List<Supplier>> = flow {
    val uid = requireUid()
    emitAll(
        db.collection("shops").document(shopId).collection("suppliers")
            .whereEqualTo("shopId", shopId)
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Supplier::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase(Locale.getDefault()) }
            }
            .logFirestoreErrors(uid, "shops/$shopId/suppliers")
    )
}

suspend fun SmartShopRepository.saveSupplier(
    shop: Shop,
    existingId: String?,
    name: String,
    phone: String,
    address: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/suppliers") {
    val id = existingId?.takeIf { it.isNotBlank() } ?: newId("sup")
    val ref = db.collection("shops").document(shop.id).collection("suppliers").document(id)
    if (existingId.isNullOrBlank()) {
        ref.set(
            mapOf(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "name" to name.trim().take(140),
                "phone" to phone.trim().take(40),
                "address" to address.trim().take(300),
                "totalPurchased" to 0.0,
                "totalPaid" to 0.0,
                "outstandingBalance" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    } else {
        ref.update(
            mapOf(
                "name" to name.trim().take(140),
                "phone" to phone.trim().take(40),
                "address" to address.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }
}

suspend fun SmartShopRepository.recordSupplierPayment(
    shop: Shop,
    supplier: Supplier,
    amount: Double,
    notes: String,
    actorName: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/suppliers/${supplier.id}") { uid ->
    require(amount > 0.0) { "Amount must be greater than 0" }
    val batch = db.batch()
    val shopRef = db.collection("shops").document(shop.id)
    batch.update(
        shopRef.collection("suppliers").document(supplier.id),
        mapOf(
            "totalPaid" to FieldValue.increment(amount),
            "outstandingBalance" to FieldValue.increment(-amount),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )
    batch.set(
        shopRef.collection("ledgerEntries").document(newId("led")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "partyType" to "SUPPLIER",
            "partyId" to supplier.id,
            "partyName" to supplier.name.take(140),
            "entryType" to "SUPPLIER_PAYMENT",
            "amount" to amount,
            "balanceAfter" to (supplier.outstandingBalance - amount),
            "reference" to "SUP-${SimpleDateFormat("yyMMddHHmm", Locale.US).format(Date())}",
            "notes" to notes.trim().take(300),
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.set(
        shopRef.collection("auditLogs").document(newId("log")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "actorUid" to uid,
            "actorName" to actorName.take(120),
            "action" to "SUPPLIER_PAYMENT",
            "details" to "Paid ${supplier.name} ${shop.currency} ${"%.2f".format(amount)}",
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.commit().await()
}

// ---------- Purchases (Atomic Stock Increment + Supplier Payable) ----------
fun SmartShopRepository.observePurchases(shopId: String): Flow<List<Purchase>> = flow {
    val uid = requireUid()
    emitAll(
        db.collection("shops").document(shopId).collection("purchases")
            .whereEqualTo("shopId", shopId)
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Purchase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(uid, "shops/$shopId/purchases")
    )
}

suspend fun SmartShopRepository.confirmPurchaseAtomic(
    shop: Shop,
    supplier: Supplier,
    items: List<BillLineItem>,
    discount: Double,
    additionalExpenses: Double,
    paidAmount: Double,
    notes: String,
    actorName: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/purchases") { uid ->
    require(items.isNotEmpty()) { "Add at least one item" }
    val itemsSubtotal = items.sumOf { it.qty * it.purchasePrice }
    val totalAmount = (itemsSubtotal - discount + additionalExpenses).coerceAtLeast(0.0)
    val clampedPaid = paidAmount.coerceAtLeast(0.0)
    val outstanding = (totalAmount - clampedPaid).coerceAtLeast(0.0)
    val purchaseId = newId("po")
    val poNum = "PO-${SimpleDateFormat("yyMMdd-HHmm", Locale.US).format(Date())}-${UUID.randomUUID().toString().take(3).uppercase(Locale.US)}"
    val batch = db.batch()
    val shopRef = db.collection("shops").document(shop.id)

    batch.set(
        shopRef.collection("purchases").document(purchaseId),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "purchaseNumber" to poNum,
            "supplierId" to supplier.id,
            "supplierName" to supplier.name.take(140),
            "items" to items.map { it.toFirestoreMap() },
            "discount" to discount.coerceAtLeast(0.0),
            "additionalExpenses" to additionalExpenses.coerceAtLeast(0.0),
            "totalAmount" to totalAmount,
            "paidAmount" to clampedPaid,
            "outstandingAmount" to outstanding,
            "status" to "CONFIRMED",
            "notes" to notes.trim().take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )
    items.filter { it.productId.isNotBlank() }.forEach { line ->
        batch.update(
            shopRef.collection("products").document(line.productId),
            mapOf(
                "stockQty" to FieldValue.increment(line.qty),
                "purchasePrice" to line.purchasePrice.coerceAtLeast(0.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            shopRef.collection("stockMovements").document(newId("mov")),
            mapOf(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "productId" to line.productId,
                "productName" to line.name.take(160),
                "type" to MovementType.PURCHASE.name,
                "qtyDelta" to line.qty,
                "reason" to "Purchase $poNum from ${supplier.name}".take(240),
                "referenceId" to purchaseId,
                "actorName" to actorName.take(120),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }
    batch.update(
        shopRef.collection("suppliers").document(supplier.id),
        mapOf(
            "totalPurchased" to FieldValue.increment(totalAmount),
            "totalPaid" to FieldValue.increment(clampedPaid),
            "outstandingBalance" to FieldValue.increment(outstanding),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )
    if (outstanding > 0.0) {
        batch.set(
            shopRef.collection("ledgerEntries").document(newId("led")),
            mapOf(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "partyType" to "SUPPLIER",
                "partyId" to supplier.id,
                "partyName" to supplier.name.take(140),
                "entryType" to "PURCHASE_CREDIT",
                "amount" to outstanding,
                "balanceAfter" to (supplier.outstandingBalance + outstanding),
                "reference" to poNum,
                "notes" to "Purchase invoice balance",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }
    batch.set(
        shopRef.collection("auditLogs").document(newId("log")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "actorUid" to uid,
            "actorName" to actorName.take(120),
            "action" to "PURCHASE_CONFIRMED",
            "details" to "$poNum from ${supplier.name} • ${shop.currency} ${"%.2f".format(totalAmount)}",
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.commit().await()
}

suspend fun SmartShopRepository.deleteCustomer(
    shop: Shop,
    customer: Customer,
    actorName: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/customers/${customer.id}") { uid ->
    val shopRef = db.collection("shops").document(shop.id)
    val batch = db.batch()
    batch.delete(shopRef.collection("customers").document(customer.id))
    batch.set(
        shopRef.collection("auditLogs").document(newId("log")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "actorUid" to uid,
            "actorName" to actorName.take(120),
            "action" to "CUSTOMER_DELETED",
            "details" to "Deleted customer ${customer.name} (bal: ${shop.currency} ${"%.2f".format(customer.outstandingBalance)})".take(400),
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.commit().await()
}

suspend fun SmartShopRepository.deleteSupplier(
    shop: Shop,
    supplier: Supplier,
    actorName: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/suppliers/${supplier.id}") { uid ->
    val shopRef = db.collection("shops").document(shop.id)
    val batch = db.batch()
    batch.delete(shopRef.collection("suppliers").document(supplier.id))
    batch.set(
        shopRef.collection("auditLogs").document(newId("log")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "actorUid" to uid,
            "actorName" to actorName.take(120),
            "action" to "SUPPLIER_DELETED",
            "details" to "Deleted supplier ${supplier.name} (bal: ${shop.currency} ${"%.2f".format(supplier.outstandingBalance)})".take(400),
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.commit().await()
}

suspend fun SmartShopRepository.payPurchaseBalance(
    shop: Shop,
    purchase: Purchase,
    supplier: Supplier?,
    amount: Double,
    notes: String,
    actorName: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/purchases/${purchase.id}") { uid ->
    require(purchase.status != "RETURNED") { "Cannot pay a returned purchase" }
    require(amount > 0.0) { "Amount must be greater than 0" }
    val clampedPay = minOf(amount, purchase.outstandingAmount.coerceAtLeast(0.0))
    require(clampedPay > 0.0) { "This purchase is already fully paid" }
    val newPaid = purchase.paidAmount + clampedPay
    val newOut = (purchase.outstandingAmount - clampedPay).coerceAtLeast(0.0)
    val shopRef = db.collection("shops").document(shop.id)
    val batch = db.batch()
    batch.update(
        shopRef.collection("purchases").document(purchase.id),
        mapOf(
            "paidAmount" to newPaid,
            "outstandingAmount" to newOut,
            "notes" to (if (notes.isNotBlank()) "${purchase.notes} | $notes".trim(' ', '|') else purchase.notes).take(300),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )
    if (supplier != null) {
        batch.update(
            shopRef.collection("suppliers").document(supplier.id),
            mapOf(
                "totalPaid" to FieldValue.increment(clampedPay),
                "outstandingBalance" to FieldValue.increment(-clampedPay),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            shopRef.collection("ledgerEntries").document(newId("led")),
            mapOf(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "partyType" to "SUPPLIER",
                "partyId" to supplier.id,
                "partyName" to supplier.name.take(140),
                "entryType" to "SUPPLIER_PAYMENT",
                "amount" to clampedPay,
                "balanceAfter" to (supplier.outstandingBalance - clampedPay),
                "reference" to purchase.purchaseNumber,
                "notes" to notes.trim().ifBlank { "Payment for ${purchase.purchaseNumber}" }.take(300),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }
    batch.set(
        shopRef.collection("auditLogs").document(newId("log")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "actorUid" to uid,
            "actorName" to actorName.take(120),
            "action" to "PURCHASE_PAYMENT",
            "details" to "${purchase.purchaseNumber} paid ${shop.currency} ${"%.2f".format(clampedPay)}".take(400),
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.commit().await()
}

suspend fun SmartShopRepository.returnPurchaseAtomic(
    shop: Shop,
    purchase: Purchase,
    supplier: Supplier?,
    reason: String,
    actorName: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/purchases/${purchase.id}") { uid ->
    require(purchase.status != "RETURNED") { "Purchase already returned" }
    val shopRef = db.collection("shops").document(shop.id)
    val batch = db.batch()
    val cleanReason = reason.trim().ifBlank { "Purchase returned" }
    batch.update(
        shopRef.collection("purchases").document(purchase.id),
        mapOf(
            "status" to "RETURNED",
            "outstandingAmount" to 0.0,
            "notes" to (if (purchase.notes.isNotBlank()) "${purchase.notes} | RETURNED: $cleanReason" else "RETURNED: $cleanReason").take(300),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )
    // Reverse stock increments for linked products
    purchase.parsedItems().filter { it.productId.isNotBlank() && it.qty > 0.0 }.forEach { line ->
        batch.update(
            shopRef.collection("products").document(line.productId),
            mapOf(
                "stockQty" to FieldValue.increment(-line.qty),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            shopRef.collection("stockMovements").document(newId("mov")),
            mapOf(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "productId" to line.productId,
                "productName" to line.name.take(160),
                "type" to MovementType.PURCHASE_RETURN.name,
                "qtyDelta" to -line.qty,
                "reason" to "Return ${purchase.purchaseNumber}: $cleanReason".take(240),
                "referenceId" to purchase.id,
                "actorName" to actorName.take(120),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }
    if (supplier != null) {
        val nextPurchased = (supplier.totalPurchased - purchase.totalAmount).coerceAtLeast(0.0)
        val nextPaid = (supplier.totalPaid - purchase.paidAmount).coerceAtLeast(0.0)
        val outReversal = purchase.outstandingAmount.coerceAtLeast(0.0)
        batch.update(
            shopRef.collection("suppliers").document(supplier.id),
            mapOf(
                "totalPurchased" to nextPurchased,
                "totalPaid" to nextPaid,
                "outstandingBalance" to FieldValue.increment(-outReversal),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            shopRef.collection("ledgerEntries").document(newId("led")),
            mapOf(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "partyType" to "SUPPLIER",
                "partyId" to supplier.id,
                "partyName" to supplier.name.take(140),
                "entryType" to "RETURN_CREDIT",
                "amount" to purchase.totalAmount,
                "balanceAfter" to (supplier.outstandingBalance - outReversal),
                "reference" to purchase.purchaseNumber,
                "notes" to cleanReason.take(300),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }
    batch.set(
        shopRef.collection("auditLogs").document(newId("log")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "actorUid" to uid,
            "actorName" to actorName.take(120),
            "action" to "PURCHASE_RETURNED",
            "details" to "Returned ${purchase.purchaseNumber} (${purchase.supplierName}) • $cleanReason".take(400),
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.commit().await()
}

// ---------- Ledger, Expenses, Staff, Shifts, Audit ----------
fun SmartShopRepository.observeLedgerEntries(shopId: String): Flow<List<LedgerEntry>> = flow {
    val uid = requireUid()
    emitAll(
        db.collection("shops").document(shopId).collection("ledgerEntries")
            .whereEqualTo("shopId", shopId)
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(LedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(uid, "shops/$shopId/ledgerEntries")
    )
}

fun SmartShopRepository.observeExpenses(shopId: String): Flow<List<Expense>> = flow {
    val uid = requireUid()
    emitAll(
        db.collection("shops").document(shopId).collection("expenses")
            .whereEqualTo("shopId", shopId)
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(uid, "shops/$shopId/expenses")
    )
}

suspend fun SmartShopRepository.addExpense(
    shop: Shop,
    category: ExpenseCategory,
    title: String,
    amount: Double,
    notes: String,
    recordedBy: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/expenses") { uid ->
    require(amount > 0.0) { "Amount must be positive" }
    db.collection("shops").document(shop.id).collection("expenses").document(newId("exp"))
        .set(
            mapOf(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "category" to category.name,
                "title" to title.trim().ifBlank { category.label }.take(160),
                "amount" to amount,
                "notes" to notes.trim().take(300),
                "recordedBy" to recordedBy.take(120),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    appendAuditLog(shop, uid, "EXPENSE_ADDED", "${category.label}: ${shop.currency} ${"%.2f".format(amount)}")
}

suspend fun SmartShopRepository.deleteExpense(shopId: String, expenseId: String): Result<Unit> =
    runSafeWrite("shops/$shopId/expenses/$expenseId") {
        db.collection("shops").document(shopId).collection("expenses").document(expenseId).delete().await()
    }

fun SmartShopRepository.observeStaff(shopId: String): Flow<List<StaffMember>> = flow {
    val uid = requireUid()
    emitAll(
        db.collection("shops").document(shopId).collection("staff")
            .whereEqualTo("shopId", shopId)
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logFirestoreErrors(uid, "shops/$shopId/staff")
    )
}

suspend fun SmartShopRepository.saveStaffMember(
    shop: Shop,
    existingId: String?,
    name: String,
    email: String,
    userUid: String,
    role: StaffRole,
    canOverridePrice: Boolean,
    canCancelBills: Boolean,
    canDeleteProducts: Boolean,
    canManageStock: Boolean,
    canViewReports: Boolean,
    canManageExpenses: Boolean,
    pinHash: String? = null,
    pinSalt: String? = null,
    canApplyDiscount: Boolean = true,
    maxDiscountPercent: Double = if (role == StaffRole.OWNER || role == StaffRole.MANAGER) 100.0 else 10.0,
    canManageSettings: Boolean = (role == StaffRole.OWNER || role == StaffRole.MANAGER),
    active: Boolean = true
): Result<Unit> = runSafeWrite("shops/${shop.id}/staff") { uid ->
    val id = existingId?.takeIf { it.isNotBlank() } ?: newId("staff")
    val ref = db.collection("shops").document(shop.id).collection("staff").document(id)
    val base = mutableMapOf<String, Any>(
        "name" to name.trim().take(120),
        "email" to email.trim().take(200),
        "userUid" to userUid.trim().take(128),
        "role" to role.name,
        "canOverridePrice" to canOverridePrice,
        "canApplyDiscount" to canApplyDiscount,
        "maxDiscountPercent" to maxDiscountPercent.coerceIn(0.0, 100.0),
        "canCancelBills" to canCancelBills,
        "canDeleteProducts" to canDeleteProducts,
        "canManageStock" to canManageStock,
        "canViewReports" to canViewReports,
        "canManageExpenses" to canManageExpenses,
        "canManageSettings" to canManageSettings,
        "active" to active,
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (!pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank()) {
        base["pinHash"] = pinHash
        base["pinSalt"] = pinSalt
    }
    if (existingId.isNullOrBlank()) {
        base["shopId"] = shop.id
        base["ownerId"] = shop.ownerId
        base["memberUids"] = shop.memberUids
        base["createdAt"] = FieldValue.serverTimestamp()
        ref.set(base).await()
    } else {
        ref.update(base).await()
    }
    appendAuditLog(shop, uid, "STAFF_UPDATED", "Staff $name (${role.label})")
}

fun SmartShopRepository.observeShifts(shopId: String): Flow<List<Shift>> = flow {
    val uid = requireUid()
    emitAll(
        db.collection("shops").document(shopId).collection("shifts")
            .whereEqualTo("shopId", shopId)
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Shift::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.openedAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(uid, "shops/$shopId/shifts")
    )
}

suspend fun SmartShopRepository.openShift(
    shop: Shop,
    cashierName: String,
    openingCash: Double
): Result<Unit> = runSafeWrite("shops/${shop.id}/shifts") { uid ->
    db.collection("shops").document(shop.id).collection("shifts").document(newId("shift"))
        .set(
            mapOf(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "cashierName" to cashierName.take(120),
                "status" to "OPEN",
                "openingCash" to openingCash.coerceAtLeast(0.0),
                "cashSales" to 0.0,
                "openedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    appendAuditLog(shop, uid, "SHIFT_OPENED", "Opening cash ${shop.currency} ${"%.2f".format(openingCash)}")
}

suspend fun SmartShopRepository.closeShift(
    shop: Shop,
    shift: Shift,
    closingCash: Double
): Result<Unit> = runSafeWrite("shops/${shop.id}/shifts/${shift.id}") { uid ->
    val expected = com.example.util.MoneyUtils.roundMoney(
        (shift.openingCash + shift.cashSales + shift.cashIn - shift.cashOut - shift.refundTotal)
            .coerceAtLeast(0.0)
    )
    val counted = com.example.util.MoneyUtils.roundMoney(closingCash.coerceAtLeast(0.0))
    val variance = com.example.util.MoneyUtils.subtract(counted, expected)
    db.collection("shops").document(shop.id).collection("shifts").document(shift.id)
        .update(
            mapOf(
                "status" to "CLOSED",
                "closingCash" to counted,
                "expectedCash" to expected,
                "variance" to variance,
                "closedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    val varLabel = when {
        variance < -0.01 -> "Shortage ${com.example.util.MoneyUtils.formatAmount(-variance)}"
        variance > 0.01 -> "Excess ${com.example.util.MoneyUtils.formatAmount(variance)}"
        else -> "Balanced"
    }
    appendAuditLog(
        shop, uid, "SHIFT_CLOSED",
        "Expected ${com.example.util.MoneyUtils.formatAmount(expected)}, Counted ${com.example.util.MoneyUtils.formatAmount(counted)} ($varLabel)"
    )
}

fun SmartShopRepository.observeAuditLogs(shopId: String): Flow<List<AuditLog>> = flow {
    val uid = requireUid()
    emitAll(
        db.collection("shops").document(shopId).collection("auditLogs")
            .whereEqualTo("shopId", shopId)
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    .take(150)
            }
            .logFirestoreErrors(uid, "shops/$shopId/auditLogs")
    )
}
