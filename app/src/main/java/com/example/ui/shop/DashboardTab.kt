package com.example.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Expense
import com.example.model.Household
import com.example.model.Shop
import com.example.model.ShopTransaction
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerText
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.InfoBg
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftCardBorder
import com.example.ui.theme.WarningBg
import com.example.ui.theme.WarningBorder
import com.example.ui.theme.WarningText
import com.example.util.BanglaUtils

@Composable
fun DashboardTab(
    shop: Shop,
    role: UserRole,
    households: List<Household>,
    transactions: List<ShopTransaction>,
    expenses: List<Expense>,
    onStartTransaction: (Household?, TransactionType) -> Unit,
    onAddExpense: (title: String, amount: Double, note: String, onSuccess: () -> Unit) -> Unit,
    onViewVoucher: (ShopTransaction) -> Unit,
    onDeleteTransaction: (ShopTransaction) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var showExpenseDialog by remember { mutableStateOf(false) }

    val now = System.currentTimeMillis()
    val totalDue = remember(households) { households.sumOf { it.currentDue.coerceAtLeast(0.0) } }
    val todayCredit = remember(transactions) {
        transactions.filter {
            it.transactionType() == TransactionType.CREDIT &&
                BanglaUtils.isSameDay(it.createdAt?.toDate()?.time ?: 0L, now)
        }.sumOf { (it.subtotal - it.discount).coerceAtLeast(0.0) }
    }
    val todayCashSale = remember(transactions) {
        transactions.filter {
            it.transactionType() == TransactionType.CASH_SALE &&
                BanglaUtils.isSameDay(it.createdAt?.toDate()?.time ?: 0L, now)
        }.sumOf { it.paidAmount }
    }
    val todayCollection = remember(transactions) {
        transactions.filter {
            it.transactionType() == TransactionType.PAYMENT &&
                BanglaUtils.isSameDay(it.createdAt?.toDate()?.time ?: 0L, now)
        }.sumOf { it.paidAmount }
    }
    val todayExpense = remember(expenses) {
        expenses.filter {
            BanglaUtils.isSameDay(it.createdAt?.toDate()?.time ?: 0L, now)
        }.sumOf { it.amount }
    }
    val netCashInHand = todayCashSale + todayCollection - todayExpense

    val dueTodayList = remember(households) {
        households.filter { hh ->
            hh.currentDue > 0.0 && hh.promisedDateMillis > 0L &&
                (BanglaUtils.isSameDay(hh.promisedDateMillis, now) || hh.promisedDateMillis < now)
        }
    }

    val matchingHouseholds = remember(households, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) emptyList()
        else {
            val qAscii = BanglaUtils.toAsciiDigits(q).lowercase()
            households.filter { hh ->
                hh.customerNumber.toString().contains(qAscii) ||
                    BanglaUtils.formatCustomerId(hh.customerNumber).contains(q) ||
                    hh.name.lowercase().contains(qAscii) ||
                    hh.phone.contains(qAscii)
            }.take(6)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("১-৪ সংখ্যার আইডি (যেমন: ১২৩০), নাম বা ফোন খুঁজুন...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "খুঁজুন") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PureWhite, RoundedCornerShape(16.dp))
                    .testTag("dashboard_search_input")
            )
        }

        if (matchingHouseholds.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, EmeraldPrimary.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = PureWhite)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("খুঁজে পাওয়া গ্রাহক:", style = MaterialTheme.typography.labelLarge, color = EmeraldDark)
                        for (hh in matchingHouseholds) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(EmeraldContainer.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${BanglaUtils.formatCustomerId(hh.customerNumber)} • ${hh.name}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "বাকি: ${BanglaUtils.formatTaka(hh.currentDue)} • ${hh.address}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (hh.currentDue > 0) DangerRed else EmeraldDark
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { onStartTransaction(hh, TransactionType.CREDIT) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text("+ বাকি", style = MaterialTheme.typography.labelMedium)
                                    }
                                    OutlinedButton(
                                        onClick = { onStartTransaction(hh, TransactionType.PAYMENT) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text("জমা", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onStartTransaction(null, TransactionType.CASH_SALE) },
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("quick_cash_sale_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("+ নগদ বিক্রি", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = { showExpenseDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("quick_expense_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.RemoveCircleOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("+ দৈনিক খরচ", color = DangerRed, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // 6 Summary Cards in 2x3 Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryMetricCard(
                        title = "মোট বাকি পাওনা",
                        value = BanglaUtils.formatTaka(totalDue),
                        bg = DangerBg,
                        accent = DangerText,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCard(
                        title = "আজকের বাকি বিক্রি",
                        value = BanglaUtils.formatTaka(todayCredit),
                        bg = WarningBg,
                        accent = WarningText,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryMetricCard(
                        title = "আজকের নগদ বিক্রি",
                        value = BanglaUtils.formatTaka(todayCashSale),
                        bg = EmeraldContainer,
                        accent = EmeraldDark,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCard(
                        title = "আজকের আদায়",
                        value = BanglaUtils.formatTaka(todayCollection),
                        bg = InfoBg,
                        accent = InfoBlue,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryMetricCard(
                        title = "আজকের খরচ",
                        value = BanglaUtils.formatTaka(todayExpense),
                        bg = PureWhite,
                        accent = DangerRed,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCard(
                        title = "হাতে নগদ",
                        value = BanglaUtils.formatTaka(netCashInHand),
                        bg = EmeraldPrimary,
                        accent = PureWhite,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Priority Alert Box: "আজ যাদের টাকা দেওয়ার কথা"
        if (dueTodayList.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, WarningBorder, RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = WarningBg.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = WarningText)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "আজ যাদের টাকা দেওয়ার কথা (${BanglaUtils.toBanglaNumber(dueTodayList.size)})",
                                style = MaterialTheme.typography.titleMedium,
                                color = WarningText
                            )
                        }
                        for (hh in dueTodayList) {
                            val reminderMsg = "আসসালামু আলাইকুম ${hh.name}, ${shop.shopName}-এ আপনার বাকি ${BanglaUtils.formatTaka(hh.currentDue)} পরিশোধের কথা ছিল। অনুগ্রহ করে পরিশোধ করবেন। ধন্যবাদ।"
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "${BanglaUtils.formatCustomerId(hh.customerNumber)} • ${hh.name}",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                "বাকি: ${BanglaUtils.formatTaka(hh.currentDue)}",
                                                color = DangerRed,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Button(
                                            onClick = { onStartTransaction(hh, TransactionType.PAYMENT) },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("আদায়")
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { BanglaUtils.launchDialer(context, hh.phone) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Call, contentDescription = "কল", modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("কল", style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            onClick = { BanglaUtils.launchWhatsApp(context, hh.phone, reminderMsg) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Chat, contentDescription = "হোয়াটসঅ্যাপ", modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            onClick = { BanglaUtils.launchSms(context, hh.phone, reminderMsg) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Sms, contentDescription = "এসএমএস", modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("SMS", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions Header
        item {
            Text(
                text = "সাম্প্রতিক লেনদেন ও মেমো",
                style = MaterialTheme.typography.titleMedium,
                color = EmeraldDark
            )
        }

        if (transactions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = PureWhite)
                ) {
                    Text(
                        text = "এখনো কোনো লেনদেন নেই। উপরে '+ নগদ বিক্রি' বা 'এলাকার খাতা' থেকে বাকি/আদায় যোগ করুন।",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(transactions.take(15), key = { it.id }) { tx ->
                val type = tx.transactionType()
                val badgeBg = when (type) {
                    TransactionType.CREDIT -> DangerBg
                    TransactionType.PAYMENT -> InfoBg
                    TransactionType.CASH_SALE -> EmeraldContainer
                }
                val badgeFg = when (type) {
                    TransactionType.CREDIT -> DangerText
                    TransactionType.PAYMENT -> InfoBlue
                    TransactionType.CASH_SALE -> EmeraldDark
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SoftCardBorder, RoundedCornerShape(16.dp))
                        .clickable { onViewVoucher(tx) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = type.labelBn,
                                        color = badgeFg,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (tx.customerNumber >= 0L) {
                                        "${BanglaUtils.formatCustomerId(tx.customerNumber)} • ${tx.customerName}"
                                    } else tx.customerName,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            val millis = tx.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            Text(
                                text = "${BanglaUtils.formatBanglaDateTime(millis)} • কর্মী: ${tx.staffName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            val displayAmount = when (type) {
                                TransactionType.PAYMENT -> tx.paidAmount
                                TransactionType.CASH_SALE -> tx.paidAmount
                                TransactionType.CREDIT -> tx.grandTotal
                            }
                            Text(
                                text = BanglaUtils.formatTaka(displayAmount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = badgeFg
                            )
                            Row {
                                IconButton(
                                    onClick = { onViewVoucher(tx) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.ReceiptLong, contentDescription = "মেমো দেখুন", tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
                                }
                                if (role == UserRole.SHOP_ADMIN) {
                                    IconButton(
                                        onClick = { onDeleteTransaction(tx) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "মুছে ফেলুন", tint = DangerRed, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExpenseDialog) {
        AddExpenseDialog(
            onDismiss = { showExpenseDialog = false },
            onSave = { title, amount, note ->
                onAddExpense(title, amount, note) {
                    showExpenseDialog = false
                }
            }
        )
    }
}

@Composable
private fun SummaryMetricCard(
    title: String,
    value: String,
    bg: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.border(1.dp, SoftCardBorder.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bg)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = accent.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AddExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (String, Double, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("দৈনিক খরচ লিখুন") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("খরচের বিবরণ *") },
                    placeholder = { Text("যেমন: চা-নাস্তা, ভাড়া, বিদ্যুৎ বিল") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("টাকার পরিমাণ (৳) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("নোট (ঐচ্ছিক)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = BanglaUtils.parseDoubleInput(amountText)
                    onSave(title, amt, note)
                }
            ) {
                Text("সেভ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
