package com.example.data

import com.example.model.Expense
import com.example.model.Household
import com.example.model.Product
import com.example.model.ProductUnits
import com.example.model.Shop
import com.example.model.ShopSession
import com.example.model.ShopTransaction
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.util.BanglaUtils
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

class DemoKhataRepository : KhataRepository {
    override val isCloudMode: Boolean = false

    private val demoUid = "demo_local_user"
    private val shopsFlow = MutableStateFlow(DemoSeedData.createSampleShops(demoUid))
    private val productsFlow = MutableStateFlow(
        mapOf(DemoSeedData.ACTIVE_SHOP_CODE to DemoSeedData.createSampleProducts(demoUid))
    )
    private val householdsFlow = MutableStateFlow(
        mapOf(DemoSeedData.ACTIVE_SHOP_CODE to DemoSeedData.createSampleHouseholds(demoUid))
    )
    private val transactionsFlow = MutableStateFlow(
        mapOf(DemoSeedData.ACTIVE_SHOP_CODE to DemoSeedData.createSampleTransactions(demoUid))
    )
    private val expensesFlow = MutableStateFlow(
        mapOf(DemoSeedData.ACTIVE_SHOP_CODE to DemoSeedData.createSampleExpenses(demoUid))
    )

    override fun observeShops(): Flow<List<Shop>> = shopsFlow

    override fun observeShop(shopCode: String): Flow<Shop?> =
        shopsFlow.map { list -> list.firstOrNull { it.shopCode == shopCode.trim().uppercase() } }

    override fun observeProducts(shopCode: String): Flow<List<Product>> =
        productsFlow.map { it[shopCode].orEmpty().sortedBy { p -> p.name } }

    override fun observeHouseholds(shopCode: String): Flow<List<Household>> =
        householdsFlow.map { it[shopCode].orEmpty().sortedBy { h -> h.customerNumber } }

    override fun observeTransactions(shopCode: String): Flow<List<ShopTransaction>> =
        transactionsFlow.map {
            it[shopCode].orEmpty().sortedByDescending { t -> t.createdAt?.toDate()?.time ?: 0L }
        }

    override fun observeExpenses(shopCode: String): Flow<List<Expense>> =
        expensesFlow.map {
            it[shopCode].orEmpty().sortedByDescending { e -> e.createdAt?.toDate()?.time ?: 0L }
        }

