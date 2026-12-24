package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object FirestoreProvider {
    @Volatile
    private var instance: FirebaseFirestore? = null

    fun get(context: Context): FirebaseFirestore {
        return instance ?: synchronized(this) {
            instance ?: run {
                val appCtx = context.applicationContext
                val dbId = appCtx.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                try {
                    val settings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(
                            PersistentCacheSettings.newBuilder()
                                .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                                .build()
                        )
                        .build()
                    db.firestoreSettings = settings
                } catch (_: IllegalStateException) {
                    // Settings already locked after first access
                }
                instance = db
                db
            }
        }
    }
}

class SmartShopRepository(
    internal val db: FirebaseFirestore,
    internal val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(FirestoreProvider.get(context))

    internal fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    internal fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    internal fun <T> Flow<T>.logFirestoreErrors(uid: String, path: String, op: OperationType = OperationType.LIST): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: (error as? Exception)
            if (root != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(root, op, path)
            }
            throw error
        }

    // ---------- User Profile ----------
    suspend fun ensureUserProfile(languageCode: String): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val user = auth.currentUser!!
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeLang = if (languageCode in listOf("en", "si", "ta")) languageCode else "en"
                val payload = mapOf(
                    "userId" to uid,
                    "email" to (user.email ?: ""),
                    "displayName" to (user.displayName ?: user.email?.substringBefore("@") ?: "Shop Owner"),
                    "language" to safeLang,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(
                    UserProfile(
                        id = uid,
                        userId = uid,
                        email = user.email ?: "",
                        displayName = payload["displayName"] as String,
                        language = payload["language"] as String
                    )
                )
            } else {
                val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid)
                Result.success(profile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserLanguage(languageCode: String): Result<Unit> = runSafeWrite("users/${auth.currentUser?.uid}") { uid ->
        val safeLang = if (languageCode in listOf("en", "si", "ta")) languageCode else "en"
        db.collection("users").document(uid).update(
            mapOf(
                "language" to safeLang,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun updateActiveShop(shopId: String): Result<Unit> = runSafeWrite("users/${auth.currentUser?.uid}") { uid ->
        db.collection("users").document(uid).update(
            mapOf(
                "activeShopId" to shopId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // ---------- Multi-Shop Tenants ----------
    fun observeMyShops(): Flow<List<Shop>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("shops")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Shop::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .flowOn(Dispatchers.Default)
                .logFirestoreErrors(uid, "shops")
        )
    }

    fun observeAllShopsForAdmin(): Flow<List<Shop>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("shops")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Shop::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .flowOn(Dispatchers.Default)
                .logFirestoreErrors(uid, "shops")
        )
    }

    suspend fun createShop(
        name: String,
        businessType: BusinessType,
        address: String,
        phone: String,
        currency: String
    ): Result<String> {
        val shopId = newId("shop")
        return try {
            val uid = requireUid()
            val cleanName = name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Shop name is required" }
            val user = auth.currentUser
            val trialEnd = Timestamp(Date(System.currentTimeMillis() + 14L * 86_400_000L))
            val shopData = mapOf(
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "name" to cleanName,
                "businessType" to businessType.name,
                "address" to address.trim().take(300),
                "phone" to phone.trim().take(40),
                "brn" to "",
                "tin" to "",
                "currency" to currency.trim().ifBlank { "LKR" }.take(12),
                "taxEnabled" to false,
                "taxRate" to 0.0,
                "timeZone" to com.example.util.MoneyUtils.DEFAULT_TIMEZONE,
                "dateFormat" to com.example.util.MoneyUtils.DEFAULT_DATE_FORMAT,
                "invoicePrefix" to "INV",
                "defaultPaymentMethod" to PaymentMethod.CASH.name,
                "activeBranchName" to "Main Branch",
                "receiptHeader" to cleanName,
                "receiptFooter" to "Thank you! Come again.\nස්තූතියි! නැවත එන්න!",
                "paperWidthMm" to 58L,
                "autoPrint" to false,
                "printerType" to PrinterType.NONE.name,
                "printerName" to "",
                "printerAddress" to "",
                "printerPort" to 9100L,
                "subscriptionStatus" to SubscriptionStatus.TRIAL.name,
                "subscriptionPlan" to SubscriptionPlan.PRO.name,
                "trialEndsAt" to trialEnd,
                "staffCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ownerStaffData = mapOf(
                "shopId" to shopId,
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "userUid" to uid,
                "name" to (user?.displayName ?: "Owner").take(120),
                "email" to (user?.email ?: "").take(200),
                "role" to StaffRole.OWNER.name,
                "canOverridePrice" to true,
                "canApplyDiscount" to true,
                "maxDiscountPercent" to 100.0,
                "canCancelBills" to true,
                "canDeleteProducts" to true,
                "canManageStock" to true,
                "canViewReports" to true,
                "canManageExpenses" to true,
                "canManageSettings" to true,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Create shop first so parent-gate exists() check passes for staff record
            db.collection("shops").document(shopId).set(shopData).await()
            db.collection("shops").document(shopId).collection("staff").document(uid).set(ownerStaffData).await()
            db.collection("users").document(uid).set(
                mapOf("activeShopId" to shopId, "updatedAt" to FieldValue.serverTimestamp()),
                SetOptions.merge()
            ).await()
            Result.success(shopId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "shops/$shopId")
            Result.failure(e)
        }
    }

    suspend fun updateShopSettings(shopId: String, updates: Map<String, Any>): Result<Unit> =
        runSafeWrite("shops/$shopId") {
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("shops").document(shopId).update(payload).await()
        }

    suspend fun adminUpdateShopSubscription(
        shopId: String,
        status: SubscriptionStatus,
        plan: SubscriptionPlan,
        trialEndsAt: Timestamp?
    ): Result<Unit> = runSafeWrite("shops/$shopId") {
        val payload = mutableMapOf<String, Any>(
            "subscriptionStatus" to status.name,
            "subscriptionPlan" to plan.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (trialEndsAt != null) payload["trialEndsAt"] = trialEndsAt
        db.collection("shops").document(shopId).update(payload).await()
    }

    // ---------- App Release Update Config ----------
    fun observeAppReleaseConfig(): Flow<com.example.update.AppReleaseConfig?> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("appConfig").document("latest")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(com.example.update.AppReleaseConfig::class.java)
                }
                .logFirestoreErrors(uid, "appConfig/latest", OperationType.GET)
        )
    }

    suspend fun adminPublishAppRelease(
        latestVersionCode: Long,
        latestVersionName: String,
        downloadUrl: String,
        githubRepo: String,
        releaseNotes: String
    ): Result<Unit> = runSafeWrite("appConfig/latest") {
        val cleanUrl = downloadUrl.trim()
        require(cleanUrl.isEmpty() || cleanUrl.startsWith("https://")) {
            "Download URL must start with https://"
        }
        val payload = mapOf(
            "latestVersionCode" to latestVersionCode.coerceAtLeast(1L),
            "latestVersionName" to latestVersionName.trim().ifBlank { "1.0" }.take(40),
            "downloadUrl" to cleanUrl.take(500),
            "githubRepo" to githubRepo.trim().removePrefix("https://github.com/").trim('/').take(120),
            "releaseNotes" to releaseNotes.trim().take(600),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("appConfig").document("latest").set(payload).await()
    }

    // ---------- Products ----------
    fun observeProducts(shopId: String): Flow<List<Product>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("shops").document(shopId).collection("products")
                .whereEqualTo("shopId", shopId)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase(Locale.getDefault()) }
                }
                .flowOn(Dispatchers.Default)
                .logFirestoreErrors(uid, "shops/$shopId/products")
        )
    }

    suspend fun upsertProduct(
        shop: Shop,
        existingId: String?,
        name: String,
        barcode: String,
        sku: String,
        category: String,
        brand: String,
        purchasePrice: Double,
        sellingPrice: Double,
        wholesalePrice: Double,
        stockQty: Double,
        minStock: Double,
        maxStock: Double,
        unit: String,
        variant: String,
        batchNumber: String,
        expiryDateMillis: Long?,
        supplierName: String,
        imageUri: String,
        description: String = "",
        specialPrice: Double = 0.0,
        wholesaleMinQty: Double = 0.0,
        manufacturingDateMillis: Long? = null,
        conversionUnit: String = "",
        conversionFactor: Double = 0.0,
        branchId: String = ""
    ): Result<String> {
        val productId = existingId?.takeIf { it.isNotBlank() } ?: newId("prod")
        val path = "shops/${shop.id}/products/$productId"
        return try {
            val uid = requireUid()
            val cleanName = name.trim().take(160)
            require(cleanName.isNotEmpty()) { "Product name is required" }
            val ref = db.collection("shops").document(shop.id).collection("products").document(productId)
            val base = mutableMapOf<String, Any?>(
                "name" to cleanName,
                "barcode" to barcode.trim().take(80),
                "sku" to sku.trim().take(80),
                "category" to category.trim().ifBlank { "General" }.take(80),
                "brand" to brand.trim().take(80),
                "description" to description.trim().take(500),
                "purchasePrice" to com.example.util.MoneyUtils.roundMoney(purchasePrice.coerceAtLeast(0.0)),
                "sellingPrice" to com.example.util.MoneyUtils.roundMoney(sellingPrice.coerceAtLeast(0.0)),
                "wholesalePrice" to com.example.util.MoneyUtils.roundMoney(wholesalePrice.coerceAtLeast(0.0)),
                "specialPrice" to com.example.util.MoneyUtils.roundMoney(specialPrice.coerceAtLeast(0.0)),
                "wholesaleMinQty" to wholesaleMinQty.coerceAtLeast(0.0),
                "stockQty" to stockQty,
                "minStock" to minStock.coerceAtLeast(0.0),
                "maxStock" to maxStock.coerceAtLeast(0.0),
                "unit" to unit.trim().ifBlank { "pcs" }.take(30),
                "conversionUnit" to conversionUnit.trim().take(30),
                "conversionFactor" to conversionFactor.coerceAtLeast(0.0),
                "variant" to variant.trim().take(80),
                "batchNumber" to batchNumber.trim().take(80),
                "manufacturingDateMillis" to manufacturingDateMillis,
                "expiryDateMillis" to expiryDateMillis,
                "supplierName" to supplierName.trim().take(120),
                "branchId" to branchId.trim().take(128),
                "imageUri" to imageUri.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingId.isNullOrBlank()) {
                base["shopId"] = shop.id
                base["ownerId"] = shop.ownerId
                base["memberUids"] = shop.memberUids
                base["soldCount"] = 0.0
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base.filterValues { it != null }).await()
                appendAuditLog(shop, uid, "PRODUCT_CREATED", "Added $cleanName")
            } else {
                val filtered = base.filterValues { it != null }
                ref.update(filtered).await()
                appendAuditLog(shop, uid, "PRODUCT_UPDATED", "Updated $cleanName")
            }
            Result.success(productId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(shop: Shop, product: Product): Result<Unit> =
        runSafeWrite("shops/${shop.id}/products/${product.id}") { uid ->
            db.collection("shops").document(shop.id).collection("products").document(product.id).delete().await()
            appendAuditLog(shop, uid, "PRODUCT_DELETED", "Deleted ${product.name}")
        }

    suspend fun adjustStock(
        shop: Shop,
        product: Product,
        qtyDelta: Double,
        reason: String,
        actorName: String
    ): Result<Unit> = runSafeWrite("shops/${shop.id}/products/${product.id}") {
        val batch = db.batch()
        val prodRef = db.collection("shops").document(shop.id).collection("products").document(product.id)
        batch.update(
            prodRef,
            mapOf(
                "stockQty" to FieldValue.increment(qtyDelta),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val movRef = db.collection("shops").document(shop.id).collection("stockMovements").document(newId("mov"))
        batch.set(
            movRef,
            mapOf(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "productId" to product.id,
                "productName" to product.name.take(160),
                "type" to MovementType.ADJUSTMENT.name,
                "qtyDelta" to qtyDelta,
                "reason" to reason.trim().ifBlank { "Manual adjustment" }.take(240),
                "actorName" to actorName.take(120),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    fun observeStockMovements(shopId: String): Flow<List<StockMovement>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("shops").document(shopId).collection("stockMovements")
                .whereEqualTo("shopId", shopId)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StockMovement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(150)
                }
                .flowOn(Dispatchers.Default)
                .logFirestoreErrors(uid, "shops/$shopId/stockMovements")
        )
    }

    // ---------- POS Atomic Checkout & Bills ----------
    fun observeInvoices(shopId: String): Flow<List<Invoice>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("shops").document(shopId).collection("invoices")
                .whereEqualTo("shopId", shopId)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Invoice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(400)
                }
                .flowOn(Dispatchers.Default)
                .logFirestoreErrors(uid, "shops/$shopId/invoices")
        )
    }

    fun observeHeldBills(shopId: String): Flow<List<HeldBill>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("shops").document(shopId).collection("heldBills")
                .whereEqualTo("shopId", shopId)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(HeldBill::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .flowOn(Dispatchers.Default)
                .logFirestoreErrors(uid, "shops/$shopId/heldBills")
        )
    }

    suspend fun holdBill(
        shop: Shop,
        label: String,
        customer: Customer?,
        items: List<BillLineItem>,
        billDiscount: Double,
        estimatedTotal: Double
    ): Result<String> {
        val billId = newId("hold")
        return try {
            requireUid()
            require(items.isNotEmpty()) { "Cart is empty" }
            val payload = mutableMapOf<String, Any?>(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "label" to label.trim().ifBlank { "Held Bill" }.take(100),
                "customerId" to customer?.id,
                "customerName" to customer?.name,
                "items" to items.map { it.toFirestoreMap() },
                "billDiscount" to billDiscount.coerceAtLeast(0.0),
                "estimatedTotal" to estimatedTotal.coerceAtLeast(0.0),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("shops").document(shop.id).collection("heldBills").document(billId).set(payload).await()
            Result.success(billId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "shops/${shop.id}/heldBills/$billId")
            Result.failure(e)
        }
    }

    suspend fun deleteHeldBill(shopId: String, billId: String): Result<Unit> =
        runSafeWrite("shops/$shopId/heldBills/$billId") {
            db.collection("shops").document(shopId).collection("heldBills").document(billId).delete().await()
        }

    suspend fun completeSaleAtomic(
        shop: Shop,
        cashierName: String,
        customer: Customer?,
        items: List<BillLineItem>,
        subtotal: Double,
        itemDiscountTotal: Double,
        billDiscount: Double,
        taxAmount: Double,
        grandTotal: Double,
        totalCost: Double,
        profit: Double,
        paymentMethod: PaymentMethod,
        cashPaid: Double,
        cardPaid: Double,
        bankPaid: Double,
        paidAmount: Double,
        creditAmount: Double,
        changeAmount: Double,
        notes: String,
        openShiftId: String?,
        heldBillIdToDelete: String?,
        branchId: String = "",
        branchName: String = shop.activeBranchName,
        cashierUid: String = "",
        billDiscountPercent: Double = 0.0,
        exchangeRefInvoiceId: String = ""
    ): Result<Invoice> {
        val invoiceId = newId("inv")
        val nextBillSeq = (shop.lastBillNumber + 1L).coerceAtLeast(1L)
        val invNum = com.example.util.MoneyUtils.generateInvoiceNumber(
            prefix = shop.invoicePrefix.ifBlank { "INV" },
            sequenceNumber = nextBillSeq,
            timeZoneId = shop.timeZone.ifBlank { com.example.util.MoneyUtils.DEFAULT_TIMEZONE }
        )
        val safeSubtotal = com.example.util.MoneyUtils.roundMoney(subtotal.coerceAtLeast(0.0))
        val safeItemDisc = com.example.util.MoneyUtils.roundMoney(itemDiscountTotal.coerceAtLeast(0.0))
        val safeBillDisc = com.example.util.MoneyUtils.roundMoney(billDiscount.coerceAtLeast(0.0))
        val safeTax = com.example.util.MoneyUtils.roundMoney(taxAmount.coerceAtLeast(0.0))
        val safeTotal = com.example.util.MoneyUtils.roundMoney(grandTotal.coerceAtLeast(0.0))
        val safeCost = com.example.util.MoneyUtils.roundMoney(totalCost.coerceAtLeast(0.0))
        val safeProfit = com.example.util.MoneyUtils.roundMoney(profit)
        val safeCash = com.example.util.MoneyUtils.roundMoney(cashPaid.coerceAtLeast(0.0))
        val safeCard = com.example.util.MoneyUtils.roundMoney(cardPaid.coerceAtLeast(0.0))
        val safeBank = com.example.util.MoneyUtils.roundMoney(bankPaid.coerceAtLeast(0.0))
        val safePaid = com.example.util.MoneyUtils.roundMoney(paidAmount.coerceAtLeast(0.0))
        val safeCredit = com.example.util.MoneyUtils.roundMoney(creditAmount.coerceAtLeast(0.0))
        val safeChange = com.example.util.MoneyUtils.roundMoney(changeAmount.coerceAtLeast(0.0))
        return try {
            val uid = requireUid()
            require(items.isNotEmpty()) { "Cart cannot be empty" }
            val status = when {
                safeCredit >= safeTotal && safeTotal > 0 -> InvoiceStatus.CREDIT
                safeCredit > 0.01 -> InvoiceStatus.PARTIAL
                else -> InvoiceStatus.COMPLETED
            }
            val batch = db.batch()
            val shopRef = db.collection("shops").document(shop.id)
            val invRef = shopRef.collection("invoices").document(invoiceId)
            // Atomically increment sequential bill counter (works offline too)
            batch.update(
                shopRef,
                mapOf(
                    "lastBillNumber" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val invPayload = mutableMapOf<String, Any?>(
                "shopId" to shop.id,
                "ownerId" to shop.ownerId,
                "memberUids" to shop.memberUids,
                "invoiceNumber" to invNum,
                "status" to status.name,
                "customerId" to customer?.id,
                "customerName" to customer?.name,
                "cashierUid" to cashierUid.ifBlank { uid }.take(128),
                "cashierName" to cashierName.take(120),
                "branchId" to branchId.take(128),
                "branchName" to branchName.take(120),
                "items" to items.map { it.toFirestoreMap() },
                "subtotal" to safeSubtotal,
                "itemDiscountTotal" to safeItemDisc,
                "billDiscount" to safeBillDisc,
                "billDiscountPercent" to billDiscountPercent.coerceIn(0.0, 100.0),
                "taxAmount" to safeTax,
                "grandTotal" to safeTotal,
                "totalCost" to safeCost,
                "profit" to safeProfit,
                "returnedTotal" to 0.0,
                "paymentMethod" to paymentMethod.name,
                "cashPaid" to safeCash,
                "cardPaid" to safeCard,
                "bankPaid" to safeBank,
                "paidAmount" to safePaid,
                "creditAmount" to safeCredit,
                "changeAmount" to safeChange,
                "exchangeRefInvoiceId" to exchangeRefInvoiceId.take(128),
                "notes" to notes.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(invRef, invPayload)

            // Decrement stock and log movement for each catalog item
            items.filter { it.productId.isNotBlank() }.forEach { line ->
                val prodRef = shopRef.collection("products").document(line.productId)
                batch.update(
                    prodRef,
                    mapOf(
                        "stockQty" to FieldValue.increment(-line.qty),
                        "soldCount" to FieldValue.increment(line.qty),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val movRef = shopRef.collection("stockMovements").document(newId("mov"))
                batch.set(
                    movRef,
                    mapOf(
                        "shopId" to shop.id,
                        "ownerId" to shop.ownerId,
                        "memberUids" to shop.memberUids,
                        "productId" to line.productId,
                        "productName" to line.name.take(160),
                        "type" to MovementType.SALE.name,
                        "qtyDelta" to -line.qty,
                        "reason" to "POS Sale $invNum",
                        "referenceId" to invoiceId,
                        "actorName" to cashierName.take(120),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Update customer credit balance and ledger if customer attached
            if (customer != null) {
                val custRef = shopRef.collection("customers").document(customer.id)
                batch.update(
                    custRef,
                    mapOf(
                        "totalPurchases" to FieldValue.increment(grandTotal),
                        "totalPaid" to FieldValue.increment(paidAmount),
                        "outstandingBalance" to FieldValue.increment(creditAmount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (creditAmount > 0.0) {
                    val ledgerRef = shopRef.collection("ledgerEntries").document(newId("led"))
                    batch.set(
                        ledgerRef,
                        mapOf(
                            "shopId" to shop.id,
                            "ownerId" to shop.ownerId,
                            "memberUids" to shop.memberUids,
                            "partyType" to "CUSTOMER",
                            "partyId" to customer.id,
                            "partyName" to customer.name.take(140),
                            "entryType" to "SALE_CREDIT",
                            "amount" to creditAmount,
                            "balanceAfter" to (customer.outstandingBalance + creditAmount),
                            "reference" to invNum,
                            "notes" to "POS credit sale",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            // Update active cash drawer shift cash sales
            val netCashIn = (cashPaid - changeAmount).coerceAtLeast(0.0)
            if (!openShiftId.isNullOrBlank() && netCashIn > 0.0) {
                val shiftRef = shopRef.collection("shifts").document(openShiftId)
                batch.update(
                    shiftRef,
                    mapOf(
                        "cashSales" to FieldValue.increment(netCashIn),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Delete resumed held bill atomically
            if (!heldBillIdToDelete.isNullOrBlank()) {
                batch.delete(shopRef.collection("heldBills").document(heldBillIdToDelete))
            }

            // Audit log
            batch.set(
                shopRef.collection("auditLogs").document(newId("log")),
                mapOf(
                    "shopId" to shop.id,
                    "ownerId" to shop.ownerId,
                    "memberUids" to shop.memberUids,
                    "actorUid" to uid,
                    "actorName" to cashierName.take(120),
                    "action" to "SALE_COMPLETED",
                    "details" to "$invNum • ${shop.currency} ${"%.2f".format(grandTotal)} (${paymentMethod.name})",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()

            Result.success(
                Invoice(
                    id = invoiceId,
                    shopId = shop.id,
                    ownerId = shop.ownerId,
                    memberUids = shop.memberUids,
                    invoiceNumber = invNum,
                    status = status.name,
                    customerId = customer?.id ?: "",
                    customerName = customer?.name ?: "",
                    cashierUid = cashierUid.ifBlank { uid },
                    cashierName = cashierName,
                    branchId = branchId,
                    branchName = branchName,
                    items = items.map { it.toFirestoreMap() },
                    subtotal = safeSubtotal,
                    itemDiscountTotal = safeItemDisc,
                    billDiscount = safeBillDisc,
                    billDiscountPercent = billDiscountPercent.coerceIn(0.0, 100.0),
                    taxAmount = safeTax,
                    grandTotal = safeTotal,
                    totalCost = safeCost,
                    profit = safeProfit,
                    paymentMethod = paymentMethod.name,
                    cashPaid = safeCash,
                    cardPaid = safeCard,
                    bankPaid = safeBank,
                    paidAmount = safePaid,
                    creditAmount = safeCredit,
                    changeAmount = safeChange,
                    exchangeRefInvoiceId = exchangeRefInvoiceId,
                    notes = notes,
                    createdAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "shops/${shop.id}/invoices/$invoiceId")
            Result.failure(e)
        }
    }

    suspend fun returnOrCancelInvoice(
        shop: Shop,
        invoice: Invoice,
        asReturn: Boolean,
        reason: String,
        actorName: String,
        customer: Customer?
    ): Result<Unit> = runSafeWrite("shops/${shop.id}/invoices/${invoice.id}") { uid ->
        val newStatus = if (asReturn) InvoiceStatus.RETURNED else InvoiceStatus.CANCELLED
        val movType = if (asReturn) MovementType.RETURN else MovementType.CANCEL_RESTORE
        val batch = db.batch()
        val shopRef = db.collection("shops").document(shop.id)
        batch.update(
            shopRef.collection("invoices").document(invoice.id),
            mapOf(
                "status" to newStatus.name,
                "notes" to reason.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        invoice.parsedItems().filter { it.productId.isNotBlank() }.forEach { line ->
            batch.update(
                shopRef.collection("products").document(line.productId),
                mapOf(
                    "stockQty" to FieldValue.increment(line.qty),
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
                    "type" to movType.name,
                    "qtyDelta" to line.qty,
                    "reason" to "${newStatus.name} ${invoice.invoiceNumber}: $reason".take(240),
                    "referenceId" to invoice.id,
                    "actorName" to actorName.take(120),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        if (customer != null && invoice.creditAmount > 0.0) {
            batch.update(
                shopRef.collection("customers").document(customer.id),
                mapOf(
                    "outstandingBalance" to FieldValue.increment(-invoice.creditAmount),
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
                    "entryType" to "RETURN_CREDIT",
                    "amount" to invoice.creditAmount,
                    "balanceAfter" to (customer.outstandingBalance - invoice.creditAmount),
                    "reference" to invoice.invoiceNumber,
                    "notes" to reason.take(300),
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
                "action" to "INVOICE_${newStatus.name}",
                "details" to "${invoice.invoiceNumber}: $reason".take(400),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun returnInvoiceItems(
        shop: Shop,
        invoice: Invoice,
        returnQtysByIndex: Map<Int, Double>,
        reason: String,
        actorName: String,
        customer: Customer?,
        openShiftId: String? = null
    ): Result<Unit> = runSafeWrite("shops/${shop.id}/invoices/${invoice.id}") { uid ->
        val originalItems = invoice.parsedItems()
        val updatedReturnedMap = invoice.returnedItemQtys.toMutableMap()
        val selected = originalItems.mapIndexedNotNull { idx, item ->
            val alreadyReturned = invoice.alreadyReturnedQty(idx)
            val remainingQty = (item.qty - alreadyReturned).coerceAtLeast(0.0)
            val rQty = com.example.ui.components.UnitUtils.roundQty(
                (returnQtysByIndex[idx] ?: 0.0).coerceIn(0.0, remainingQty)
            )
            if (rQty > 0.0001) {
                updatedReturnedMap[idx.toString()] = com.example.ui.components.UnitUtils.roundQty(alreadyReturned + rQty)
                item to rQty
            } else null
        }
        require(selected.isNotEmpty()) { "Select at least one remaining item quantity to return." }

        val returnedTotal = com.example.util.MoneyUtils.sumCents(
            selected.map { (item, rQty) ->
                val ratio = if (item.qty > 0.0) rQty / item.qty else 0.0
                com.example.util.MoneyUtils.roundMoney((item.total * ratio).coerceAtLeast(0.0))
            }
        )
        val cumulativeReturnedTotal = com.example.util.MoneyUtils.add(invoice.returnedTotal, returnedTotal)
            .coerceAtMost(invoice.grandTotal.coerceAtLeast(returnedTotal))
        val allReturned = originalItems.indices.all { idx ->
            val item = originalItems[idx]
            val totalReturned = updatedReturnedMap[idx.toString()] ?: 0.0
            totalReturned >= item.qty - 0.0005
        }
        val newStatus = if (allReturned) InvoiceStatus.RETURNED else InvoiceStatus.PARTIAL_RETURN
        val summaryNote = buildString {
            if (invoice.notes.isNotBlank()) append("${invoice.notes} | ")
            append(if (allReturned) "Full return: " else "Partial return: ")
            append(selected.joinToString(", ") { "${it.first.name} ×${com.example.ui.components.UnitUtils.formatQtyClean(it.second)}" })
            if (reason.isNotBlank()) append(" (${reason.trim()})")
        }.take(300)

        val batch = db.batch()
        val shopRef = db.collection("shops").document(shop.id)
        batch.update(
            shopRef.collection("invoices").document(invoice.id),
            mapOf(
                "status" to newStatus.name,
                "returnedTotal" to cumulativeReturnedTotal,
                "returnedItemQtys" to updatedReturnedMap,
                "notes" to summaryNote,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        selected.filter { it.first.productId.isNotBlank() }.forEach { (line, rQty) ->
            batch.update(
                shopRef.collection("products").document(line.productId),
                mapOf(
                    "stockQty" to FieldValue.increment(rQty),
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
                    "type" to MovementType.RETURN.name,
                    "qtyDelta" to rQty,
                    "reason" to "${newStatus.name} ${invoice.invoiceNumber}: $reason".take(240),
                    "referenceId" to invoice.id,
                    "actorName" to actorName.take(120),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }

        val creditReduction = minOf(invoice.creditAmount, returnedTotal)
        val cashRefund = com.example.util.MoneyUtils.subtract(returnedTotal, creditReduction).coerceAtLeast(0.0)
        if (customer != null && creditReduction > 0.01) {
            batch.update(
                shopRef.collection("customers").document(customer.id),
                mapOf(
                    "outstandingBalance" to FieldValue.increment(-creditReduction),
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
                    "entryType" to "RETURN_CREDIT",
                    "amount" to creditReduction,
                    "balanceAfter" to (customer.outstandingBalance - creditReduction),
                    "reference" to invoice.invoiceNumber,
                    "notes" to summaryNote,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }

        if (!openShiftId.isNullOrBlank() && cashRefund > 0.01 && invoice.paymentMethod == PaymentMethod.CASH.name) {
            batch.update(
                shopRef.collection("shifts").document(openShiftId),
                mapOf(
                    "refundTotal" to FieldValue.increment(cashRefund),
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
                "action" to "INVOICE_${newStatus.name}",
                "details" to "${invoice.invoiceNumber}: $summaryNote".take(400),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    internal suspend fun appendAuditLog(shop: Shop, actorUid: String, action: String, details: String) {
        try {
            val actorName = auth.currentUser?.displayName ?: "User"
            db.collection("shops").document(shop.id).collection("auditLogs").document(newId("log"))
                .set(
                    mapOf(
                        "shopId" to shop.id,
                        "ownerId" to shop.ownerId,
                        "memberUids" to shop.memberUids,
                        "actorUid" to actorUid,
                        "actorName" to actorName.take(120),
                        "action" to action.take(80),
                        "details" to details.take(400),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (_: Exception) {
            // Non-fatal audit append failure
        }
    }

    internal suspend fun runSafeWrite(path: String, block: suspend (uid: String) -> Unit): Result<Unit> =
        try {
            val uid = requireUid()
            block(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
}
