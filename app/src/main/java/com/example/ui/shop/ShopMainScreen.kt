package com.example.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Expense
import com.example.model.Household
import com.example.model.Product
import com.example.model.Shop
import com.example.model.ShopSession
import com.example.model.ShopTransaction
import com.example.model.SubscriptionStatus
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.auth.SubscriptionLockScreen
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MintSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarningBg
import com.example.ui.theme.WarningBorder
import com.example.ui.theme.WarningText
import com.example.util.BanglaUtils

private data class NavTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopMainScreen(
    shop: Shop?,
    session: ShopSession,
    productsState: UiState<List<Product>>,
    householdsState: UiState<List<Household>>,
    transactionsState: UiState<List<ShopTransaction>>,
    expensesState: UiState<List<Expense>>,
    latestVoucher: ShopTransaction?,
    onLogoutShop: () -> Unit,
    onSaveProduct: (Product, () -> Unit) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onImportProductsCsv: (String, (Int) -> Unit) -> Unit,
    onSaveHousehold: (Household, () -> Unit) -> Unit,
    onDeleteHousehold: (Household) -> Unit,
    onImportHouseholdsCsv: (String, (Int) -> Unit) -> Unit,
    onRecordTransaction: (ShopTransaction, (ShopTransaction) -> Unit) -> Unit,
    onDeleteTransaction: (ShopTransaction) -> Unit,
    onAddExpense: (String, Double, String, () -> Unit) -> Unit,
    onUpdateStaffPin: (String) -> Unit,
    onExportJson: ((String) -> Unit) -> Unit,
    onRestoreJson: (String) -> Unit,
    onShowVoucher: (ShopTransaction) -> Unit,
    onDismissVoucher: () -> Unit,
    onNotify: (String) -> Unit
) {
    if (shop == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = EmeraldPrimary)
        }
        return
    }

    val status = shop.subscriptionStatus()
    if (status == SubscriptionStatus.LOCKED_EXPIRED) {
        SubscriptionLockScreen(shop = shop, onSwitchShop = onLogoutShop)
        return
    }

    val tabs = remember(session.role) {
        buildList {
            add(NavTab("ড্যাশবোর্ড", Icons.Default.Dashboard, "nav_dashboard"))
            add(NavTab("পণ্য তালিকা", Icons.Default.Inventory2, "nav_products"))
            add(NavTab("এলাকার খাতা", Icons.Default.HomeWork, "nav_households"))
            if (session.role == UserRole.SHOP_ADMIN) {
                add(NavTab("রিপোর্ট", Icons.Default.Assessment, "nav_reports"))
            }
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var billingTarget by remember { mutableStateOf<Pair<Household?, TransactionType>?>(null) }

    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val households = (householdsState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val expenses = (expensesState as? UiState.Success)?.data.orEmpty()

    if (billingTarget != null) {
        TransactionBillingScreen(
            initialHousehold = billingTarget!!.first,
            initialType = billingTarget!!.second,
            households = households,
            products = products,
            onBack = { billingTarget = null },
            onSubmit = { tx ->
                onRecordTransaction(tx) {
                    billingTarget = null
                }
            }
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 700.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MintSurface,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(shop.shopName, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                                Text(
                                    text = "${shop.shopCode} • ${session.role.labelBn} (${session.deviceName})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite.copy(alpha = 0.9f)
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onLogoutShop,
                                modifier = Modifier.testTag("shop_logout_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "লগআউট", tint = PureWhite)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = EmeraldPrimary,
                            titleContentColor = PureWhite
                        )
                    )
                },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar(containerColor = PureWhite) {
                            tabs.forEachIndexed { idx, tab ->
                                NavigationBarItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { padding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    if (isWideScreen) {
                        NavigationRail(
                            containerColor = PureWhite,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            tabs.forEachIndexed { idx, tab ->
                                NavigationRailItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        // 3-Day Warning Banner
                        if (status == SubscriptionStatus.EXPIRING_SOON) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .background(WarningBg, RoundedCornerShape(14.dp))
                                    .border(1.dp, WarningBorder, RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                                    .testTag("subscription_warning_banner"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = "সতর্কতা", tint = WarningText, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "সতর্কতা: আপনার মাসিক সাবস্ক্রিপশনের মেয়াদ ${BanglaUtils.formatBanglaDate(shop.expiryEpochMillis)} তারিখে শেষ হবে। নিরবচ্ছিন্ন সেবা পেতে পেমেন্ট সম্পন্ন করুন।",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WarningText
                                )
                            }
                        }

                        when (selectedTab.coerceIn(0, tabs.lastIndex)) {
                            0 -> DashboardTab(
                                shop = shop,
                                role = session.role,
                                households = households,
                                transactions = transactions,
                                expenses = expenses,
                                onStartTransaction = { hh, type -> billingTarget = hh to type },
                                onAddExpense = onAddExpense,
                                onViewVoucher = onShowVoucher,
                                onDeleteTransaction = onDeleteTransaction
                            )
                            1 -> ProductCatalogTab(
                                role = session.role,
                                products = products,
                                onSaveProduct = onSaveProduct,
                                onDeleteProduct = onDeleteProduct,
                                onImportCsv = onImportProductsCsv
                            )
                            2 -> HouseholdDirectoryTab(
                                role = session.role,
                                households = households,
                                onSaveHousehold = onSaveHousehold,
                                onDeleteHousehold = onDeleteHousehold,
                                onImportCsv = onImportHouseholdsCsv,
                                onStartTransaction = { hh, type -> billingTarget = hh to type }
                            )
                            3 -> ReportsTab(
                                shop = shop,
                                products = products,
                                households = households,
                                transactions = transactions,
                                expenses = expenses,
                                onUpdateStaffPin = onUpdateStaffPin,
                                onExportJson = onExportJson,
                                onRestoreJson = onRestoreJson,
                                onNotify = onNotify
                            )
                        }
                    }
                }
            }
        }
    }

    if (latestVoucher != null) {
        VoucherDialog(
            shop = shop,
            transaction = latestVoucher,
            onDismiss = onDismissVoucher,
            onNotify = onNotify
        )
    }
}
