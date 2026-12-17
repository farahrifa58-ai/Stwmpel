package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApprovalReceipt
import com.example.data.Customer
import com.example.data.LocalPreferences
import com.example.data.LoyaltyRepository
import com.example.data.StampLog
import com.example.data.StampRequest
import com.example.data.StoreSettings
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class LoyaltyViewModel(
    private val repository: LoyaltyRepository,
    private val localPrefs: LocalPreferences,
    private val currentUserId: String
) : ViewModel() {

    val lastWhatsapp: StateFlow<String> = localPrefs.lastWhatsappFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), "")

    val lastCustomerName: StateFlow<String> = localPrefs.lastCustomerNameFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), "")

    val sellerPin: StateFlow<String> = localPrefs.sellerPinFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            LocalPreferences.DEFAULT_SELLER_PIN
        )

    val storeSettings: StateFlow<StoreSettings> = repository.observeStoreSettings()
        .catch { error ->
            if (isPureCancellation(error)) throw error
            Log.w(TAG, "Failed observing store settings", error)
            emit(StoreSettings())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), StoreSettings())

    val customerCardsState: StateFlow<UiState<List<Customer>>> =
        repository.observeCustomerByUser(currentUserId)
            .map<List<Customer>, UiState<List<Customer>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreStreamError(error, "Gagal memuat data kartu")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val activeCustomer: StateFlow<Customer?> = combine(customerCardsState, lastWhatsapp) { state, savedWa ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.whatsapp == savedWa } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val customerRequestsState: StateFlow<UiState<List<StampRequest>>> =
        repository.observeCustomerRequests(currentUserId)
            .map<List<StampRequest>, UiState<List<StampRequest>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreStreamError(error, "Gagal memuat riwayat pengajuan")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val customerLogsState: StateFlow<UiState<List<StampLog>>> =
        repository.observeCustomerLogs(currentUserId)
            .map<List<StampLog>, UiState<List<StampLog>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreStreamError(error, "Gagal memuat riwayat cap")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val _isAdminUnlocked = MutableStateFlow(false)
    val isAdminUnlocked: StateFlow<Boolean> = _isAdminUnlocked.asStateFlow()

    private val _isFirestoreAdmin = MutableStateFlow<Boolean?>(null)
    val isFirestoreAdmin: StateFlow<Boolean?> = _isFirestoreAdmin.asStateFlow()

    // Safe admin streams gated by both PIN unlock and verified Firestore admin role
    val adminPendingRequests: StateFlow<UiState<List<StampRequest>>> =
        observeAdminStream(repository.observePendingRequests(), "Gagal memuat antrean pending")

    val adminAllCustomers: StateFlow<UiState<List<Customer>>> =
        observeAdminStream(repository.observeAllCustomers(), "Gagal memuat daftar pelanggan")

    val adminAllLogs: StateFlow<UiState<List<StampLog>>> =
        observeAdminStream(repository.observeAllLogs(), "Gagal memuat log cap")

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _latestReceipt = MutableStateFlow<ApprovalReceipt?>(null)
    val latestReceipt: StateFlow<ApprovalReceipt?> = _latestReceipt.asStateFlow()

    init {
        refreshAdminPrivilege()
    }

    fun refreshAdminPrivilege() {
        viewModelScope.launch {
            _isFirestoreAdmin.value = repository.isCurrentUserAdmin()
        }
    }

    fun unlockAdminWithPin(enteredPin: String): Boolean {
        val valid = enteredPin == sellerPin.value
        if (valid) {
            _isAdminUnlocked.value = true
            refreshAdminPrivilege()
        } else {
            _feedbackMessage.value = "PIN Penjual salah. Silakan coba lagi."
        }
        return valid
    }

    fun lockAdmin() {
        _isAdminUnlocked.value = false
    }

    fun updateSellerPin(newPin: String) {
        val clean = newPin.trim()
        if (clean.length < 4 || clean.length > 8 || !clean.all { it.isDigit() }) {
            _feedbackMessage.value = "PIN harus berupa 4–8 digit angka."
            return
        }
        viewModelScope.launch {
            localPrefs.saveSellerPin(clean)
            _feedbackMessage.value = "PIN Penjual berhasil diperbarui."
        }
    }

    fun submitNewCustomerRegistration(name: String, rawWhatsapp: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.submitNewRegisterRequest(name, rawWhatsapp)
            _isSubmitting.value = false
            result.onSuccess { normalizedWa ->
                localPrefs.saveCustomerIdentity(normalizedWa, name.trim())
                _feedbackMessage.value = "Pendaftaran terkirim! Tunjukkan ke kasir untuk verifikasi +1 cap."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal mengirim pendaftaran."
            }
        }
    }

    fun submitAddStamp(customer: Customer) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.submitAddStampRequest(customer)
            _isSubmitting.value = false
            result.onSuccess {
                localPrefs.saveCustomerIdentity(customer.whatsapp, customer.name)
                _feedbackMessage.value = "Pengajuan +1 cap terkirim! Menunggu persetujuan penjual."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal mengajukan +1 cap."
            }
        }
    }

    fun switchCustomerProfile() {
        viewModelScope.launch {
            localPrefs.clearCustomerIdentity()
        }
    }

    fun approveRequest(request: StampRequest) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.approveStampRequest(request)
            _isSubmitting.value = false
            result.onSuccess { receipt ->
                _latestReceipt.value = receipt
                _feedbackMessage.value = "Cap disetujui! ${receipt.customerName} kini ${receipt.stampAfter}/${Customer.MAX_STAMPS} cap."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyetujui pengajuan."
            }
        }
    }

    fun rejectRequest(request: StampRequest) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.rejectStampRequest(request)
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessage.value = "Pengajuan dari ${request.customerName} ditolak."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menolak pengajuan."
            }
        }
    }

    fun claimReward(customer: Customer) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.claimRewardAndReset(customer)
            _isSubmitting.value = false
            result.onSuccess { receipt ->
                _latestReceipt.value = receipt
                _feedbackMessage.value = "Hadiah diklaim! Cap ${customer.name} direset ke 0/${Customer.MAX_STAMPS}."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal memproses klaim hadiah."
            }
        }
    }

    fun saveStoreSettings(
        shopName: String,
        rewardName: String,
        sellerWhatsapp: String,
        portalUrl: String
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.saveStoreSettings(shopName, rewardName, sellerWhatsapp, portalUrl)
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessage.value = "Pengaturan toko berhasil disimpan."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan pengaturan toko."
            }
        }
    }

    fun postMessage(message: String) {
        _feedbackMessage.value = message
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun clearLatestReceipt() {
        _latestReceipt.value = null
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun <T> observeAdminStream(
        upstream: kotlinx.coroutines.flow.Flow<List<T>>,
        fallbackError: String
    ): StateFlow<UiState<List<T>>> =
        combine(isAdminUnlocked, isFirestoreAdmin) { unlocked, isAdmin ->
            unlocked && isAdmin == true
        }.flatMapLatest { allowed ->
            if (!allowed) {
                flowOf(UiState.Success(emptyList()))
            } else {
                upstream
                    .map<List<T>, UiState<List<T>>> { UiState.Success(it) }
                    .catch { error -> emit(unwrapFirestoreStreamError(error, fallbackError)) }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private fun isPureCancellation(error: Throwable): Boolean {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return firestoreError == null && error is CancellationException
    }

    private fun <T> unwrapFirestoreStreamError(error: Throwable, fallback: String): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        return UiState.Error(rootError.localizedMessage ?: fallback)
    }

    private companion object {
        const val TAG = "LoyaltyVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
