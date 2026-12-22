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
    creditLimit: Double
): Result<Unit> = runSafeWrite("shops/${shop.id}/customers") {
    val id = existingId?.takeIf { it.isNotBlank() } ?: newId("cust")
    val ref = db.collection("shops").document(shop.id).collection("customers").document(id)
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
    canManageExpenses: Boolean
): Result<Unit> = runSafeWrite("shops/${shop.id}/staff") { uid ->
    val id = existingId?.takeIf { it.isNotBlank() } ?: newId("staff")
    val ref = db.collection("shops").document(shop.id).collection("staff").document(id)
    val base = mapOf(
        "name" to name.trim().take(120),
        "email" to email.trim().take(200),
        "userUid" to userUid.trim().take(128),
        "role" to role.name,
        "canOverridePrice" to canOverridePrice,
        "canCancelBills" to canCancelBills,
        "canDeleteProducts" to canDeleteProducts,
        "canManageStock" to canManageStock,
        "canViewReports" to canViewReports,
        "canManageExpenses" to canManageExpenses,
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (existingId.isNullOrBlank()) {
        val full = base.toMutableMap().apply {
            put("shopId", shop.id)
            put("ownerId", shop.ownerId)
            put("memberUids", shop.memberUids)
            put("createdAt", FieldValue.serverTimestamp())
        }
        ref.set(full).await()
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
    val expected = shift.openingCash + shift.cashSales
    db.collection("shops").document(shop.id).collection("shifts").document(shift.id)
        .update(
            mapOf(
                "status" to "CLOSED",
                "closingCash" to closingCash.coerceAtLeast(0.0),
                "expectedCash" to expected,
                "closedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    appendAuditLog(shop, uid, "SHIFT_CLOSED", "Expected ${"%.2f".format(expected)}, Counted ${"%.2f".format(closingCash)}")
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
