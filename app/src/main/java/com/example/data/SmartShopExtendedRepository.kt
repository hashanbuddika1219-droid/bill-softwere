package com.example.data

import com.example.export.CsvImportRow
import com.example.util.MoneyUtils
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// ---------- Branches & Stock Transfers ----------
fun SmartShopRepository.observeBranches(shopId: String): Flow<List<Branch>> = flow {
    val uid = requireUid()
    emitAll(
        db.collection("shops").document(shopId).collection("branches")
            .whereEqualTo("shopId", shopId)
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Branch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<Branch> { it.isDefault }.thenBy { it.name.lowercase(Locale.getDefault()) })
            }
            .flowOn(Dispatchers.Default)
            .logFirestoreErrors(uid, "shops/$shopId/branches")
    )
}

suspend fun SmartShopRepository.saveBranch(
    shop: Shop,
    existingId: String?,
    name: String,
    address: String,
    phone: String,
    isDefault: Boolean
): Result<String> {
    val id = existingId?.takeIf { it.isNotBlank() } ?: newId("br")
    return try {
        val uid = requireUid()
        val cleanName = name.trim().take(120)
        require(cleanName.isNotEmpty()) { "Branch name is required" }
        val ref = db.collection("shops").document(shop.id).collection("branches").document(id)
        val base = mapOf(
            "name" to cleanName,
            "address" to address.trim().take(300),
            "phone" to phone.trim().take(40),
            "isDefault" to isDefault,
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
            appendAuditLog(shop, uid, "BRANCH_CREATED", "Created branch $cleanName")
        } else {
            ref.update(base).await()
            appendAuditLog(shop, uid, "BRANCH_UPDATED", "Updated branch $cleanName")
        }
        Result.success(id)
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "shops/${shop.id}/branches/$id")
        Result.failure(e)
    }
}

suspend fun SmartShopRepository.deleteBranch(shop: Shop, branch: Branch): Result<Unit> =
    runSafeWrite("shops/${shop.id}/branches/${branch.id}") { uid ->
        require(!branch.isDefault) { "Cannot delete the default branch." }
        db.collection("shops").document(shop.id).collection("branches").document(branch.id).delete().await()
        appendAuditLog(shop, uid, "BRANCH_DELETED", "Deleted branch ${branch.name}")
    }

fun SmartShopRepository.observeStockTransfers(shopId: String): Flow<List<StockTransfer>> = flow {
    val uid = requireUid()
    emitAll(
        db.collection("shops").document(shopId).collection("stockTransfers")
            .whereEqualTo("shopId", shopId)
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(StockTransfer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    .take(150)
            }
            .flowOn(Dispatchers.Default)
            .logFirestoreErrors(uid, "shops/$shopId/stockTransfers")
    )
}

