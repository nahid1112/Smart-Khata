package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Shop
import com.example.model.SubscriptionStatus
import com.example.model.UiState
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerText
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MintSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftCardBorder
import com.example.ui.theme.WarningBg
import com.example.ui.theme.WarningText
import com.example.util.BanglaUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperAdminScreen(
    shopsState: UiState<List<Shop>>,
    onBack: () -> Unit,
    onCreateShop: (
        shopCode: String,
        shopName: String,
        ownerName: String,
        ownerPhone: String,
        adminPin: String,
        staffPin: String,
        monthlyFee: Long,
        expiryEpochMillis: Long,
        devPhone: String,
        devBkash: String,
        devNagad: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onExtendOneMonth: (Shop) -> Unit,
    onToggleSuspend: (Shop, Boolean) -> Unit,
    onUpdateDevInfo: (List<Shop>, String, String, String, () -> Unit) -> Unit,
    onOpenShop: (Shop) -> Unit
) {
    BackHandler { onBack() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showDevInfoDialog by remember { mutableStateOf(false) }

    val shops = (shopsState as? UiState.Success)?.data.orEmpty()
    val defaultDevPhone = shops.firstOrNull()?.developerPhone ?: "01811009999"
    val defaultDevBkash = shops.firstOrNull()?.developerBkash ?: "01811009999 (পার্সোনাল)"
    val defaultDevNagad = shops.firstOrNull()?.developerNagad ?: "01811009999"

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MintSurface,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("সুপার অ্যাডমিন প্যানেল", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "সফটওয়্যার মালিক / ক্লায়েন্ট দোকান নিয়ন্ত্রণ",
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("super_admin_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ফিরে যান", tint = PureWhite)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showDevInfoDialog = true },
                        modifier = Modifier.testTag("dev_payment_info_button")
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = "পেমেন্ট ও বিকাশ তথ্য", tint = PureWhite)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = EmeraldPrimary,
                    titleContentColor = PureWhite
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = EmeraldPrimary,
                contentColor = PureWhite,
                modifier = Modifier.testTag("create_shop_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("নতুন দোকান যোগ করুন")
            }
        }
    ) { padding ->
        when (shopsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = EmeraldPrimary)
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(shopsState.message, color = DangerRed)
                }
            }
            is UiState.Success -> {
                val activeCount = shops.count { it.subscriptionStatus() == SubscriptionStatus.ACTIVE }
                val expiringCount = shops.count { it.subscriptionStatus() == SubscriptionStatus.EXPIRING_SOON }
                val lockedCount = shops.count { it.subscriptionStatus() == SubscriptionStatus.LOCKED_EXPIRED }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatPill("মোট: ${BanglaUtils.toBanglaNumber(shops.size)}", EmeraldContainer, EmeraldDark, Modifier.weight(1f))
                            StatPill("সক্রিয়: ${BanglaUtils.toBanglaNumber(activeCount)}", EmeraldContainer, EmeraldDark, Modifier.weight(1f))
                            StatPill("প্রায় শেষ: ${BanglaUtils.toBanglaNumber(expiringCount)}", WarningBg, WarningText, Modifier.weight(1f))
                            StatPill("বন্ধ: ${BanglaUtils.toBanglaNumber(lockedCount)}", DangerBg, DangerText, Modifier.weight(1f))
                        }
                    }

                    items(shops, key = { it.shopCode }) { shop ->
                        val status = shop.subscriptionStatus()
                        val (badgeBg, badgeText, statusLabel) = when (status) {
                            SubscriptionStatus.ACTIVE -> Triple(EmeraldContainer, EmeraldDark, "সক্রিয় (Active)")
                            SubscriptionStatus.EXPIRING_SOON -> Triple(WarningBg, WarningText, "মেয়াদ প্রায় শেষ")
                            SubscriptionStatus.LOCKED_EXPIRED -> Triple(DangerBg, DangerText, "বন্ধ / মেয়াদোত্তীর্ণ")
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, SoftCardBorder, RoundedCornerShape(18.dp)),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Store, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(shop.shopName, style = MaterialTheme.typography.titleMedium)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "কোড: ${shop.shopCode} • মালিক: ${shop.ownerName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "ফোন: ${BanglaUtils.toBanglaDigits(shop.ownerPhone)} • মাসিক ফি: ${BanglaUtils.formatTaka(shop.monthlyFee)}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = "মেয়াদ শেষ: ${BanglaUtils.formatBanglaDate(shop.expiryEpochMillis)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (status == SubscriptionStatus.LOCKED_EXPIRED) DangerRed else EmeraldDark
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = badgeBg
                                    ) {
                                        Text(
                                            text = statusLabel,
                                            color = badgeText,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onExtendOneMonth(shop) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("extend_shop_${shop.shopCode}"),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.EventRepeat, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("+ ১ মাস বাড়ান", style = MaterialTheme.typography.labelMedium)
                                    }

                                    val isCurrentlyLocked = shop.suspended
                                    OutlinedButton(
                                        onClick = { onToggleSuspend(shop, !isCurrentlyLocked) },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = if (isCurrentlyLocked) EmeraldPrimary else DangerRed
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("toggle_suspend_${shop.shopCode}"),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            if (isCurrentlyLocked) Icons.Default.CheckCircle else Icons.Default.Block,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            if (isCurrentlyLocked) "সক্রিয় করুন" else "সাময়িক বন্ধ",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                TextButton(
                                    onClick = { onOpenShop(shop) },
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("দোকানের খাতায় ঢুকুন")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateClientShopDialog(
            defaultDevPhone = defaultDevPhone,
            defaultDevBkash = defaultDevBkash,
            defaultDevNagad = defaultDevNagad,
            onDismiss = { showCreateDialog = false },
            onCreate = { code, name, owner, phone, adminPin, staffPin, fee, expiryMillis ->
                onCreateShop(
                    code, name, owner, phone, adminPin, staffPin, fee, expiryMillis,
                    defaultDevPhone, defaultDevBkash, defaultDevNagad
                ) {
                    showCreateDialog = false
                }
            }
        )
    }

    if (showDevInfoDialog) {
        DeveloperPaymentInfoDialog(
            initialPhone = defaultDevPhone,
            initialBkash = defaultDevBkash,
            initialNagad = defaultDevNagad,
            onDismiss = { showDevInfoDialog = false },
            onSave = { phone, bkash, nagad ->
                onUpdateDevInfo(shops, phone, bkash, nagad) {
                    showDevInfoDialog = false
                }
            }
        )
    }
}

@Composable
private fun StatPill(
    text: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(bg, RoundedCornerShape(12.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CreateClientShopDialog(
    defaultDevPhone: String,
    defaultDevBkash: String,
    defaultDevNagad: String,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, String, String, Long, Long) -> Unit
) {
    var shopName by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf("") }
    var ownerPhone by remember { mutableStateOf("") }
    var shopCode by remember { mutableStateOf("SHOP-${(1050..9900).random()}") }
    var adminPin by remember { mutableStateOf("1234") }
    var staffPin by remember { mutableStateOf("1111") }
    var monthlyFeeText by remember { mutableStateOf("500") }
    var durationDays by remember { mutableIntStateOf(30) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন ক্লায়েন্ট দোকান যোগ করুন") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it },
                    label = { Text("দোকানের নাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("মালিকের নাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ownerPhone,
                    onValueChange = { ownerPhone = it },
                    label = { Text("মালিকের মোবাইল নম্বর") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = shopCode,
                    onValueChange = { shopCode = it.uppercase() },
                    label = { Text("ইউনিক শপ কোড *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = adminPin,
                        onValueChange = { adminPin = it },
                        label = { Text("মালিক পিন") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = staffPin,
                        onValueChange = { staffPin = it },
                        label = { Text("স্টাফ পিন") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = monthlyFeeText,
                    onValueChange = { monthlyFeeText = it },
                    label = { Text("মাসিক ফি (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("মেয়াদ নির্বাচন করুন:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30 to "৩০ দিন", 90 to "৩ মাস", 365 to "১ বছর", -1 to "মেয়াদোত্তীর্ণ").forEach { (days, label) ->
                        FilterChip(
                            selected = durationDays == days,
                            onClick = { durationDays = days },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val fee = BanglaUtils.parseDoubleInput(monthlyFeeText).toLong().coerceAtLeast(0L)
                    val expiry = System.currentTimeMillis() + durationDays.toLong() * 86_400_000L
                    onCreate(shopCode, shopName, ownerName, ownerPhone, adminPin, staffPin, fee, expiry)
                }
            ) {
                Text("তৈরি করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
private fun DeveloperPaymentInfoDialog(
    initialPhone: String,
    initialBkash: String,
    initialNagad: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var phone by remember { mutableStateOf(initialPhone) }
    var bkash by remember { mutableStateOf(initialBkash) }
    var nagad by remember { mutableStateOf(initialNagad) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ডেভেলপার যোগাযোগ ও পেমেন্ট তথ্য") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "সাবস্ক্রিপশনের মেয়াদ শেষ হলে লক স্ক্রিনে এই নম্বরগুলো দেখাবে:",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("ডেভেলপার ফোন নম্বর") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bkash,
                    onValueChange = { bkash = it },
                    label = { Text("বিকাশ (bKash) নম্বর") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nagad,
                    onValueChange = { nagad = it },
                    label = { Text("নগদ (Nagad) নম্বর") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(phone, bkash, nagad) }) {
                Text("সেভ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
