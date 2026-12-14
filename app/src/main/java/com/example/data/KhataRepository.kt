package com.example.data

import com.example.model.Expense
import com.example.model.Household
import com.example.model.Product
import com.example.model.Shop
import com.example.model.ShopSession
import com.example.model.ShopTransaction
import kotlinx.coroutines.flow.Flow

interface KhataRepository {
    val isCloudMode: Boolean

    fun observeShops(): Flow<List<Shop>>
    fun observeShop(shopCode: String): Flow<Shop?>
    fun observeProducts(shopCode: String): Flow<List<Product>>
    fun observeHouseholds(shopCode: String): Flow<List<Household>>
    fun observeTransactions(shopCode: String): Flow<List<ShopTransaction>>
    fun observeExpenses(shopCode: String): Flow<List<Expense>>

    suspend fun ensureDemoSeededIfEmpty(): Result<Unit>

    // Super Admin Controls
    suspend fun createShop(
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
    ): Result<Unit>

    suspend fun extendShopOneMonth(shop: Shop): Result<Unit>
    suspend fun toggleShopSuspended(shop: Shop, suspend: Boolean): Result<Unit>
    suspend fun updateDeveloperPaymentInfo(
        shops: List<Shop>,
        developerPhone: String,
        developerBkash: String,
        developerNagad: String
    ): Result<Unit>

    // Shop Login & PIN Controls
    suspend fun authenticateShop(
        shopCode: String,
        pin: String,
        deviceName: String
    ): Result<ShopSession>

    suspend fun updateStaffJointPin(shop: Shop, newStaffPin: String): Result<Unit>
    suspend fun syncMembersToSubcollections(shop: Shop): Result<Unit>

    // Product Catalog
    suspend fun saveProduct(shop: Shop, product: Product): Result<Unit>
    suspend fun deleteProduct(shopCode: String, productId: String): Result<Unit>
    suspend fun importProductsCsv(shop: Shop, csvText: String): Result<Int>

    // Households
    suspend fun saveHousehold(shop: Shop, household: Household): Result<Unit>
    suspend fun deleteHousehold(shopCode: String, householdId: String): Result<Unit>
    suspend fun importHouseholdsCsv(shop: Shop, csvText: String): Result<Int>

    // Transactions & Expenses
    suspend fun recordTransaction(shop: Shop, transaction: ShopTransaction): Result<ShopTransaction>
    suspend fun deleteTransaction(shop: Shop, transaction: ShopTransaction): Result<Unit>
    suspend fun addExpense(shop: Shop, title: String, amount: Double, staffName: String, note: String): Result<Unit>
    suspend fun deleteExpense(shopCode: String, expenseId: String): Result<Unit>

    // JSON Backup & Restore
    suspend fun exportShopJson(shopCode: String): Result<String>
    suspend fun restoreShopJson(shop: Shop, jsonString: String): Result<Int>
}
