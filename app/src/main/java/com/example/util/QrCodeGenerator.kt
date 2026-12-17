package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.data.StoreSettings
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

object QrCodeGenerator {

    fun generateQrBitmap(content: String, sizePx: Int = 640): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1
        )
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bitmap.setPixel(
                    x,
                    y,
                    if (bitMatrix[x, y]) Color.parseColor("#231915") else Color.WHITE
                )
            }
        }
        return bitmap
    }

    fun generatePrintableStandPoster(
        qrContent: String,
        settings: StoreSettings
    ): Bitmap {
        val width = 1080
        val height = 1440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                Color.parseColor("#B4431F"),
                Color.parseColor("#6E2208"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // White inner poster card
        val cardRect = RectF(64f, 64f, width - 64f, height - 64f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFDF9")
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardPaint)

        val shopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B4431F")
            textSize = 54f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(settings.shopName.take(24), width / 2f, 180f, shopPaint)

        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231915")
            textSize = 44f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("SCAN QR UNTUK CAP LOYALITAS", width / 2f, 256f, headingPaint)

        val rewardPill = RectF(160f, 290f, width - 160f, 366f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFDBD0")
        }
        canvas.drawRoundRect(rewardPill, 38f, 38f, pillPaint)

        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A2B0A")
            textSize = 30f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Kumpulkan 10 Cap = ${settings.rewardName.take(28)}", width / 2f, 338f, pillTextPaint)

        // QR Frame
        val qrSize = 620
        val qrBitmap = generateQrBitmap(qrContent, qrSize)
        val qrFrame = RectF(
            (width - qrSize) / 2f - 36f,
            420f,
            (width + qrSize) / 2f + 36f,
            420f + qrSize + 72f
        )
        val qrFramePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }
        val qrStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.parseColor("#E5CFC0")
        }
        canvas.drawRoundRect(qrFrame, 36f, 36f, qrFramePaint)
        canvas.drawRoundRect(qrFrame, 36f, 36f, qrStrokePaint)
        canvas.drawBitmap(qrBitmap, (width - qrSize) / 2f, 456f, null)

        val urlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#53433B")
            textSize = 26f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        canvas.drawText(qrContent.take(46), width / 2f, 1184f, urlPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231915")
            textSize = 30f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("1. Scan QR   •   2. Ajukan +1 Cap   •   3. Verifikasi Kasir", width / 2f, 1270f, footerPaint)

        return bitmap
    }
}
