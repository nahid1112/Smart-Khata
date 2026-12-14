package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val labelBn: String) {
    SUPER_ADMIN("সুপার অ্যাডমিন"),
    SHOP_ADMIN("দোকান মালিক"),
    STAFF("স্টাফ / বিক্রেতা")
}

enum class SubscriptionStatus(val labelBn: String) {
    ACTIVE("সক্রিয়"),
    EXPIRING_SOON("মেয়াদ প্রায় শেষ"),
    LOCKED_EXPIRED("বন্ধ/মেয়াদোত্তীর্ণ")
}

enum class TransactionType(val labelBn: String) {
    CREDIT("বাকি দিলাম"),
    PAYMENT("টাকা পেলাম"),
    CASH_SALE("নগদ বিক্রি")
}

object ProductUnits {
    val all = listOf(
        "কেজি", "গ্রাম", "পিস", "পাতা", "বক্স", "লিটার", "প্যাকেট", "বস্তা", "ডজন"
    )
}

object ProductCategories {
    val all = listOf("সব", "মুদি", "ফার্মেসি", "নার্সারি", "অন্যান্য")
}

@Keep
@IgnoreExtraProperties
data class Shop(
    @DocumentId val id: String = "",
    val shopCode: String = "",
    val shopName: String = "",
    val ownerName: String = "",
    val ownerPhone: String = "",
    val shopAdminPin: String = "1234",
    val staffJointPin: String = "1111",
    val monthlyFee: Long = 500L,
    val expiryEpochMillis: Long = 0L,
    val suspended: Boolean = false,
    val developerPhone: String = "01800009999",
    val developerBkash: String = "01800009999 (পার্সোনাল)",
    val developerNagad: String = "01800009999",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun subscriptionStatus(nowMillis: Long = System.currentTimeMillis()): SubscriptionStatus {
        if (suspended || nowMillis > expiryEpochMillis) {
            return SubscriptionStatus.LOCKED_EXPIRED
        }
        val daysLeft = com.example.util.BanglaUtils.daysUntil(expiryEpochMillis, nowMillis)
        return if (daysLeft in 0L..3L) SubscriptionStatus.EXPIRING_SOON else SubscriptionStatus.ACTIVE
    }

    fun toCreateMap(): Map<String, Any> = mapOf(
        "shopCode" to shopCode,
        "shopName" to shopName,
        "ownerName" to ownerName,
        "ownerPhone" to ownerPhone,
        "shopAdminPin" to shopAdminPin,
        "staffJointPin" to staffJointPin,
        "monthlyFee" to monthlyFee,
        "expiryEpochMillis" to expiryEpochMillis,
        "suspended" to suspended,
        "developerPhone" to developerPhone,
        "developerBkash" to developerBkash,
        "developerNagad" to developerNagad,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val shopCode: String = "",
    val name: String = "",
    val unit: String = "পিস",
    val sellingPrice: Double = 0.0,
    val purchasePrice: Double = 0.0,
    val category: String = "মুদি",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "shopCode" to shopCode,
        "name" to name,
        "unit" to unit,
        "sellingPrice" to sellingPrice,
        "purchasePrice" to purchasePrice,
        "category" to category,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Household(
    @DocumentId val id: String = "",
    val shopCode: String = "",
    val customerNumber: Long = 0L,
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val currentDue: Double = 0.0,
    val promisedDateMillis: Long = 0L,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "shopCode" to shopCode,
        "customerNumber" to customerNumber,
        "name" to name,
        "phone" to phone,
        "address" to address,
        "currentDue" to currentDue,
        "promisedDateMillis" to promisedDateMillis,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class LineItem(
    val productName: String = "",
    val quantity: Double = 1.0,
    val unit: String = "পিস",
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productName" to productName,
        "quantity" to quantity,
        "unit" to unit,
        "unitPrice" to unitPrice,
        "lineTotal" to lineTotal
    )
}

@Keep
@IgnoreExtraProperties
data class ShopTransaction(
    @DocumentId val id: String = "",
    val shopCode: String = "",
    val householdId: String = "",
    val customerNumber: Long = -1L,
    val customerName: String = "",
    val customerPhone: String = "",
    val txType: String = TransactionType.CREDIT.name,
    val items: List<LineItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val previousDue: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paidAmount: Double = 0.0,
    val promisedDateMillis: Long = 0L,
    val note: String = "",
    val staffName: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun transactionType(): TransactionType =
        enumValues<TransactionType>().firstOrNull { it.name == txType } ?: TransactionType.CREDIT

    fun toCreateMap(): Map<String, Any> = mapOf(
        "shopCode" to shopCode,
        "householdId" to householdId,
        "customerNumber" to customerNumber,
        "customerName" to customerName,
        "customerPhone" to customerPhone,
        "txType" to txType,
        "items" to items.map { it.toMap() },
        "subtotal" to subtotal,
        "discount" to discount,
        "previousDue" to previousDue,
        "grandTotal" to grandTotal,
        "paidAmount" to paidAmount,
        "promisedDateMillis" to promisedDateMillis,
        "note" to note,
        "staffName" to staffName,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val shopCode: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val staffName: String = "",
    val note: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "shopCode" to shopCode,
        "title" to title,
        "amount" to amount,
        "staffName" to staffName,
        "note" to note,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

data class ShopSession(
    val shopCode: String,
    val role: UserRole,
    val deviceName: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
