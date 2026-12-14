package com.example.data

import android.content.Context
import com.example.R
import com.example.model.Expense
import com.example.model.Household
import com.example.model.LineItem
import com.example.model.Product
import com.example.model.ProductUnits
import com.example.model.Shop
import com.example.model.ShopSession
import com.example.model.ShopTransaction
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.util.BanglaUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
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

object FirestoreProvider {
    @Volatile
    private var configured = false

    fun getInstance(context: Context): FirebaseFirestore {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)
        if (!configured) {
            synchronized(this) {
                if (!configured) {
                    runCatching {
                        db.firestoreSettings = firestoreSettings {
                            setLocalCacheSettings(persistentCacheSettings {})
                        }
                    }
                    configured = true
                }
            }
        }
        return db
    }
}

class FirestoreKhataRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : KhataRepository {

    override val isCloudMode: Boolean = true

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("ক্লাউড ব্যবহারের জন্য Google দিয়ে সাইন ইন করুন।")
    }

    private fun mapStreamError(error: Throwable, operationType: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw (firestoreError ?: error)
    }

    override fun observeShops(): Flow<List<Shop>> = flow {
        val uid = requireUserId()
        val path = "shops"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Shop::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.shopCode }
                }
                .catch { error -> mapStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observeShop(shopCode: String): Flow<Shop?> = flow {
        val uid = requireUserId()
        val normalized = shopCode.trim().uppercase()
        val path = "shops/$normalized"
        emitAll(
            db.collection("shops").document(normalized)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(Shop::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> mapStreamError(error, OperationType.GET, path, uid) }
        )
    }

    override fun observeProducts(shopCode: String): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val path = "shops/$shopCode/products"
        emitAll(
            db.collection("shops").document(shopCode).collection("products")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name }
                }
                .catch { error -> mapStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observeHouseholds(shopCode: String): Flow<List<Household>> = flow {
        val uid = requireUserId()
        val path = "shops/$shopCode/households"
        emitAll(
            db.collection("shops").document(shopCode).collection("households")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.customerNumber }
                }
                .catch { error -> mapStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observeTransactions(shopCode: String): Flow<List<ShopTransaction>> = flow {
        val uid = requireUserId()
        val path = "shops/$shopCode/transactions"
        emitAll(
            db.collection("shops").document(shopCode).collection("transactions")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ShopTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> mapStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observeExpenses(shopCode: String): Flow<List<Expense>> = flow {
        val uid = requireUserId()
        val path = "shops/$shopCode/expenses"
        emitAll(
            db.collection("shops").document(shopCode).collection("expenses")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> mapStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    override suspend fun ensureDemoSeededIfEmpty(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val existing = db.collection("shops")
                .whereArrayContains("memberUids", uid)
                .limit(1)
                .get()
                .await()
            if (!existing.isEmpty) return Result.success(Unit)

            val batch = db.batch()
            val shops = DemoSeedData.createSampleShops(uid)
            for (shop in shops) {
                val shopRef = db.collection("shops").document(shop.shopCode)
                batch.set(shopRef, shop.toCreateMap())
            }
            val activeCode = DemoSeedData.ACTIVE_SHOP_CODE
            val activeShopRef = db.collection("shops").document(activeCode)
            for (product in DemoSeedData.createSampleProducts(uid, activeCode)) {
                batch.set(activeShopRef.collection("products").document(product.id), product.toCreateMap())
            }
            for (hh in DemoSeedData.createSampleHouseholds(uid, activeCode)) {
                batch.set(activeShopRef.collection("households").document(hh.id), hh.toCreateMap())
            }
            for (tx in DemoSeedData.createSampleTransactions(uid, activeCode)) {
                batch.set(activeShopRef.collection("transactions").document(tx.id), tx.toCreateMap())
            }
            for (exp in DemoSeedData.createSampleExpenses(uid, activeCode)) {
                batch.set(activeShopRef.collection("expenses").document(exp.id), exp.toCreateMap())
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "shops/seed")
            Result.failure(e)
        }
    }

    override suspend fun createShop(
        shopCode: String,
        shopName: String,
        ownerName: String,
        ownerPhone: String,
        adminPin: String,
        staffPin: String,
        monthlyFee: Long,
        expiryEpochMillis: Long,
        developerPhone: String,
        developerBkash: String,
        developerNagad: String
    ): Result<Unit> {
        val normalizedCode = shopCode.trim().uppercase().replace(" ", "-")
        val path = "shops/$normalizedCode"
        return try {
            val uid = requireUserId()
            require(normalizedCode.matches(Regex("^[a-zA-Z0-9_\\-]{3,32}$"))) {
                "দোকানের কোড ৩-৩২ অক্ষরের মধ্যে (ইংরেজি অক্ষর/সংখ্যা/-) হতে হবে"
            }
            require(shopName.isNotBlank()) { "দোকানের নাম লিখুন" }
            require(adminPin.length in 4..12 && staffPin.length in 4..12) {
                "পিন ৪ থেকে ১২ সংখ্যার মধ্যে হতে হবে"
            }

            val shop = Shop(
                shopCode = normalizedCode,
                shopName = shopName.trim(),
                ownerName = ownerName.trim().ifBlank { "দোকান মালিক" },
                ownerPhone = BanglaUtils.toAsciiDigits(ownerPhone).trim(),
                shopAdminPin = BanglaUtils.toAsciiDigits(adminPin).trim(),
                staffJointPin = BanglaUtils.toAsciiDigits(staffPin).trim(),
                monthlyFee = monthlyFee.coerceAtLeast(0L),
                expiryEpochMillis = expiryEpochMillis,
                suspended = false,
                developerPhone = BanglaUtils.toAsciiDigits(developerPhone).trim(),
                developerBkash = developerBkash.trim(),
                developerNagad = developerNagad.trim(),
                ownerUid = uid,
                memberUids = listOf(uid)
            )
            db.collection("shops").document(normalizedCode).set(shop.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun extendShopOneMonth(shop: Shop): Result<Unit> {
        val path = "shops/${shop.shopCode}"
        return try {
            requireUserId()
            val baseMillis = maxOf(shop.expiryEpochMillis, System.currentTimeMillis())
            val newExpiry = baseMillis + 30L * 86_400_000L
            db.collection("shops").document(shop.shopCode).update(
                mapOf(
                    "expiryEpochMillis" to newExpiry,
                    "suspended" to false,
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

    override suspend fun toggleShopSuspended(shop: Shop, suspend: Boolean): Result<Unit> {
        val path = "shops/${shop.shopCode}"
        return try {
            requireUserId()
            db.collection("shops").document(shop.shopCode).update(
                mapOf(
                    "suspended" to suspend,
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

    override suspend fun updateDeveloperPaymentInfo(
        shops: List<Shop>,
        developerPhone: String,
        developerBkash: String,
        developerNagad: String
    ): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            for (shop in shops) {
                val ref = db.collection("shops").document(shop.shopCode)
                batch.update(
                    ref,
                    mapOf(
                        "developerPhone" to BanglaUtils.toAsciiDigits(developerPhone).trim(),
                        "developerBkash" to developerBkash.trim(),
                        "developerNagad" to developerNagad.trim(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "shops/developerInfo")
            Result.failure(e)
        }
    }

    override suspend fun authenticateShop(
        shopCode: String,
        pin: String,
        deviceName: String
    ): Result<ShopSession> {
        val normalizedCode = shopCode.trim().uppercase()
        val normalizedPin = BanglaUtils.toAsciiDigits(pin).trim()
        val path = "shops/$normalizedCode"
        return try {
            val uid = requireUserId()
            require(normalizedCode.matches(Regex("^[a-zA-Z0-9_\\-]{3,32}$"))) {
                "সঠিক শপ কোড লিখুন (যেমন: SHOP-1024)"
            }
            require(normalizedPin.length in 4..12) { "সঠিক পিন নম্বর দিন" }

            val shopRef = db.collection("shops").document(normalizedCode)
            // First try direct read (works if already a member or owner)
            val snap = try {
                shopRef.get().await()
            } catch (readEx: Exception) {
                if (readEx is CancellationException) throw readEx
                // Not yet in memberUids -> attempt rule-validated join by PIN
                shopRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "lastJoinPinAttempt" to normalizedPin,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                shopRef.get().await()
            }

            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("এই শপ কোডটি পাওয়া যায়নি"))
            }
            val shop = snap.toObject(Shop::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("দোকানের তথ্য পড়া যায়নি"))

            val role = when (normalizedPin) {
                shop.shopAdminPin -> UserRole.SHOP_ADMIN
                shop.staffJointPin -> UserRole.STAFF
                else -> return Result.failure(IllegalArgumentException("ভুল পিন! দয়া করে সঠিক পিন দিন।"))
            }

            val cleanDevice = if (role == UserRole.SHOP_ADMIN) {
                deviceName.trim().ifBlank { "দোকান মালিক" }
            } else {
                deviceName.trim().ifBlank { "স্টাফ ফোন" }
            }
            Result.success(ShopSession(shopCode = normalizedCode, role = role, deviceName = cleanDevice))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(IllegalArgumentException("ভুল শপ কোড বা পিন, অথবা ইন্টারনেট সংযোগ নেই।"))
        }
    }

    override suspend fun updateStaffJointPin(shop: Shop, newStaffPin: String): Result<Unit> {
        val path = "shops/${shop.shopCode}"
        return try {
            requireUserId()
            val clean = BanglaUtils.toAsciiDigits(newStaffPin).trim()
            require(clean.length in 4..12) { "স্টাফ পিন ৪ থেকে ১২ সংখ্যার মধ্যে হতে হবে" }
            db.collection("shops").document(shop.shopCode).update(
                mapOf(
                    "staffJointPin" to clean,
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

    override suspend fun syncMembersToSubcollections(shop: Shop): Result<Unit> {
        return try {
            val uid = requireUserId()
            val shopRef = db.collection("shops").document(shop.shopCode)
            val members = shop.memberUids
            val subcollections = listOf("products", "households", "transactions", "expenses")
            val batch = db.batch()
            var ops = 0
            for (sub in subcollections) {
                val docs = shopRef.collection(sub).whereArrayContains("memberUids", uid).get().await()
                for (doc in docs.documents) {
                    val docMembers = (doc.get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    if (!docMembers.containsAll(members) && ops < 450) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "memberUids" to members,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        ops++
                    }
                }
            }
            if (ops > 0) batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "shops/${shop.shopCode}/sync")
            Result.failure(e)
        }
    }

    override suspend fun saveProduct(shop: Shop, product: Product): Result<Unit> {
        val path = "shops/${shop.shopCode}/products/${product.id}"
        return try {
            val uid = requireUserId()
            require(product.name.isNotBlank()) { "পণ্যের নাম লিখুন" }
            require(product.sellingPrice >= 0.0) { "বিক্রয় মূল্য সঠিক নয়" }
            val colRef = db.collection("shops").document(shop.shopCode).collection("products")
            if (product.id.isBlank()) {
                val docRef = colRef.document()
                val toSave = product.copy(
                    shopCode = shop.shopCode,
                    ownerUid = uid,
                    memberUids = (shop.memberUids + uid).distinct()
                )
                docRef.set(toSave.toCreateMap()).await()
            } else {
                colRef.document(product.id).update(
                    mapOf(
                        "name" to product.name.trim(),
                        "unit" to product.unit,
                        "sellingPrice" to product.sellingPrice,
                        "purchasePrice" to product.purchasePrice,
                        "category" to product.category,
                        "memberUids" to (shop.memberUids + uid).distinct(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteProduct(shopCode: String, productId: String): Result<Unit> {
        val path = "shops/$shopCode/products/$productId"
        return try {
            requireUserId()
            db.collection("shops").document(shopCode).collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun importProductsCsv(shop: Shop, csvText: String): Result<Int> {
        return try {
            val uid = requireUserId()
            val members = (shop.memberUids + uid).distinct()
            val lines = csvText.lines().map { it.trim() }.filter { it.isNotBlank() }
            val colRef = db.collection("shops").document(shop.shopCode).collection("products")
            val batch = db.batch()
            var count = 0
            for ((index, line) in lines.withIndex()) {
                val parts = line.split(",").map { it.trim() }
                if (parts.isEmpty()) continue
                val name = parts[0]
                if (index == 0 && (name.contains("নাম") || name.equals("name", ignoreCase = true))) continue
                if (name.isBlank()) continue
                val unit = parts.getOrNull(1)?.takeIf { it in ProductUnits.all } ?: "পিস"
                val selling = BanglaUtils.parseDoubleInput(parts.getOrNull(2) ?: "0")
                val purchase = BanglaUtils.parseDoubleInput(parts.getOrNull(3) ?: "0")
                val category = parts.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "মুদি"
                val product = Product(
                    shopCode = shop.shopCode,
                    name = name.take(120),
                    unit = unit,
                    sellingPrice = selling.coerceAtLeast(0.0),
                    purchasePrice = purchase.coerceAtLeast(0.0),
                    category = category.take(40),
                    ownerUid = uid,
                    memberUids = members
                )
                batch.set(colRef.document(), product.toCreateMap())
                count++
                if (count >= 400) break
            }
            if (count > 0) batch.commit().await()
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "shops/${shop.shopCode}/products/csv")
            Result.failure(e)
        }
    }

    override suspend fun saveHousehold(shop: Shop, household: Household): Result<Unit> {
        val path = "shops/${shop.shopCode}/households/${household.id}"
        return try {
            val uid = requireUserId()
            require(household.name.isNotBlank()) { "গ্রাহকের নাম লিখুন" }
            require(household.customerNumber in 0L..9999L) { "আইডি ০ থেকে ৯৯৯৯ এর মধ্যে হতে হবে" }
            val colRef = db.collection("shops").document(shop.shopCode).collection("households")
            if (household.id.isBlank()) {
                val docRef = colRef.document()
                val toSave = household.copy(
                    shopCode = shop.shopCode,
                    ownerUid = uid,
                    memberUids = (shop.memberUids + uid).distinct()
                )
                docRef.set(toSave.toCreateMap()).await()
            } else {
                colRef.document(household.id).update(
                    mapOf(
                        "customerNumber" to household.customerNumber,
                        "name" to household.name.trim(),
                        "phone" to BanglaUtils.toAsciiDigits(household.phone).trim(),
                        "address" to household.address.trim(),
                        "currentDue" to household.currentDue,
                        "promisedDateMillis" to household.promisedDateMillis,
                        "memberUids" to (shop.memberUids + uid).distinct(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteHousehold(shopCode: String, householdId: String): Result<Unit> {
        val path = "shops/$shopCode/households/$householdId"
        return try {
            requireUserId()
            db.collection("shops").document(shopCode).collection("households").document(householdId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun importHouseholdsCsv(shop: Shop, csvText: String): Result<Int> {
        return try {
            val uid = requireUserId()
            val members = (shop.memberUids + uid).distinct()
            val lines = csvText.lines().map { it.trim() }.filter { it.isNotBlank() }
            val colRef = db.collection("shops").document(shop.shopCode).collection("households")
            val batch = db.batch()
            var count = 0
            for ((index, line) in lines.withIndex()) {
                val parts = line.split(",").map { it.trim() }
                if (parts.size < 2) continue
                val idVal = BanglaUtils.parseIntInput(parts[0])
                if (index == 0 && idVal == null) continue
                val num = (idVal ?: (1000 + count)).coerceIn(0, 9999).toLong()
                val name = parts[1]
                if (name.isBlank()) continue
                val phone = BanglaUtils.toAsciiDigits(parts.getOrNull(2) ?: "").trim()
                val address = parts.getOrNull(3) ?: ""
                val hh = Household(
                    shopCode = shop.shopCode,
                    customerNumber = num,
                    name = name.take(120),
                    phone = phone.take(30),
                    address = address.take(200),
                    currentDue = 0.0,
                    promisedDateMillis = 0L,
                    ownerUid = uid,
                    memberUids = members
                )
                batch.set(colRef.document(), hh.toCreateMap())
                count++
                if (count >= 400) break
            }
            if (count > 0) batch.commit().await()
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "shops/${shop.shopCode}/households/csv")
            Result.failure(e)
        }
    }

    override suspend fun recordTransaction(shop: Shop, transaction: ShopTransaction): Result<ShopTransaction> {
        val shopRef = db.collection("shops").document(shop.shopCode)
        return try {
            val uid = requireUserId()
            val members = (shop.memberUids + uid).distinct()
            val txRef = shopRef.collection("transactions").document()
            val finalTx = transaction.copy(
                id = txRef.id,
                shopCode = shop.shopCode,
                ownerUid = uid,
                memberUids = members
            )

            val batch = db.batch()
            batch.set(txRef, finalTx.toCreateMap())

            if (finalTx.householdId.isNotBlank() && finalTx.transactionType() != TransactionType.CASH_SALE) {
                val hhRef = shopRef.collection("households").document(finalTx.householdId)
                val newDue = finalTx.grandTotal.coerceAtLeast(0.0)
                val hhUpdates = mutableMapOf<String, Any>(
                    "currentDue" to newDue,
                    "memberUids" to members,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (finalTx.promisedDateMillis > 0L) {
                    hhUpdates["promisedDateMillis"] = finalTx.promisedDateMillis
                } else if (newDue <= 0.0) {
                    hhUpdates["promisedDateMillis"] = 0L
                }
                batch.update(hhRef, hhUpdates)
            }
            batch.commit().await()
            Result.success(finalTx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "shops/${shop.shopCode}/transactions")
            Result.failure(e)
        }
    }

    override suspend fun deleteTransaction(shop: Shop, transaction: ShopTransaction): Result<Unit> {
        val path = "shops/${shop.shopCode}/transactions/${transaction.id}"
        return try {
            requireUserId()
            val shopRef = db.collection("shops").document(shop.shopCode)
            val batch = db.batch()
            batch.delete(shopRef.collection("transactions").document(transaction.id))
            if (transaction.householdId.isNotBlank() && transaction.transactionType() != TransactionType.CASH_SALE) {
                batch.update(
                    shopRef.collection("households").document(transaction.householdId),
                    mapOf(
                        "currentDue" to transaction.previousDue.coerceAtLeast(0.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addExpense(
        shop: Shop,
        title: String,
        amount: Double,
        staffName: String,
        note: String
    ): Result<Unit> {
        val path = "shops/${shop.shopCode}/expenses"
        return try {
            val uid = requireUserId()
            require(title.isNotBlank()) { "খরচের বিবরণ লিখুন" }
            require(amount > 0.0) { "খরচের পরিমাণ ০ এর বেশি হতে হবে" }
            val exp = Expense(
                shopCode = shop.shopCode,
                title = title.trim(),
                amount = amount,
                staffName = staffName.trim().ifBlank { "দোকান" },
                note = note.trim(),
                ownerUid = uid,
                memberUids = (shop.memberUids + uid).distinct()
            )
            db.collection("shops").document(shop.shopCode).collection("expenses").document()
                .set(exp.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteExpense(shopCode: String, expenseId: String): Result<Unit> {
        val path = "shops/$shopCode/expenses/$expenseId"
        return try {
            requireUserId()
            db.collection("shops").document(shopCode).collection("expenses").document(expenseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun exportShopJson(shopCode: String): Result<String> {
        return try {
            val uid = requireUserId()
            val shopRef = db.collection("shops").document(shopCode)
            val products = shopRef.collection("products").whereArrayContains("memberUids", uid).get().await()
                .toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val households = shopRef.collection("households").whereArrayContains("memberUids", uid).get().await()
                .toObjects(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val transactions = shopRef.collection("transactions").whereArrayContains("memberUids", uid).get().await()
                .toObjects(ShopTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val expenses = shopRef.collection("expenses").whereArrayContains("memberUids", uid).get().await()
                .toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            Result.success(JsonBackupHelper.encodeBackup(shopCode, products, households, transactions, expenses))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "shops/$shopCode/export")
            Result.failure(e)
        }
    }

    override suspend fun restoreShopJson(shop: Shop, jsonString: String): Result<Int> {
        return try {
            val uid = requireUserId()
            val members = (shop.memberUids + uid).distinct()
            val parsed = JsonBackupHelper.decodeBackup(shop.shopCode, uid, members, jsonString)
            val shopRef = db.collection("shops").document(shop.shopCode)
            val batch = db.batch()
            var count = 0
            for (p in parsed.products) {
                batch.set(shopRef.collection("products").document(), p.toCreateMap())
                count++
            }
            for (h in parsed.households) {
                batch.set(shopRef.collection("households").document(), h.toCreateMap())
                count++
            }
            for (e in parsed.expenses) {
                batch.set(shopRef.collection("expenses").document(), e.toCreateMap())
                count++
            }
            if (count > 0) batch.commit().await()
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "shops/${shop.shopCode}/restore")
            Result.failure(e)
        }
    }
}

object JsonBackupHelper {
    data class DecodedBackup(
        val products: List<Product>,
        val households: List<Household>,
        val expenses: List<Expense>
    )

    fun encodeBackup(
        shopCode: String,
        products: List<Product>,
        households: List<Household>,
        transactions: List<ShopTransaction>,
        expenses: List<Expense>
    ): String {
        val root = JSONObject()
        root.put("shopCode", shopCode)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val prodArr = JSONArray()
        for (p in products) {
            prodArr.put(JSONObject().apply {
                put("name", p.name)
                put("unit", p.unit)
                put("sellingPrice", p.sellingPrice)
                put("purchasePrice", p.purchasePrice)
                put("category", p.category)
            })
        }
        root.put("products", prodArr)

        val hhArr = JSONArray()
        for (h in households) {
            hhArr.put(JSONObject().apply {
                put("customerNumber", h.customerNumber)
                put("name", h.name)
                put("phone", h.phone)
                put("address", h.address)
                put("currentDue", h.currentDue)
                put("promisedDateMillis", h.promisedDateMillis)
            })
        }
        root.put("households", hhArr)

        val txArr = JSONArray()
        for (t in transactions) {
            txArr.put(JSONObject().apply {
                put("customerNumber", t.customerNumber)
                put("customerName", t.customerName)
                put("txType", t.txType)
                put("subtotal", t.subtotal)
                put("discount", t.discount)
                put("grandTotal", t.grandTotal)
                put("paidAmount", t.paidAmount)
                put("staffName", t.staffName)
            })
        }
        root.put("transactions", txArr)

        val expArr = JSONArray()
        for (e in expenses) {
            expArr.put(JSONObject().apply {
                put("title", e.title)
                put("amount", e.amount)
                put("staffName", e.staffName)
                put("note", e.note)
            })
        }
        root.put("expenses", expArr)
        return root.toString(2)
    }

    fun decodeBackup(
        shopCode: String,
        uid: String,
        memberUids: List<String>,
        jsonString: String
    ): DecodedBackup {
        val root = JSONObject(jsonString)
        val products = mutableListOf<Product>()
        val prodArr = root.optJSONArray("products") ?: JSONArray()
        for (i in 0 until prodArr.length()) {
            val obj = prodArr.getJSONObject(i)
            val name = obj.optString("name").trim()
            if (name.isBlank()) continue
            products += Product(
                shopCode = shopCode,
                name = name,
                unit = obj.optString("unit", "পিস"),
                sellingPrice = obj.optDouble("sellingPrice", 0.0),
                purchasePrice = obj.optDouble("purchasePrice", 0.0),
                category = obj.optString("category", "মুদি"),
                ownerUid = uid,
                memberUids = memberUids
            )
        }

        val households = mutableListOf<Household>()
        val hhArr = root.optJSONArray("households") ?: JSONArray()
        for (i in 0 until hhArr.length()) {
            val obj = hhArr.getJSONObject(i)
            val name = obj.optString("name").trim()
            if (name.isBlank()) continue
            households += Household(
                shopCode = shopCode,
                customerNumber = obj.optLong("customerNumber", 0L).coerceIn(0L, 9999L),
                name = name,
                phone = obj.optString("phone", ""),
                address = obj.optString("address", ""),
                currentDue = obj.optDouble("currentDue", 0.0),
                promisedDateMillis = obj.optLong("promisedDateMillis", 0L),
                ownerUid = uid,
                memberUids = memberUids
            )
        }

        val expenses = mutableListOf<Expense>()
        val expArr = root.optJSONArray("expenses") ?: JSONArray()
        for (i in 0 until expArr.length()) {
            val obj = expArr.getJSONObject(i)
            val title = obj.optString("title").trim()
            if (title.isBlank()) continue
            expenses += Expense(
                shopCode = shopCode,
                title = title,
                amount = obj.optDouble("amount", 0.0),
                staffName = obj.optString("staffName", "দোকান"),
                note = obj.optString("note", ""),
                ownerUid = uid,
                memberUids = memberUids
            )
        }

        return DecodedBackup(products, households, expenses)
    }
}
