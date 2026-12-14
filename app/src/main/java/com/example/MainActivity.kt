package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.DemoKhataRepository
import com.example.data.FirestoreKhataRepository
import com.example.data.FirestoreProvider
import com.example.data.SessionPreferences
import com.example.ui.KhataViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.ShopLoginScreen
import com.example.ui.auth.SuperAdminScreen
import com.example.ui.auth.signOut
import com.example.ui.shop.ShopMainScreen
import com.example.ui.theme.BusinessKhataTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var inviteShopCodeState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        inviteShopCodeState = extractInviteShopCode(intent)

        setContent {
            BusinessKhataTheme {
                AppContent(inviteShopCode = inviteShopCodeState)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractInviteShopCode(intent)?.let { code ->
            inviteShopCodeState = code
        }
    }

    private fun extractInviteShopCode(intent: Intent?): String? {
        return intent?.data?.getQueryParameter("shop")
            ?.trim()
            ?.uppercase()
            ?.takeIf { it.isNotBlank() }
    }
}

@Composable
fun AppContent(inviteShopCode: String?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val sessionPreferences = remember(context) { SessionPreferences(context.applicationContext) }
    val isDemoMode by sessionPreferences.isDemoMode.collectAsStateWithLifecycle(initialValue = false)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null && !isDemoMode) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onEnterDemoMode = {
                scope.launch { sessionPreferences.setDemoMode(true) }
            }
        )
    } else {
        val sessionKey = if (user != null) "cloud_${user.uid}" else "local_demo"
        key(sessionKey) {
            val viewModel: KhataViewModel = viewModel(
                key = sessionKey,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val prefs = SessionPreferences(app)
                        val repo = if (user != null) {
                            FirestoreKhataRepository(FirestoreProvider.getInstance(app))
                        } else {
                            DemoKhataRepository()
                        }
                        KhataViewModel(
                            repository = repo,
                            sessionPreferences = prefs,
                            currentUserId = user?.uid ?: "demo_local_user",
                            initialInviteShopCode = inviteShopCode
                        )
                    }
                }
            )

            LaunchedEffect(inviteShopCode) {
                if (!inviteShopCode.isNullOrBlank()) {
                    viewModel.setPrefilledShopCode(inviteShopCode)
                }
            }

            AuthenticatedKhataFlow(
                viewModel = viewModel,
                onSignOutAccount = {
                    viewModel.logoutShop()
                    if (user != null) {
                        signOut(credentialManager, scope) {
                            currentUser = null
                        }
                    } else {
                        scope.launch { sessionPreferences.setDemoMode(false) }
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedKhataFlow(
    viewModel: KhataViewModel,
    onSignOutAccount: () -> Unit
) {
    val shopsState by viewModel.shopsState.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val activeShop by viewModel.activeShop.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val householdsState by viewModel.householdsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val superAdminUnlocked by viewModel.superAdminUnlocked.collectAsStateWithLifecycle()
    val prefilledShopCode by viewModel.prefilledShopCode.collectAsStateWithLifecycle()
    val latestVoucher by viewModel.latestVoucher.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        val msg = message
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            superAdminUnlocked -> {
                SuperAdminScreen(
                    shopsState = shopsState,
                    onBack = viewModel::closeSuperAdmin,
                    onCreateShop = viewModel::createShop,
                    onExtendOneMonth = viewModel::extendShopOneMonth,
                    onToggleSuspend = viewModel::toggleShopSuspended,
                    onUpdateDevInfo = viewModel::updateDeveloperPaymentInfo,
                    onOpenShop = viewModel::enterShopAsSuperAdmin
                )
            }
            session == null -> {
                ShopLoginScreen(
                    isCloudMode = viewModel.isCloudMode,
                    prefilledShopCode = prefilledShopCode,
                    onLogin = { code, pin, device ->
                        viewModel.loginToShop(code, pin, device)
                    },
                    onUnlockSuperAdmin = viewModel::unlockSuperAdmin,
                    onSignOutAccount = onSignOutAccount
                )
            }
            else -> {
                ShopMainScreen(
                    shop = activeShop,
                    session = session!!,
                    productsState = productsState,
                    householdsState = householdsState,
                    transactionsState = transactionsState,
                    expensesState = expensesState,
                    latestVoucher = latestVoucher,
                    onLogoutShop = viewModel::logoutShop,
                    onSaveProduct = viewModel::saveProduct,
                    onDeleteProduct = viewModel::deleteProduct,
                    onImportProductsCsv = viewModel::importProductsCsv,
                    onSaveHousehold = viewModel::saveHousehold,
                    onDeleteHousehold = viewModel::deleteHousehold,
                    onImportHouseholdsCsv = viewModel::importHouseholdsCsv,
                    onRecordTransaction = viewModel::recordTransaction,
                    onDeleteTransaction = viewModel::deleteTransaction,
                    onAddExpense = viewModel::addExpense,
                    onUpdateStaffPin = viewModel::updateStaffJointPin,
                    onExportJson = viewModel::exportShopJson,
                    onRestoreJson = viewModel::restoreShopJson,
                    onShowVoucher = viewModel::showVoucher,
                    onDismissVoucher = viewModel::dismissVoucher,
                    onNotify = viewModel::showMessage
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(bottom = 16.dp)
        )
    }
}
