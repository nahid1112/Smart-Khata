package com.example.ui.shop

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.Shop
import com.example.model.ShopTransaction
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftCardBorder
import com.example.util.BanglaUtils

@Composable
fun VoucherDialog(
    shop: Shop,
    transaction: ShopTransaction,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current

    val pdfSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    BanglaUtils.writeVoucherPdf(shop, transaction, out)
                }
            }.onSuccess {
                onNotify("ক্যাশ মেমো PDF সেভ হয়েছে")
            }.onFailure {
                onNotify("PDF সেভ করা যায়নি")
            }
        }
    }

    val imageSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    BanglaUtils.writeVoucherImage(shop, transaction, out)
                }
            }.onSuccess {
                onNotify("ক্যাশ মেমোর ছবি সেভ হয়েছে")
            }.onFailure {
                onNotify("ছবি সেভ করা যায়নি")
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .border(1.5.dp, EmeraldPrimary.copy(alpha = 0.5f), RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ক্যাশ মেমো / ভাউচার",
                        style = MaterialTheme.typography.titleLarge,
                        color = EmeraldDark
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_voucher_button")) {
                        Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন")
                    }
                }

                // Printable Memo Preview Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EmeraldContainer.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                        .border(1.dp, SoftCardBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = shop.shopName,
                        style = MaterialTheme.typography.titleLarge,
                        color = EmeraldPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "ফোন: ${BanglaUtils.toBanglaDigits(shop.ownerPhone)} • ${transaction.transactionType().labelBn}",
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider(color = SoftCardBorder)
                    val txMillis = transaction.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    Text("মেমো নং: ${BanglaUtils.toBanglaDigits(transaction.id.takeLast(6).uppercase())}", style = MaterialTheme.typography.bodyMedium)
                    Text("তারিখ: ${BanglaUtils.formatBanglaDateTime(txMillis)}", style = MaterialTheme.typography.bodyMedium)
                    val cid = if (transaction.customerNumber >= 0L) " (আইডি: ${BanglaUtils.formatCustomerId(transaction.customerNumber)})" else ""
                    Text("ক্রেতা: ${transaction.customerName}$cid", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("কর্মী: ${transaction.staffName}", style = MaterialTheme.typography.labelMedium)

                    if (transaction.items.isNotEmpty()) {
                        HorizontalDivider(color = SoftCardBorder)
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("পণ্য", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.8f))
                            Text("পরিমাণ", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                            Text("দর", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                            Text("মোট", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        }
                        for (item in transaction.items) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(item.productName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1.8f))
                                Text("${BanglaUtils.toBanglaDecimal(item.quantity)} ${item.unit}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                                Text(BanglaUtils.formatTaka(item.unitPrice), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                                Text(BanglaUtils.formatTaka(item.lineTotal), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                            }
                        }
                    }

                    HorizontalDivider(color = SoftCardBorder)
                    if (transaction.subtotal > 0.0) MemoLine("মোট বিল:", BanglaUtils.formatTaka(transaction.subtotal))
                    if (transaction.discount > 0.0) MemoLine("ছাড়:", "-${BanglaUtils.formatTaka(transaction.discount)}")
                    if (transaction.previousDue != 0.0) MemoLine("আগের বাকি:", BanglaUtils.formatTaka(transaction.previousDue))
                    if (transaction.paidAmount > 0.0) MemoLine("জমা / পরিশোধ:", BanglaUtils.formatTaka(transaction.paidAmount))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("সর্বমোট পাওনা:", style = MaterialTheme.typography.titleMedium, color = EmeraldDark)
                        Text(BanglaUtils.formatTaka(transaction.grandTotal), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                    }
                    if (transaction.promisedDateMillis > 0L) {
                        Text(
                            "টাকা দেওয়ার সম্ভাব্য তারিখ: ${BanglaUtils.formatBanglaDate(transaction.promisedDateMillis)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldDark
                        )
                    }
                }

                // Print buttons (A4/A5 & 58mm/80mm Thermal)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val html = BanglaUtils.buildVoucherHtml(shop, transaction, thermal58mm = false)
                            BanglaUtils.printHtmlDocument(context, "Memo-${transaction.id.takeLast(6)}", html)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("print_a4_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("প্রিন্ট (A4/A5)")
                    }
                    OutlinedButton(
                        onClick = {
                            val html = BanglaUtils.buildVoucherHtml(shop, transaction, thermal58mm = true)
                            BanglaUtils.printHtmlDocument(context, "Thermal-${transaction.id.takeLast(6)}", html)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("print_thermal_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("৫৮মিমি প্রিন্ট")
                    }
                }

                // WhatsApp & SMS 1-Tap Receipt
                val receiptMsg = BanglaUtils.buildReceiptMessage(shop, transaction)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { BanglaUtils.launchWhatsApp(context, transaction.customerPhone, receiptMsg) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WhatsApp রসিদ")
                    }
                    OutlinedButton(
                        onClick = { BanglaUtils.launchSms(context, transaction.customerPhone, receiptMsg) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SMS রসিদ")
                    }
                }

                // PDF & Image download
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { pdfSaver.launch("memo_${transaction.id.takeLast(6)}.pdf") },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF ডাউনলোড")
                    }
                    OutlinedButton(
                        onClick = { imageSaver.launch("memo_${transaction.id.takeLast(6)}.png") },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ছবি ডাউনলোড")
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
