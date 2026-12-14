package com.example.ui.shop

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Expense
import com.example.model.Household
import com.example.model.Product
import com.example.model.Shop
import com.example.model.ShopTransaction
import com.example.model.TransactionType
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftCardBorder
import com.example.util.BanglaUtils
import java.util.Calendar

@Composable
fun ReportsTab(
    shop: Shop,
    products: List<Product>,
    households: List<Household>,
    transactions: List<ShopTransaction>,
    expenses: List<Expense>,
    onUpdateStaffPin: (String) -> Unit,
    onExportJson: (onReady: (String) -> Unit) -> Unit,
    onRestoreJson: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var staffPinInput by remember(shop.staffJointPin) { mutableStateOf(shop.staffJointPin) }
    var pendingBackupJson by remember { mutableStateOf<String?>(null) }

    val jsonExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val payload = pendingBackupJson
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(payload) }
            }.onSuccess {
                onNotify("JSON ব্যাকআপ ফাইল সেভ হয়েছে")
            }.onFailure {
                onNotify("ব্যাকআপ সেভ করা যায়নি")
            }
        }
        pendingBackupJson = null
    }

    val jsonImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { content ->
                onRestoreJson(content)
            }
        }
    }

    val calNow = Calendar.getInstance()
    val currentMonth = calNow.get(Calendar.MONTH)
    val currentYear = calNow.get(Calendar.YEAR)

    val monthlyTx = remember(transactions) {
        transactions.filter { tx ->
            val millis = tx.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            val c = Calendar.getInstance().apply { timeInMillis = millis }
            c.get(Calendar.MONTH) == currentMonth && c.get(Calendar.YEAR) == currentYear
        }
    }

    val monthlyExpenses = remember(expenses) {
        expenses.filter { exp ->
            val millis = exp.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            val c = Calendar.getInstance().apply { timeInMillis = millis }
            c.get(Calendar.MONTH) == currentMonth && c.get(Calendar.YEAR) == currentYear
        }
    }

    val monthCredit = monthlyTx.filter { it.transactionType() == TransactionType.CREDIT }
        .sumOf { (it.subtotal - it.discount).coerceAtLeast(0.0) }
    val monthCashSale = monthlyTx.filter { it.transactionType() == TransactionType.CASH_SALE }
        .sumOf { it.paidAmount }
    val monthCollection = monthlyTx.filter { it.transactionType() == TransactionType.PAYMENT }
        .sumOf { it.paidAmount }
    val monthExpenseTotal = monthlyExpenses.sumOf { it.amount }
    val totalDueAll = households.sumOf { it.currentDue.coerceAtLeast(0.0) }

    // Estimate gross profit using product purchasePrice
    val purchaseMap = remember(products) { products.associateBy { it.name.trim().lowercase() } }
    val estimatedCostOfGoods = monthlyTx
        .filter { it.transactionType() != TransactionType.PAYMENT }
        .sumOf { tx ->
            tx.items.sumOf { item ->
                val p = purchaseMap[item.productName.trim().lowercase()]
                val unitCost = if (p != null && p.purchasePrice > 0.0) p.purchasePrice else item.unitPrice * 0.85
                unitCost * item.quantity
            }
        }
    val totalSales = monthCredit + monthCashSale
    val estimatedNetProfit = totalSales - estimatedCostOfGoods - monthExpenseTotal

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Monthly Summary Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SoftCardBorder, RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "মাসিক ব্যবসার সারসংক্ষেপ (শুধু মালিকের জন্য)",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldDark
                    )
                    ReportLine("মোট বাকি বিক্রি (এই মাস):", BanglaUtils.formatTaka(monthCredit))
                    ReportLine("মোট নগদ বিক্রি (এই মাস):", BanglaUtils.formatTaka(monthCashSale))
                    ReportLine("মোট বাকি আদায় (এই মাস):", BanglaUtils.formatTaka(monthCollection))
                    ReportLine("মোট দৈনিক খরচ (এই মাস):", BanglaUtils.formatTaka(monthExpenseTotal), DangerRed)
                    ReportLine("বর্তমান মোট পাওনা:", BanglaUtils.formatTaka(totalDueAll), DangerRed)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EmeraldContainer, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("আনুমানিক নিট লাভ:", style = MaterialTheme.typography.titleMedium, color = EmeraldDark)
                        Text(
                            BanglaUtils.formatTaka(estimatedNetProfit),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (estimatedNetProfit >= 0) EmeraldPrimary else DangerRed
                        )
                    }

                    Button(
                        onClick = {
                            val html = buildMonthlyReportHtml(
                                shop, monthCredit, monthCashSale, monthCollection,
                                monthExpenseTotal, totalDueAll, estimatedNetProfit
                            )
                            BanglaUtils.printHtmlDocument(context, "Report-${shop.shopCode}", html)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("print_monthly_report_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("মাসিক রিপোর্ট প্রিন্ট করুন")
                    }
                }
            }
        }

        // Staff Joint PIN & 1-Tap WhatsApp Staff Invite Link
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SoftCardBorder, RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("স্টাফ ফোন সংযোগ ও পিন (৩-৪টি ফোন)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "সংযুক্ত ডিভাইস/অ্যাকাউন্ট: ${BanglaUtils.toBanglaNumber(shop.memberUids.size)}টি • শপ কোড: ${shop.shopCode}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = staffPinInput,
                            onValueChange = { staffPinInput = it },
                            label = { Text("স্টাফ জয়েন্ট পিন") },
                            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onUpdateStaffPin(staffPinInput) },
                            modifier = Modifier.height(54.dp)
                        ) {
                            Text("আপডেট")
                        }
                    }

                    val inviteMsg = "🏪 *${shop.shopName}* — ব্যবসার খাতা স্টাফ লগইন আমন্ত্রণ\n" +
                        "শপ কোড: *${shop.shopCode}*\n" +
                        "স্টাফ পিন: *${shop.staffJointPin}*\n" +
                        "সরাসরি যুক্ত হতে লিংকে ক্লিক করুন:\n" +
                        "https://babsharkhata.app/join?shop=${shop.shopCode}"

                    Button(
                        onClick = { BanglaUtils.launchWhatsApp(context, "", inviteMsg) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("whatsapp_staff_invite_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("১-ট্যাপে WhatsApp স্টাফ আমন্ত্রণ লিংক পাঠান")
                    }
                }
            }
        }

        // JSON Backup & Restore
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SoftCardBorder, RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("JSON ব্যাকআপ ও রিস্টোর", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "পণ্য, গ্রাহক, লেনদেন এবং খরচের সম্পূর্ণ ব্যাকআপ ফাইল ফোনে সেভ করুন অথবা রিস্টোর করুন।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onExportJson { json ->
                                    pendingBackupJson = json
                                    jsonExporter.launch("${shop.shopCode}_backup.json")
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ব্যাকআপ সেভ")
                        }
                        OutlinedButton(
                            onClick = { jsonImporter.launch(arrayOf("application/json", "text/*")) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("রিস্টোর করুন")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportLine(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

private fun buildMonthlyReportHtml(
    shop: Shop,
    credit: Double,
    cashSale: Double,
    collection: Double,
    expense: Double,
    totalDue: Double,
    netProfit: Double
): String = """
<!DOCTYPE html>
<html lang="bn">
<head>
  <meta charset="UTF-8" />
  <style>
    body { font-family: sans-serif; padding: 20px; color: #111; }
    h1 { color: #0B7A4B; text-align: center; margin-bottom: 4px; }
    p.sub { text-align: center; color: #555; margin-top: 0; }
    table { width: 100%; border-collapse: collapse; margin-top: 20px; }
    td { padding: 10px; border-bottom: 1px solid #ddd; font-size: 16px; }
    td.val { text-align: right; font-weight: bold; }
    tr.total { background: #DFF4E8; color: #043821; font-size: 18px; }
  </style>
</head>
<body>
  <h1>${shop.shopName}</h1>
  <p class="sub">মাসিক ব্যবসার রিপোর্ট • কোড: ${shop.shopCode} • তারিখ: ${BanglaUtils.formatBanglaDate(System.currentTimeMillis())}</p>
  <table>
    <tr><td>মোট বাকি বিক্রি (চলতি মাস)</td><td class="val">${BanglaUtils.formatTaka(credit)}</td></tr>
    <tr><td>মোট নগদ বিক্রি (চলতি মাস)</td><td class="val">${BanglaUtils.formatTaka(cashSale)}</td></tr>
    <tr><td>মোট বাকি আদায় (চলতি মাস)</td><td class="val">${BanglaUtils.formatTaka(collection)}</td></tr>
    <tr><td>মোট দৈনিক খরচ (চলতি মাস)</td><td class="val">${BanglaUtils.formatTaka(expense)}</td></tr>
    <tr><td>সর্বমোট বর্তমান বাকি পাওনা</td><td class="val">${BanglaUtils.formatTaka(totalDue)}</td></tr>
    <tr class="total"><td>আনুমানিক নিট লাভ</td><td class="val">${BanglaUtils.formatTaka(netProfit)}</td></tr>
  </table>
</body>
</html>
""".trimIndent()