    override suspend fun ensureDemoSeededIfEmpty(): Result<Unit> = Result.success(Unit)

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
        val code = shopCode.trim().uppercase().replace(" ", "-")
        if (code.length < 3 || shopName.isBlank()) {
            return Result.failure(IllegalArgumentException("সঠিক শপ কোড ও দোকানের নাম দিন"))
        }
        val now = Timestamp.now()
        val shop = Shop(
            id = code,
            shopCode = code,
            shopName = shopName.trim(),
            ownerName = ownerName.trim().ifBlank { "দোকান মালিক" },
            ownerPhone = BanglaUtils.toAsciiDigits(ownerPhone).trim(),
            shopAdminPin = BanglaUtils.toAsciiDigits(adminPin).trim(),
            staffJointPin = BanglaUtils.toAsciiDigits(staffPin).trim(),
            monthlyFee = monthlyFee,
            expiryEpochMillis = expiryEpochMillis,
            suspended = false,
            developerPhone = developerPhone,
            developerBkash = developerBkash,
            developerNagad = developerNagad,
            ownerUid = demoUid,
            memberUids = listOf(demoUid),
            createdAt = now,
            updatedAt = now
        )
        shopsFlow.update { list -> list.filterNot { it.shopCode == code } + shop }
        return Result.success(Unit)
    }

    override suspend fun extendShopOneMonth(shop: Shop): Result<Unit> {
        val baseMillis = maxOf(shop.expiryEpochMillis, System.currentTimeMillis())
        val newExpiry = baseMillis + 30L * 86_400_000L
        shopsFlow.update { list ->
            list.map {
                if (it.shopCode == shop.shopCode) {
                    it.copy(expiryEpochMillis = newExpiry, suspended = false, updatedAt = Timestamp.now())
                } else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun toggleShopSuspended(shop: Shop, suspend: Boolean): Result<Unit> {
        shopsFlow.update { list ->
            list.map {
                if (it.shopCode == shop.shopCode) it.copy(suspended = suspend, updatedAt = Timestamp.now())
                else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun updateDeveloperPaymentInfo(
        shops: List<Shop>,
        developerPhone: String,
        developerBkash: String,
        developerNagad: String
    ): Result<Unit> {
        shopsFlow.update { list ->
            list.map {
                it.copy(
                    developerPhone = developerPhone,
                    developerBkash = developerBkash,
                    developerNagad = developerNagad,
                    updatedAt = Timestamp.now()
                )
            }
        }
        return Result.success(Unit)
    }

    override suspend fun authenticateShop(
        shopCode: String,
        pin: String,
        deviceName: String
    ): Result<ShopSession> {
        val code = shopCode.trim().uppercase()
        val cleanPin = BanglaUtils.toAsciiDigits(pin).trim()
        val shop = shopsFlow.value.firstOrNull { it.shopCode == code }
            ?: return Result.failure(IllegalArgumentException("এই শপ কোডটি পাওয়া যায়নি"))
        val role = when (cleanPin) {
            shop.shopAdminPin -> UserRole.SHOP_ADMIN
            shop.staffJointPin -> UserRole.STAFF
            else -> return Result.failure(IllegalArgumentException("ভুল পিন! সঠিক পিন দিন।"))
        }
        val device = if (role == UserRole.SHOP_ADMIN) {
            deviceName.trim().ifBlank { "দোকান মালিক" }
        } else {
            deviceName.trim().ifBlank { "কাউন্টার-১" }
        }
        return Result.success(ShopSession(shopCode = code, role = role, deviceName = device))
    }

    override suspend fun updateStaffJointPin(shop: Shop, newStaffPin: String): Result<Unit> {
        val clean = BanglaUtils.toAsciiDigits(newStaffPin).trim()
        if (clean.length < 4) return Result.failure(IllegalArgumentException("কমপক্ষে ৪ সংখ্যার পিন দিন"))
        shopsFlow.update { list ->
            list.map { if (it.shopCode == shop.shopCode) it.copy(staffJointPin = clean) else it }
        }
        return Result.success(Unit)
    }

    override suspend fun syncMembersToSubcollections(shop: Shop): Result<Unit> = Result.success(Unit)

    override suspend fun saveProduct(shop: Shop, product: Product): Result<Unit> {
        if (product.name.isBlank()) return Result.failure(IllegalArgumentException("পণ্যের নাম দিন"))
        val now = Timestamp.now()
        val saved = if (product.id.isBlank()) {
            product.copy(id = "prod_${UUID.randomUUID().toString().take(8)}", shopCode = shop.shopCode, createdAt = now, updatedAt = now)
        } else {
            product.copy(shopCode = shop.shopCode, updatedAt = now)
        }
        productsFlow.update { map ->
            val current = map[shop.shopCode].orEmpty()
            val updated = if (product.id.isBlank()) current + saved else current.map { if (it.id == saved.id) saved else it }
            map + (shop.shopCode to updated)
        }
        return Result.success(Unit)
    }

    override suspend fun deleteProduct(shopCode: String, productId: String): Result<Unit> {
        productsFlow.update { map ->
            map + (shopCode to map[shopCode].orEmpty().filterNot { it.id == productId })
        }
        return Result.success(Unit)
    }

    override suspend fun importProductsCsv(shop: Shop, csvText: String): Result<Int> {
        val lines = csvText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val added = mutableListOf<Product>()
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
            added += Product(
                id = "prod_${UUID.randomUUID().toString().take(8)}",
                shopCode = shop.shopCode,
                name = name,
                unit = unit,
                sellingPrice = selling,
                purchasePrice = purchase,
                category = category,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        }
        productsFlow.update { map -> map + (shop.shopCode to map[shop.shopCode].orEmpty() + added) }
        return Result.success(added.size)
    }

    override suspend fun saveHousehold(shop: Shop, household: Household): Result<Unit> {
        if (household.name.isBlank()) return Result.failure(IllegalArgumentException("নাম লিখুন"))
        val now = Timestamp.now()
        val saved = if (household.id.isBlank()) {
            household.copy(id = "hh_${UUID.randomUUID().toString().take(8)}", shopCode = shop.shopCode, createdAt = now, updatedAt = now)
        } else {
            household.copy(shopCode = shop.shopCode, updatedAt = now)
        }
        householdsFlow.update { map ->
            val current = map[shop.shopCode].orEmpty()
            val updated = if (household.id.isBlank()) current + saved else current.map { if (it.id == saved.id) saved else it }
            map + (shop.shopCode to updated)
        }
        return Result.success(Unit)
    }

    override suspend fun deleteHousehold(shopCode: String, householdId: String): Result<Unit> {
        householdsFlow.update { map ->
            map + (shopCode to map[shopCode].orEmpty().filterNot { it.id == householdId })
        }
        return Result.success(Unit)
    }

    override suspend fun importHouseholdsCsv(shop: Shop, csvText: String): Result<Int> {
        val lines = csvText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val added = mutableListOf<Household>()
        for ((index, line) in lines.withIndex()) {
            val parts = line.split(",").map { it.trim() }
            if (parts.size < 2) continue
            val idVal = BanglaUtils.parseIntInput(parts[0])
            if (index == 0 && idVal == null) continue
            val num = (idVal ?: (1000 + added.size)).coerceIn(0, 9999).toLong()
            val name = parts[1]
            if (name.isBlank()) continue
            added += Household(
                id = "hh_${UUID.randomUUID().toString().take(8)}",
                shopCode = shop.shopCode,
                customerNumber = num,
                name = name,
                phone = BanglaUtils.toAsciiDigits(parts.getOrNull(2) ?: ""),
                address = parts.getOrNull(3) ?: "",
                currentDue = 0.0,
                promisedDateMillis = 0L,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        }
        householdsFlow.update { map -> map + (shop.shopCode to map[shop.shopCode].orEmpty() + added) }
        return Result.success(added.size)
    }

    override suspend fun recordTransaction(shop: Shop, transaction: ShopTransaction): Result<ShopTransaction> {
        val now = Timestamp.now()
        val saved = transaction.copy(
            id = "tx_${UUID.randomUUID().toString().take(8)}",
            shopCode = shop.shopCode,
            createdAt = now,
            updatedAt = now
        )
        transactionsFlow.update { map -> map + (shop.shopCode to listOf(saved) + map[shop.shopCode].orEmpty()) }
        if (saved.householdId.isNotBlank() && saved.transactionType() != TransactionType.CASH_SALE) {
            householdsFlow.update { map ->
                val updated = map[shop.shopCode].orEmpty().map { hh ->
                    if (hh.id == saved.householdId) {
                        val newDue = saved.grandTotal.coerceAtLeast(0.0)
                        hh.copy(
                            currentDue = newDue,
                            promisedDateMillis = if (saved.promisedDateMillis > 0L) saved.promisedDateMillis
                            else if (newDue <= 0.0) 0L else hh.promisedDateMillis,
                            updatedAt = now
                        )
                    } else hh
                }
                map + (shop.shopCode to updated)
            }
        }
        return Result.success(saved)
    }

    override suspend fun deleteTransaction(shop: Shop, transaction: ShopTransaction): Result<Unit> {
        transactionsFlow.update { map ->
            map + (shop.shopCode to map[shop.shopCode].orEmpty().filterNot { it.id == transaction.id })
        }
        if (transaction.householdId.isNotBlank() && transaction.transactionType() != TransactionType.CASH_SALE) {
            householdsFlow.update { map ->
                val updated = map[shop.shopCode].orEmpty().map { hh ->
                    if (hh.id == transaction.householdId) {
                        hh.copy(currentDue = transaction.previousDue.coerceAtLeast(0.0))
                    } else hh
                }
                map + (shop.shopCode to updated)
            }
        }
        return Result.success(Unit)
    }

    override suspend fun addExpense(
        shop: Shop,
        title: String,
        amount: Double,
        staffName: String,
        note: String
    ): Result<Unit> {
        if (title.isBlank() || amount <= 0.0) {
            return Result.failure(IllegalArgumentException("খরচের বিবরণ ও সঠিক পরিমাণ দিন"))
        }
        val exp = Expense(
            id = "exp_${UUID.randomUUID().toString().take(8)}",
            shopCode = shop.shopCode,
            title = title.trim(),
            amount = amount,
            staffName = staffName,
            note = note,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        expensesFlow.update { map -> map + (shop.shopCode to listOf(exp) + map[shop.shopCode].orEmpty()) }
        return Result.success(Unit)
    }

    override suspend fun deleteExpense(shopCode: String, expenseId: String): Result<Unit> {
        expensesFlow.update { map ->
            map + (shopCode to map[shopCode].orEmpty().filterNot { it.id == expenseId })
        }
        return Result.success(Unit)
    }

    override suspend fun exportShopJson(shopCode: String): Result<String> {
        val json = JsonBackupHelper.encodeBackup(
            shopCode = shopCode,
            products = productsFlow.value[shopCode].orEmpty(),
            households = householdsFlow.value[shopCode].orEmpty(),
            transactions = transactionsFlow.value[shopCode].orEmpty(),
            expenses = expensesFlow.value[shopCode].orEmpty()
        )
        return Result.success(json)
    }

    override suspend fun restoreShopJson(shop: Shop, jsonString: String): Result<Int> {
        return try {
            val decoded = JsonBackupHelper.decodeBackup(shop.shopCode, demoUid, listOf(demoUid), jsonString)
            productsFlow.update { it + (shop.shopCode to it[shop.shopCode].orEmpty() + decoded.products.mapIndexed { idx, p -> p.copy(id = "rest_p_$idx") }) }
            householdsFlow.update { it + (shop.shopCode to it[shop.shopCode].orEmpty() + decoded.households.mapIndexed { idx, h -> h.copy(id = "rest_h_$idx") }) }
            expensesFlow.update { it + (shop.shopCode to it[shop.shopCode].orEmpty() + decoded.expenses.mapIndexed { idx, e -> e.copy(id = "rest_e_$idx") }) }
            Result.success(decoded.products.size + decoded.households.size + decoded.expenses.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
