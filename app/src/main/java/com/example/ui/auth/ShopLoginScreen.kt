package com.example.ui.auth

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.DemoSeedData
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MintSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftCardBorder

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShopLoginScreen(
    isCloudMode: Boolean,
    prefilledShopCode: String,
    onLogin: (shopCode: String, pin: String, deviceName: String) -> Unit,
    onUnlockSuperAdmin: (pin: String) -> Boolean,
    onSignOutAccount: () -> Unit
) {
    var isStaffLogin by remember { mutableStateOf(prefilledShopCode.isNotBlank()) }
    var shopCode by remember { mutableStateOf(prefilledShopCode.ifBlank { DemoSeedData.ACTIVE_SHOP_CODE }) }
    var pin by remember { mutableStateOf("1234") }
    var deviceName by remember { mutableStateOf("কাউন্টার-১") }
    var showSuperAdminDialog by remember { mutableStateOf(false) }
    var superAdminPin by remember { mutableStateOf("") }
    var superAdminError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(prefilledShopCode) {
        if (prefilledShopCode.isNotBlank()) {
            shopCode = prefilledShopCode
            isStaffLogin = true
            pin = ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MintSurface)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = EmeraldContainer
                ) {
                    Text(
                        text = if (isCloudMode) "☁️ ক্লাউড সিঙ্ক চালু" else "🧪 লোকাল ডেমো মোড",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldDark,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Secret/Protected Super Admin entry button
                    IconButton(
                        onClick = {
                            superAdminPin = ""
                            superAdminError = null
                            showSuperAdminDialog = true
                        },
                        modifier = Modifier.testTag("super_admin_secret_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = "সুপার অ্যাডমিন প্যানেল",
                            tint = EmeraldPrimary
                        )
                    }
                    IconButton(
                        onClick = onSignOutAccount,
                        modifier = Modifier.testTag("account_logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "অ্যাকাউন্ট লগআউট",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Long-pressable header logo also opens Super Admin PIN dialog
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(EmeraldPrimary)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                superAdminPin = ""
                                superAdminError = null
                                showSuperAdminDialog = true
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Store,
                        contentDescription = "ব্যবসার খাতা",
                        tint = PureWhite,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "ব্যবসার খাতা — দোকান লগইন",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EmeraldDark
                )
                Text(
                    text = "দোকানের কোড ও পিন দিয়ে খাতা খুলুন",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SoftCardBorder, RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilterChip(
                                selected = !isStaffLogin,
                                onClick = {
                                    isStaffLogin = false
                                    pin = "1234"
                                },
                                label = { Text("দোকান মালিক") },
                                leadingIcon = {
                                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("role_shop_admin_chip")
                            )
                            FilterChip(
                                selected = isStaffLogin,
                                onClick = {
                                    isStaffLogin = true
                                    pin = "1111"
                                },
                                label = { Text("স্টাফ লগইন") },
                                leadingIcon = {
                                    Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("role_staff_chip")
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = shopCode,
                            onValueChange = { shopCode = it.uppercase() },
                            label = { Text("দোকানের কোড (Shop Code)") },
                            placeholder = { Text("যেমন: SHOP-1024") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Store, contentDescription = null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("shop_code_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it },
                            label = {
                                Text(if (isStaffLogin) "স্টাফ জয়েন্ট পিন (Staff PIN)" else "দোকান মালিক পিন (Admin PIN)")
                            },
                            placeholder = { Text(if (isStaffLogin) "যেমন: 1111" else "যেমন: 1234") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("shop_pin_input")
                        )

                        if (isStaffLogin) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = deviceName,
                                onValueChange = { deviceName = it },
                                label = { Text("স্টাফ / ডিভাইসের নাম") },
                                placeholder = { Text("যেমন: কাউন্টার-১, মাঠকর্মী") },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("staff_device_name_input")
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = { onLogin(shopCode, pin, if (isStaffLogin) deviceName else "দোকান মালিক") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("shop_login_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = "খাতা খুলুন",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Demo quick-fill helper cards
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = EmeraldContainer.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "দ্রুত ডেমো পরীক্ষার জন্য ট্যাপ করুন:",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldDark
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AssistChip(
                                onClick = {
                                    shopCode = DemoSeedData.ACTIVE_SHOP_CODE
                                    pin = if (isStaffLogin) "1111" else "1234"
                                },
                                label = { Text("SHOP-1024 (সক্রিয়)", fontWeight = FontWeight.SemiBold) },
                                colors = AssistChipDefaults.assistChipColors(containerColor = PureWhite),
                                modifier = Modifier.weight(1f)
                            )
                            AssistChip(
                                onClick = {
                                    shopCode = DemoSeedData.EXPIRED_SHOP_CODE
                                    pin = if (isStaffLogin) "1111" else "1234"
                                },
                                label = { Text("SHOP-2050 (মেয়াদোত্তীর্ণ)", color = DangerRed, fontWeight = FontWeight.SemiBold) },
                                colors = AssistChipDefaults.assistChipColors(containerColor = DangerBg),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "মালিক পিন: ১২৩৪ • স্টাফ পিন: ১১১১ • সুপার অ্যাডমিন (উপরে ডানে): ৯৯৯৯",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showSuperAdminDialog) {
        AlertDialog(
            onDismissRequest = { showSuperAdminDialog = false },
            title = { Text("সুপার অ্যাডমিন প্যানেল") },
            text = {
                Column {
                    Text(
                        text = "সফটওয়্যার মালিক / ডেভেলপার মাস্টার পিন দিন (ডেমো পিন: ৯৯৯৯):",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = superAdminPin,
                        onValueChange = { superAdminPin = it },
                        label = { Text("মাস্টার পিন") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("super_admin_pin_input")
                    )
                    if (!superAdminError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(superAdminError!!, color = DangerRed, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onUnlockSuperAdmin(superAdminPin)) {
                            showSuperAdminDialog = false
                        } else {
                            superAdminError = "ভুল মাস্টার পিন!"
                        }
                    },
                    modifier = Modifier.testTag("super_admin_unlock_button")
                ) {
                    Text("প্রবেশ করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSuperAdminDialog = false }) {
                    Text("বাতিল")
                }
            }
        )
    }
}
