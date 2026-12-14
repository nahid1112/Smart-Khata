package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DemoSeedData
import com.example.data.KhataRepository
import com.example.data.SessionPreferences
import com.example.model.Expense
import com.example.model.Household
import com.example.model.Product
import com.example.model.Shop
import com.example.model.ShopSession
import com.example.model.ShopTransaction
import com.example.model.UiState
import com.example.model.UserRole
import com.example.util.BanglaUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class KhataViewModel(
    private val repository: KhataRepository,
    private val sessionPreferences: SessionPreferences,
    private val currentUserId: String,
    initialInviteShopCode: String? = null
) : ViewModel() {

    val isCloudMode: Boolean get() = repository.isCloudMode

    private val _session = MutableStateFlow<ShopSession?>(null)
    val session: StateFlow<ShopSession?> = _session.asStateFlow()

    private val _superAdminUnlocked = MutableStateFlow(false)
    val superAdminUnlocked: StateFlow<Boolean> = _superAdminUnlocked.asStateFlow()

    private val _prefilledShopCode = MutableStateFlow(initialInviteShopCode?.trim()?.uppercase().orEmpty())
    val prefilledShopCode: StateFlow<String> = _prefilledShopCode.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _latestVoucher = MutableStateFlow<ShopTransaction?>(null)
    val latestVoucher: StateFlow<ShopTransaction?> = _latestVoucher.asStateFlow()

    private var lastSyncedMemberCount = 0

    init {
        viewModelScope.launch {
            if (repository.isCloudMode) {
                repository.ensureDemoSeededIfEmpty()
            }
        }
        viewModelScope.launch {
            sessionPreferences.savedSession.collect { saved ->
                if (_session.value == null && saved != null && _prefilledShopCode.value.isBlank()) {
                    _session.value = saved
                }
            }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(tag: String, fallbackMsg: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(tag, fallbackMsg, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackMsg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val shopsState: StateFlow<UiState<List<Shop>>> =
        repository.observeShops().toUiStateFlow("KhataVM", "দোকানের তালিকা লোড করা যায়নি")

    val activeShop: StateFlow<Shop?> = _session
        .flatMapLatest { sess ->
            if (sess == null) flowOf(null) else repository.observeShop(sess.shopCode)
        }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w("KhataVM", "Error observing active shop", error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val productsState: StateFlow<UiState<List<Product>>> = _session
        .flatMapLatest { sess ->
            if (sess == null) flowOf(emptyList()) else repository.observeProducts(sess.shopCode)
        }
        .toUiStateFlow("KhataVM", "পণ্যের তালিকা লোড করা যায়নি")

    val householdsState: StateFlow<UiState<List<Household>>> = _session
        .flatMapLatest { sess ->
            if (sess == null) flowOf(emptyList()) else repository.observeHouseholds(sess.shopCode)
        }
        .toUiStateFlow("KhataVM", "গ্রাহক তালিকা লোড করা যায়নি")

    val transactionsState: StateFlow<UiState<List<ShopTransaction>>> = _session
        .flatMapLatest { sess ->
            if (sess == null) flowOf(emptyList()) else repository.observeTransactions(sess.shopCode)
        }
        .toUiStateFlow("KhataVM", "লেনদেনের তালিকা লোড করা যায়নি")

    val expensesState: StateFlow<UiState<List<Expense>>> = _session
        .flatMapLatest { sess ->
            if (sess == null) flowOf(emptyList()) else repository.observeExpenses(sess.shopCode)
        }
        .toUiStateFlow("KhataVM", "খরচের তালিকা লোড করা যায়নি")

    init {
        viewModelScope.launch {
            combine(activeShop, _session) { shop, sess -> shop to sess }
                .collect { (shop, sess) ->
                    if (shop != null && sess?.role == UserRole.SHOP_ADMIN && shop.memberUids.size > lastSyncedMemberCount) {
                        lastSyncedMemberCount = shop.memberUids.size
                        repository.syncMembersToSubcollections(shop)
                    }
                }
        }
    }

    fun setPrefilledShopCode(code: String) {
        _prefilledShopCode.value = code.trim().uppercase()
    }

    fun clearMessage() {
        _message.value = null
    }

    fun showMessage(msg: String) {
        _message.value = msg
    }

    fun dismissVoucher() {
        _latestVoucher.value = null
    }

    fun showVoucher(tx: ShopTransaction) {
        _latestVoucher.value = tx
    }

    fun unlockSuperAdmin(pin: String): Boolean {
        val clean = BanglaUtils.toAsciiDigits(pin).trim()
        return if (clean == DemoSeedData.DEFAULT_SUPER_ADMIN_PIN) {
            _superAdminUnlocked.value = true
            true
        } else {
            _message.value = "ভুল সুপার অ্যাডমিন পিন!"
            false
        }
    }

    fun closeSuperAdmin() {
        _superAdminUnlocked.value = false
    }

    fun loginToShop(shopCode: String, pin: String, deviceName: String, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.authenticateShop(shopCode, pin, deviceName)
            result.onSuccess { sess ->
                _session.value = sess
                sessionPreferences.saveSession(sess)
                _superAdminUnlocked.value = false
            }.onFailure { err ->
                val msg = err.message ?: "লগইন ব্যর্থ হয়েছে"
                _message.value = msg
                onError(msg)
            }
        }
    }

    fun enterShopAsSuperAdmin(shop: Shop) {
        viewModelScope.launch {
            val sess = ShopSession(shopCode = shop.shopCode, role = UserRole.SHOP_ADMIN, deviceName = "সুপার অ্যাডমিন")
            _session.value = sess
            sessionPreferences.saveSession(sess)
            _superAdminUnlocked.value = false
        }
    }

    fun logoutShop() {
        viewModelScope.launch {
            _session.value = null
            sessionPreferences.saveSession(null)
        }
    }

    fun createShop(
        shopCode: String,
        shopName: String,
        ownerName: String,
        ownerPhone: String,
        adminPin: String,
        staffPin: String,
        monthlyFee: Long,
        expiryEpochMillis: Long,
        developerPhone: String,
        developerBkash: String,
        developerNagad: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            repository.createShop(
                shopCode, shopName, ownerName, ownerPhone, adminPin, staffPin,
                monthlyFee, expiryEpochMillis, developerPhone, developerBkash, developerNagad
            ).onSuccess {
                _message.value = "নতুন দোকান সফলভাবে যোগ হয়েছে"
                onSuccess()
            }.onFailure {
                _message.value = it.message ?: "দোকান তৈরি করা যায়নি"
            }
        }
    }

    fun extendShopOneMonth(shop: Shop) {
        viewModelScope.launch {
            repository.extendShopOneMonth(shop).onSuccess {
                _message.value = "${shop.shopName} — মেয়াদ ১ মাস বাড়ানো হয়েছে"
            }.onFailure {
                _message.value = it.message ?: "মেয়াদ বাড়ানো যায়নি"
            }
        }
    }

    fun toggleShopSuspended(shop: Shop, suspend: Boolean) {
        viewModelScope.launch {
            repository.toggleShopSuspended(shop, suspend).onSuccess {
                _message.value = if (suspend) "${shop.shopName} সাময়িক বন্ধ করা হয়েছে" else "${shop.shopName} সক্রিয় করা হয়েছে"
            }.onFailure {
                _message.value = it.message ?: "অবস্থা পরিবর্তন করা যায়নি"
            }
        }
    }

    fun updateDeveloperPaymentInfo(
        shops: List<Shop>,
        developerPhone: String,
        developerBkash: String,
        developerNagad: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            repository.updateDeveloperPaymentInfo(shops, developerPhone, developerBkash, developerNagad)
                .onSuccess {
                    _message.value = "ডেভেলপার যোগাযোগ ও পেমেন্ট তথ্য সেভ হয়েছে"
                    onSuccess()
                }.onFailure {
                    _message.value = it.message ?: "আপডেট ব্যর্থ হয়েছে"
                }
        }
    }

    fun updateStaffJointPin(newPin: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.updateStaffJointPin(shop, newPin).onSuccess {
                _message.value = "স্টাফ জয়েন্ট পিন আপডেট হয়েছে"
            }.onFailure {
                _message.value = it.message ?: "পিন পরিবর্তন করা যায়নি"
            }
        }
    }

    fun saveProduct(product: Product, onSuccess: () -> Unit = {}) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.saveProduct(shop, product).onSuccess {
                _message.value = "পণ্য সফলভাবে সেভ হয়েছে"
                onSuccess()
            }.onFailure {
                _message.value = it.message ?: "পণ্য সেভ করা যায়নি"
            }
        }
    }

    fun deleteProduct(product: Product) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.deleteProduct(shop.shopCode, product.id).onSuccess {
                _message.value = "${product.name} মুছে ফেলা হয়েছে"
            }.onFailure {
                _message.value = it.message ?: "মুছে ফেলা যায়নি"
            }
        }
    }

    fun importProductsCsv(csvText: String, onSuccess: (Int) -> Unit = {}) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.importProductsCsv(shop, csvText).onSuccess { count ->
                _message.value = "${BanglaUtils.toBanglaNumber(count)}টি পণ্য ইম্পোর্ট হয়েছে"
                onSuccess(count)
            }.onFailure {
                _message.value = it.message ?: "CSV ইম্পোর্ট ব্যর্থ হয়েছে"
            }
        }
    }

    fun saveHousehold(household: Household, onSuccess: () -> Unit = {}) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.saveHousehold(shop, household).onSuccess {
                _message.value = "গ্রাহক (${household.name}) সেভ হয়েছে"
                onSuccess()
            }.onFailure {
                _message.value = it.message ?: "গ্রাহক সেভ করা যায়নি"
            }
        }
    }

    fun deleteHousehold(household: Household) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.deleteHousehold(shop.shopCode, household.id).onSuccess {
                _message.value = "গ্রাহক মুছে ফেলা হয়েছে"
            }.onFailure {
                _message.value = it.message ?: "মুছে ফেলা যায়নি"
            }
        }
    }

    fun importHouseholdsCsv(csvText: String, onSuccess: (Int) -> Unit = {}) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.importHouseholdsCsv(shop, csvText).onSuccess { count ->
                _message.value = "${BanglaUtils.toBanglaNumber(count)}জন গ্রাহক ইম্পোর্ট হয়েছে"
                onSuccess(count)
            }.onFailure {
                _message.value = it.message ?: "CSV ইম্পোর্ট ব্যর্থ হয়েছে"
            }
        }
    }

    fun recordTransaction(transaction: ShopTransaction, onRecorded: (ShopTransaction) -> Unit = {}) {
        val shop = activeShop.value ?: return
        val device = _session.value?.deviceName ?: "দোকান"
        viewModelScope.launch {
            val enriched = transaction.copy(staffName = device)
            repository.recordTransaction(shop, enriched).onSuccess { saved ->
                _latestVoucher.value = saved
                _message.value = "হিসাব সংরক্ষণ ও মেমো তৈরি হয়েছে"
                onRecorded(saved)
            }.onFailure {
                _message.value = it.message ?: "হিসাব সেভ করা যায়নি"
            }
        }
    }

    fun deleteTransaction(transaction: ShopTransaction) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.deleteTransaction(shop, transaction).onSuccess {
                _message.value = "এন্ট্রি মুছে ফেলা হয়েছে"
            }.onFailure {
                _message.value = it.message ?: "এন্ট্রি মোছা যায়নি"
            }
        }
    }

    fun addExpense(title: String, amount: Double, note: String, onSuccess: () -> Unit = {}) {
        val shop = activeShop.value ?: return
        val device = _session.value?.deviceName ?: "দোকান"
        viewModelScope.launch {
            repository.addExpense(shop, title, amount, device, note).onSuccess {
                _message.value = "খরচ সেভ হয়েছে"
                onSuccess()
            }.onFailure {
                _message.value = it.message ?: "খরচ সেভ করা যায়নি"
            }
        }
    }

    fun deleteExpense(expense: Expense) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.deleteExpense(shop.shopCode, expense.id).onSuccess {
                _message.value = "খরচ মুছে ফেলা হয়েছে"
            }
        }
    }

    fun exportShopJson(onReady: (String) -> Unit) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.exportShopJson(shop.shopCode).onSuccess(onReady).onFailure {
                _message.value = it.message ?: "ব্যাকআপ তৈরি করা যায়নি"
            }
        }
    }

    fun restoreShopJson(jsonString: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.restoreShopJson(shop, jsonString).onSuccess { count ->
                _message.value = "${BanglaUtils.toBanglaNumber(count)}টি রেকর্ড রিস্টোর হয়েছে"
            }.onFailure {
                _message.value = it.message ?: "রিস্টোর ব্যর্থ হয়েছে"
            }
        }
    }
}
