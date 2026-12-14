package com.example.data

import com.example.model.Expense
import com.example.model.Household
import com.example.model.LineItem
import com.example.model.Product
import com.example.model.Shop
import com.example.model.ShopTransaction
import com.example.model.TransactionType
import com.google.firebase.Timestamp
import java.util.Date

object DemoSeedData {
    const val DEFAULT_SUPER_ADMIN_PIN = "9999"
    const val ACTIVE_SHOP_CODE = "SHOP-1024"
    const val EXPIRED_SHOP_CODE = "SHOP-2050"

    fun createSampleShops(ownerUid: String, nowMillis: Long = System.currentTimeMillis()): List<Shop> {
        val activeExpiry = nowMillis + 2L * 86_400_000L // Within 3 days so user immediately sees 3-day warning banner & can also extend
        val expiredExpiry = nowMillis - 5L * 86_400_000L
        return listOf(
            Shop(
                id = ACTIVE_SHOP_CODE,
                shopCode = ACTIVE_SHOP_CODE,
                shopName = "মা-বাবা জেনারেল স্টোর ও ফার্মেসি",
                ownerName = "মোঃ আব্দুর রহমান",
                ownerPhone = "01711223344",
                shopAdminPin = "1234",
                staffJointPin = "1111",
                monthlyFee = 500L,
                expiryEpochMillis = activeExpiry,
                suspended = false,
                developerPhone = "01811009999",
                developerBkash = "01811009999 (পার্সোনাল)",
                developerNagad = "01811009999",
                ownerUid = ownerUid,
                memberUids = listOf(ownerUid),
                createdAt = Timestamp(Date(nowMillis - 30L * 86_400_000L)),
                updatedAt = Timestamp(Date(nowMillis))
            ),
            Shop(
                id = EXPIRED_SHOP_CODE,
                shopCode = EXPIRED_SHOP_CODE,
                shopName = "সবুজ বাংলা নার্সারি ও বীজ ভান্ডার",
                ownerName = "কামাল উদ্দিন",
                ownerPhone = "01911445566",
                shopAdminPin = "1234",
                staffJointPin = "1111",
                monthlyFee = 500L,
                expiryEpochMillis = expiredExpiry,
                suspended = false,
                developerPhone = "01811009999",
                developerBkash = "01811009999 (পার্সোনাল)",
                developerNagad = "01811009999",
                ownerUid = ownerUid,
                memberUids = listOf(ownerUid),
                createdAt = Timestamp(Date(nowMillis - 40L * 86_400_000L)),
                updatedAt = Timestamp(Date(nowMillis))
            )
        )
    }

    fun createSampleProducts(ownerUid: String, shopCode: String = ACTIVE_SHOP_CODE): List<Product> {
        val now = Timestamp.now()
        val items = listOf(
            Triple("মিনিকেট চাল", "কেজি", Pair(72.0, 64.0)) to "মুদি",
            Triple("নাপা ট্যাবলেট", "পাতা", Pair(12.0, 9.5)) to "ফার্মেসি",
            Triple("ফার্মের ডিম", "পিস", Pair(13.0, 11.0)) to "মুদি",
            Triple("কমলা চারা (কলম)", "পিস", Pair(250.0, 170.0)) to "নার্সারি",
            Triple("সয়াবিন তেল", "লিটার", Pair(175.0, 160.0)) to "মুদি",
            Triple("ওমিপ্রাজল ২০ মি.গ্রা.", "পাতা", Pair(50.0, 38.0)) to "ফার্মেসি",
            Triple("মসুর ডাল (দেশি)", "কেজি", Pair(135.0, 120.0)) to "মুদি",
            Triple("আম্রপালি আম চারা", "পিস", Pair(180.0, 120.0)) to "নার্সারি"
        )
        return items.mapIndexed { idx, (triple, cat) ->
            Product(
                id = "prod_${idx + 1}",
                shopCode = shopCode,
                name = triple.first,
                unit = triple.second,
                sellingPrice = triple.third.first,
                purchasePrice = triple.third.second,
                category = cat,
                ownerUid = ownerUid,
                memberUids = listOf(ownerUid),
                createdAt = now,
                updatedAt = now
            )
        }
    }

