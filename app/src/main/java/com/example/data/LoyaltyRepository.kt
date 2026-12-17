package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LoyaltyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan akun Google terlebih dahulu.")
    }

    fun observeStoreSettings(): Flow<StoreSettings> =
        db.collection("store_settings").document("default")
            .snapshots()
            .map { it.toStoreSettings() }

    fun observeCustomerByUser(userId: String): Flow<List<Customer>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "customers"
        emitAll(
            db.collection(path)
                .whereEqualTo("user_id", userId)
                .snapshots()
                .map { snapshot -> snapshot.documents.mapNotNull { it.toCustomerOrNull() } }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeCustomerRequests(userId: String): Flow<List<StampRequest>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "stamp_requests"
        emitAll(
            db.collection(path)
                .whereEqualTo("user_id", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { it.toStampRequestOrNull() }
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeCustomerLogs(userId: String): Flow<List<StampLog>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "stamp_logs"
        emitAll(
            db.collection(path)
                .whereEqualTo("user_id", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { it.toStampLogOrNull() }
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observePendingRequests(): Flow<List<StampRequest>> = flow {
        val uid = requireUserId()
        val path = "stamp_requests"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", StampRequestStatus.PENDING.wireValue)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { it.toStampRequestOrNull() }
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAllCustomers(): Flow<List<Customer>> = flow {
        val uid = requireUserId()
        val path = "customers"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { it.toCustomerOrNull() }
                        .sortedByDescending { it.currentStamps }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAllLogs(): Flow<List<StampLog>> = flow {
        val uid = requireUserId()
        val path = "stamp_logs"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { it.toStampLogOrNull() }
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.isEmailVerified && user.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)) {
            return true
        }
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun submitNewRegisterRequest(name: String, rawWhatsapp: String): Result<String> {
        val cleanName = name.trim()
        val normalizedWa = WhatsappHelper.normalizeWhatsapp(rawWhatsapp)
        if (cleanName.isEmpty() || cleanName.length > 80) {
            return Result.failure(IllegalArgumentException("Nama harus diisi (1–80 karakter)."))
        }
        if (!WhatsappHelper.isValidWhatsapp(normalizedWa)) {
            return Result.failure(IllegalArgumentException("Nomor WhatsApp tidak valid (contoh: 08123456789)."))
        }

        var path = "stamp_requests"
        return try {
            val uid = requireUserId()
            val reqRef = db.collection("stamp_requests").document()
            path = reqRef.path
            val payload = mapOf(
                "customer_whatsapp" to normalizedWa,
                "customer_name" to cleanName,
                "request_type" to StampRequestType.NEW_REGISTER.wireValue,
                "status" to StampRequestStatus.PENDING.wireValue,
                "user_id" to uid,
                "created_at" to FieldValue.serverTimestamp()
            )
            reqRef.set(payload).await()
            Result.success(normalizedWa)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitAddStampRequest(customer: Customer): Result<Unit> {
        if (customer.currentStamps >= Customer.MAX_STAMPS) {
            return Result.failure(IllegalStateException("Kartu sudah penuh 10/10 cap! Silakan klaim hadiah terlebih dahulu di kasir."))
        }
        var path = "stamp_requests"
        return try {
            val uid = requireUserId()
            val reqRef = db.collection("stamp_requests").document()
            path = reqRef.path
            val payload = mapOf(
                "customer_whatsapp" to customer.whatsapp,
                "customer_name" to customer.name,
                "request_type" to StampRequestType.ADD_STAMP.wireValue,
                "status" to StampRequestStatus.PENDING.wireValue,
                "user_id" to uid,
                "created_at" to FieldValue.serverTimestamp()
            )
            reqRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun approveStampRequest(request: StampRequest): Result<ApprovalReceipt> {
        var path = "stamp_requests/${request.id}"
        return try {
            requireUserId()
            require(request.id.isNotBlank()) { "Request ID cannot be blank" }
            val customerRef = db.collection("customers").document(request.customerWhatsapp)
            val requestRef = db.collection("stamp_requests").document(request.id)
            val logRef = db.collection("stamp_logs").document()
            path = customerRef.path

            val existingSnap = customerRef.get().await()
            val existingCustomer = existingSnap.toCustomerOrNull()
            val stampBefore = existingCustomer?.currentStamps ?: 0

            if (stampBefore >= Customer.MAX_STAMPS) {
                return Result.failure(
                    IllegalStateException("Pelanggan ${request.customerName} sudah memiliki 10/10 cap. Klaim hadiah dahulu sebelum menambah cap.")
                )
            }

            val stampAfter = (stampBefore + 1).coerceAtMost(Customer.MAX_STAMPS)
            val lifetimeAfter = (existingCustomer?.totalLifetimeStamps ?: 0) + 1
            val action = if (existingCustomer == null) {
                StampAction.NEW_REGISTER_STAMP
            } else {
                StampAction.ADD_STAMP
            }

            val batch = db.batch()
            if (existingCustomer == null) {
                batch.set(
                    customerRef,
                    mapOf(
                        "name" to request.customerName,
                        "whatsapp" to request.customerWhatsapp,
                        "current_stamps" to stampAfter,
                        "total_lifetime_stamps" to lifetimeAfter,
                        "redeemed_rewards" to 0,
                        "user_id" to request.userId,
                        "last_stamp_at" to FieldValue.serverTimestamp(),
                        "created_at" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    customerRef,
                    mapOf(
                        "name" to request.customerName,
                        "current_stamps" to stampAfter,
                        "total_lifetime_stamps" to lifetimeAfter,
                        "last_stamp_at" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.update(
                requestRef,
                mapOf(
                    "status" to StampRequestStatus.APPROVED.wireValue,
                    "reviewed_at" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                logRef,
                mapOf(
                    "customer_whatsapp" to request.customerWhatsapp,
                    "customer_name" to request.customerName,
                    "action" to action.wireValue,
                    "stamp_before" to stampBefore,
                    "stamp_after" to stampAfter,
                    "user_id" to request.userId,
                    "created_at" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()

            Result.success(
                ApprovalReceipt(
                    customerName = request.customerName,
                    customerWhatsapp = request.customerWhatsapp,
                    stampBefore = stampBefore,
                    stampAfter = stampAfter,
                    actionLabel = action.label
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectStampRequest(request: StampRequest): Result<Unit> {
        var path = "stamp_requests/${request.id}"
        return try {
            requireUserId()
            val customerSnap = db.collection("customers").document(request.customerWhatsapp).get().await()
            val currentStamps = customerSnap.toCustomerOrNull()?.currentStamps ?: 0
            val requestRef = db.collection("stamp_requests").document(request.id)
            val logRef = db.collection("stamp_logs").document()

            val batch = db.batch()
            batch.update(
                requestRef,
                mapOf(
                    "status" to StampRequestStatus.REJECTED.wireValue,
                    "reviewed_at" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "customer_whatsapp" to request.customerWhatsapp,
                    "customer_name" to request.customerName,
                    "action" to StampAction.REJECT_REQUEST.wireValue,
                    "stamp_before" to currentStamps,
                    "stamp_after" to currentStamps,
                    "user_id" to request.userId,
                    "created_at" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimRewardAndReset(customer: Customer): Result<ApprovalReceipt> {
        if (customer.currentStamps < Customer.MAX_STAMPS) {
            return Result.failure(IllegalStateException("Cap belum mencapai 10/10 untuk klaim hadiah."))
        }
        val path = "customers/${customer.whatsapp}"
        return try {
            requireUserId()
            val customerRef = db.collection("customers").document(customer.whatsapp)
            val logRef = db.collection("stamp_logs").document()

            val batch = db.batch()
            batch.update(
                customerRef,
                mapOf(
                    "current_stamps" to 0,
                    "redeemed_rewards" to customer.redeemedRewards + 1,
                    "last_stamp_at" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "customer_whatsapp" to customer.whatsapp,
                    "customer_name" to customer.name,
                    "action" to StampAction.CLAIM_REWARD_RESET.wireValue,
                    "stamp_before" to customer.currentStamps,
                    "stamp_after" to 0,
                    "user_id" to customer.userId,
                    "created_at" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(
                ApprovalReceipt(
                    customerName = customer.name,
                    customerWhatsapp = customer.whatsapp,
                    stampBefore = customer.currentStamps,
                    stampAfter = 0,
                    actionLabel = StampAction.CLAIM_REWARD_RESET.label
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStoreSettings(
        shopName: String,
        rewardName: String,
        rawSellerWhatsapp: String,
        portalUrl: String
    ): Result<Unit> {
        val cleanShop = shopName.trim()
        val cleanReward = rewardName.trim()
        val cleanWa = WhatsappHelper.normalizeWhatsapp(rawSellerWhatsapp)
        val cleanPortal = portalUrl.trim().ifBlank { "stempelku://scan" }

        if (cleanShop.isEmpty() || cleanShop.length > 80) {
            return Result.failure(IllegalArgumentException("Nama toko harus diisi (1–80 karakter)."))
        }
        if (cleanReward.isEmpty() || cleanReward.length > 100) {
            return Result.failure(IllegalArgumentException("Nama hadiah harus diisi (1–100 karakter)."))
        }
        if (!WhatsappHelper.isValidWhatsapp(cleanWa)) {
            return Result.failure(IllegalArgumentException("Nomor WA penjual tidak valid (contoh: 08123456789)."))
        }

        val path = "store_settings/default"
        return try {
            requireUserId()
            db.collection("store_settings").document("default").set(
                mapOf(
                    "shop_name" to cleanShop,
                    "reward_name" to cleanReward,
                    "seller_whatsapp" to cleanWa,
                    "portal_url" to cleanPortal,
                    "updated_at" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "farahrifa58@gmail.com"
    }
}
