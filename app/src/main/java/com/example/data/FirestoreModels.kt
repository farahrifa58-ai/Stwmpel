package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val name: String = "",
    val whatsapp: String = "",
    val currentStamps: Int = 0,
    val totalLifetimeStamps: Int = 0,
    val redeemedRewards: Int = 0,
    val userId: String = "",
    @ServerTimestamp val lastStampAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val isRewardReady: Boolean
        get() = currentStamps >= MAX_STAMPS

    companion object {
        const val MAX_STAMPS = 10
    }
}

enum class StampRequestType(val wireValue: String, val label: String) {
    NEW_REGISTER("new_register", "Pelanggan Baru"),
    ADD_STAMP("add_stamp", "Tambah +1 Cap");

    companion object {
        fun fromWire(raw: String?): StampRequestType =
            entries.firstOrNull { it.wireValue == raw } ?: ADD_STAMP
    }
}

enum class StampRequestStatus(val wireValue: String, val label: String) {
    PENDING("pending", "Menunggu"),
    APPROVED("approved", "Disetujui"),
    REJECTED("rejected", "Ditolak");

    companion object {
        fun fromWire(raw: String?): StampRequestStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class StampRequest(
    @DocumentId val id: String = "",
    val customerWhatsapp: String = "",
    val customerName: String = "",
    val requestType: StampRequestType = StampRequestType.ADD_STAMP,
    val status: StampRequestStatus = StampRequestStatus.PENDING,
    val userId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val reviewedAt: Timestamp? = null
)

enum class StampAction(val wireValue: String, val label: String) {
    NEW_REGISTER_STAMP("new_register_stamp", "Daftar Baru +1 Cap"),
    ADD_STAMP("add_stamp", "Tambah +1 Cap"),
    CLAIM_REWARD_RESET("claim_reward_reset", "Klaim Hadiah & Reset"),
    REJECT_REQUEST("reject_request", "Pengajuan Ditolak");

    companion object {
        fun fromWire(raw: String?): StampAction =
            entries.firstOrNull { it.wireValue == raw } ?: ADD_STAMP
    }
}

@Keep
@IgnoreExtraProperties
data class StampLog(
    @DocumentId val id: String = "",
    val customerWhatsapp: String = "",
    val customerName: String = "",
    val action: StampAction = StampAction.ADD_STAMP,
    val stampBefore: Int = 0,
    val stampAfter: Int = 0,
    val userId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoreSettings(
    val shopName: String = "Kedai StempelKu",
    val rewardName: String = "Gratis 1 Paket Menu",
    val sellerWhatsapp: String = "6281234567890",
    val portalUrl: String = "stempelku://scan",
    val updatedAt: Timestamp? = null
)

data class ApprovalReceipt(
    val customerName: String,
    val customerWhatsapp: String,
    val stampBefore: Int,
    val stampAfter: Int,
    val actionLabel: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

fun DocumentSnapshot.toCustomerOrNull(): Customer? {
    if (!exists()) return null
    val wa = getString("whatsapp") ?: id
    return Customer(
        id = id,
        name = getString("name") ?: "",
        whatsapp = wa,
        currentStamps = (getLong("current_stamps") ?: 0L).toInt(),
        totalLifetimeStamps = (getLong("total_lifetime_stamps") ?: 0L).toInt(),
        redeemedRewards = (getLong("redeemed_rewards") ?: 0L).toInt(),
        userId = getString("user_id") ?: "",
        lastStampAt = getTimestamp("last_stamp_at", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        createdAt = getTimestamp("created_at", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}

fun DocumentSnapshot.toStampRequestOrNull(): StampRequest? {
    if (!exists()) return null
    return StampRequest(
        id = id,
        customerWhatsapp = getString("customer_whatsapp") ?: "",
        customerName = getString("customer_name") ?: "",
        requestType = StampRequestType.fromWire(getString("request_type")),
        status = StampRequestStatus.fromWire(getString("status")),
        userId = getString("user_id") ?: "",
        createdAt = getTimestamp("created_at", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        reviewedAt = getTimestamp("reviewed_at", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}

fun DocumentSnapshot.toStampLogOrNull(): StampLog? {
    if (!exists()) return null
    return StampLog(
        id = id,
        customerWhatsapp = getString("customer_whatsapp") ?: "",
        customerName = getString("customer_name") ?: "",
        action = StampAction.fromWire(getString("action")),
        stampBefore = (getLong("stamp_before") ?: 0L).toInt(),
        stampAfter = (getLong("stamp_after") ?: 0L).toInt(),
        userId = getString("user_id") ?: "",
        createdAt = getTimestamp("created_at", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}

fun DocumentSnapshot.toStoreSettings(): StoreSettings {
    if (!exists()) return StoreSettings()
    return StoreSettings(
        shopName = getString("shop_name") ?: "Kedai StempelKu",
        rewardName = getString("reward_name") ?: "Gratis 1 Paket Menu",
        sellerWhatsapp = getString("seller_whatsapp") ?: "6281234567890",
        portalUrl = getString("portal_url") ?: "stempelku://scan",
        updatedAt = getTimestamp("updated_at", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}
