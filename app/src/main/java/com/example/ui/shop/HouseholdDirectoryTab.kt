package com.example.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.model.Household
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftCardBorder
import com.example.util.BanglaUtils

@Composable
fun HouseholdDirectoryTab(
    role: UserRole,
    households: List<Household>,
    onSaveHousehold: (Household, onSuccess: () -> Unit) -> Unit,
    onDeleteHousehold: (Household) -> Unit,
    onImportCsv: (String, onSuccess: (Int) -> Unit) -> Unit,
    onStartTransaction: (Household, TransactionType) -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var editingHousehold by remember { mutableStateOf<Household?>(null) }
    var showCsvDialog by remember { mutableStateOf(false) }

    val nextSuggestedId = remember(households) {
        val maxId = households.maxOfOrNull { it.customerNumber } ?: 1229L
        (maxId + 1L).coerceIn(0L, 9999L)
    }

    val filtered = remember(households, search) {
        val q = search.trim()
        if (q.isBlank()) households
        else {
            val qAscii = BanglaUtils.toAsciiDigits(q).lowercase()
            households.filter { hh ->
                hh.customerNumber.toString().contains(qAscii) ||
                    BanglaUtils.formatCustomerId(hh.customerNumber).contains(q) ||
                    hh.name.lowercase().contains(qAscii) ||
                    hh.phone.contains(qAscii) ||
                    hh.address.lowercase().contains(qAscii)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { editingHousehold = Household(customerNumber = nextSuggestedId) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_household_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("নতুন বাড়ি/গ্রাহক")
                }
                OutlinedButton(
                    onClick = { showCsvDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_households_csv_button")
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CSV ইম্পোর্ট")
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("আইডি (০-৯৯৯৯), নাম, ফোন বা পাড়া খুঁজুন...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PureWhite, RoundedCornerShape(14.dp))
            )
        }

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("কোনো গ্রাহক পাওয়া যায়নি। নতুন গ্রাহক বা বাড়ি নিবন্ধন করুন।")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { hh ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SoftCardBorder, RoundedCornerShape(18.dp)),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(EmeraldPrimary, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = BanglaUtils.formatCustomerId(hh.customerNumber),
                                        color = PureWhite,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(hh.name, style = MaterialTheme.typography.titleMedium)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${hh.address.ifBlank { "ঠিকানা নেই" }} • ${BanglaUtils.toBanglaDigits(hh.phone)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = BanglaUtils.formatTaka(hh.currentDue),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hh.currentDue > 0.0) DangerRed else EmeraldPrimary
                                    )
                                    Text(
                                        text = if (hh.currentDue > 0.0) "বাকি" else "পরিশোধিত",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (hh.currentDue > 0.0) DangerRed else EmeraldDark
                                    )
                                }
                            }

                            if (hh.promisedDateMillis > 0L && hh.currentDue > 0.0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "সম্ভাব্য পরিশোধের তারিখ: ${BanglaUtils.formatBanglaDate(hh.promisedDateMillis)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldDark
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = { onStartTransaction(hh, TransactionType.CREDIT) },
                                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("বাকি দিলাম", style = MaterialTheme.typography.labelMedium)
                                }
                                Button(
                                    onClick = { onStartTransaction(hh, TransactionType.PAYMENT) },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("টাকা পেলাম", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { onStartTransaction(hh, TransactionType.CASH_SALE) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("নগদ", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                if (hh.phone.isNotBlank()) {
                                    IconButton(onClick = { BanglaUtils.launchDialer(context, hh.phone) }) {
                                        Icon(Icons.Default.Call, contentDescription = "কল করুন", tint = EmeraldPrimary)
                                    }
                                }
                                IconButton(onClick = { editingHousehold = hh }) {
                                    Icon(Icons.Default.Edit, contentDescription = "সম্পাদনা", tint = EmeraldPrimary)
                                }
                                if (role == UserRole.SHOP_ADMIN) {
                                    IconButton(onClick = { onDeleteHousehold(hh) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "মুছে ফেলুন", tint = DangerRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingHousehold?.let { hh ->
        HouseholdEditorDialog(
            household = hh,
            onDismiss = { editingHousehold = null },
            onSave = { saved, addAnother ->
                onSaveHousehold(saved) {
                    if (addAnother) {
                        val nextId = (saved.customerNumber + 1L).coerceIn(0L, 9999L)
                        editingHousehold = Household(customerNumber = nextId)
                    } else {
                        editingHousehold = null
                    }
                }
            }
        )
    }

    if (showCsvDialog) {
        CsvImportDialog(
            title = "এলাকার খাতা CSV / Excel ইম্পোর্ট",
            hint = "ফরম্যাট: আইডি (০-৯৯৯৯), নাম, মোবাইল, পাড়া/ঠিকানা\nউদাহরণ:\n১২৩৫, করিম মিয়া, ০১৭১১০০২২৩৩, পূর্বপাড়া\n১২৩৬, নাসিমা আক্তার, ০১৮১২২২৩৩৪৪, বাজার রোড",
            onDismiss = { showCsvDialog = false },
            onImport = { csv ->
                onImportCsv(csv) { showCsvDialog = false }
            }
        )
    }
}

@Composable
private fun HouseholdEditorDialog(
    household: Household,
    onDismiss: () -> Unit,
    onSave: (Household, addAnother: Boolean) -> Unit
) {
    var idText by remember(household) { mutableStateOf(household.customerNumber.toString()) }
    var name by remember(household) { mutableStateOf(household.name) }
    var phone by remember(household) { mutableStateOf(household.phone) }
    var address by remember(household) { mutableStateOf(household.address) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (household.id.isBlank()) "নতুন বাড়ি / গ্রাহক নিবন্ধন" else "গ্রাহক তথ্য আপডেট") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = idText,
                    onValueChange = { idText = it },
                    label = { Text("৪-সংখ্যার গ্রাহক আইডি (০-৯৯৯৯) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("গ্রাহকের নাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("মোবাইল নম্বর") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("বাড়ির ঠিকানা / পাড়া") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (household.id.isBlank()) {
                    Text(
                        text = "শুরুতে বাকি: ৳০ (স্বয়ংক্রিয়)",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldDark
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (household.id.isBlank()) {
                    OutlinedButton(
                        onClick = {
                            val num = (BanglaUtils.parseIntInput(idText) ?: 0).coerceIn(0, 9999).toLong()
                            onSave(
                                household.copy(
                                    customerNumber = num,
                                    name = name.trim(),
                                    phone = BanglaUtils.toAsciiDigits(phone).trim(),
                                    address = address.trim()
                                ),
                                true
                            )
                        }
                    ) {
                        Text("সেভ ও পরেরটি লিখুন")
                    }
                }
                Button(
                    onClick = {
                        val num = (BanglaUtils.parseIntInput(idText) ?: 0).coerceIn(0, 9999).toLong()
                        onSave(
                            household.copy(
                                customerNumber = num,
                                name = name.trim(),
                                phone = BanglaUtils.toAsciiDigits(phone).trim(),
                                address = address.trim()
                            ),
                            false
                        )
                    }
                ) {
                    Text("সেভ")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
