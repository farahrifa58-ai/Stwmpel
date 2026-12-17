package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WhatsappHelper {

    private val WA_REGEX = Regex("^62[0-9]{7,14}$")

    fun normalizeWhatsapp(raw: String): String {
        val digitsOnly = raw.filter { it.isDigit() }
        return when {
            digitsOnly.isEmpty() -> ""
            digitsOnly.startsWith("62") -> digitsOnly
            digitsOnly.startsWith("0") -> "62${digitsOnly.drop(1)}"
            digitsOnly.startsWith("8") -> "62$digitsOnly"
            else -> digitsOnly
        }
    }

    fun isValidWhatsapp(normalized: String): Boolean = WA_REGEX.matches(normalized)

    fun buildCustomerStickerUrl(portalBaseUrl: String, whatsapp: String): String {
        val cleanBase = portalBaseUrl.trimEnd('/')
        return if (cleanBase.startsWith("stempelku://")) {
            "stempelku://kartu?wa=$whatsapp"
        } else {
            "$cleanBase/kartu?wa=$whatsapp"
        }
    }

    fun buildBuyerApprovalMessage(
        receipt: ApprovalReceipt,
        settings: StoreSettings
    ): String {
        val stickerUrl = buildCustomerStickerUrl(settings.portalUrl, receipt.customerWhatsapp)
        val rewardNote = if (receipt.stampAfter >= Customer.MAX_STAMPS) {
            "\nSELAMAT! Kartu Anda sudah penuh 10/10 cap dan berhak klaim *${settings.rewardName}*!"
        } else {
            "\nKumpulkan ${Customer.MAX_STAMPS - receipt.stampAfter} cap lagi untuk klaim *${settings.rewardName}*."
        }
        return buildString {
            append("Halo *${receipt.customerName}*!\n")
            append("Cap loyalitas Anda di *${settings.shopName}* baru saja disetujui.\n\n")
            append("Progress Cap: *${receipt.stampAfter}/${Customer.MAX_STAMPS} Cap*")
            append(rewardNote)
            append("\n\nLihat & simpan kartu stiker Anda:\n$stickerUrl")
        }
    }

    fun buildSellerArchiveMessage(
        receipt: ApprovalReceipt,
        settings: StoreSettings
    ): String {
        val formatter = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID"))
        val formattedTime = formatter.format(Date(receipt.timestampMillis))
        return buildString {
            append("[ARSIP STEMPEL - ${settings.shopName}]\n")
            append("Pelanggan: ${receipt.customerName}\n")
            append("No. WA: ${receipt.customerWhatsapp}\n")
            append("Aksi: ${receipt.actionLabel}\n")
            append("Cap: ${receipt.stampBefore} -> ${receipt.stampAfter}/${Customer.MAX_STAMPS}\n")
            append("Waktu: $formattedTime")
        }
    }

    fun openWhatsAppChat(context: Context, targetWhatsapp: String, message: String): Boolean {
        val normalized = normalizeWhatsapp(targetWhatsapp)
        if (!isValidWhatsapp(normalized)) return false
        val encoded = URLEncoder.encode(message, StandardCharsets.UTF_8.toString())
        val uri = Uri.parse("https://wa.me/$normalized?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
