package com.example.ui.shop

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Household
import com.example.model.LineItem
import com.example.model.Product
import com.example.model.ProductUnits
import com.example.model.ShopTransaction
import com.example.model.TransactionType
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MintSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftCardBorder
import com.example.util.BanglaUtils

private class EditableRowState(
    initialName: String = "",
    initialQty: String = "1",
    initialUnit: String = "কেজি",
    initialPrice: String = "0"
) {
    var name by mutableStateOf(initialName)
    var qtyText by mutableStateOf(initialQty)
    var unit by mutableStateOf(initialUnit)
    var priceText by mutableStateOf(initialPrice)

    fun qtyValue(): Double = BanglaUtils.parseDoubleInput(qtyText).coerceAtLeast(0.0)
    fun priceValue(): Double = BanglaUtils.parseDoubleInput(priceText).coerceAtLeast(0.0)
    fun lineTotal(): Double = qtyValue() * priceValue()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionBillingScreen(
    initialHousehold: Household?,
    initialType: TransactionType,
    households: List<Household>,
    products: List<Product>,
    onBack: () -> Unit,
    onSubmit: (ShopTransaction) -> Unit
) {
    BackHandler { onBack() }

    var txType by remember { mutableStateOf(initialType) }
    var selectedHousehold by remember { mutableStateOf(initialHousehold) }
    var householdQuery by remember {
        mutableStateOf(
            initialHousehold?.let { "${BanglaUtils.formatCustomerId(it.customerNumber)} - ${it.name}" } ?: ""
        )
    }
    var householdDropdownExpanded by remember { mutableStateOf(false) }

    val rows = remember {
        mutableStateListOf<EditableRowState>().apply {
            if (initialType != TransactionType.PAYMENT) {
                val first = products.firstOrNull()
                add(
                    EditableRowState(
                        initialName = first?.name ?: "",
                        initialQty = "1",
                        initialUnit = first?.unit ?: "কেজি",
                        initialPrice = first?.sellingPrice?.toString()?.removeSuffix(".0") ?: ""
                    )
                )
            }
        }
    }

    var discountText by remember { mutableStateOf("0") }
    var paidText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var promisedDateMillis by remember {
        mutableLongStateOf(
            if (initialType == TransactionType.CREDIT) System.currentTimeMillis() + 7L * 86_400_000L else 0L
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val subtotal = rows.sumOf { it.lineTotal() }
    val discount = BanglaUtils.parseDoubleInput(discountText).coerceAtLeast(0.0)
    val previousDue = if (txType == TransactionType.CASH_SALE) 0.0 else (selectedHousehold?.currentDue ?: 0.0)
    val autoPaid = if (txType == TransactionType.CASH_SALE && paidText.isBlank()) {
        (subtotal - discount).coerceAtLeast(0.0)
    } else {
        BanglaUtils.parseDoubleInput(paidText).coerceAtLeast(0.0)
    }
    val grandTotal = when (txType) {
        TransactionType.CASH_SALE -> (subtotal - discount).coerceAtLeast(0.0)
        TransactionType.CREDIT -> (previousDue + subtotal - discount - autoPaid).coerceAtLeast(0.0)
        TransactionType.PAYMENT -> (previousDue - autoPaid).coerceAtLeast(0.0)
    }

    val filteredHouseholds = remember(households, householdQuery) {
        val q = householdQuery.trim()
        if (q.isBlank()) households.take(15)
        else {
            val qAscii = BanglaUtils.toAsciiDigits(q).lowercase()
            households.filter { hh ->
                hh.customerNumber.toString().contains(qAscii) ||
                    BanglaUtils.formatCustomerId(hh.customerNumber).contains(q) ||
                    hh.name.lowercase().contains(qAscii) ||
                    hh.phone.contains(qAscii)
            }.take(15)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MintSurface,
        topBar = {
            TopAppBar(
                title = { Text("বিলিং ও ক্যাশ মেমো", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("billing_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ফিরে যান", tint = PureWhite)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = EmeraldPrimary,
                    titleContentColor = PureWhite
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Transaction Type Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransactionType.entries.forEach { type ->
                    FilterChip(
                        selected = txType == type,
                        onClick = {
                            txType = type
                            if (type != TransactionType.PAYMENT && rows.isEmpty()) {
                                rows.add(EditableRowState())
                            }
                            if (type == TransactionType.CREDIT && promisedDateMillis == 0L) {
                                promisedDateMillis = System.currentTimeMillis() + 7L * 86_400_000L
                            }
                        },
                        label = { Text(type.labelBn, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Household Selector
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SoftCardBorder, RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (txType == TransactionType.CASH_SALE) "গ্রাহক নির্বাচন (ঐচ্ছিক - আইডি থাকলে দিন)" else "গ্রাহক / বাড়ি নির্বাচন *",
                        style = MaterialTheme.typography.titleMedium
                    )

                    ExposedDropdownMenuBox(
                        expanded = householdDropdownExpanded,
                        onExpandedChange = { householdDropdownExpanded = !householdDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = householdQuery,
                            onValueChange = {
                                householdQuery = it
                                householdDropdownExpanded = true
                            },
                            placeholder = { Text("আইডি (যেমন: ১২৩০) বা নাম লিখুন...") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = householdDropdownExpanded) },
                            singleLine = true,
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = householdDropdownExpanded,
                            onDismissRequest = { householdDropdownExpanded = false }
                        ) {
                            if (txType == TransactionType.CASH_SALE) {
                                DropdownMenuItem(
                                    text = { Text("নগদ ক্রেতা (আইডি ছাড়া)") },
                                    onClick = {
                                        selectedHousehold = null
                                        householdQuery = "নগদ ক্রেতা"
                                        householdDropdownExpanded = false
                                    }
                                )
                            }
                            filteredHouseholds.forEach { hh ->
                                DropdownMenuItem(
                                    text = {
                                        Text("${BanglaUtils.formatCustomerId(hh.customerNumber)} • ${hh.name} (বাকি: ${BanglaUtils.formatTaka(hh.currentDue)})")
                                    },
                                    onClick = {
                                        selectedHousehold = hh
                                        householdQuery = "${BanglaUtils.formatCustomerId(hh.customerNumber)} - ${hh.name}"
                                        householdDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    selectedHousehold?.let { hh ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EmeraldContainer.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("আগের বাকি:", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                BanglaUtils.formatTaka(hh.currentDue),
                                fontWeight = FontWeight.Bold,
                                color = if (hh.currentDue > 0) DangerRed else EmeraldDark
                            )
                        }
                    }
                }
            }

            // Multi-Row Itemized Billing Table (for CREDIT and CASH_SALE)
            if (txType != TransactionType.PAYMENT) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SoftCardBorder, RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("পণ্যের বিবরণ (কেজি / পিস / পাতা)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${BanglaUtils.toBanglaNumber(rows.size)}টি আইটেম",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldDark
                            )
                        }

                        rows.forEachIndexed { idx, row ->
                            BillingLineRowCard(
                                index = idx,
                                row = row,
                                products = products,
                                canDelete = rows.size > 1,
                                onDelete = { rows.removeAt(idx) }
                            )
                        }

                        OutlinedButton(
                            onClick = { rows.add(EditableRowState()) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("add_billing_row_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("+ আরও পণ্য যোগ করুন")
                        }
                    }
                }
            }

            // Calculation, Discount, Paid Amount & Promised Date
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SoftCardBorder, RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (txType != TransactionType.PAYMENT) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = discountText,
                                onValueChange = { discountText = it },
                                label = { Text("ছাড় (Discount ৳)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = paidText,
                                onValueChange = { paidText = it },
                                label = {
                                    Text(if (txType == TransactionType.CASH_SALE) "নগদ গ্রহণ (৳)" else "আংশিক জমা (৳)")
                                },
                                placeholder = {
                                    Text(if (txType == TransactionType.CASH_SALE) BanglaUtils.toBanglaDecimal((subtotal - discount).coerceAtLeast(0.0)) else "০")
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = paidText,
                            onValueChange = { paidText = it },
                            label = { Text("টাকা পেলেন (৳) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("payment_amount_input")
                        )
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("মন্তব্য / নোট (ঐচ্ছিক)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (txType != TransactionType.CASH_SALE) {
                        Text("টাকা দেওয়ার সম্ভাব্য তারিখ:", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val now = System.currentTimeMillis()
                            val presets = listOf(
                                0L to "তারিখ নেই",
                                now to "আজ",
                                (now + 3L * 86_400_000L) to "৩ দিন পর",
                                (now + 7L * 86_400_000L) to "৭ দিন পর",
                                (now + 30L * 86_400_000L) to "১ মাস পর"
                            )
                            items(presets) { (millis, label) ->
                                FilterChip(
                                    selected = (millis == 0L && promisedDateMillis == 0L) ||
                                        (millis > 0L && BanglaUtils.isSameDay(millis, promisedDateMillis)),
                                    onClick = { promisedDateMillis = millis },
                                    label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                            item {
                                OutlinedButton(onClick = { showDatePicker = true }) {
                                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("তারিখ বাছুন", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        if (promisedDateMillis > 0L) {
                            Text(
                                "নির্বাচিত তারিখ: ${BanglaUtils.formatBanglaDate(promisedDateMillis)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldDark
                            )
                        }
                    }

                    HorizontalDivider(color = SoftCardBorder)

                    // Real-time Summary Box
                    if (txType != TransactionType.PAYMENT) {
                        SummaryRow("মোট বিল (Subtotal):", BanglaUtils.formatTaka(subtotal))
                        if (discount > 0.0) {
                            SummaryRow("ছাড়:", "-${BanglaUtils.formatTaka(discount)}")
                        }
                    }
                    if (txType != TransactionType.CASH_SALE) {
                        SummaryRow("আগের বাকি:", BanglaUtils.formatTaka(previousDue))
                    }
                    if (autoPaid > 0.0) {
                        SummaryRow("জমা / নগদ প্রদান:", BanglaUtils.formatTaka(autoPaid))
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EmeraldContainer, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (txType == TransactionType.CASH_SALE) "সর্বমোট বিল:" else "সর্বমোট পাওনা:",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldDark
                            )
                            Text(
                                text = BanglaUtils.formatTaka(grandTotal),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary
                            )
                        }
                    }
                }
            }

            val canSubmit = when (txType) {
                TransactionType.CASH_SALE -> rows.any { it.name.isNotBlank() && it.lineTotal() > 0.0 }
                TransactionType.CREDIT -> selectedHousehold != null && rows.any { it.name.isNotBlank() && it.lineTotal() > 0.0 }
                TransactionType.PAYMENT -> selectedHousehold != null && autoPaid > 0.0
            }

            Button(
                onClick = {
                    val lineItems = if (txType == TransactionType.PAYMENT) emptyList() else {
                        rows.filter { it.name.isNotBlank() && it.qtyValue() > 0.0 }.map {
                            LineItem(
                                productName = it.name.trim(),
                                quantity = it.qtyValue(),
                                unit = it.unit,
                                unitPrice = it.priceValue(),
                                lineTotal = it.lineTotal()
                            )
                        }
                    }
                    val hh = selectedHousehold
                    val tx = ShopTransaction(
                        householdId = hh?.id ?: "",
                        customerNumber = hh?.customerNumber ?: -1L,
                        customerName = hh?.name ?: "নগদ ক্রেতা",
                        customerPhone = hh?.phone ?: "",
                        txType = txType.name,
                        items = lineItems,
                        subtotal = if (txType == TransactionType.PAYMENT) 0.0 else subtotal,
                        discount = if (txType == TransactionType.PAYMENT) 0.0 else discount,
                        previousDue = previousDue,
                        grandTotal = grandTotal,
                        paidAmount = autoPaid,
                        promisedDateMillis = if (txType == TransactionType.CASH_SALE) 0L else promisedDateMillis,
                        note = noteText.trim()
                    )
                    onSubmit(tx)
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_transaction_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("সেভ করুন ও ক্যাশ মেমো দেখুন", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = if (promisedDateMillis > 0L) promisedDateMillis else System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { promisedDateMillis = it }
                        showDatePicker = false
                    }
                ) { Text("ঠিক আছে") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("বাতিল") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BillingLineRowCard(
    index: Int,
    row: EditableRowState,
    products: List<Product>,
    canDelete: Boolean,
    onDelete: () -> Unit
) {
    var productMenuExpanded by remember { mutableStateOf(false) }
    var unitMenuExpanded by remember { mutableStateOf(false) }

    val matchedProducts = remember(products, row.name) {
        val q = row.name.trim().lowercase()
        if (q.isBlank()) products.take(10)
        else products.filter { it.name.lowercase().contains(q) }.take(10)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MintSurface, RoundedCornerShape(14.dp))
            .border(1.dp, SoftCardBorder, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "পণ্য #${BanglaUtils.toBanglaNumber(index + 1)}",
                style = MaterialTheme.typography.labelLarge,
                color = EmeraldDark
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "মোট: ${BanglaUtils.formatTaka(row.lineTotal())}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldPrimary
                )
                if (canDelete) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "সারি মুছুন", tint = DangerRed, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // 1. Product Name (searchable dropdown OR custom input)
        ExposedDropdownMenuBox(
            expanded = productMenuExpanded,
            onExpandedChange = { productMenuExpanded = !productMenuExpanded }
        ) {
            OutlinedTextField(
                value = row.name,
                onValueChange = {
                    row.name = it
                    productMenuExpanded = true
                },
                label = { Text("পণ্যের নাম (বাছুন বা লিখুন)") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productMenuExpanded) },
                singleLine = true,
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryEditable)
                    .fillMaxWidth()
            )
            if (matchedProducts.isNotEmpty()) {
                ExposedDropdownMenu(
                    expanded = productMenuExpanded,
                    onDismissRequest = { productMenuExpanded = false }
                ) {
                    matchedProducts.forEach { prod ->
                        DropdownMenuItem(
                            text = {
                                Text("${prod.name} (${prod.unit} • ${BanglaUtils.formatTaka(prod.sellingPrice)})")
                            },
                            onClick = {
                                row.name = prod.name
                                row.unit = prod.unit
                                row.priceText = prod.sellingPrice.toString().removeSuffix(".0")
                                productMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // 2. Quantity, 3. Unit, 4. Unit Price
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = row.qtyText,
                onValueChange = { row.qtyText = it },
                label = { Text("পরিমাণ") },
                placeholder = { Text("১.৫") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )

            ExposedDropdownMenuBox(
                expanded = unitMenuExpanded,
                onExpandedChange = { unitMenuExpanded = !unitMenuExpanded },
                modifier = Modifier.weight(1.1f)
            ) {
                OutlinedTextField(
                    value = row.unit,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("একক") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitMenuExpanded) },
                    singleLine = true,
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = unitMenuExpanded,
                    onDismissRequest = { unitMenuExpanded = false }
                ) {
                    ProductUnits.all.forEach { u ->
                        DropdownMenuItem(
                            text = { Text(u) },
                            onClick = {
                                row.unit = u
                                unitMenuExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = row.priceText,
                onValueChange = { row.priceText = it },
                label = { Text("দর (৳)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}