suspend fun SmartShopRepository.recordStockTransferAtomic(
    shop: Shop,
    fromBranch: Branch,
    toBranch: Branch,
    product: Product,
    qty: Double,
    notes: String,
    actorName: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/stockTransfers") { uid ->
    require(fromBranch.id != toBranch.id) { "Choose two different branches." }
    require(qty > 0.0) { "Transfer quantity must be greater than 0." }
    val shopRef = db.collection("shops").document(shop.id)
    val transferId = newId("trf")
    val batch = db.batch()
    batch.set(
        shopRef.collection("stockTransfers").document(transferId),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "fromBranchId" to fromBranch.id,
            "fromBranchName" to fromBranch.name.take(120),
            "toBranchId" to toBranch.id,
            "toBranchName" to toBranch.name.take(120),
            "productId" to product.id,
            "productName" to product.name.take(160),
            "qty" to qty,
            "notes" to notes.trim().take(240),
            "actorName" to actorName.take(120),
            "status" to "COMPLETED",
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.set(
        shopRef.collection("stockMovements").document(newId("mov")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "productId" to product.id,
            "productName" to product.name.take(160),
            "type" to MovementType.TRANSFER_OUT.name,
            "qtyDelta" to -qty,
            "reason" to "Transfer to ${toBranch.name}: $notes".take(240),
            "referenceId" to transferId,
            "branchId" to fromBranch.id,
            "actorName" to actorName.take(120),
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.set(
        shopRef.collection("stockMovements").document(newId("mov")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "productId" to product.id,
            "productName" to product.name.take(160),
            "type" to MovementType.TRANSFER_IN.name,
            "qtyDelta" to qty,
            "reason" to "Transfer from ${fromBranch.name}: $notes".take(240),
            "referenceId" to transferId,
            "branchId" to toBranch.id,
            "actorName" to actorName.take(120),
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
            "action" to "STOCK_TRANSFER",
            "details" to "${product.name} ×$qty from ${fromBranch.name} to ${toBranch.name}".take(400),
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.commit().await()
}

// ---------- Product Batches & Expiry ----------
fun SmartShopRepository.observeBatches(shopId: String): Flow<List<ProductBatch>> = flow {
    val uid = requireUid()
    emitAll(
        db.collection("shops").document(shopId).collection("batches")
            .whereEqualTo("shopId", shopId)
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ProductBatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.expiryDateMillis ?: Long.MAX_VALUE }
            }
            .flowOn(Dispatchers.Default)
            .logFirestoreErrors(uid, "shops/$shopId/batches")
    )
}

suspend fun SmartShopRepository.saveProductBatch(
    shop: Shop,
    existingId: String?,
    product: Product,
    batchNumber: String,
    qty: Double,
    purchasePrice: Double,
    manufacturingDateMillis: Long?,
    expiryDateMillis: Long?,
    branchId: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/batches") { uid ->
    val id = existingId?.takeIf { it.isNotBlank() } ?: newId("bat")
    val ref = db.collection("shops").document(shop.id).collection("batches").document(id)
    val base = mutableMapOf<String, Any?>(
        "productId" to product.id,
        "productName" to product.name.take(160),
        "branchId" to branchId.take(128),
        "batchNumber" to batchNumber.trim().ifBlank { "BATCH-1" }.take(80),
        "qty" to qty.coerceAtLeast(0.0),
        "purchasePrice" to MoneyUtils.roundMoney(purchasePrice.coerceAtLeast(0.0)),
        "manufacturingDateMillis" to manufacturingDateMillis,
        "expiryDateMillis" to expiryDateMillis,
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (existingId.isNullOrBlank()) {
        base["shopId"] = shop.id
        base["ownerId"] = shop.ownerId
        base["memberUids"] = shop.memberUids
        base["createdAt"] = FieldValue.serverTimestamp()
        ref.set(base.filterValues { it != null }).await()
        appendAuditLog(shop, uid, "BATCH_CREATED", "${product.name} batch $batchNumber (×$qty)")
    } else {
        ref.update(base.filterValues { it != null }).await()
        appendAuditLog(shop, uid, "BATCH_UPDATED", "${product.name} batch $batchNumber (×$qty)")
    }
}

suspend fun SmartShopRepository.deleteProductBatch(shop: Shop, batchId: String): Result<Unit> =
    runSafeWrite("shops/${shop.id}/batches/$batchId") {
        db.collection("shops").document(shop.id).collection("batches").document(batchId).delete().await()
    }

// ---------- Cash Drawer Entries (Cash In / Cash Out / Reconciliation) ----------
fun SmartShopRepository.observeCashDrawerEntries(shopId: String): Flow<List<CashDrawerEntry>> = flow {
    val uid = requireUid()
    emitAll(
        db.collection("shops").document(shopId).collection("cashDrawerEntries")
            .whereEqualTo("shopId", shopId)
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(CashDrawerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    .take(200)
            }
            .flowOn(Dispatchers.Default)
            .logFirestoreErrors(uid, "shops/$shopId/cashDrawerEntries")
    )
}

suspend fun SmartShopRepository.recordCashDrawerEntryAtomic(
    shop: Shop,
    shift: Shift,
    type: CashDrawerEntryType,
    amount: Double,
    reason: String,
    actorName: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/cashDrawerEntries") { uid ->
    val safeAmt = MoneyUtils.roundMoney(amount)
    require(safeAmt > 0.0) { "Amount must be greater than 0" }
    val shopRef = db.collection("shops").document(shop.id)
    val batch = db.batch()
    batch.set(
        shopRef.collection("cashDrawerEntries").document(newId("cdr")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "shiftId" to shift.id,
            "type" to type.name,
            "amount" to safeAmt,
            "reason" to reason.trim().ifBlank { type.name }.take(240),
            "actorName" to actorName.take(120),
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    val shiftUpdate = when (type) {
        CashDrawerEntryType.CASH_IN -> mapOf("cashIn" to FieldValue.increment(safeAmt), "updatedAt" to FieldValue.serverTimestamp())
        CashDrawerEntryType.CASH_OUT, CashDrawerEntryType.EXPENSE -> mapOf("cashOut" to FieldValue.increment(safeAmt), "updatedAt" to FieldValue.serverTimestamp())
        CashDrawerEntryType.REFUND -> mapOf("refundTotal" to FieldValue.increment(safeAmt), "updatedAt" to FieldValue.serverTimestamp())
        else -> mapOf("updatedAt" to FieldValue.serverTimestamp())
    }
    batch.update(shopRef.collection("shifts").document(shift.id), shiftUpdate)
    batch.set(
        shopRef.collection("auditLogs").document(newId("log")),
        mapOf(
            "shopId" to shop.id,
            "ownerId" to shop.ownerId,
            "memberUids" to shop.memberUids,
            "actorUid" to uid,
            "actorName" to actorName.take(120),
            "action" to "DRAWER_${type.name}",
            "details" to "${shop.currency} ${MoneyUtils.formatAmount(safeAmt)} — $reason".take(400),
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.commit().await()
}

// ---------- Bulk CSV Product Import ----------
suspend fun SmartShopRepository.bulkImportProducts(
    shop: Shop,
    rows: List<CsvImportRow>,
    existingProducts: List<Product>,
    actorName: String
): Result<Int> {
    return try {
        val uid = requireUid()
        if (rows.isEmpty()) return Result.success(0)
        val byBarcode = existingProducts.filter { it.barcode.isNotBlank() }.associateBy { it.barcode.lowercase(Locale.US) }
        val bySku = existingProducts.filter { it.sku.isNotBlank() }.associateBy { it.sku.lowercase(Locale.US) }
        val byName = existingProducts.associateBy { it.name.lowercase(Locale.US) }
        val shopRef = db.collection("shops").document(shop.id)

        var imported = 0
        // Firestore limits write batches to 500 ops; chunk at 350 for safety
        rows.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { row ->
                val existing = row.barcode.takeIf { it.isNotBlank() }?.lowercase(Locale.US)?.let { byBarcode[it] }
                    ?: row.sku.takeIf { it.isNotBlank() }?.lowercase(Locale.US)?.let { bySku[it] }
                    ?: byName[row.name.lowercase(Locale.US)]
                val docId = existing?.id ?: newId("prod")
                val ref = shopRef.collection("products").document(docId)
                val data = mutableMapOf<String, Any>(
                    "name" to row.name.take(160),
                    "barcode" to row.barcode.take(80),
                    "sku" to row.sku.take(80),
                    "category" to row.category.ifBlank { "General" }.take(80),
                    "brand" to row.brand.take(80),
                    "purchasePrice" to MoneyUtils.roundMoney(row.purchasePrice.coerceAtLeast(0.0)),
                    "sellingPrice" to MoneyUtils.roundMoney(row.sellingPrice.coerceAtLeast(0.0)),
                    "wholesalePrice" to MoneyUtils.roundMoney(row.wholesalePrice.coerceAtLeast(0.0)),
                    "stockQty" to row.stockQty,
                    "minStock" to row.minStock.coerceAtLeast(0.0),
                    "maxStock" to row.maxStock.coerceAtLeast(0.0),
                    "unit" to row.unit.ifBlank { "pcs" }.take(30),
                    "variant" to row.variant.take(80),
                    "batchNumber" to row.batchNumber.take(80),
                    "supplierName" to row.supplierName.take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existing == null) {
                    data["shopId"] = shop.id
                    data["ownerId"] = shop.ownerId
                    data["memberUids"] = shop.memberUids
                    data["soldCount"] = 0.0
                    data["createdAt"] = FieldValue.serverTimestamp()
                    batch.set(ref, data)
                } else {
                    batch.update(ref, data)
                }
                imported++
            }
            batch.commit().await()
        }
        appendAuditLog(shop, uid, "BULK_CSV_IMPORT", "$actorName imported $imported product rows")
        Result.success(imported)
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "shops/${shop.id}/products")
        Result.failure(e)
    }
}

// ---------- Purchase Order Draft -> Receive Stock ----------
suspend fun SmartShopRepository.createPurchaseOrder(
    shop: Shop,
    supplier: Supplier,
    items: List<BillLineItem>,
    discount: Double,
    additionalExpenses: Double,
    notes: String,
    actorName: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/purchases") { uid ->
    require(items.isNotEmpty()) { "Add at least one item" }
    val itemsSubtotal = MoneyUtils.sumCents(items.map { MoneyUtils.multiply(it.qty, it.purchasePrice) })
    val totalAmount = MoneyUtils.roundMoney((itemsSubtotal - discount + additionalExpenses).coerceAtLeast(0.0))
    val purchaseId = newId("po")
    val poNum = "PO-${SimpleDateFormat("yyMMdd-HHmm", Locale.US).format(Date())}-${UUID.randomUUID().toString().take(3).uppercase(Locale.US)}"
    db.collection("shops").document(shop.id).collection("purchases").document(purchaseId)
        .set(
            mapOf(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "purchaseNumber" to poNum,
                "supplierId" to supplier.id,
                "supplierName" to supplier.name.take(140),
                "items" to items.map { it.toFirestoreMap() },
                "discount" to MoneyUtils.roundMoney(discount.coerceAtLeast(0.0)),
                "additionalExpenses" to MoneyUtils.roundMoney(additionalExpenses.coerceAtLeast(0.0)),
                "totalAmount" to totalAmount,
                "paidAmount" to 0.0,
                "outstandingAmount" to totalAmount,
                "status" to PurchaseStatus.ORDERED.name,
                "notes" to notes.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    appendAuditLog(shop, uid, "PURCHASE_ORDER_CREATED", "$poNum ordered from ${supplier.name} by $actorName")
}

suspend fun SmartShopRepository.receivePurchaseOrderAtomic(
    shop: Shop,
    purchase: Purchase,
    supplier: Supplier?,
    paidAmount: Double,
    actorName: String
): Result<Unit> = runSafeWrite("shops/${shop.id}/purchases/${purchase.id}") { uid ->
    require(purchase.status == PurchaseStatus.ORDERED.name || purchase.status == PurchaseStatus.DRAFT.name) {
        "Only pending purchase orders can be received."
    }
    val clampedPaid = MoneyUtils.roundMoney(paidAmount.coerceIn(0.0, purchase.totalAmount))
    val outstanding = MoneyUtils.subtract(purchase.totalAmount, clampedPaid).coerceAtLeast(0.0)
    val shopRef = db.collection("shops").document(shop.id)
    val batch = db.batch()
    batch.update(
        shopRef.collection("purchases").document(purchase.id),
        mapOf(
            "status" to PurchaseStatus.CONFIRMED.name,
            "paidAmount" to clampedPaid,
            "outstandingAmount" to outstanding,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )
    purchase.parsedItems().filter { it.productId.isNotBlank() && it.qty > 0.0 }.forEach { line ->
        batch.update(
            shopRef.collection("products").document(line.productId),
            mapOf(
                "stockQty" to FieldValue.increment(line.qty),
                "purchasePrice" to MoneyUtils.roundMoney(line.purchasePrice.coerceAtLeast(0.0)),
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
                "reason" to "PO Received ${purchase.purchaseNumber}".take(240),
                "referenceId" to purchase.id,
                "actorName" to actorName.take(120),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }
    if (supplier != null) {
        batch.update(
            shopRef.collection("suppliers").document(supplier.id),
            mapOf(
                "totalPurchased" to FieldValue.increment(purchase.totalAmount),
                "totalPaid" to FieldValue.increment(clampedPaid),
                "outstandingBalance" to FieldValue.increment(outstanding),
                "updatedAt" to FieldValue.serverTimestamp()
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
            "action" to "PURCHASE_ORDER_RECEIVED",
            "details" to "Received ${purchase.purchaseNumber} from ${purchase.supplierName}".take(400),
            "createdAt" to FieldValue.serverTimestamp()
        )
    )
    batch.commit().await()
}