    fun createSampleHouseholds(
        ownerUid: String,
        shopCode: String = ACTIVE_SHOP_CODE,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Household> {
        val now = Timestamp(Date(nowMillis))
        return listOf(
            Household(
                id = "hh_1230",
                shopCode = shopCode,
                customerNumber = 1230L,
                name = "রফিকুল ইসলাম",
                phone = "01712345678",
                address = "উত্তরপাড়া, মসজিদ রোড",
                currentDue = 850.0,
                promisedDateMillis = nowMillis, // Today promised!
                ownerUid = ownerUid,
                memberUids = listOf(ownerUid),
                createdAt = now,
                updatedAt = now
            ),
            Household(
                id = "hh_1231",
                shopCode = shopCode,
                customerNumber = 1231L,
                name = "সালমা বেগম",
                phone = "01819876543",
                address = "দক্ষিণ বাজার, কলেজ গেট",
                currentDue = 420.0,
                promisedDateMillis = nowMillis, // Today promised!
                ownerUid = ownerUid,
                memberUids = listOf(ownerUid),
                createdAt = now,
                updatedAt = now
            ),
            Household(
                id = "hh_1232",
                shopCode = shopCode,
                customerNumber = 1232L,
                name = "জাহিদ হাসান",
                phone = "01611223344",
                address = "মোল্লা বাড়ি, পূর্বপাড়া",
                currentDue = 1250.0,
                promisedDateMillis = nowMillis + 4L * 86_400_000L,
                ownerUid = ownerUid,
                memberUids = listOf(ownerUid),
                createdAt = now,
                updatedAt = now
            ),
            Household(
                id = "hh_1233",
                shopCode = shopCode,
                customerNumber = 1233L,
                name = "তানভীর আহমেদ",
                phone = "01915556677",
                address = "স্টেশন রোড, বটতলা",
                currentDue = 0.0,
                promisedDateMillis = 0L,
                ownerUid = ownerUid,
                memberUids = listOf(ownerUid),
                createdAt = now,
                updatedAt = now
            ),
            Household(
                id = "hh_1234",
                shopCode = shopCode,
                customerNumber = 1234L,
                name = "মাহমুদা আক্তার",
                phone = "01755443322",
                address = "স্কুল পাড়া, ২নং গলি",
                currentDue = 310.0,
                promisedDateMillis = nowMillis + 2L * 86_400_000L,
                ownerUid = ownerUid,
                memberUids = listOf(ownerUid),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    fun createSampleTransactions(
        ownerUid: String,
        shopCode: String = ACTIVE_SHOP_CODE,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ShopTransaction> {
        val todayTs = Timestamp(Date(nowMillis - 3600_000L))
        return listOf(
            ShopTransaction(
                id = "tx_demo_1",
                shopCode = shopCode,
                householdId = "hh_1230",
                customerNumber = 1230L,
                customerName = "রফিকুল ইসলাম",
                customerPhone = "01712345678",
                txType = TransactionType.CREDIT.name,
                items = listOf(
                    LineItem("মিনিকেট চাল", 5.0, "কেজি", 72.0, 360.0),
                    LineItem("সয়াবিন তেল", 2.0, "লিটার", 175.0, 350.0),
                    LineItem("নাপা ট্যাবলেট", 2.0, "পাতা", 12.0, 24.0)
                ),
                subtotal = 734.0,
                discount = 14.0,
                previousDue = 130.0,
                grandTotal = 850.0,
                paidAmount = 0.0,
                promisedDateMillis = nowMillis,
                note = "মাসিক বাজার ও ওষুধ",
                staffName = "কাউন্টার-১",
                ownerUid = ownerUid,
                memberUids = listOf(ownerUid),
                createdAt = todayTs,
                updatedAt = todayTs
            ),
            ShopTransaction(
                id = "tx_demo_2",
                shopCode = shopCode,
                householdId = "",
                customerNumber = -1L,
                customerName = "নগদ ক্রেতা",
                customerPhone = "",
                txType = TransactionType.CASH_SALE.name,
                items = listOf(
                    LineItem("কমলা চারা (কলম)", 2.0, "পিস", 250.0, 500.0),
                    LineItem("ফার্মের ডিম", 12.0, "পিস", 13.0, 156.0)
                ),
                subtotal = 656.0,
                discount = 6.0,
                previousDue = 0.0,
                grandTotal = 650.0,
                paidAmount = 650.0,
                promisedDateMillis = 0L,
                note = "নগদ বিক্রি",
                staffName = "দোকান মালিক",
                ownerUid = ownerUid,
                memberUids = listOf(ownerUid),
                createdAt = todayTs,
                updatedAt = todayTs
            ),
            ShopTransaction(
                id = "tx_demo_3",
                shopCode = shopCode,
                householdId = "hh_1233",
                customerNumber = 1233L,
                customerName = "তানভীর আহমেদ",
                customerPhone = "01915556677",
                txType = TransactionType.PAYMENT.name,
                items = emptyList(),
                subtotal = 0.0,
                discount = 0.0,
                previousDue = 400.0,
                grandTotal = 0.0,
                paidAmount = 400.0,
                promisedDateMillis = 0L,
                note = "সম্পূর্ণ বাকি পরিশোধ",
                staffName = "কাউন্টার-১",
                ownerUid = ownerUid,
                memberUids = listOf(ownerUid),
                createdAt = todayTs,
                updatedAt = todayTs
            )
        )
    }

    fun createSampleExpenses(
        ownerUid: String,
        shopCode: String = ACTIVE_SHOP_CODE,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Expense> {
        val todayTs = Timestamp(Date(nowMillis - 1800_000L))
        return listOf(
            Expense(
                id = "exp_demo_1",
                shopCode = shopCode,
                title = "দোকানের চা-নাস্তা ও বিদ্যুৎ বিল",
                amount = 180.0,
                staffName = "দোকান মালিক",
                note = "দৈনিক খরচ",
                ownerUid = ownerUid,
                memberUids = listOf(ownerUid),
                createdAt = todayTs,
                updatedAt = todayTs
            )
        )
    }
}
